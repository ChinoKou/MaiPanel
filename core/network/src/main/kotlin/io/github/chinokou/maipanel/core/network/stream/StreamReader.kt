package io.github.chinokou.maipanel.core.network.stream

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.StreamEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.wireName
import io.github.chinokou.maipanel.core.network.pipeline.decodeFailureReason
import io.github.chinokou.maipanel.core.network.pipeline.httpErrorFor
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.time.Duration

/** NDJSON 流读取（docs/ARCHITECTURE.md §6.6 第 1 条）。 */
public interface StreamReader {
    /**
     * 读取 [endpoint] 的 NDJSON 流。
     *
     * 每个完整行发出一个 [ApiResult]：解码成功发 `Success`，单行解码失败发一次 `Contract` 失败后
     * 继续读取；连接或 HTTP 错误发一次失败并结束流。收集协程被取消时请求随之取消。
     */
    public fun <Payload : Any, Element : Any> read(
        endpoint: StreamEndpoint<Payload, Element>,
        request: Payload,
    ): Flow<ApiResult<Element>>
}

/** 基于会话 OkHttp 客户端的流读取实现（docs/ARCHITECTURE.md §6.6 第 1 条）。 */
internal class OkHttpStreamReader(
    client: OkHttpClient,
    private val endpoint: ServerEndpoint,
    private val clock: Clock,
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
) : StreamReader {
    /** 流式读取不设读取超时，由服务端结束流（docs/ARCHITECTURE.md §6.4 第 5 条）。 */
    private val streamingClient: OkHttpClient = client.newBuilder().readTimeout(Duration.ZERO).build()

    override fun <Payload : Any, Element : Any> read(
        endpoint: StreamEndpoint<Payload, Element>,
        request: Payload,
    ): Flow<ApiResult<Element>> {
        val summary: RequestSummary = RequestSummary(method = endpoint.method.name, pathTemplate = endpoint.pathTemplate)
        val bodyText: String = ContractJson.encodeToString(endpoint.requestSerializer, request)
        val httpRequest: Request =
            Request
                .Builder()
                .url(streamUrl(endpoint))
                .method(endpoint.method.name, bodyText.toRequestBody(JSON_MEDIA_TYPE))
                .build()
        return channelFlow {
            val call: Call = streamingClient.newCall(httpRequest)
            val cancellation = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
            try {
                readLines(call = call, endpoint = endpoint, summary = summary)
            } finally {
                cancellation.dispose()
                call.cancel()
            }
        }
    }

    private suspend fun <Element : Any> ProducerScope<ApiResult<Element>>.readLines(
        call: Call,
        endpoint: StreamEndpoint<*, Element>,
        summary: RequestSummary,
    ) {
        try {
            withContext(dispatchers.io) {
                call.execute().use { response: Response ->
                    if (!response.isSuccessful) {
                        val errorBody: String = response.body.string()
                        send(
                            ApiResult.Failure(
                                httpErrorFor(
                                    code = response.code,
                                    errorBodyText = errorBody,
                                    headers = response.headers,
                                    now = clock.now(),
                                    summary = summary,
                                ),
                            ),
                        )
                        return@use
                    }
                    logger.info("${endpoint.method.name} ${endpoint.pathTemplate} ${response.code}")
                    val source = response.body.source()
                    while (true) {
                        val line: String = source.readUtf8Line() ?: break
                        if (line.isBlank()) {
                            continue
                        }
                        send(decodeLine(endpoint = endpoint, summary = summary, line = line))
                    }
                }
            }
        } catch (error: IOException) {
            if (currentCoroutineContext().isActive) {
                send(ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error))))
            }
        }
    }

    private fun <Element : Any> decodeLine(
        endpoint: StreamEndpoint<*, Element>,
        summary: RequestSummary,
        line: String,
    ): ApiResult<Element> =
        try {
            ApiResult.Success(ContractJson.decodeFromString(endpoint.elementSerializer, line))
        } catch (error: SerializationException) {
            ApiResult.Failure(ApiError.Contract(summary, decodeFailureReason(error)))
        }

    private fun streamUrl(endpoint: StreamEndpoint<*, *>): HttpUrl {
        val builder: HttpUrl.Builder =
            HttpUrl
                .Builder()
                .scheme(this.endpoint.scheme.wireName)
                .host(this.endpoint.host)
                .port(this.endpoint.port)
        endpoint.pathTemplate
            .split('/')
            .filter { segment -> segment.isNotEmpty() }
            .forEach { segment -> builder.addPathSegment(segment) }
        return builder.build()
    }

    private companion object {
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
