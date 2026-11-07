package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRequestEvent
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnostics
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RequestDiagnosticsTest {
    @Test
    fun inactiveRequestsAndLateResultsCannotEnterAnotherCapture() {
        val diagnostics = RequestDiagnostics()
        assertNull(diagnostics.token())
        diagnostics.beginCapture()
        val first: Long? = diagnostics.token()
        assertNotNull(first)
        diagnostics.endCapture()
        diagnostics.beginCapture()
        diagnostics.record(first, request())
        diagnostics.record(diagnostics.token(), request().copy(resultCategory = "success"))
        val capture = diagnostics.endCapture()
        assertEquals(1, capture.requests.size)
        assertEquals("success", capture.requests.single().resultCategory)
        assertNull(diagnostics.token())
    }

    @Test
    fun boundedRequestsReportOmissionsSeparately() {
        val diagnostics = RequestDiagnostics()
        diagnostics.beginCapture()
        repeat(10_002) { diagnostics.record(diagnostics.token(), request()) }
        val capture = diagnostics.endCapture()
        assertEquals(10_000, capture.requests.size)
        assertEquals(2, capture.omittedRequests)
    }

    @Test
    fun productionAdapterRecordsTemplateAndResultWithoutCredentialsOrAddress() =
        runTest {
            FakeMaiBotServer().use { server ->
                server.start()
                server.on("GET", "/private-prefix/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/private-prefix/api/webui/auth/check") { FakeResponse(status = 401, body = "{}") }
                val diagnostics = RequestDiagnostics()
                val factory =
                    BackendSessionFactory(
                        logger = RecordingLogger(),
                        clock = FakeClock(Instant.EPOCH),
                        authEvents = AuthEvents(),
                        userAgent = "MaiPanel/test",
                        secretProvider = SecretProvider { Secret.of("private-token-value") },
                        issuedSecretSink = RecordingIssuedSecretSink(),
                        requestDiagnostics = diagnostics,
                    )
                factory
                    .create(
                        endpoint = ServerEndpoint(Scheme.Http, server.url().host, server.url().port, "/private-prefix"),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    ).use { session ->
                        val api: AuthApi = session.api(AuthApi::class)
                        api.health()
                        diagnostics.beginCapture()
                        api.health()
                        api.authCheck()
                        val requests = diagnostics.endCapture().requests
                        assertEquals(2, requests.size)
                        assertEquals(listOf("success", "unauthorized"), requests.map { event -> event.resultCategory })
                        assertEquals("/api/webui/health", requests.first().pathTemplate)
                        assertTrue(requests.all { event -> event.endNanos >= event.startNanos })
                        assertTrue(requests.all { event -> event.instanceCode.startsWith("instance-") })
                        assertFalse(requests.toString().contains("private-token-value"))
                        assertFalse(requests.toString().contains("private-prefix"))
                        assertFalse(requests.toString().contains(server.url().host))
                    }
            }
        }
}

private fun request(): BenchmarkRequestEvent = BenchmarkRequestEvent("GET", "/api/example/{id}", 1L, 2L, "http-failure", "instance-1")
