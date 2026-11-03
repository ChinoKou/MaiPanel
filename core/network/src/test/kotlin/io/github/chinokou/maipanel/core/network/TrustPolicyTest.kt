package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.test.runTest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** 证书指纹信任的用例（docs/ARCHITECTURE.md §6.7 第 3 条）。 */
class TrustPolicyTest {
    private val sessions: MutableList<BackendSession> = mutableListOf()
    private lateinit var server: FakeMaiBotServer
    private lateinit var serverCertificate: HeldCertificate
    private lateinit var logger: RecordingLogger

    @Before
    fun setUp() {
        serverCertificate =
            HeldCertificate
                .Builder()
                .commonName("localhost")
                .addSubjectAlternativeName("localhost")
                .addSubjectAlternativeName("127.0.0.1")
                .signedBy(null)
                .build()
        val serverCertificates: HandshakeCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(serverCertificate)
                .build()
        server = FakeMaiBotServer()
        server.useHttps(serverCertificates)
        server.start()
        server.on("GET", "/api/webui/health") {
            FakeResponse(body = Fixtures.read("auth", "health-ok"))
        }
        logger = RecordingLogger()
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun pinnedCertificateAccepted() =
        runTest {
            val api = newApi(TrustPolicy.PinnedCertificate(sha256(serverCertificate)))

            val result: ApiResult<*> = api.health()

            assertIs<ApiResult.Success<*>>(result)
        }

    @Test
    fun wrongFingerprintRejected() =
        runTest {
            val other: HeldCertificate =
                HeldCertificate
                    .Builder()
                    .commonName("localhost")
                    .addSubjectAlternativeName("localhost")
                    .signedBy(null)
                    .build()
            val api = newApi(TrustPolicy.PinnedCertificate(sha256(other)))

            val failure = assertIs<ApiResult.Failure>(api.health())

            assertEquals(NetworkFailure.UntrustedCertificate, assertIs<ApiError.Network>(failure.error).failure)
        }

    @Test
    fun systemTrustRejected() =
        runTest {
            val api = newApi(TrustPolicy.System)

            val failure = assertIs<ApiResult.Failure>(api.health())

            assertEquals(NetworkFailure.UntrustedCertificate, assertIs<ApiError.Network>(failure.error).failure)
        }

    private fun newApi(trustPolicy: TrustPolicy): AuthApi {
        val url = server.url("/")
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Https, url.host, url.port, "")
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = FakeClock(Instant.parse("2026-11-03T00:00:00Z")),
                authEvents = AuthEvents(),
                userAgent = "MaiPanel/test",
                secretProvider = SecretProvider { null },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        val session: BackendSession = factory.create(endpoint, trustPolicy, cleartextAcknowledged = false)
        sessions += session
        return session.api(AuthApi::class)
    }

    private fun sha256(certificate: HeldCertificate): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(certificate.certificate.encoded)
}
