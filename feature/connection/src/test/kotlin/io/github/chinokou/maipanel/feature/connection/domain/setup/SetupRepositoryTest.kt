package io.github.chinokou.maipanel.feature.connection.domain.setup

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.models.ModelEntryDto
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplates
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 首次配置向导的领域入口（docs/ARCHITECTURE.md §7.1）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class SetupRepositoryTest {
    @Test
    fun readsSchemaAndConfig() =
        repositoryTest { environment, repository ->
            environment.routeBotSchema()
            environment.routeBotConfig()

            val schema: ApiResult<ConfigSchemaDto> = repository.botSchema()
            val config = repository.botConfig()

            assertIs<ApiResult.Success<ConfigSchemaDto>>(schema)
            assertEquals("Config", schema.value.className)
            val bot: JsonObject =
                assertIs<ApiResult.Success<io.github.chinokou.maipanel.core.contract.config.BotConfigDto>>(
                    config,
                ).value.config["bot"] as JsonObject
            assertEquals("麦麦", bot["nickname"]?.jsonPrimitive?.content)
        }

    @Test
    fun writesBotSection() =
        repositoryTest { environment, repository ->
            environment.routeBotSection(section = "bot")

            val result: ApiResult<Unit> =
                repository.updateBotSection(
                    "bot",
                    JsonObject(
                        mapOf("nickname" to kotlinx.serialization.json.JsonPrimitive("麦子")),
                    ),
                )

            assertIs<ApiResult.Success<Unit>>(result)
            val request = environment.requests().single { recorded -> recorded.method == "POST" }
            assertEquals("/api/webui/config/bot/section/bot", request.url.encodedPath)
        }

    @Test
    fun readsAndWritesModelConfig() =
        repositoryTest { environment, repository ->
            environment.routeModelConfig()
            environment.routeModelSave()
            val document: ModelConfigDocument =
                assertIs<ApiResult.Success<ModelConfigDocument>>(repository.modelConfig()).value
            assertEquals("DeepSeek", document.apiProviders.single().name)

            val result: ApiResult<Unit> = repository.updateModelConfig(document)

            assertIs<ApiResult.Success<Unit>>(result)
            val request = environment.requests().single { recorded -> recorded.method == "POST" }
            assertEquals("/api/webui/config/model", request.url.encodedPath)
            assertTrue(request.body?.utf8()?.contains("api_providers") == true)
        }

    @Test
    fun listModelsSendsTemplateParameters() =
        repositoryTest { environment, repository ->
            environment.routeModelsList()
            val template = ProviderTemplates.byId("deepseek") ?: error("缺少 deepseek 模板")

            val models: ApiResult<List<ModelEntryDto>> =
                repository.listModels(
                    template = template,
                    baseUrl = "https://api.deepseek.com",
                    apiKey = Secret.of("sk-test"),
                )

            assertIs<ApiResult.Success<List<ModelEntryDto>>>(models)
            assertEquals(2, models.value.size)
            val request = environment.requests().single { recorded -> recorded.url.encodedPath == "/api/webui/models/list-by-url" }
            assertEquals("https://api.deepseek.com", request.url.queryParameter("base_url"))
            assertEquals("sk-test", request.url.queryParameter("api_key"))
            assertEquals("openai", request.url.queryParameter("parser"))
            assertEquals("/models", request.url.queryParameter("endpoint"))
            assertEquals("bearer", request.url.queryParameter("auth_type"))
            assertNull(request.url.queryParameter("auth_header_name"))
        }

    @Test
    fun listModelsWithoutKeyOmitsQuery() =
        repositoryTest { environment, repository ->
            environment.routeModelsList(body = Fixtures.read("models", "list-by-url-private"), status = 400)
            val template = ProviderTemplates.byId("deepseek") ?: error("缺少 deepseek 模板")

            val models: ApiResult<List<ModelEntryDto>> =
                repository.listModels(
                    template = template,
                    baseUrl = "http://127.0.0.1:11434",
                    apiKey = null,
                    authType = "none",
                )

            val failure = assertIs<ApiResult.Failure>(models)
            assertIs<ApiError.Http>(failure.error)
            val request = environment.requests().single { recorded -> recorded.url.encodedPath == "/api/webui/models/list-by-url" }
            assertNull(request.url.queryParameter("api_key"), "auth_type = none 时不带 api_key")
            assertEquals("none", request.url.queryParameter("auth_type"))
        }

    @Test
    fun failurePropagates() =
        repositoryTest { environment, repository ->
            environment.server.on("GET", "/api/webui/config/model") {
                FakeResponse(status = 500, body = """{"detail": "读取失败"}""")
            }

            val result: ApiResult<ModelConfigDocument> = repository.modelConfig()

            val failure = assertIs<ApiResult.Failure>(result)
            assertIs<ApiError.Http>(failure.error)
        }

    private fun repositoryTest(block: suspend (TestSessionEnvironment, SetupRepository) -> Unit) =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.seedProfile()
                environment.controller.connect()
                val repository = SetupRepository(sessionController = environment.controller, profileStore = environment.profileStore)
                block(environment, repository)
            } finally {
                environment.close()
            }
        }
}

private typealias FakeResponse = io.github.chinokou.maipanel.core.testing.FakeResponse
