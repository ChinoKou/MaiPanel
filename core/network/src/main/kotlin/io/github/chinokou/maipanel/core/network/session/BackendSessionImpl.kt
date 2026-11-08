package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WsTokenDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.raw.RawRequests
import io.github.chinokou.maipanel.core.network.raw.RawRequestsImpl
import io.github.chinokou.maipanel.core.network.realtime.OkHttpRealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.realtime.WsTokenSource
import io.github.chinokou.maipanel.core.network.stream.OkHttpStreamReader
import io.github.chinokou.maipanel.core.network.stream.StreamReader
import io.github.chinokou.maipanel.core.network.transfer.OkHttpTransferChannel
import io.github.chinokou.maipanel.core.network.transfer.TransferChannel
import io.github.chinokou.maipanel.core.security.Secret
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

/** 关闭会话时等待已取消调用交付回调的上限。 */
private const val CLOSE_TIMEOUT_MILLIS: Long = 200

/**
 * 会话的实现（docs/ARCHITECTURE.md §6.1、§6.5、§6.6）。
 *
 * Retrofit、原始请求、流、传输与实时通道共用同一个 OkHttp 客户端；[close] 先关闭实时通道，再取消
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
) : BackendSession {
    @Volatile
    private var closed: Boolean = false
    private val realtimeLock: Any = Any()
    private var realtimeChannel: RealtimeChannel? = null
    private var realtimeEndpoint: RealtimeEndpoint? = null
    private var realtimeTokenSource: WsTokenSource? = null
    private var realtimeTiming: RealtimeTiming? = null

    override val raw: RawRequests =
        RawRequestsImpl(client = client, endpoint = endpoint, logger = logger, dispatchers = dispatchers)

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
                                RequestSummary(method = "POST", pathTemplate = "/api/webui/ws-token"),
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
        channel?.close()
        dispatcher.cancelAll()
        dispatcher.executorService.shutdown()
        try {
            dispatcher.executorService.awaitTermination(CLOSE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        connectionPool.evictAll()
    }
}
