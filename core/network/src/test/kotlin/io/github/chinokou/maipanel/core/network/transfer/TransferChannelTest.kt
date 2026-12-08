package io.github.chinokou.maipanel.core.network.transfer

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TokenUsage
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 上传与下载通道（docs/ARCHITECTURE.md §6.6 第 2、3、4 条）。 */
class TransferChannelTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var session: BackendSession
    private val targets: MutableList<File> = mutableListOf()

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        session = newSession()
    }

    @After
    fun tearDown() {
        session.close()
        server.close()
        targets.forEach { target -> target.delete() }
    }

    @Test
    fun multipartUploadSendsFileAndFields() {
        server.on("POST", CHAT_UPLOADS_PATH) { FakeResponse(body = """{"file_ref":"ref-1"}""") }

        val completed: TransferEvent.Completed<TransferResponseDto> =
            runBlocking {
                session.transfers
                    .upload(
                        endpoint = MULTIPART_UPLOAD,
                        parameters = emptyMap(),
                        file = TransferFile(name = "a.txt", contentType = "text/plain", source = TransferSources.ofBytes(FILE_BYTES)),
                        query = listOf("session_id" to "s-1", "name" to "a.txt"),
                        fields = listOf("description" to "说明"),
                        decode = { text -> decodeResponse(text) },
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferResponseDto>>()
                    .single()
            }

        assertEquals("ref-1", assertIs<ApiResult.Success<TransferResponseDto>>(completed.result).value.file_ref)
        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "POST" }
        assertEquals("s-1", request.url.queryParameter("session_id"))
        val body: String = requireNotNull(request.body).utf8()
        assertTrue(body.contains("""name="file""""), "multipart 缺少文件字段：$body")
        assertTrue(body.contains("""filename="a.txt""""), "multipart 缺少文件名：$body")
        assertTrue(body.contains("hello-file"), "multipart 缺少文件内容")
        assertTrue(body.contains("""name="description""""), "multipart 缺少文本字段：$body")
        assertTrue(body.contains("说明"))
    }

    @Test
    fun multipartUploadFilesSendsMultiplePartsWithTotalProgress() {
        server.on("POST", MULTI_UPLOADS_PATH) { FakeResponse(body = """{"success":true,"file_ref":"batch-1"}""") }

        val events: List<TransferEvent<TransferResponseDto>> =
            runBlocking {
                session.transfers
                    .uploadFiles(
                        endpoint = MULTI_FILE_UPLOAD,
                        parameters = emptyMap(),
                        files =
                            listOf(
                                TransferFile(
                                    name = "first.png",
                                    contentType = "image/png",
                                    source = TransferSources.ofBytes("part-1".toByteArray()),
                                ),
                                TransferFile(
                                    name = "second.png",
                                    contentType = "image/png",
                                    source = TransferSources.ofBytes("part-22".toByteArray()),
                                ),
                            ),
                        fields = listOf("emotion" to "开心"),
                        decode = { text -> decodeResponse(text) },
                    ).toList()
            }

        val completed = events.filterIsInstance<TransferEvent.Completed<TransferResponseDto>>().single()
        assertEquals("batch-1", assertIs<ApiResult.Success<TransferResponseDto>>(completed.result).value.file_ref)
        val progresses = events.filterIsInstance<TransferEvent.Progress>()
        assertTrue(progresses.isNotEmpty())
        assertEquals(13L, progresses.last().totalBytes)
        assertEquals(13L, progresses.last().bytesTransferred)

        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "POST" }
        val body: String = requireNotNull(request.body).utf8()
        assertTrue(body.contains("""name="files"; filename="first.png""""), "缺少首个文件 part：$body")
        assertTrue(body.contains("""name="files"; filename="second.png""""), "缺少第二个文件 part：$body")
        assertTrue(body.contains("part-1"))
        assertTrue(body.contains("part-22"))
        assertTrue(body.contains("""name="emotion""""))
    }

    @Test
    fun rawUploadSendsBytes() {
        server.on("POST", UPLOADS_PATH) { FakeResponse(body = """{"file_ref":"ref-2"}""") }

        val completed: TransferEvent.Completed<TransferResponseDto> =
            runBlocking {
                session.transfers
                    .upload(
                        endpoint = RAW_UPLOAD,
                        parameters = emptyMap(),
                        file =
                            TransferFile(
                                name = "a.bin",
                                contentType = "application/octet-stream",
                                source = TransferSources.ofBytes(FILE_BYTES),
                            ),
                        decode = { text -> decodeResponse(text) },
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferResponseDto>>()
                    .single()
            }

        assertEquals("ref-2", assertIs<ApiResult.Success<TransferResponseDto>>(completed.result).value.file_ref)
        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "POST" }
        assertEquals("application/octet-stream", request.headers["Content-Type"])
        assertEquals("hello-file", requireNotNull(request.body).utf8())
    }

    @Test
    fun uploadFailureIsReturnedAsApiError() {
        server.on("POST", CHAT_UPLOADS_PATH) { FakeResponse(status = 409, body = """{"detail":"附件正在传输"}""") }

        val completed: TransferEvent.Completed<TransferResponseDto> =
            runBlocking {
                session.transfers
                    .upload(
                        endpoint = MULTIPART_UPLOAD,
                        parameters = emptyMap(),
                        file = TransferFile(name = "a.txt", contentType = "text/plain", source = TransferSources.ofBytes(FILE_BYTES)),
                        decode = { text -> decodeResponse(text) },
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferResponseDto>>()
                    .single()
            }

        val http = assertIs<ApiError.Http>(assertIs<ApiResult.Failure>(completed.result).error)
        assertEquals(409, http.status)
    }

    @Test
    fun uploadBusinessFailureInEnvelopeIsReturnedAsApiError() {
        server.on("POST", UPLOADS_PATH) {
            FakeResponse(body = """{"success":false,"error":"导入被拒绝"}""")
        }

        val completed: TransferEvent.Completed<TransferResponseDto> =
            runBlocking {
                session.transfers
                    .upload(
                        endpoint = ENVELOPE_UPLOAD,
                        parameters = emptyMap(),
                        file = TransferFile(name = "a.txt", contentType = "text/plain", source = TransferSources.ofBytes(FILE_BYTES)),
                        decode = { text -> decodeResponse(text) },
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferResponseDto>>()
                    .single()
            }

        val business = assertIs<ApiError.Business>(assertIs<ApiResult.Failure>(completed.result).error)
        assertEquals("导入被拒绝", business.message)
    }

    @Test
    fun downloadWritesFileAndReturnsEtag() {
        server.on("GET", TOKEN_PATH) {
            FakeResponse(headers = listOf("ETag" to "\"etag-1\""), body = "abcde")
        }

        val target: File = newTarget()
        val completed: TransferEvent.Completed<TransferDownload> =
            runBlocking {
                session.transfers
                    .download(endpoint = TOKEN_DOWNLOAD, parameters = mapOf("token" to "token-1"), sink = TransferSinks.ofFile(target))
                    .toList()
                    .filterIsInstance<TransferEvent.Completed<TransferDownload>>()
                    .single()
            }

        val download = assertIs<ApiResult.Success<TransferDownload>>(completed.result).value
        assertEquals(5L, download.bytes)
        assertEquals("\"etag-1\"", download.etag)
        assertEquals("abcde", target.readText())
    }

    @Test
    fun downloadResumesWithRangeAndEtag() {
        server.on("GET", TOKEN_PATH) {
            FakeResponse(
                status = 206,
                headers = listOf("ETag" to "\"etag-2\"", "Content-Range" to "bytes 3-4/5"),
                body = "de",
            )
        }

        val target: File = newTarget()
        target.writeText("abc")
        val completed: TransferEvent.Completed<TransferDownload> =
            runBlocking {
                session.transfers
                    .download(
                        endpoint = TOKEN_DOWNLOAD,
                        parameters = mapOf("token" to "token-1"),
                        sink = TransferSinks.ofFile(target),
                        resume = TransferResume(etag = "\"etag-2\""),
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferDownload>>()
                    .single()
            }

        assertEquals("abcde", target.readText())
        assertEquals(5L, assertIs<ApiResult.Success<TransferDownload>>(completed.result).value.bytes)
        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "GET" }
        assertEquals("bytes=3-", request.headers["Range"])
        assertEquals("\"etag-2\"", request.headers["If-Range"])
    }

    @Test
    fun downloadRestartsWhenEtagChanged() {
        var requests: Int = 0
        server.on("GET", TOKEN_PATH) {
            requests += 1
            if (requests == 1) {
                FakeResponse(
                    status = 206,
                    headers = listOf("ETag" to "\"new-etag\"", "Content-Range" to "bytes 3-4/5"),
                    body = "de",
                )
            } else {
                FakeResponse(headers = listOf("ETag" to "\"new-etag\""), body = "abcde")
            }
        }

        val target: File = newTarget()
        target.writeText("abc")
        val completed: TransferEvent.Completed<TransferDownload> =
            runBlocking {
                session.transfers
                    .download(
                        endpoint = TOKEN_DOWNLOAD,
                        parameters = mapOf("token" to "token-1"),
                        sink = TransferSinks.ofFile(target),
                        resume = TransferResume(etag = "\"old-etag\""),
                    ).toList()
                    .filterIsInstance<TransferEvent.Completed<TransferDownload>>()
                    .single()
            }

        assertEquals("abcde", target.readText())
        assertEquals(5L, assertIs<ApiResult.Success<TransferDownload>>(completed.result).value.bytes)
        val recorded: List<RecordedRequest> = server.requests().filter { request -> request.method == "GET" }
        assertEquals(2, recorded.size)
        assertEquals("bytes=3-", recorded[0].headers["Range"])
        assertNull(recorded[1].headers["Range"])
    }

    @Test
    fun downloadWithoutRangeSupportStartsFromScratch() {
        server.on("GET", EXPORT_PATH) {
            FakeResponse(headers = listOf("Content-Disposition" to "attachment; filename=\"export.zip\""), body = "zip-bytes")
        }

        val target: File = newTarget()
        target.writeText("stale")
        val completed: TransferEvent.Completed<TransferDownload> =
            runBlocking {
                session.transfers
                    .download(endpoint = EXPORT_DOWNLOAD, parameters = mapOf("job_id" to "job-1"), sink = TransferSinks.ofFile(target))
                    .toList()
                    .filterIsInstance<TransferEvent.Completed<TransferDownload>>()
                    .single()
            }

        assertEquals("zip-bytes", target.readText())
        assertEquals(9L, assertIs<ApiResult.Success<TransferDownload>>(completed.result).value.bytes)
        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "GET" }
        assertNull(request.headers["Range"])
    }

    @Test
    fun tokenDownloadDoesNotSendCookie() {
        server.on("GET", TOKEN_PATH) { FakeResponse(body = "abc") }

        val target: File = newTarget()
        runBlocking {
            session.transfers
                .download(endpoint = TOKEN_DOWNLOAD, parameters = mapOf("token" to "token-1"), sink = TransferSinks.ofFile(target))
                .toList()
        }

        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "GET" }
        assertNull(request.headers["Cookie"])
        assertNull(request.headers["Authorization"])
        assertTrue(request.url.encodedPath.endsWith("/api/files/transfers/token-1"))
    }

    @Test
    fun probeReadsMetadata() {
        server.on("HEAD", TOKEN_PATH) {
            FakeResponse(headers = listOf("ETag" to "\"etag-5\""))
        }

        val result: ApiResult<TransferDownload> =
            runBlocking {
                session.transfers.probe(endpoint = TOKEN_METADATA, parameters = mapOf("token" to "token-1"))
            }

        val metadata = assertIs<ApiResult.Success<TransferDownload>>(result).value
        assertEquals("\"etag-5\"", metadata.etag)
    }

    private fun decodeResponse(text: String): TransferResponseDto =
        io.github.chinokou.maipanel.core.contract.ContractJson
            .decodeFromString(TransferResponseDto.serializer(), text)

    private fun newTarget(): File {
        val directory = File("build/test-transfers").apply { mkdirs() }
        return File(directory, "download-${UUID.randomUUID()}.bin").also { target -> targets += target }
    }

    private fun newSession(): BackendSession {
        val url = server.url("/")
        val endpoint = ServerEndpoint(scheme = Scheme.Http, host = url.host, port = url.port, basePath = "")
        return BackendSessionFactory(
            logger = logger,
            clock = FakeClock(Instant.now()),
            authEvents = AuthEvents(),
            userAgent = USER_AGENT,
            secretProvider = SecretProvider { Secret.of(SESSION_TOKEN) },
            issuedSecretSink = IssuedSecretSink { },
            dispatchers = DefaultAppDispatchers,
        ).create(endpoint = endpoint, trustPolicy = TrustPolicy.System, cleartextAcknowledged = true)
    }

    private companion object {
        private const val CHAT_UPLOADS_PATH: String = "/api/webui/files/chat-uploads"
        private const val MULTI_UPLOADS_PATH: String = "/api/webui/emoji/batch/upload"
        private const val UPLOADS_PATH: String = "/api/webui/files/uploads"
        private const val TOKEN_PATH: String = "/api/files/transfers/token-1"
        private const val EXPORT_PATH: String = "/api/webui/data-transfer/export/job-1/download"
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val SESSION_TOKEN: String = "session-token"
        private val FILE_BYTES: ByteArray = "hello-file".toByteArray()

        private val MULTIPART_UPLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.POST
                override val pathTemplate: String = CHAT_UPLOADS_PATH
                override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "file")
            }

        private val MULTI_FILE_UPLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.POST
                override val pathTemplate: String = MULTI_UPLOADS_PATH
                override val shape: TransferShape = TransferShape.MultipartUpload(fileFieldName = "files")
                override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
            }

        private val RAW_UPLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.POST
                override val pathTemplate: String = UPLOADS_PATH
                override val shape: TransferShape = TransferShape.RawUpload
            }

        private val ENVELOPE_UPLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.POST
                override val pathTemplate: String = UPLOADS_PATH
                override val shape: TransferShape = TransferShape.RawUpload
                override val responseEnvelope: EnvelopeKind = EnvelopeKind.Success
            }

        private val TOKEN_DOWNLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.GET
                override val pathTemplate: String = "/api/files/transfers/{token}"
                override val shape: TransferShape = TransferShape.Token(TokenUsage.Download)
            }

        private val TOKEN_METADATA: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.HEAD
                override val pathTemplate: String = "/api/files/transfers/{token}"
                override val shape: TransferShape = TransferShape.Token(TokenUsage.Metadata)
            }

        private val EXPORT_DOWNLOAD: TransferEndpoint =
            object : TransferEndpoint {
                override val method: EndpointMethod = EndpointMethod.GET
                override val pathTemplate: String = "/api/webui/data-transfer/export/{job_id}/download"
                override val shape: TransferShape = TransferShape.Download(rangeSupported = false, etagSupported = false)
            }
    }
}

/** 上传响应用的最小 DTO。 */
@Serializable
private data class TransferResponseDto(
    val file_ref: String = "",
)
