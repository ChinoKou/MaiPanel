package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.models.ModelTestDto
import io.github.chinokou.maipanel.core.contract.models.ModelsApi
import io.github.chinokou.maipanel.core.contract.models.TestModelRequestDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.pipeline.DEFAULT_REQUEST_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.declaredRequestTimeoutSeconds
import io.github.chinokou.maipanel.core.network.pipeline.requestTimeoutSeconds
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
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.http.GET
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 模型测试端点的信封与请求时限（docs/ARCHITECTURE.md §6.4）。
 *
 * `test-model` 的 200 + `success=false` 是业务结果：信封为 None，页面自己判定；耗时与 Token 不丢失。
 */
class TestModelEnvelopeTest {
    private val sessions: MutableList<BackendSession> = mutableListOf()
    private lateinit var server: FakeMaiBotServer

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun failedBusinessResultIsSuccessEnvelope() =
        runTest {
            server.on("POST", "/api/webui/models/test-model") {
                FakeResponse(body = Fixtures.read("models", "test-model-failed"))
            }

            val result: ApiResult<ModelTestDto> = api().testModel(TestModelRequestDto(modelName = "deepseek-chat"))

            val success = assertIs<ApiResult.Success<ModelTestDto>>(result, "200 与 success=false 不应转成业务失败")
            assertFalse(success.value.success)
            assertEquals(90210.5, success.value.latencyMillis)
            assertEquals(0, success.value.totalTokens)
            assertTrue(
                success.value.error
                    .orEmpty()
                    .contains("Timeout"),
            )
        }

    @Test
    fun successfulResultCarriesUsage() =
        runTest {
            server.on("POST", "/api/webui/models/test-model") { FakeResponse(body = Fixtures.read("models", "test-model")) }

            val result: ApiResult<ModelTestDto> = api().testModel(TestModelRequestDto(modelName = "deepseek-chat"))

            val success = assertIs<ApiResult.Success<ModelTestDto>>(result)
            assertTrue(success.value.success)
            assertEquals(150, success.value.totalTokens)
            assertNull(success.value.error)
        }

    @Test
    fun testModelDeclaresLongerTimeout() {
        val method = ModelsApi::class.java.declaredMethods.single { candidate -> candidate.name == "testModel" }

        assertEquals(120L, declaredRequestTimeoutSeconds(method.annotations))
        assertEquals(
            EnvelopeKind.None,
            method.annotations
                .filterIsInstance<io.github.chinokou.maipanel.core.contract.ResponseEnvelope>()
                .single()
                .kind,
        )
    }

    @Test
    fun timeoutDefaultsAndEndpointDeclarations() {
        val defaultAnnotations: Array<Annotation> = GetProbe::class.java.getMethod("read").annotations
        assertEquals(DEFAULT_REQUEST_TIMEOUT.inWholeSeconds, requestTimeoutSeconds(defaultAnnotations))
        assertNull(declaredRequestTimeoutSeconds(defaultAnnotations))

        val declaredAnnotations: Array<Annotation> = TimeoutProbe::class.java.getMethod("read").annotations
        assertEquals(120L, requestTimeoutSeconds(declaredAnnotations))
        assertEquals(120L, declaredRequestTimeoutSeconds(declaredAnnotations))

        val declared: Map<String, Long> =
            ModelsApi::class.java.declaredMethods
                .mapNotNull { method ->
                    declaredRequestTimeoutSeconds(method.annotations)?.let { seconds -> method.name to seconds }
                }.toMap()
        assertEquals(60L, declared["listModelsByUrl"])
        assertEquals(60L, declared["listModels"])
        assertEquals(120L, declared["testConnectionByName"])
        assertEquals(120L, declared["testModel"])
    }

    private fun api(): ModelsApi = newSession().api(ModelsApi::class)

    private fun newSession(): BackendSession {
        val url = server.url("/")
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, url.host, url.port, "")
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = RecordingLogger(),
                clock = FakeClock(Instant.parse("2026-11-09T00:00:00Z")),
                authEvents = AuthEvents(),
                userAgent = "MaiPanel/test",
                secretProvider = SecretProvider { Secret.of("token-123") },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        val session: BackendSession = factory.create(endpoint, TrustPolicy.System, cleartextAcknowledged = true)
        sessions += session
        return session
    }
}

private interface GetProbe {
    @GET("/probe")
    fun read(): Unit
}

private interface TimeoutProbe {
    @RequestTimeout(seconds = 120)
    @GET("/probe")
    fun read(): Unit
}
