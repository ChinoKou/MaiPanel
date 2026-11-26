package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 响应下发的会话 Cookie 的接收（docs/ARCHITECTURE.md §6.4 第 1 条）。
 *
 * 触发条件是持久且未过期的非空 `maibot_session`。判定依赖 OkHttp 用系统时间把 `Max-Age` 换算成
 * `expiresAt`，因此这里使用系统时钟而不是固定时刻的替身。
 */
class IssuedCookieInterceptorTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var sink: RecordingIssuedSecretSink
    private lateinit var factory: BackendSessionFactory
    private val sessions: MutableList<BackendSession> = mutableListOf()

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        sink = RecordingIssuedSecretSink()
        factory =
            BackendSessionFactory(
                logger = RecordingLogger(),
                clock = SystemClock,
                authEvents = AuthEvents(),
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { null },
                issuedSecretSink = sink,
            )
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun issuedCookieIsDelivered() {
        callWithSetCookies("maibot_session=Abcdefgh1!; Max-Age=604800; Path=/; HttpOnly")

        assertEquals(listOf(Secret.of("Abcdefgh1!")), sink.received, "持久且未过期的会话 Cookie 应交给 sink")
    }

    @Test
    fun percentSignIsKeptAsIs() {
        callWithSetCookies("maibot_session=Abcdefgh%1; Max-Age=604800")

        assertEquals(listOf(Secret.of("Abcdefgh%1")), sink.received, "值原样交付，不做百分号解码")
    }

    @Test
    fun maxAgeZeroIsIgnored() {
        callWithSetCookies("maibot_session=Abcdefgh1!; Max-Age=0")

        assertTrue(sink.received.isEmpty(), "删除 Cookie 的响应不应触发接收")
    }

    @Test
    fun expiredCookieIsIgnored() {
        callWithSetCookies("maibot_session=Abcdefgh1!; Expires=Wed, 21 Oct 2015 07:28:00 GMT")

        assertTrue(sink.received.isEmpty(), "已过期的 Cookie 不应触发接收")
    }

    @Test
    fun emptyValueIsIgnored() {
        callWithSetCookies("maibot_session=")

        assertTrue(sink.received.isEmpty(), "空值不应触发接收")
    }

    @Test
    fun otherCookieNameIsIgnored() {
        callWithSetCookies("other_session=Abcdefgh1!; Max-Age=604800")

        assertTrue(sink.received.isEmpty(), "其他名字的 Cookie 不应触发接收")
    }

    @Test
    fun unparsableHeaderIsSkipped() {
        val result: ApiResult<HealthDto> = callWithSetCookies("this is not a cookie")

        assertIs<ApiResult.Success<HealthDto>>(result, "无法解析的 Set-Cookie 不应影响请求结果")
        assertTrue(sink.received.isEmpty(), "无法解析的头不应产生签发值")
    }

    @Test
    fun onlySessionCookieFromSeveralIsDelivered() {
        callWithSetCookies(
            "other_session=Abcdefgh1!; Max-Age=604800",
            "maibot_session=Abcdefgh2!; Max-Age=604800",
        )

        assertEquals(listOf(Secret.of("Abcdefgh2!")), sink.received, "只有 maibot_session 交给 sink")
    }

    private fun callWithSetCookies(vararg setCookies: String): ApiResult<HealthDto> =
        runBlocking {
            server.on("GET", "/api/webui/health") {
                FakeResponse(
                    body = Fixtures.read("auth", "health-ok"),
                    headers = setCookies.map { value -> "Set-Cookie" to value },
                )
            }
            val url = server.url("/")
            val endpoint = ServerEndpoint(Scheme.Http, url.host, url.port, "")
            val session: BackendSession = factory.create(endpoint, TrustPolicy.System, cleartextAcknowledged = true)
            sessions += session
            session.api(AuthApi::class).health()
        }

    private companion object {
        private const val USER_AGENT: String = "MaiPanel/test"
    }
}
