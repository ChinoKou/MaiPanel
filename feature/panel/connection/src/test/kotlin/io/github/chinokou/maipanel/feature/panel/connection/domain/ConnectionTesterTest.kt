package io.github.chinokou.maipanel.feature.panel.connection.domain

import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeLocalNetworkGate
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.runBlocking
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实例编辑页的连接测试（docs/ARCHITECTURE.md §6.1 第 2 条、§6.7）。 */
class ConnectionTesterTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var authEvents: AuthEvents
    private lateinit var localNetworkGate: FakeLocalNetworkGate
    private lateinit var tester: ConnectionTester

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        authEvents = AuthEvents()
        localNetworkGate = FakeLocalNetworkGate()
        val factory =
            BackendSessionFactory(
                logger = logger,
                clock = FakeClock(Instant.now()),
                authEvents = authEvents,
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { Secret.of(CURRENT_TOKEN) },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        tester =
            ConnectionTester(
                sessionFactory = factory,
                certificateProbe = CertificateProbe(logger, DefaultAppDispatchers),
                localNetworkGate = localNetworkGate,
            )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun reachableInstance() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        server.on("GET", "/api/webui/version-compatibility") {
            FakeResponse(body = versionBody(CoreCompatibility.MIN_SUPPORTED.toString()))
        }

        val result: ApiResult<ConnectionConclusion> = test()

        val conclusion = assertIs<ApiResult.Success<ConnectionConclusion>>(result).value
        val reachable = assertIs<ConnectionConclusion.Reachable>(conclusion)
        assertEquals(CoreCompatibility.MIN_SUPPORTED, reachable.version, "应返回服务端主程序版本")
        assertEquals(CoreSupport.Supported, reachable.support, "支持范围内的版本为 Supported")
    }

    @Test
    fun reachableInstanceReplaysCapturedRealHandshakeResponses() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-real")) }
        server.on("GET", "/api/webui/version-compatibility") {
            FakeResponse(body = Fixtures.read("auth", "version-compatibility-real"))
        }

        val result: ApiResult<ConnectionConclusion> = test()

        val conclusion = assertIs<ApiResult.Success<ConnectionConclusion>>(result).value
        val reachable = assertIs<ConnectionConclusion.Reachable>(conclusion)
        assertTrue(reachable.version.toString().isNotBlank(), "真实样本应返回非空主程序版本")
        assertEquals(CoreSupport.Supported, reachable.support, "已验证基线版本的真实样本应为 Supported")
    }

    @Test
    fun unverifiedVersionIsReported() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
        server.on("GET", "/api/webui/version-compatibility") {
            FakeResponse(body = versionBody("${CoreCompatibility.MAX_SUPPORTED}.1"))
        }

        val conclusion = assertIs<ApiResult.Success<ConnectionConclusion>>(test()).value

        assertEquals(
            CoreSupport.Unverified,
            assertIs<ConnectionConclusion.Reachable>(conclusion).support,
            "高于已验证上限的版本为 Unverified",
        )
    }

    @Test
    fun notMaiBot() {
        server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-other-service")) }

        val result: ApiResult<ConnectionConclusion> = test()

        assertEquals(ConnectionConclusion.NotMaiBot, assertIs<ApiResult.Success<ConnectionConclusion>>(result).value)
    }

    @Test
    fun localNetworkPermissionRequiredDoesNotRequest() {
        localNetworkGate.access = LocalNetworkAccess.PermissionRequired

        val result: ApiResult<ConnectionConclusion> = test()

        assertEquals(
            ConnectionConclusion.LocalNetworkPermissionRequired,
            assertIs<ApiResult.Success<ConnectionConclusion>>(result).value,
        )
        assertTrue(server.requests().isEmpty(), "本地网络未授权时不应发出请求")
    }

    @Test
    fun unauthorizedCarriesNoCookieAndNoAuthEvent() =
        runBlocking {
            server.on("GET", "/api/webui/health") {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            }

            authEvents.events.test {
                val result: ApiResult<ConnectionConclusion> = test()

                assertIs<ApiError.Unauthorized>(assertIs<ApiResult.Failure>(result).error)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }

            val request = server.takeRequest()
            assertNull(request.headers["Cookie"], "测试连接不携带当前会话的凭证")
        }

    @Test
    fun untrustedCertificateIsReported() {
        val certificate: HeldCertificate =
            HeldCertificate
                .Builder()
                .commonName("localhost")
                .addSubjectAlternativeName("localhost")
                .addSubjectAlternativeName("127.0.0.1")
                .signedBy(null)
                .build()
        val tlsServer = FakeMaiBotServer()
        tlsServer.useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build())
        tlsServer.start()
        try {
            val url = tlsServer.url("/")
            val endpoint = ServerEndpoint(Scheme.Https, url.host, url.port, "")

            val result: ApiResult<ConnectionConclusion> =
                runBlocking { tester.test(endpoint, TrustPolicy.System, cleartextAcknowledged = false) }

            val conclusion = assertIs<ApiResult.Success<ConnectionConclusion>>(result).value
            val untrusted = assertIs<ConnectionConclusion.UntrustedCertificate>(conclusion)
            assertTrue(untrusted.certificate.hostMatches, "SAN 含目标主机时应匹配")
            assertTrue(
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(certificate.certificate.encoded)
                    .contentEquals(untrusted.certificate.sha256),
                "证书指纹应与叶证书 DER 的 SHA-256 一致",
            )
        } finally {
            tlsServer.close()
        }
    }

    @Test
    fun httpFailureIsReturnedAsFailure() {
        server.on("GET", "/api/webui/health") {
            FakeResponse(status = 500, body = """{"detail": "内部错误"}""")
        }

        val result: ApiResult<ConnectionConclusion> = test()

        assertEquals(500, assertIs<ApiError.Http>(assertIs<ApiResult.Failure>(result).error).status)
    }

    private fun test(endpoint: ServerEndpoint = endpointOf(server)): ApiResult<ConnectionConclusion> =
        runBlocking { tester.test(endpoint, TrustPolicy.System, cleartextAcknowledged = true) }

    private fun endpointOf(target: FakeMaiBotServer): ServerEndpoint {
        val url = target.url("/")
        return ServerEndpoint(Scheme.Http, url.host, url.port, "")
    }

    private fun versionBody(version: String): String = """{"main_program_version": "$version"}"""

    private companion object {
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val CURRENT_TOKEN: String = "current-session-token"
    }
}
