package io.github.chinokou.maipanel.core.network.raw

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.wireName
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.time.Duration

/** 对当前会话端点执行原始请求（docs/ARCHITECTURE.md §6.6 第 7 条）。 */
public interface RawRequests {
    /**
     * 执行 [request]。
     *
     * HTTP 状态原样返回；网络失败返回 [ApiError.Network]。路径与请求头的非法输入属于调用方错误，
     * 抛出 [IllegalArgumentException]；401 与 429 仍由会话的鉴权事件通道发出。
     */
    public suspend fun execute(request: RawRequest): ApiResult<RawResponse>
}

/**
 * 原始请求的实现（docs/ARCHITECTURE.md §6.6 第 3、7 条）。
 *
 * 与 Api 方法共用会话的 OkHttp 客户端：同源检查、basePath 拼接、User-Agent、Cookie 注入与鉴权事件
 * 识别都在请求管线中执行。本类只负责把 [RawRequest] 变成请求并读取响应体。
 *
 * 请求带 [RawRequestMarker] 标记：文件传输令牌路径与编码分隔符的检查只对原始请求执行，加了标记后
 * 拦截器能区分两类请求。响应体读取在注入的 IO 调度器上执行（[AppDispatchers]）。
 */
internal class RawRequestsImpl(
    private val client: OkHttpClient,
    private val endpoint: ServerEndpoint,
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
) : RawRequests {
    override suspend fun execute(request: RawRequest): ApiResult<RawResponse> {
        require(!request.path.contains("://")) {
            "原始请求的路径不允许绝对 URL：${request.path}"
        }
        require(request.path.startsWith("/")) {
            "原始请求的路径必须以 / 开头（相对会话端点）：${request.path}"
        }
        request.headers.forEach { (name, _) ->
            require(!name.equals(COOKIE_HEADER, ignoreCase = true) && !name.equals(AUTHORIZATION_HEADER, ignoreCase = true)) {
                "原始请求不允许设置 $name 头"
            }
        }
        val url: HttpUrl = buildUrl(request)
        val builder: Request.Builder =
            Request
                .Builder()
                .url(url)
                .method(request.method, request.body?.toRequestBody(request.contentType?.toMediaTypeOrNull()))
                .tag(RawRequestMarker::class, RawRequestMarker)
        request.headers.forEach { (name, value) -> builder.addHeader(name, value) }
        val call = client.newCall(builder.build())
        var startedAt: Long = System.nanoTime()
        return try {
            withContext(dispatchers.io) {
                startedAt = System.nanoTime()
                call.execute().use { response: Response ->
                    val body: BodyRead = readBody(response)
                    val elapsed: Duration = Duration.ofNanos(System.nanoTime() - startedAt)
                    logger.info("${request.method} RAW ${response.code} ${elapsed.toMillis()}ms")
                    ApiResult.Success(
                        RawResponse(
                            status = response.code,
                            headers = response.headers.toList(),
                            contentType = response.body.contentType()?.toString(),
                            body = body.bytes,
                            truncated = body.truncated,
                            elapsed = elapsed,
                        ),
                    )
                }
            }
        } catch (error: IOException) {
            val elapsed: Duration = Duration.ofNanos(System.nanoTime() - startedAt)
            logger.info("${request.method} RAW - ${elapsed.toMillis()}ms")
            ApiResult.Failure(
                ApiError.Network(RequestSummary(method = request.method, pathTemplate = request.path), mapNetworkFailure(error)),
            )
        }
    }

    private fun buildUrl(request: RawRequest): HttpUrl {
        val builder: HttpUrl.Builder =
            HttpUrl
                .Builder()
                .scheme(endpoint.scheme.wireName)
                .host(endpoint.host)
                .port(endpoint.port)
                .encodedPath(request.path)
        request.query.forEach { (name, value) -> builder.addQueryParameter(name, value) }
        return builder.build()
    }

    /** 读取响应体，最多 [MAX_RESPONSE_BYTES]；超出时截断并置 [BodyRead.truncated]。 */
    private fun readBody(response: Response): BodyRead {
        val buffer = Buffer()
        val source = response.body.source()
        var total: Long = 0L
        while (true) {
            val read: Long = source.read(buffer, READ_CHUNK_BYTES)
            if (read == -1L) {
                break
            }
            total += read
            if (total > MAX_RESPONSE_BYTES) {
                return BodyRead(bytes = buffer.readByteArray(MAX_RESPONSE_BYTES), truncated = true)
            }
        }
        return BodyRead(bytes = buffer.readByteArray(), truncated = false)
    }

    private data class BodyRead(
        val bytes: ByteArray,
        val truncated: Boolean,
    )

    private companion object {
        private const val COOKIE_HEADER: String = "Cookie"
        private const val AUTHORIZATION_HEADER: String = "Authorization"
        private const val MAX_RESPONSE_BYTES: Long = 8L * 1024L * 1024L
        private const val READ_CHUNK_BYTES: Long = 64L * 1024L
    }
}

/** 原始请求的标记；路径检查只对带这个标记的请求执行（docs/ARCHITECTURE.md §6.6 第 3 条）。 */
internal object RawRequestMarker
