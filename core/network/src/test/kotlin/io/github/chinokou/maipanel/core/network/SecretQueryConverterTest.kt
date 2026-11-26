package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.models.ModelListDto
import io.github.chinokou.maipanel.core.contract.models.ModelsApi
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
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `Secret` 查询参数转换器的行为（docs/ARCHITECTURE.md §6.4、R5）。 */
class SecretQueryConverterTest {
    private val sessions: MutableList<BackendSession> = mutableListOf()
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
    }

    @After
    fun tearDown() {
        sessions.forEach { session -> session.close() }
        server.close()
    }

    @Test
    fun apiKeyQueryCarriesOriginalValue() =
        runTest {
            server.on("GET", "/api/webui/models/list-by-url") { FakeResponse(body = Fixtures.read("models", "list-by-url")) }

            val result: ApiResult<ModelListDto> =
                newApi().listModelsByUrl(
                    baseUrl = "https://api.deepseek.com",
                    apiKey = Secret.of(SECRET_VALUE),
                    parser = "openai",
                    endpoint = "/models",
                    clientType = "openai",
                    authType = "bearer",
                    authHeaderName = null,
                    authHeaderPrefix = null,
                    authQueryName = null,
                )

            assertIs<ApiResult.Success<ModelListDto>>(result)
            val request: RecordedRequest = server.requests().single()
            assertEquals(SECRET_VALUE, request.url.queryParameter("api_key"), "服务端应收到原值而不是掩码")
            assertFalse(
                request.url.query
                    .orEmpty()
                    .contains("Secret"),
                "查询串不应出现掩码",
            )
        }

    @Test
    fun nullApiKeyOmitsQueryKey() =
        runTest {
            server.on("GET", "/api/webui/models/list-by-url") { FakeResponse(body = Fixtures.read("models", "list-by-url")) }

            val result: ApiResult<ModelListDto> =
                newApi().listModelsByUrl(
                    baseUrl = "http://127.0.0.1:11434/v1",
                    apiKey = null,
                    parser = "openai",
                    endpoint = "/models",
                    clientType = "openai",
                    authType = "none",
                    authHeaderName = null,
                    authHeaderPrefix = null,
                    authQueryName = null,
                )

            assertIs<ApiResult.Success<ModelListDto>>(result)
            val request: RecordedRequest = server.requests().single()
            assertNull(request.url.queryParameter("api_key"), "null 的 api_key 应省略查询键")
            assertEquals("none", request.url.queryParameter("auth_type"))
        }

    @Test
    fun requestLogKeepsOnlyPathTemplate() =
        runTest {
            server.on("GET", "/api/webui/models/list-by-url") { FakeResponse(body = Fixtures.read("models", "list-by-url")) }

            newApi().listModelsByUrl(
                baseUrl = "https://api.deepseek.com",
                apiKey = Secret.of(SECRET_VALUE),
                parser = "openai",
                endpoint = "/models",
                clientType = "openai",
                authType = "bearer",
                authHeaderName = "Authorization",
                authHeaderPrefix = "Bearer",
                authQueryName = "api_key",
            )

            val messages: List<String> = logger.entries.map { entry -> entry.message }
            assertTrue(messages.any { message -> message.contains("/api/webui/models/list-by-url") })
            assertTrue(messages.none { message -> message.contains(SECRET_VALUE) }, "请求日志不得包含查询串")
            assertTrue(messages.none { message -> message.contains("api.deepseek.com") }, "请求日志不得包含目标地址")
        }

    private fun newApi(): ModelsApi {
        val url = server.url("/")
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, url.host, url.port, "")
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = FakeClock(Instant.parse("2026-11-03T00:00:00Z")),
                authEvents = AuthEvents(),
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { null },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        val session: BackendSession = factory.create(endpoint, TrustPolicy.System, cleartextAcknowledged = true)
        sessions += session
        return session.api(ModelsApi::class)
    }

    private companion object {
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val SECRET_VALUE: String = "sk-query-secret"
    }
}
