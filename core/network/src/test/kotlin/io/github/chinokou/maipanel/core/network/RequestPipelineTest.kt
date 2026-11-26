package io.github.chinokou.maipanel.core.network

import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyRequestDto
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.pipeline.SessionHeadersInterceptor
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Path
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 请求管线的行为（docs/ARCHITECTURE.md §6.4）。 */
class RequestPipelineTest {
    private val sessions: MutableList<BackendSession> = mutableListOf()
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var clock: FakeClock
    private lateinit var authEvents: AuthEvents

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        clock = FakeClock(NOW)
        authEvents = AuthEvents()
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun noneEnvelopeSuccess() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }

        val result: ApiResult<HealthDto> = runCall { newApi().health() }

        val success = assertIs<ApiResult.Success<HealthDto>>(result)
        assertEquals("MaiBot WebUI", success.value.service)
    }

    @Test
    fun successEnvelopeTrue() {
        server.on("POST", "/api/webui/auth/logout") { FakeResponse(body = Fixtures.read("auth", "auth-logout")) }

        val result: ApiResult<MessageResponseDto> = runCall { newApi().logout() }

        val success = assertIs<ApiResult.Success<MessageResponseDto>>(result)
        assertTrue(success.value.success)
    }

    @Test
    fun successEnvelopeFalse() {
        server.on("POST", "/api/webui/auth/logout") {
            FakeResponse(body = """{"success": false, "message": "未登录"}""")
        }

        val failure = assertIs<ApiResult.Failure>(runCall { newApi().logout() })

        val business = assertIs<ApiError.Business>(failure.error)
        assertEquals("未登录", business.message)
    }

    @Test
    fun validEnvelopeFalse() {
        server.on("POST", "/api/webui/auth/verify") {
            FakeResponse(body = Fixtures.read("auth", "auth-verify-invalid"))
        }

        val failure =
            assertIs<ApiResult.Failure>(
                runCall { newApi().verify(VerifyRequestDto(Secret.of(DEFAULT_TOKEN))) },
            )

        val business = assertIs<ApiError.Business>(failure.error)
        assertEquals("Token 无效或已过期", business.message)
    }

    @Test
    fun unauthorized() =
        runTest {
            server.on("GET", "/api/webui/auth/check") {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            }
            val api = newApi()

            authEvents.events.test {
                val failure = assertIs<ApiResult.Failure>(api.authCheck())

                assertIs<ApiError.Unauthorized>(failure.error)
                assertIs<AuthEvent.Unauthorized>(awaitItem())
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun rateLimitedSeconds() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(status = 429, headers = listOf("Retry-After" to "60")) }
            val api = newApi()

            authEvents.events.test {
                val failure = assertIs<ApiResult.Failure>(api.health())

                assertEquals(Duration.ofSeconds(60), assertIs<ApiError.RateLimited>(failure.error).retryAfter)
                assertEquals(Duration.ofSeconds(60), assertIs<AuthEvent.RateLimited>(awaitItem()).retryAfter)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun rateLimitedDate() =
        runTest {
            val retryAt: Instant = NOW.plusSeconds(90)
            server.on("GET", "/api/webui/health") {
                FakeResponse(status = 429, headers = listOf("Retry-After" to httpDate(retryAt)))
            }
            val api = newApi()

            authEvents.events.test {
                val failure = assertIs<ApiResult.Failure>(api.health())

                assertEquals(Duration.ofSeconds(90), assertIs<ApiError.RateLimited>(failure.error).retryAfter)
                assertEquals(Duration.ofSeconds(90), assertIs<AuthEvent.RateLimited>(awaitItem()).retryAfter)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun validationArray() {
        server.on("POST", "/api/webui/auth/verify") {
            FakeResponse(
                status = 422,
                body =
                    """{"detail": [{"loc": ["body", "token"], "msg": "字段必填", "type": "missing"}]}""",
            )
        }

        val failure =
            assertIs<ApiResult.Failure>(
                runCall { newApi().verify(VerifyRequestDto(Secret.of(DEFAULT_TOKEN))) },
            )

        val validation = assertIs<ApiError.Validation>(failure.error)
        assertNull(validation.message)
        assertEquals(1, validation.fieldErrors.size)
        assertEquals(listOf("body", "token"), validation.fieldErrors.single().location)
        assertEquals("字段必填", validation.fieldErrors.single().message)
    }

    @Test
    fun validationString() {
        server.on("POST", "/api/webui/auth/verify") {
            FakeResponse(status = 422, body = """{"detail": "请求参数不合法"}""")
        }

        val failure =
            assertIs<ApiResult.Failure>(
                runCall { newApi().verify(VerifyRequestDto(Secret.of(DEFAULT_TOKEN))) },
            )

        val validation = assertIs<ApiError.Validation>(failure.error)
        assertEquals("请求参数不合法", validation.message)
        assertTrue(validation.fieldErrors.isEmpty())
    }

    @Test
    fun httpError() {
        server.on("GET", "/api/webui/health") {
            FakeResponse(status = 500, body = """{"detail": "内部错误"}""")
        }

        val failure = assertIs<ApiResult.Failure>(runCall { newApi().health() })

        val http = assertIs<ApiError.Http>(failure.error)
        assertEquals(500, http.status)
        assertEquals("内部错误", http.message)
    }

    @Test
    fun malformedBody() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = "{not json") }

        val failure = assertIs<ApiResult.Failure>(runCall { newApi().health() })

        val contract = assertIs<ApiError.Contract>(failure.error)
        assertTrue(contract.reason.contains("offset") || contract.reason.contains("path"))
        assertFalse(contract.reason.contains("{not json"))
    }

    @Test
    fun connectionDrop() {
        server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }

        val failure = assertIs<ApiResult.Failure>(runCall { newApi().health() })

        val network = assertIs<ApiError.Network>(failure.error)
        assertEquals(NetworkFailure.Unreachable, network.failure)
    }

    @Test
    fun requestShape() {
        server.on("GET", "/maibot/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val api = newApi(basePath = "/maibot", secret = Secret.of(REQUEST_SHAPE_TOKEN))

        assertIs<ApiResult.Success<HealthDto>>(runCall { api.health() })

        val request = server.takeRequest()
        assertEquals(USER_AGENT, request.headers["User-Agent"])
        val cookie: String? = request.headers["Cookie"]
        assertNotNull(cookie, "请求没有 Cookie 头")
        assertTrue(cookie == "maibot_session=$REQUEST_SHAPE_TOKEN", "Cookie 头与凭证不一致")
        assertEquals("/maibot/api/webui/health", request.url.encodedPath)
    }

    @Test
    fun cookieEncodedForNonAscii() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val api = newApi(secret = Secret.of("中文 abc!"))

        assertIs<ApiResult.Success<HealthDto>>(runCall { api.health() })

        val request = server.takeRequest()
        assertEquals("maibot_session=%E4%B8%AD%E6%96%87%20abc%21", request.headers["Cookie"])
    }

    @Test
    fun cookieAsciiTokenUnchanged() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val api = newApi(secret = Secret.of(ASCII_TOKEN))

        assertIs<ApiResult.Success<HealthDto>>(runCall { api.health() })

        val request = server.takeRequest()
        val cookie: String? = request.headers["Cookie"]
        assertNotNull(cookie, "请求没有 Cookie 头")
        assertTrue(cookie == "maibot_session=$ASCII_TOKEN", "Cookie 头与凭证不一致")
    }

    @Test
    fun noCookieWithoutSecret() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val api = newApi(secret = null)

        assertIs<ApiResult.Success<HealthDto>>(runCall { api.health() })

        val request = server.takeRequest()
        assertNull(request.headers["Cookie"])
    }

    @Test
    fun requestSummaryOnFailure() {
        server.on("GET", "/api/webui/health") { FakeResponse(status = 500, body = """{"detail": "内部错误"}""") }

        val failure = assertIs<ApiResult.Failure>(runCall { newApi().health() })

        assertEquals(RequestSummary("GET", "/api/webui/health"), failure.error.request)
    }

    @Test
    fun logsWithoutSecrets() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }

        assertIs<ApiResult.Success<HealthDto>>(runCall { newApi().health() })

        val entries = logger.entries
        assertEquals(1, entries.size)
        val message: String = entries.single().message
        assertTrue(message.contains("GET"))
        assertTrue(message.contains("/api/webui/health"))
        assertTrue(message.contains("200"))
        assertTrue(entries.none { entry -> entry.message.contains(DEFAULT_TOKEN) })
    }

    @Test
    fun crossOriginCrashes() {
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, "expected.example", 8080, "")
        val interceptor: SessionHeadersInterceptor =
            SessionHeadersInterceptor(endpoint, USER_AGENT, SecretProvider { null })
        val client: OkHttpClient = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val request: Request = Request.Builder().url("http://other.example:8080/api/webui/health").build()

        assertFailsWith<IllegalStateException> {
            client.newCall(request).execute()
        }
    }

    @Test
    fun crossOriginInSuspendCallCrashes() {
        val api = newSession().api(AbsoluteUrlApi::class)

        assertFailsWith<IllegalStateException> {
            runTest { api.health() }
        }
    }

    @Test
    fun uppercaseHostIsNormalized() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val session = newSession(host = "LOCALHOST")

        assertEquals("localhost", session.endpoint.host)
        assertIs<ApiResult.Success<HealthDto>>(runCall { session.api(AuthApi::class).health() })
    }

    @Test
    fun envelopeMismatchCrashes() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        val api = newSession().api(MismatchedEnvelopeApi::class)

        assertFailsWith<IllegalStateException> {
            runTest { api.health() }
        }
    }

    private fun <T : Any> runCall(block: suspend TestScope.() -> ApiResult<T>): ApiResult<T> {
        var result: ApiResult<T>? = null
        runTest { result = block() }
        return checkNotNull(result) { "请求没有返回结果" }
    }

    @Test
    fun noneEnvelopeUnitAcceptsEmptyBody() {
        server.on("DELETE", "/api/webui/bot-accounts/1") { FakeResponse(status = 204) }

        val result: ApiResult<Unit> =
            runCall { newSession().api(UnitApi::class).deleteBotAccount("1") }

        assertIs<ApiResult.Success<Unit>>(result)
    }

    private fun newSession(
        basePath: String = "",
        secret: Secret? = Secret.of(DEFAULT_TOKEN),
        host: String = server.url("/").host,
    ): BackendSession {
        val url = server.url("/")
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, host, url.port, basePath)
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = clock,
                authEvents = authEvents,
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { secret },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        val session: BackendSession = factory.create(endpoint, TrustPolicy.System, cleartextAcknowledged = true)
        sessions += session
        return session
    }

    private fun newApi(
        basePath: String = "",
        secret: Secret? = Secret.of(DEFAULT_TOKEN),
    ): AuthApi = newSession(basePath, secret).api(AuthApi::class)

    private fun httpDate(instant: Instant): String =
        DateTimeFormatter
            .ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
            .withZone(ZoneOffset.UTC)
            .format(instant)

    private companion object {
        private val NOW: Instant = Instant.parse("2026-11-03T00:00:00Z")
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val DEFAULT_TOKEN: String = "token-123"
        private const val REQUEST_SHAPE_TOKEN: String = "maibot_session=token-123"
        private const val ASCII_TOKEN: String = "Abc!@#$%^&*()_+-="
    }
}

/** 声明 `Valid` 信封但响应 DTO 不实现 [io.github.chinokou.maipanel.core.contract.envelope.ValidEnvelope] 的测试接口。 */
private interface MismatchedEnvelopeApi {
    @ResponseEnvelope(EnvelopeKind.Valid)
    @GET("/api/webui/health")
    suspend fun health(): ApiResult<HealthDto>
}

/** 返回 `ApiResult<Unit>` 的删除接口；服务端以 204 无响应体应答。 */
private interface UnitApi {
    @ResponseEnvelope(EnvelopeKind.None)
    @DELETE("/api/webui/bot-accounts/{account_id}")
    suspend fun deleteBotAccount(
        @Path("account_id") accountId: String,
    ): ApiResult<Unit>
}

/** 用绝对 URL 指向另一个源，用于验证挂起调用路径上的同源检查编程错误。 */
private interface AbsoluteUrlApi {
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("http://example.invalid/api/webui/health")
    suspend fun health(): ApiResult<HealthDto>
}
