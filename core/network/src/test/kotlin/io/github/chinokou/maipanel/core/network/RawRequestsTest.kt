package io.github.chinokou.maipanel.core.network

import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.raw.RawRequest
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.RecordingDispatcher
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 原始请求（docs/ARCHITECTURE.md §6.6 第 3、7 条、R7、R11）。
 *
 * HTTP 状态原样返回、路径与请求头检查、文件传输令牌路径拒绝、鉴权事件与响应体上限。
 */
class RawRequestsTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var clock: FakeClock
    private lateinit var authEvents: AuthEvents

    private val sessions: MutableList<BackendSession> = mutableListOf()

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        clock = FakeClock(Instant.parse("2026-11-05T00:00:00Z"))
        authEvents = AuthEvents()
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun getReturnsStatusHeadersAndBody() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(body = HEALTH_BODY) }
            val session = newSession()

            val result = session.raw.execute(request(method = "GET", path = "/api/webui/health"))

            val success = assertIs<ApiResult.Success<RawResponse>>(result)
            assertEquals(200, success.value.status)
            assertEquals(HEALTH_BODY, success.value.body.decodeToString())
            assertFalse(success.value.truncated)
            assertEquals("application/json", success.value.contentType)
            assertTrue(
                success.value.headers.any { (name, value) -> name == "Content-Type" && value == "application/json" },
                "响应头里没有 Content-Type",
            )
            assertTrue(success.value.elapsed >= java.time.Duration.ZERO, "耗时不能是负数")
        }

    @Test
    fun postCarriesBodyAndContentType() =
        runTest {
            server.on("POST", "/api/webui/auth/verify") { FakeResponse(body = """{"valid": true}""") }
            val session = newSession()

            val result =
                session.raw.execute(
                    request(method = "POST", path = "/api/webui/auth/verify").copy(
                        body = """{"token": "abc"}""".encodeToByteArray(),
                        contentType = "application/json",
                    ),
                )

            assertIs<ApiResult.Success<RawResponse>>(result)
            val recorded = server.takeRequest()
            assertEquals("""{"token": "abc"}""", recorded.body?.utf8())
            assertEquals("application/json", recorded.headers["Content-Type"])
        }

    @Test
    fun queryParametersAreAppended() =
        runTest {
            server.on("GET", "/api/webui/news") { FakeResponse(body = "[]") }
            val session = newSession()

            val result =
                session.raw.execute(
                    request(method = "GET", path = "/api/webui/news").copy(
                        query = listOf("force" to "true", "keyword" to "两 个"),
                    ),
                )

            assertIs<ApiResult.Success<RawResponse>>(result)
            val recorded = server.takeRequest()
            assertEquals("true", recorded.url.queryParameter("force"))
            assertEquals("两 个", recorded.url.queryParameter("keyword"))
        }

    @Test
    fun customHeadersAreSent() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(body = HEALTH_BODY) }
            val session = newSession()

            val result =
                session.raw.execute(
                    request(method = "GET", path = "/api/webui/health").copy(
                        headers = listOf("X-MaiPanel-Test" to "raw"),
                    ),
                )

            assertIs<ApiResult.Success<RawResponse>>(result)
            assertEquals("raw", server.takeRequest().headers["X-MaiPanel-Test"])
        }

    @Test
    fun httpStatusIsReturnedAsIs() =
        runTest {
            val session = newSession()

            val result = session.raw.execute(request(method = "GET", path = "/api/webui/not-found"))

            val success = assertIs<ApiResult.Success<RawResponse>>(result)
            assertEquals(404, success.value.status)
        }

    @Test
    fun cookieHeaderIsRejected() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(
                    request(method = "GET", path = "/api/webui/health").copy(
                        headers = listOf("Cookie" to "maibot_session=abc"),
                    ),
                )
            }
        }

    @Test
    fun authorizationHeaderIsRejected() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(
                    request(method = "GET", path = "/api/webui/health").copy(
                        headers = listOf("AUTHORIZATION" to "Bearer abc"),
                    ),
                )
            }
        }

    @Test
    fun absoluteUrlIsRejected() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "http://example.com/api/webui/health"))
            }
        }

    @Test
    fun fileTransferPathIsRejected() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/api/files/transfers/token-1"))
            }
        }

    @Test
    fun fileTransferPathIsRejectedAfterBasePath() =
        runTest {
            val session = newSession(basePath = "/api/files/transfers")

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/token-1"))
            }
        }

    @Test
    fun encodedSeparatorIsRejectedInBothCases() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/api%2Ffiles%2Ftransfers%2Ftoken-1"))
            }
            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/api%2ffiles%2ftransfers%2ftoken-1"))
            }
        }

    @Test
    fun dotSegmentsNormalizeIntoTheTransferPrefix() =
        runTest {
            val session = newSession()

            // OkHttp 构建 HttpUrl 时把 .. 与 %2E%2E 归一为 /api/files/transfers/token-1；
            // 抛出异常的是归一后路径命中的文件传输前缀检查，拦截器里的点段检查在这里不可达。
            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/api/webui/../files/transfers/token-1"))
            }
            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "/api/webui/%2E%2E/files/transfers/token-1"))
            }
        }

    @Test
    fun doubleSlashPathIsRejected() =
        runTest {
            val session = newSession()

            assertFailsWith<IllegalArgumentException> {
                session.raw.execute(request(method = "GET", path = "//api/webui/health"))
            }
        }

    @Test
    fun unauthorizedEmitsEventAndReturnsStatus() =
        runTest {
            server.on("GET", "/api/webui/auth/check") {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            }
            val session = newSession()

            authEvents.events.test {
                val result = session.raw.execute(request(method = "GET", path = "/api/webui/auth/check"))

                val success = assertIs<ApiResult.Success<RawResponse>>(result)
                assertEquals(401, success.value.status)
                assertIs<AuthEvent.Unauthorized>(awaitItem())
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun rateLimitedReturnsStatusAndEmitsEvent() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(status = 429, headers = listOf("Retry-After" to "60")) }
            val session = newSession()

            authEvents.events.test {
                val result = session.raw.execute(request(method = "GET", path = "/api/webui/health"))

                assertEquals(429, assertIs<ApiResult.Success<RawResponse>>(result).value.status)
                val event = assertIs<AuthEvent.RateLimited>(awaitItem())
                assertEquals(java.time.Duration.ofSeconds(60), event.retryAfter)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun oversizedBodyIsTruncated() =
        runTest {
            val oversized: String = "x".repeat(MAX_RESPONSE_BYTES + 16)
            server.on("GET", "/api/webui/health") { FakeResponse(body = oversized) }
            val session = newSession()

            val result = session.raw.execute(request(method = "GET", path = "/api/webui/health"))

            val success = assertIs<ApiResult.Success<RawResponse>>(result)
            assertTrue(success.value.truncated, "超过上限的响应体没有标记为截断")
            assertEquals(MAX_RESPONSE_BYTES, success.value.body.size)
        }

    @Test
    fun networkFailureIsModelled() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }
            val session = newSession()

            val failure = assertIs<ApiResult.Failure>(session.raw.execute(request(method = "GET", path = "/api/webui/health")))

            assertEquals(NetworkFailure.Unreachable, assertIs<ApiError.Network>(failure.error).failure)
        }

    @Test
    fun logsContainMethodRawAndStatusOnly() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(body = HEALTH_BODY) }
            val session = newSession()

            assertIs<ApiResult.Success<RawResponse>>(session.raw.execute(request(method = "GET", path = "/api/webui/health")))

            val message: String = logger.entries.single().message
            assertTrue(message.startsWith("GET RAW 200 "), "原始请求日志缺少方法、RAW 与状态码：$message")
            assertFalse(message.contains("/api/webui/health"), "原始请求日志写入了路径：$message")
        }

    @Test
    fun bodyReadUsesInjectedIoDispatcher() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(body = HEALTH_BODY) }
            val io: RecordingDispatcher = RecordingDispatcher(delegate = Dispatchers.IO)
            val session: BackendSession = newSession(dispatchers = FakeAppDispatchers(io = io, default = Dispatchers.Default))

            assertIs<ApiResult.Success<RawResponse>>(session.raw.execute(request(method = "GET", path = "/api/webui/health")))

            assertTrue(io.dispatchCount > 0, "响应体读取没有经过注入的 IO 调度器")
        }

    private fun request(
        method: String,
        path: String,
    ): RawRequest =
        RawRequest(
            method = method,
            path = path,
            query = emptyList(),
            headers = emptyList(),
            body = null,
            contentType = null,
        )

    private fun newSession(
        basePath: String = "",
        dispatchers: AppDispatchers = DefaultAppDispatchers,
    ): BackendSession {
        val url = server.url("/")
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, url.host, url.port, basePath)
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = clock,
                authEvents = authEvents,
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { Secret.of(DEFAULT_TOKEN) },
                issuedSecretSink = RecordingIssuedSecretSink(),
                dispatchers = dispatchers,
            )
        val session: BackendSession = factory.create(endpoint, TrustPolicy.System, cleartextAcknowledged = true)
        sessions += session
        return session
    }

    private companion object {
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val DEFAULT_TOKEN: String = "token-123"
        private const val MAX_RESPONSE_BYTES: Int = 8 * 1024 * 1024
        private const val HEALTH_BODY: String = """{"service": "MaiBot WebUI"}"""
    }
}
