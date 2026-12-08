package io.github.chinokou.maipanel.core.network.transfer

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TokenUsage
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.IOException
import java.time.Duration

/** 文件传输令牌请求的标记：请求管线据此不注入 Cookie（docs/ARCHITECTURE.md §6.6 第 3 条）。 */
internal object TransferTokenMarker

/**
 * 上传与下载通道的实现（docs/ARCHITECTURE.md §6.6 第 2、3、4 条）。
 *
 * 与 Api 方法共用会话的 OkHttp 客户端：同源检查、basePath 拼接、User-Agent 与鉴权事件识别都在请求
 * 管线里执行；令牌请求额外带 [TransferTokenMarker]，请求管线不为它注入 Cookie。传输是流式的，
 * 不设读取超时（§6.4 第 5 条）。
 */
internal class OkHttpTransferChannel(
    client: OkHttpClient,
    private val endpoint: ServerEndpoint,
    private val clock: Clock,
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
) : TransferChannel {
    private val streamingClient: OkHttpClient = client.newBuilder().readTimeout(Duration.ZERO).build()

    override fun <Payload : Any> upload(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        file: TransferFile,
        query: List<Pair<String, String>>,
        fields: List<Pair<String, String>>,
        decode: (String) -> Payload,
    ): Flow<TransferEvent<Payload>> {
        requireUploadShape(endpoint)
        return when (endpoint.shape) {
            is TransferShape.MultipartUpload -> {
                uploadFiles(
                    endpoint = endpoint,
                    parameters = parameters,
                    files = listOf(file),
                    query = query,
                    fields = fields,
                    decode = decode,
                )
            }

            else -> {
                executeUpload(
                    endpoint = endpoint,
                    parameters = parameters,
                    query = query,
                    decode = decode,
                    buildBody = { reportProgress ->
                        val fileLength: Long = file.source.contentLength()
                        streamingRequestBody(file = file) { transferred ->
                            reportProgress(transferred, fileLength)
                        }
                    },
                )
            }
        }
    }

    override fun <Payload : Any> uploadFiles(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        files: List<TransferFile>,
        query: List<Pair<String, String>>,
        fields: List<Pair<String, String>>,
        decode: (String) -> Payload,
    ): Flow<TransferEvent<Payload>> {
        val shape: TransferShape.MultipartUpload =
            endpoint.shape as? TransferShape.MultipartUpload
                ?: throw IllegalArgumentException("端点不是 multipart 上传形态：${endpoint.method.name} ${endpoint.pathTemplate}")
        require(files.isNotEmpty()) { "multipart 上传至少需要一个文件：${endpoint.pathTemplate}" }
        return executeUpload(
            endpoint = endpoint,
            parameters = parameters,
            query = query,
            decode = decode,
            buildBody = { reportProgress ->
                val lengths: List<Long> = files.map { item -> item.source.contentLength() }
                val totalLength: Long = if (lengths.any { it < 0L }) -1L else lengths.sum()
                val progressByFile = LongArray(files.size)
                val builder: MultipartBody.Builder = MultipartBody.Builder().setType(MultipartBody.FORM)
                fields.forEach { (name, value) -> builder.addFormDataPart(name, value) }
                files.forEachIndexed { index, item ->
                    builder.addFormDataPart(
                        shape.fileFieldName,
                        item.name,
                        streamingRequestBody(file = item) { transferred ->
                            progressByFile[index] = transferred
                            reportProgress(progressByFile.sum(), totalLength)
                        },
                    )
                }
                builder.build()
            },
        )
    }

    private fun <Payload : Any> executeUpload(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        query: List<Pair<String, String>>,
        decode: (String) -> Payload,
        buildBody: (reportProgress: (Long, Long) -> Unit) -> RequestBody,
    ): Flow<TransferEvent<Payload>> {
        val summary: RequestSummary = summaryOf(endpoint)
        return channelFlow {
            val body: RequestBody =
                buildBody { transferred, totalBytes ->
                    trySend(TransferEvent.Progress(bytesTransferred = transferred, totalBytes = totalBytes))
                }
            val request: Request =
                requestBuilder(endpoint = endpoint, parameters = parameters, query = query)
                    .method(endpoint.method.name, body)
                    .build()
            val call = streamingClient.newCall(request)
            val cancellation = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
            try {
                withContext(dispatchers.io) {
                    call.execute().use { response: Response ->
                        val text: String = response.body.string()
                        if (!response.isSuccessful) {
                            send(TransferEvent.Completed(failureFrom(response = response, body = text, summary = summary)))
                            return@use
                        }
                        val envelopeFailure: ApiResult.Failure? =
                            envelopeFailureOf(endpoint = endpoint, body = text, summary = summary)
                        if (envelopeFailure != null) {
                            send(TransferEvent.Completed(envelopeFailure))
                            return@use
                        }
                        val result: ApiResult<Payload> =
                            try {
                                ApiResult.Success(decode(text))
                            } catch (error: SerializationException) {
                                ApiResult.Failure(ApiError.Contract(summary, decodeFailureReason(error)))
                            }
                        logger.info("${endpoint.method.name} ${endpoint.pathTemplate} ${response.code}")
                        send(TransferEvent.Completed(result))
                    }
                }
            } catch (error: IOException) {
                if (currentCoroutineContext().isActive) {
                    send(TransferEvent.Completed(ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))))
                }
            } finally {
                cancellation.dispose()
                call.cancel()
            }
        }
    }

    override fun download(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        sink: TransferSink,
        resume: TransferResume?,
        query: List<Pair<String, String>>,
    ): Flow<TransferEvent<TransferDownload>> {
        val rangeSupported: Boolean
        val etagSupported: Boolean
        when (val shape = endpoint.shape) {
            is TransferShape.Download -> {
                rangeSupported = shape.rangeSupported
                etagSupported = shape.etagSupported
            }

            is TransferShape.Token -> {
                require(shape.usage == TokenUsage.Download) {
                    "端点不是下载形态：${endpoint.method.name} ${endpoint.pathTemplate}"
                }
                rangeSupported = true
                etagSupported = true
            }

            else -> {
                throw IllegalArgumentException("端点不是下载形态：${endpoint.method.name} ${endpoint.pathTemplate}")
            }
        }
        val summary: RequestSummary = summaryOf(endpoint)
        return channelFlow {
            try {
                downloadToSink(
                    endpoint = endpoint,
                    parameters = parameters,
                    sink = sink,
                    resume = resume,
                    query = query,
                    rangeSupported = rangeSupported,
                    etagSupported = etagSupported,
                    summary = summary,
                )
            } finally {
                sink.close()
            }
        }
    }

    override suspend fun probe(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        query: List<Pair<String, String>>,
    ): ApiResult<TransferDownload> {
        val tokenMetadata: Boolean =
            (endpoint.shape as? TransferShape.Token)?.usage == TokenUsage.Metadata
        require(tokenMetadata || endpoint.method == EndpointMethod.HEAD) {
            "端点不是元数据探测形态：${endpoint.method.name} ${endpoint.pathTemplate}"
        }
        val summary: RequestSummary = summaryOf(endpoint)
        val request: Request =
            requestBuilder(endpoint = endpoint, parameters = parameters, query = query)
                .method(EndpointMethod.HEAD.name, null)
                .build()
        return try {
            withContext(dispatchers.io) {
                streamingClient.newCall(request).execute().use { response: Response ->
                    if (!response.isSuccessful) {
                        return@use ApiResult.Failure(
                            httpErrorFor(
                                code = response.code,
                                errorBodyText = response.body.string(),
                                headers = response.headers,
                                now = clock.now(),
                                summary = summary,
                            ),
                        )
                    }
                    ApiResult.Success(
                        TransferDownload(
                            bytes = response.header(CONTENT_LENGTH_HEADER)?.toLongOrNull() ?: -1L,
                            etag = response.header(ETAG_HEADER),
                            contentType = response.header(CONTENT_TYPE_HEADER),
                        ),
                    )
                }
            }
        } catch (error: IOException) {
            ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))
        }
    }

    private suspend fun ProducerScope<TransferEvent<TransferDownload>>.downloadToSink(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        sink: TransferSink,
        resume: TransferResume?,
        query: List<Pair<String, String>>,
        rangeSupported: Boolean,
        etagSupported: Boolean,
        summary: RequestSummary,
    ) {
        val resumeEtag: String? = if (etagSupported) resume?.etag else null
        var resumeFromLocal: Boolean = rangeSupported && resume != null && sink.existingBytes() > 0L
        var attempt: Int = 0
        while (attempt < MAX_DOWNLOAD_ATTEMPTS) {
            attempt += 1
            val startOffset: Long = if (resumeFromLocal) sink.existingBytes() else 0L
            val requestBuilder: Request.Builder = requestBuilder(endpoint = endpoint, parameters = parameters, query = query)
            if (startOffset > 0L) {
                requestBuilder.header(RANGE_HEADER, "bytes=$startOffset-")
                resumeEtag?.let { etag -> requestBuilder.header(IF_RANGE_HEADER, etag) }
            }
            val call = streamingClient.newCall(requestBuilder.build())
            val cancellation = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
            var retryFromScratch: Boolean = false
            try {
                withContext(dispatchers.io) {
                    call.execute().use { response: Response ->
                        if (response.code == HTTP_RANGE_NOT_SATISFIABLE) {
                            if (attempt < MAX_DOWNLOAD_ATTEMPTS && sink.existingBytes() > 0L) {
                                sink.reset()
                                resumeFromLocal = false
                                retryFromScratch = true
                            } else {
                                send(
                                    TransferEvent.Completed(
                                        failureFrom(response = response, body = response.body.string(), summary = summary),
                                    ),
                                )
                            }
                            return@use
                        }
                        if (!response.isSuccessful) {
                            send(
                                TransferEvent.Completed(
                                    failureFrom(response = response, body = response.body.string(), summary = summary),
                                ),
                            )
                            return@use
                        }
                        val responseEtag: String? = response.header(ETAG_HEADER)
                        if (startOffset > 0L &&
                            resumeEtag != null &&
                            etagSupported &&
                            responseEtag != null &&
                            responseEtag != resumeEtag
                        ) {
                            sink.reset()
                            resumeFromLocal = false
                            retryFromScratch = true
                            return@use
                        }
                        val append: Boolean = startOffset > 0L && response.code == HTTP_PARTIAL_CONTENT
                        val baseOffset: Long = if (append) startOffset else 0L
                        val totalBytes: Long = expectedTotalBytes(response = response, baseOffset = baseOffset)
                        val written: Long =
                            writeBody(
                                response = response,
                                sink = sink,
                                append = append,
                                baseOffset = baseOffset,
                                onProgress = { transferred ->
                                    trySend(TransferEvent.Progress(bytesTransferred = transferred, totalBytes = totalBytes))
                                },
                            )
                        logger.info("GET ${endpoint.pathTemplate} ${response.code}")
                        send(
                            TransferEvent.Completed(
                                ApiResult.Success(
                                    TransferDownload(
                                        bytes = baseOffset + written,
                                        etag = responseEtag,
                                        contentType = response.body.contentType()?.toString(),
                                    ),
                                ),
                            ),
                        )
                    }
                }
            } catch (error: IOException) {
                if (currentCoroutineContext().isActive) {
                    send(TransferEvent.Completed(ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))))
                }
                return
            } finally {
                cancellation.dispose()
                call.cancel()
            }
            if (!retryFromScratch) {
                return
            }
        }
        send(TransferEvent.Completed(ApiResult.Failure(ApiError.Contract(summary, "下载重试次数超过上限"))))
    }

    private fun envelopeFailureOf(
        endpoint: TransferEndpoint,
        body: String,
        summary: RequestSummary,
    ): ApiResult.Failure? {
        val kind: EnvelopeKind = endpoint.responseEnvelope
        if (kind == EnvelopeKind.None) {
            return null
        }
        val payload: JsonObject =
            try {
                ContractJson.parseToJsonElement(body) as? JsonObject
            } catch (_: SerializationException) {
                null
            } ?: return ApiResult.Failure(ApiError.Contract(summary, "上传响应不是 JSON 对象"))
        val flag: Boolean? =
            when (kind) {
                EnvelopeKind.Success -> (payload["success"] as? JsonPrimitive)?.booleanOrNull
                EnvelopeKind.Valid -> (payload["valid"] as? JsonPrimitive)?.booleanOrNull
                EnvelopeKind.None -> null
            }
        if (flag != false) {
            return null
        }
        val message: String? =
            (payload["message"] ?: payload["error"])
                ?.let { value -> (value as? JsonPrimitive)?.contentOrNull }
        return ApiResult.Failure(ApiError.Business(summary, message))
    }

    private fun failureFrom(
        response: Response,
        body: String,
        summary: RequestSummary,
    ): ApiResult.Failure =
        ApiResult.Failure(
            httpErrorFor(
                code = response.code,
                errorBodyText = body,
                headers = response.headers,
                now = clock.now(),
                summary = summary,
            ),
        )

    private fun requireUploadShape(endpoint: TransferEndpoint) {
        val shape: TransferShape = endpoint.shape
        val upload: Boolean =
            shape is TransferShape.MultipartUpload ||
                shape is TransferShape.RawUpload ||
                (shape is TransferShape.Token && shape.usage == TokenUsage.Upload)
        require(upload) { "端点不是上传形态：${endpoint.method.name} ${endpoint.pathTemplate}" }
    }

    private fun requestBuilder(
        endpoint: TransferEndpoint,
        parameters: Map<String, String>,
        query: List<Pair<String, String>>,
    ): Request.Builder {
        val builder: Request.Builder =
            Request
                .Builder()
                .url(buildUrl(pathTemplate = endpoint.pathTemplate, parameters = parameters, query = query))
        if (endpoint.shape is TransferShape.Token) {
            builder.tag(TransferTokenMarker::class, TransferTokenMarker)
        }
        return builder
    }

    private fun buildUrl(
        pathTemplate: String,
        parameters: Map<String, String>,
        query: List<Pair<String, String>>,
    ): HttpUrl {
        val builder: HttpUrl.Builder =
            HttpUrl
                .Builder()
                .scheme(endpoint.scheme.wireName)
                .host(endpoint.host)
                .port(endpoint.port)
        pathTemplate
            .split('/')
            .filter { segment -> segment.isNotEmpty() }
            .forEach { segment ->
                if (segment.startsWith('{') && segment.endsWith('}')) {
                    val name: String = segment.substring(1, segment.length - 1)
                    val value: String =
                        parameters[name]
                            ?: throw IllegalArgumentException("传输端点缺少路径参数：$name（$pathTemplate）")
                    builder.addPathSegment(value)
                } else {
                    builder.addPathSegment(segment)
                }
            }
        query.forEach { (name, value) -> builder.addQueryParameter(name, value) }
        return builder.build()
    }

    private fun streamingRequestBody(
        file: TransferFile,
        onProgress: (Long) -> Unit,
    ): RequestBody =
        object : RequestBody() {
            override fun contentType(): MediaType? = file.contentType.toMediaTypeOrNull()

            override fun contentLength(): Long = file.source.contentLength()

            override fun writeTo(sink: BufferedSink) {
                file.source.open().use { input ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    var transferred: Long = 0L
                    var reported: Long = 0L
                    while (true) {
                        val read: Int = input.read(buffer)
                        if (read == -1) {
                            break
                        }
                        sink.write(buffer, 0, read)
                        transferred += read
                        if (transferred - reported >= PROGRESS_STEP_BYTES) {
                            reported = transferred
                            onProgress(transferred)
                        }
                    }
                    onProgress(transferred)
                }
            }
        }

    private fun writeBody(
        response: Response,
        sink: TransferSink,
        append: Boolean,
        baseOffset: Long,
        onProgress: (Long) -> Unit,
    ): Long {
        if (!append) {
            sink.reset()
        }
        var written: Long = 0L
        var reported: Long = 0L
        val source = response.body.source()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read: Int = source.read(buffer, 0, buffer.size)
            if (read == -1) {
                break
            }
            sink.append(buffer, 0, read)
            written += read
            if (written - reported >= PROGRESS_STEP_BYTES) {
                reported = written
                onProgress(baseOffset + written)
            }
        }
        return written
    }

    private fun expectedTotalBytes(
        response: Response,
        baseOffset: Long,
    ): Long {
        val contentRange: String? = response.header(CONTENT_RANGE_HEADER)
        if (contentRange != null) {
            val total: Long? = contentRange.substringAfterLast('/').trim().toLongOrNull()
            if (total != null) {
                return total
            }
        }
        val contentLength: Long? = response.header(CONTENT_LENGTH_HEADER)?.toLongOrNull()
        return if (contentLength == null) -1L else contentLength + baseOffset
    }

    private fun summaryOf(endpoint: TransferEndpoint): RequestSummary =
        RequestSummary(method = endpoint.method.name, pathTemplate = endpoint.pathTemplate)

    private companion object {
        private const val RANGE_HEADER: String = "Range"
        private const val IF_RANGE_HEADER: String = "If-Range"
        private const val ETAG_HEADER: String = "ETag"
        private const val CONTENT_LENGTH_HEADER: String = "Content-Length"
        private const val CONTENT_RANGE_HEADER: String = "Content-Range"
        private const val CONTENT_TYPE_HEADER: String = "Content-Type"
        private const val HTTP_PARTIAL_CONTENT: Int = 206
        private const val HTTP_RANGE_NOT_SATISFIABLE: Int = 416
        private const val MAX_DOWNLOAD_ATTEMPTS: Int = 2
        private const val BUFFER_BYTES: Int = 64 * 1024
        private const val PROGRESS_STEP_BYTES: Long = 256L * 1024L
    }
}
