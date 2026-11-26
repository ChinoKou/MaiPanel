package io.github.chinokou.maipanel.feature.apps.modelmanager.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionsDto
import io.github.chinokou.maipanel.core.contract.config.modelEntriesTyped
import io.github.chinokou.maipanel.core.contract.config.taskAssignmentsTyped
import io.github.chinokou.maipanel.core.contract.models.ModelTestDto
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型配置的领域入口（docs/ARCHITECTURE.md §7.1）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ModelConfigRepositoryTest {
    @Test
    fun readsConfigVersionsAndTests() =
        repositoryTest { environment, repository ->
            environment.routeModelConfig(body = Fixtures.read("config", "model-config-full"))
            environment.routeModelVersions()
            environment.routeTestModel()
            environment.routeTestConnectionByName()
            environment.routeModelsListByName()

            val document: ModelConfigDocument = assertIs<ApiResult.Success<ModelConfigDocument>>(repository.load()).value
            assertEquals(2, document.apiProviders.size)
            val versions =
                assertIs<ApiResult.Success<io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionsDto>>(
                    repository.versions(),
                ).value
            assertEquals("默认配置", versions.activeVersion.label)
            val test: ModelTestDto = assertIs<ApiResult.Success<ModelTestDto>>(repository.testModel("deepseek-chat")).value
            assertTrue(test.success)
            val connection =
                assertIs<ApiResult.Success<io.github.chinokou.maipanel.core.contract.models.ConnectionTestDto>>(
                    repository.testConnection("DeepSeek"),
                ).value
            assertTrue(connection.networkOk)
            assertEquals(2, assertIs<ApiResult.Success<List<String>>>(repository.listModels("DeepSeek")).value.size)
        }

    @Test
    fun readsCapturedSchemaAndVersions() =
        repositoryTest { environment, repository ->
            environment.routeModelSchema(body = Fixtures.read("config", "model-schema-real"))
            environment.routeModelVersions(body = Fixtures.read("config", "model-versions-real"))

            val schema = assertIs<ApiResult.Success<ConfigSchemaDto>>(repository.modelSchema()).value
            assertTrue(schema.nested.keys.containsAll(listOf("models", "api_providers", "model_task_config")))

            val versions = assertIs<ApiResult.Success<ModelConfigVersionsDto>>(repository.versions()).value
            assertTrue(versions.activeVersion.active)
            val copy = versions.versions.single { it.label == "MaiPanel renamed" }
            assertFalse(copy.active)
            assertTrue(copy.id.isNotEmpty() && copy.id != versions.activeVersion.id)
        }

    @Test
    fun providerRenameUpdatesModelsAndKeepsSecret() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            routeModelSave(environment)
            repository.load()

            val outcome: ModelMutationOutcome =
                repository.saveProvider(
                    originalName = "DeepSeek",
                    draft =
                        ProviderDraft(
                            name = "DeepSeek2",
                            baseUrl = "https://api.deepseek.com",
                            clientType = "openai",
                            apiKey = null,
                        ),
                )

            assertIs<ModelMutationOutcome.Updated>(outcome)
            val body: JsonObject = lastModelSaveBody(environment)
            val provider: JsonObject =
                body["api_providers"]
                    ?.jsonArray
                    ?.first { element ->
                        element.jsonObject["name"]?.jsonPrimitive?.content == "DeepSeek2"
                    }?.jsonObject
                    ?: error("缺少改名后的提供商")
            assertEquals("sk-deepseek-test", provider["api_key"]?.jsonPrimitive?.content, "空密钥保留原值")
            val providers: List<String> =
                body["models"]?.jsonArray.orEmpty().map { element ->
                    element.jsonObject["api_provider"]
                        ?.jsonPrimitive
                        ?.content
                        .orEmpty()
                }
            assertTrue(providers.all { name -> name != "DeepSeek" }, "模型引用一并改名")
        }

    @Test
    fun providerDeletionIsBlocked() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            repository.load()

            val outcome: ModelMutationOutcome = repository.deleteProvider("DeepSeek")

            val rejected = assertIs<ModelMutationOutcome.Rejected>(outcome)
            assertIs<ConfigViolation.ProviderInUse>(rejected.violation)
            assertTrue(environment.requests().none { request -> request.method == "POST" }, "被引用时不写")
        }

    @Test
    fun deleteProviderCascadeRemovesModelsAndTaskReferencesWhilePreservingOtherModels() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            val loaded: ModelConfigDocument =
                assertIs<ApiResult.Success<ModelConfigDocument>>(repository.load()).value
            val prepared: ModelConfigDocument =
                assertIs<ModelMutation.Updated>(
                    loaded.assignTask(taskName = "planner", modelNames = listOf("deepseek-chat", "local-llm")),
                ).document

            val afterDeepSeek: ModelConfigDocument =
                assertIs<ModelMutation.Updated>(prepared.deleteProviderCascade("DeepSeek")).document

            assertEquals(listOf("Local"), afterDeepSeek.apiProviders.map { provider -> provider.name })
            assertEquals(listOf("local-llm"), afterDeepSeek.modelEntriesTyped().map { model -> model.name })
            val tasksByName = afterDeepSeek.taskAssignmentsTyped().associateBy { task -> task.taskName }
            assertEquals(listOf("local-llm"), tasksByName["planner"]?.modelNames)
            assertEquals(
                "保留",
                tasksByName["planner"]
                    ?.unknown
                    ?.get("unknown_task_key")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(emptyList(), tasksByName["replyer"]?.modelNames)
            assertEquals(emptyList(), tasksByName["utils"]?.modelNames)
            assertEquals(emptyList(), tasksByName["embedding"]?.modelNames)
            assertEquals(listOf("search-main"), tasksByName["web_search"]?.modelNames)

            val afterLocal: ModelConfigDocument =
                assertIs<ModelMutation.Updated>(afterDeepSeek.deleteProviderCascade("Local")).document
            assertTrue(afterLocal.apiProviders.isEmpty())
            assertTrue(afterLocal.modelEntriesTyped().isEmpty())
            assertEquals(
                listOf("search-main"),
                afterLocal.taskAssignmentsTyped().firstOrNull { task -> task.taskName == "web_search" }?.modelNames,
            )
            assertTrue(environment.requests().none { request -> request.method == "POST" }, "级联更新文档不触发写请求")
        }

    @Test
    fun modelRenameUpdatesTaskReferencesAndDeletionIsBlocked() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            routeModelSave(environment)
            repository.load()

            val outcome: ModelMutationOutcome =
                repository.saveModel(
                    originalName = "deepseek-chat",
                    model =
                        io.github.chinokou.maipanel.core.contract.config.ModelEntry(
                            name = "chat-renamed",
                            modelIdentifier = "deepseek-chat",
                            apiProvider = "DeepSeek",
                            modelType = "llm",
                        ),
                )

            assertIs<ModelMutationOutcome.Updated>(outcome)
            val planner: JsonArray =
                lastModelSaveBody(environment)["model_task_config"]
                    ?.jsonObject
                    ?.get("planner")
                    ?.jsonObject
                    ?.get("model_list")
                    ?.jsonArray
                    ?: error("缺少 planner")
            assertEquals("chat-renamed", planner.single().jsonPrimitive.content)

            val deleted: ModelMutationOutcome = repository.deleteModel("deepseek-reasoner")
            assertTrue(
                assertIs<ConfigViolation.ModelInUse>(
                    assertIs<ModelMutationOutcome.Rejected>(deleted).violation,
                ).taskNames.contains("replyer"),
            )
        }

    @Test
    fun webServiceWritesWholeSectionAndKeepsSecret() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            environment.routeModelSection(section = "web", body = Fixtures.read("config", "section-saved"))
            repository.load()

            val outcome: ModelMutationOutcome =
                repository.saveWebService(
                    originalName = "search-main",
                    draft =
                        WebServiceDraft(
                            name = "search-main",
                            adapter = "tavily",
                            baseUrl = "https://api.tavily.com",
                            serverRef = "",
                            timeoutSeconds = 60.0,
                            searchDepth = "advanced",
                            extractDepth = "basic",
                            category = "",
                            apiKey = null,
                        ),
                    previewChars = 5000,
                )

            assertIs<ModelMutationOutcome.Updated>(outcome)
            val body: JsonObject = lastSectionBody(environment, "/api/webui/config/model/section/web")
            assertEquals(5000, body["preview_chars"]?.jsonPrimitive?.content?.toInt())
            val service: JsonObject = body["services"]?.jsonObject?.get("search-main")?.jsonObject ?: error("缺少服务")
            assertEquals("placeholder-web-key", service["api_key"]?.jsonPrimitive?.content, "已存密钥合并回写")
            assertEquals("advanced", service["search_depth"]?.jsonPrimitive?.content)
        }

    @Test
    fun hotReloadFailureIsReported() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            environment.routeModelSave(body = Fixtures.read("config", "model-reload-failed"), status = 500)
            repository.load()

            val outcome: ModelMutationOutcome = repository.saveTaskModels("planner", listOf("deepseek-reasoner"))

            val failed = assertIs<ModelMutationOutcome.Failed>(outcome)
            val error = assertIs<ApiError.Http>(failed.error)
            assertEquals(500, error.status)
        }

    @Test
    fun webSearchTaskValidatesAgainstWebServicesAndTaskParamsPreserveUnknownKeys() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            routeModelSave(environment)
            repository.load()

            val webOutcome: ModelMutationOutcome = repository.saveTaskModels(WEB_SEARCH_TASK, listOf("search-main"))
            assertIs<ModelMutationOutcome.Updated>(webOutcome)

            val missingWebOutcome: ModelMutationOutcome = repository.saveTaskModels(WEB_SEARCH_TASK, listOf("missing-web"))
            assertIs<ModelMutationOutcome.Rejected>(missingWebOutcome)

            val taskOutcome: ModelMutationOutcome =
                repository.saveTaskAssignment(
                    taskName = "planner",
                    modelNames = listOf("deepseek-chat"),
                    selectionStrategy = "balance",
                    temperature = 0.6,
                    maxTokens = 2048,
                    hardTimeout = 180.0,
                    updateTaskParams = true,
                )
            assertIs<ModelMutationOutcome.Updated>(taskOutcome)
            val planner: JsonObject =
                lastModelSaveBody(environment)["model_task_config"]
                    ?.jsonObject
                    ?.get("planner")
                    ?.jsonObject
                    ?: error("缺少 planner")
            assertEquals("保留", planner["unknown_task_key"]?.jsonPrimitive?.content)
            assertEquals("balance", planner["selection_strategy"]?.jsonPrimitive?.content)
            assertEquals(0.6, planner["temperature"]?.jsonPrimitive?.content?.toDouble())
            assertEquals(2048, planner["max_tokens"]?.jsonPrimitive?.content?.toInt())
            assertEquals(180, planner["hard_timeout"]?.jsonPrimitive?.content?.toInt())
        }

    @Test
    fun saveDraftSubmitsChangedScopesAndReportsPartialWebFailure() =
        repositoryTest { environment, repository ->
            routeModelDocument(environment)
            val initial: ModelConfigDocument = assertIs<ApiResult.Success<ModelConfigDocument>>(repository.load()).value

            environment.routeModelSave(body = Fixtures.read("config", "model-saved"))
            val updatedDoc: ModelConfigDocument =
                assertIs<ModelMutation.Updated>(
                    initial.addOrUpdateProvider(
                        originalName = "DeepSeek",
                        draft =
                            ProviderDraft(
                                name = "DeepSeekUpdated",
                                baseUrl = "https://api.deepseek.com",
                                clientType = "openai",
                                apiKey = null,
                            ),
                    ),
                ).document

            val modelOnlyOutcome: ModelDraftSaveOutcome =
                repository.saveDraft(
                    draft = updatedDoc,
                    saveModelDocument = true,
                    saveWebSection = false,
                )
            assertIs<ModelDraftSaveOutcome.Saved>(modelOnlyOutcome)
            assertTrue(
                environment.requests().none { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model/section/web"
                },
                "未改动 web 时不应写 web 分节",
            )

            environment.routeModelSection(section = "web", body = "{\"error\":\"boom\"}", status = 500)
            val partialOutcome: ModelDraftSaveOutcome =
                repository.saveDraft(
                    draft = updatedDoc.withWeb(updatedDoc.webConfigOrDefault().copy(previewChars = 6000)),
                    saveModelDocument = true,
                    saveWebSection = true,
                )
            assertIs<ModelDraftSaveOutcome.PartialWebFailed>(partialOutcome)
        }

    private fun routeModelDocument(environment: TestSessionEnvironment) {
        environment.routeModelConfig(body = Fixtures.read("config", "model-config-full"))
    }

    private fun routeModelSave(environment: TestSessionEnvironment) {
        environment.routeModelSave(body = Fixtures.read("config", "model-saved"))
        environment.routeModelConfig(body = Fixtures.read("config", "model-config-full"))
    }

    private fun lastModelSaveBody(environment: TestSessionEnvironment): JsonObject {
        val request =
            environment.requests().lastOrNull { recorded ->
                recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model"
            } ?: error("没有模型配置写入请求")
        return ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
    }

    private fun lastSectionBody(
        environment: TestSessionEnvironment,
        path: String,
    ): JsonObject {
        val request =
            environment.requests().lastOrNull { recorded -> recorded.method == "POST" && recorded.url.encodedPath == path }
                ?: error("没有分节写入请求")
        return ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
    }

    private fun repositoryTest(block: suspend (TestSessionEnvironment, ModelConfigRepository) -> Unit) =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                block(environment, ModelConfigRepository(environment.controller))
            } finally {
                environment.close()
            }
        }
}
