package io.github.chinokou.maipanel.core.network.stream

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.declaration.TestStreamDeclaration
import io.github.chinokou.maipanel.core.network.declaration.TestStreamElement
import io.github.chinokou.maipanel.core.network.declaration.TestStreamRequest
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** NDJSON 流读取（docs/ARCHITECTURE.md §6.6 第 1 条）。 */
class StreamReaderTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var session: BackendSession
    private lateinit var endpoint: ServerEndpoint

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        endpoint = endpointOf(server)
        session = newSession(endpoint = endpoint, logger = logger)
    }

    @After
    fun tearDown() {
        session.close()
        server.close()
    }

    @Test
    fun emitsEveryDecodedLine() {
        server.on("POST", STREAM_PATH) {
            FakeResponse(body = """{"type":"progress"}""" + "\n" + """{"type":"result"}""" + "\n")
        }

        val results: List<ApiResult<TestStreamElement>> =
            runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).toList() }

        assertEquals(2, results.size)
        assertEquals("progress", assertIs<ApiResult.Success<TestStreamElement>>(results[0]).value.type)
        assertEquals("result", assertIs<ApiResult.Success<TestStreamElement>>(results[1]).value.type)
    }

    @Test
    fun skipsBlankLines() {
        server.on("POST", STREAM_PATH) {
            FakeResponse(body = "\n" + """{"type":"progress"}""" + "\n\n" + "   \n" + """{"type":"result"}""" + "\n\n")
        }

        val results = runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).toList() }

        assertEquals(2, results.size)
        assertTrue(results.all { result -> result is ApiResult.Success })
    }

    @Test
    fun badLineEmitsContractFailureAndContinues() {
        server.on("POST", STREAM_PATH) {
            FakeResponse(body = """{"type":"progress"}""" + "\n" + "{broken" + "\n" + """{"type":"result"}""" + "\n")
        }

        val results = runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).toList() }

        assertEquals(3, results.size)
        assertIs<ApiResult.Success<TestStreamElement>>(results[0])
        val failure = assertIs<ApiResult.Failure>(results[1])
        val contract = assertIs<ApiError.Contract>(failure.error)
        assertTrue(contract.reason.isNotBlank())
        assertTrue(!contract.reason.contains("{broken"), "解码失败原因不应携带原始响应体：${contract.reason}")
        assertEquals("result", assertIs<ApiResult.Success<TestStreamElement>>(results[2]).value.type)
    }

    @Test
    fun httpFailureEndsTheStream() {
        server.on("POST", STREAM_PATH) { FakeResponse(status = 500, body = """{"detail":"流式读取失败"}""") }

        val results = runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).toList() }

        assertEquals(1, results.size)
        val failure = assertIs<ApiResult.Failure>(results.single())
        val http = assertIs<ApiError.Http>(failure.error)
        assertEquals(500, http.status)
    }

    @Test
    fun unauthorizedIsReportedAndEndsTheStream() {
        server.on("POST", STREAM_PATH) { FakeResponse(status = 401, body = """{"detail":"Token 无效"}""") }

        val results = runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).toList() }

        assertEquals(1, results.size)
        val failure = assertIs<ApiResult.Failure>(results.single())
        assertIs<ApiError.Unauthorized>(failure.error)
    }

    @Test
    fun sendsSerializedRequest() {
        server.on("POST", STREAM_PATH) { FakeResponse(body = """{"type":"result"}""" + "\n") }

        runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest(source_id = "cnb")).toList() }

        val request: RecordedRequest = server.requests().first { recorded -> recorded.method == "POST" }
        assertEquals("""{"source_id":"cnb"}""", request.body?.utf8())
    }

    @Test
    fun takingOneItemCancelsTheStream() {
        server.on("POST", STREAM_PATH) {
            FakeResponse(body = """{"type":"progress"}""" + "\n" + """{"type":"result"}""" + "\n")
        }

        val first: ApiResult<TestStreamElement> =
            runBlocking { session.streams.read(TestStreamDeclaration, TestStreamRequest()).first() }

        assertEquals("progress", assertIs<ApiResult.Success<TestStreamElement>>(first).value.type)
        assertTrue(logger.entries.none { entry -> entry.message.contains("result") })
    }

    private fun endpointOf(target: FakeMaiBotServer): ServerEndpoint {
        val url = target.url("/")
        return ServerEndpoint(scheme = Scheme.Http, host = url.host, port = url.port, basePath = "")
    }

    private fun newSession(
        endpoint: ServerEndpoint,
        logger: RecordingLogger,
    ): BackendSession =
        BackendSessionFactory(
            logger = logger,
            clock = FakeClock(Instant.now()),
            authEvents = AuthEvents(),
            userAgent = USER_AGENT,
            secretProvider = SecretProvider { Secret.of(SESSION_TOKEN) },
            issuedSecretSink = IssuedSecretSink { },
            dispatchers = DefaultAppDispatchers,
        ).create(endpoint = endpoint, trustPolicy = TrustPolicy.System, cleartextAcknowledged = true)

    private companion object {
        private const val STREAM_PATH: String = "/api/webui/system/self-update/check-stream"
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val SESSION_TOKEN: String = "session-token"
    }
}
