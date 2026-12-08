package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WsTokenDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryReportDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryResponseDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeRuntimeProfileDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelHandle
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelTelemetry
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.pipeline.httpErrorFor
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import io.github.chinokou.maipanel.core.network.realtime.OkHttpRealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.realtime.WsTokenSource
import io.github.chinokou.maipanel.core.network.stream.OkHttpStreamReader
import io.github.chinokou.maipanel.core.network.stream.StreamReader
import io.github.chinokou.maipanel.core.network.transfer.OkHttpTransferChannel
import io.github.chinokou.maipanel.core.network.transfer.TransferChannel
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import retrofit2.Retrofit
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

/** 关闭会话时等待已取消调用交付回调的上限。 */
private const val CLOSE_TIMEOUT_MILLIS: Long = 200
private val JSON_UTF8_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * 会话的实现（docs/ARCHITECTURE.md §6.1、§6.5、§6.6）。
 *
 * Retrofit、流、传输与实时通道共用同一个 OkHttp 客户端；[close] 先关闭实时通道，再取消
 * 全部调用并释放连接池与调度器。
 */
internal class BackendSessionImpl(
    override val id: SessionId,
    override val endpoint: ServerEndpoint,
    private val retrofit: Retrofit,
    private val dispatcher: Dispatcher,
    private val connectionPool: ConnectionPool,
    private val client: OkHttpClient,
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
    private val authEvents: AuthEvents,
    private val clock: Clock,
    override val isBridgeSession: Boolean = false,
    private val bridgeTelemetryProvider: (() -> BridgeTunnelTelemetry)? = null,
    private val detachTunnelHandle: (() -> BridgeTunnelHandle?)? = null,
    private val onClose: () -> Unit = {},
) : BackendSession,
    PlatformCallFactoryOwner {
    @Volatile
    private var closed: Boolean = false
    private val realtimeLock: Any = Any()
    private var realtimeChannel: RealtimeChannel? = null
    private var realtimeEndpoint: RealtimeEndpoint? = null
    private var realtimeTokenSource: WsTokenSource? = null
    private var realtimeTiming: RealtimeTiming? = null

    override val streams: StreamReader =
        OkHttpStreamReader(
            client = client,
            endpoint = endpoint,
            clock = clock,
            logger = logger,
            dispatchers = dispatchers,
        )

    override val transfers: TransferChannel =
        OkHttpTransferChannel(
            client = client,
            endpoint = endpoint,
            clock = clock,
            logger = logger,
            dispatchers = dispatchers,
        )

    override fun <T : Any> api(service: KClass<T>): T {
        check(!closed) { "会话已关闭，不能再取得 Api 实现" }
        return retrofit.create(service.java)
    }

    override suspend fun fetchBridgeRuntimeProfile(): ApiResult<BridgeRuntimeProfileDto>? {
        check(!closed) { "会话已关闭，不能读取远程桥运行配置" }
        if (!isBridgeSession) {
            return null
        }
        val summary = RequestSummary(method = "GET", pathTemplate = "/_bridge/v1/profile")
        val url: HttpUrl =
            HttpUrl
                .Builder()
                .scheme(if (endpoint.scheme == Scheme.Https) "https" else "http")
                .host(endpoint.host)
                .port(endpoint.port)
                .addPathSegment("_bridge")
                .addPathSegment("v1")
                .addPathSegment("profile")
                .build()
        val request: Request =
            Request
                .Builder()
                .url(url)
                .get()
                .build()
        return withContext(dispatchers.io) {
            try {
                client.newCall(request).execute().use { response: Response ->
                    val text: String = response.body.string()
                    if (!response.isSuccessful) {
                        ApiResult.Failure(
                            httpErrorFor(
                                code = response.code,
                                errorBodyText = text,
                                headers = response.headers,
                                now = clock.now(),
                                summary = summary,
                            ),
                        )
                    } else {
                        try {
                            ApiResult.Success(
                                ContractJson.decodeFromString(BridgeRuntimeProfileDto.serializer(), text),
                            )
                        } catch (_: SerializationException) {
                            ApiResult.Failure(ApiError.Contract(summary, "远程桥运行配置格式不合法"))
                        }
                    }
                }
            } catch (error: IOException) {
                ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))
            }
        }
    }

    override suspend fun reportBridgeTelemetry(report: BridgeClientTelemetryReportDto): ApiResult<BridgeClientTelemetryResponseDto>? {
        if (closed || !isBridgeSession) {
            return null
        }
        val summary = RequestSummary(method = "POST", pathTemplate = "/_bridge/v1/telemetry")
        val url: HttpUrl =
            HttpUrl
                .Builder()
                .scheme(if (endpoint.scheme == Scheme.Https) "https" else "http")
                .host(endpoint.host)
                .port(endpoint.port)
                .addPathSegment("_bridge")
                .addPathSegment("v1")
                .addPathSegment("telemetry")
                .build()
        val bodyText: String = ContractJson.encodeToString(BridgeClientTelemetryReportDto.serializer(), report)
        val request: Request =
            Request
                .Builder()
                .url(url)
                .post(bodyText.toRequestBody(JSON_UTF8_MEDIA_TYPE))
                .build()
        return withContext(dispatchers.io) {
            try {
                client.newCall(request).execute().use { response: Response ->
                    val text: String = response.body.string()
                    if (!response.isSuccessful) {
                        ApiResult.Failure(
                            httpErrorFor(
                                code = response.code,
                                errorBodyText = text,
                                headers = response.headers,
                                now = clock.now(),
                                summary = summary,
                            ),
                        )
                    } else if (text.isBlank()) {
                        ApiResult.Success(BridgeClientTelemetryResponseDto())
                    } else {
                        try {
                            ApiResult.Success(
                                ContractJson.decodeFromString(BridgeClientTelemetryResponseDto.serializer(), text),
                            )
                        } catch (error: SerializationException) {
                            ApiResult.Failure(
                                ApiError.Contract(summary, "遥测响应格式无法解析：${error.message.orEmpty()}"),
                            )
                        }
                    }
                }
            } catch (error: IOException) {
                ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))
            }
        }
    }

    override fun readBridgeTunnelTelemetry(): BridgeTunnelTelemetry? {
        if (closed || !isBridgeSession) {
            return null
        }
        return bridgeTelemetryProvider?.invoke()
    }

    override fun detachBridgeTunnelHandle(): BridgeTunnelHandle? {
        if (closed || !isBridgeSession) {
            return null
        }
        return detachTunnelHandle?.invoke()
    }

    override fun callFactoryForPlatform(): Call.Factory {
        check(!closed) { "会话已关闭，不能再取得平台 Call.Factory" }
        return client
    }

    override fun realtime(
        endpoint: RealtimeEndpoint,
        timing: RealtimeTiming,
    ): RealtimeChannel = realtime(endpoint = endpoint, tokenSource = defaultWsTokenSource, timing = timing)

    private val wsTokenApi: AuthApi by lazy { api(AuthApi::class) }

    private val defaultWsTokenSource: WsTokenSource =
        WsTokenSource {
            when (val result: ApiResult<WsTokenDto> = wsTokenApi.wsToken()) {
                is ApiResult.Success -> {
                    val token: Secret? = result.value.token
                    if (token == null) {
                        ApiResult.Failure(
                            ApiError.Contract(
                                RequestSummary(method = "GET", pathTemplate = "/api/webui/ws-token"),
                                "ws-token 响应缺少 token",
                            ),
                        )
                    } else {
                        ApiResult.Success(token)
                    }
                }

                is ApiResult.Failure -> {
                    result
                }
            }
        }

    override fun realtime(
        endpoint: RealtimeEndpoint,
        tokenSource: WsTokenSource,
        timing: RealtimeTiming,
    ): RealtimeChannel =
        synchronized(realtimeLock) {
            check(!closed) { "会话已关闭，不能再建立实时通道" }
            val existing: RealtimeChannel? = realtimeChannel
            if (existing != null) {
                check(realtimeEndpoint == endpoint && realtimeTokenSource === tokenSource && realtimeTiming == timing) {
                    "同一会话的实时通道参数与首次建立时不一致"
                }
                return existing
            }
            OkHttpRealtimeChannel(
                client = client,
                endpoint = this.endpoint,
                declaration = endpoint,
                tokenSource = tokenSource,
                authEvents = authEvents,
                logger = logger,
                dispatchers = dispatchers,
                timing = timing,
            ).also { channel ->
                realtimeChannel = channel
                realtimeEndpoint = endpoint
                realtimeTokenSource = tokenSource
                realtimeTiming = timing
            }
        }

    /**
     * 关闭会话：先关闭实时通道，再取消全部调用、等待已取消调用的失败回调交付完，最后释放连接池与
     * 调度器。等待有上限：取消后的回调通常在毫秒级完成，超过上限继续关闭，不阻塞调用方。
     */
    override fun close() {
        if (closed) {
            return
        }
        closed = true
        val channel: RealtimeChannel? =
            synchronized(realtimeLock) {
                realtimeChannel.also { realtimeChannel = null }
            }
        runNetworkCloseOffMainThread(dispatchers.io) {
            channel?.close()
            dispatcher.cancelAll()
            dispatcher.executorService.shutdown()
            try {
                dispatcher.executorService.awaitTermination(CLOSE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            connectionPool.evictAll()
            onClose()
        }
    }
}
