package io.github.chinokou.maipanel.feature.connection.ui.setup

import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.draft.Draft
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.fingerprint
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryDraftStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.setup.SetupRepository
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 首次配置向导的 ViewModel（docs/ARCHITECTURE.md §10.1、§11.8）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class SetupWizardViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun stepsFollowSessionState() =
        wizardTest(setupStatusBody = FIRST_SETUP_CONFIGURED) { _, _, viewModel ->
            viewModel.state.test {
                val state: SetupWizardUiState = awaitState { current -> current.bot.contentState is ContentState.Content }
                assertEquals(listOf(SetupStep.Bot, SetupStep.Models), state.steps, "令牌已配置时从资料步骤开始")
                assertEquals(SetupStep.Bot, state.step)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun tokenStepAppearsWhenCustomTokenRequired() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_TEMPORARY,
            routes = RouteSetup(botSchema = false, botConfig = false, modelConfig = false),
        ) { _, _, viewModel ->
            viewModel.state.test {
                val state: SetupWizardUiState = awaitState { current -> current.steps.isNotEmpty() }
                assertEquals(listOf(SetupStep.Token, SetupStep.Bot, SetupStep.Models), state.steps)
                assertEquals(SetupStep.Token, state.step)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun tokenSubmitUpdatesSessionAndAdvances() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHealth()
                environment.routeVersion()
                environment.routeAuthCheck()
                environment.routeSetupStatusSequence(
                    bodies = listOf(FIRST_SETUP_TEMPORARY, FIRST_SETUP_CONFIGURED),
                )
                environment.routeUpdateToken()
                environment.routeBotSchema()
                environment.routeBotConfig()
                environment.seedProfile()
                environment.controller.connect()
                val viewModel = newViewModel(environment = environment, draftStore = InMemoryDraftStore(), draftScope = this)
                viewModel.state.test {
                    awaitState { current -> current.step == SetupStep.Token }
                    viewModel.submitToken(Secret.of(NEW_TOKEN))
                    val state: SetupWizardUiState =
                        awaitState { current ->
                            current.steps == listOf(SetupStep.Bot, SetupStep.Models) &&
                                current.bot.contentState is ContentState.Content
                        }
                    assertEquals(SetupStep.Bot, state.step, "设置令牌后进入资料步骤")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun skipBotMovesToModelsWithoutWriting() =
        wizardTest(setupStatusBody = FIRST_SETUP_CONFIGURED) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                val state: SetupWizardUiState =
                    awaitState { current ->
                        current.step == SetupStep.Models && current.models.contentState is ContentState.Content
                    }
                assertEquals(ContentState.Content(Unit), state.models.contentState)
                assertTrue(
                    environment.requests().none { request -> request.url.encodedPath.startsWith("/api/webui/config/bot/section") },
                    "跳过资料步骤不应写入配置",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveBotSubmitsOnlyModifiedSectionsAndVerifies() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            routes = RouteSetup(botConfig = false),
            beforeViewModel = { environment, _ ->
                environment.routeBotConfigSequence(
                    bodies =
                        listOf(
                            Fixtures.read("config", "bot-config"),
                            Fixtures.read("config", "bot-config"),
                            verifiedBotConfig(nickname = "麦子"),
                        ),
                )
            },
        ) { environment, _, viewModel ->
            environment.routeBotSection(section = "bot")
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                viewModel.saveBot()
                val state: SetupWizardUiState =
                    awaitState { current -> current.step == SetupStep.Models || current.submitState is SubmitState.Failed }
                assertEquals(SetupStep.Models, state.step, "资料保存失败：${state.submitState}")
                val loaded: SetupWizardUiState =
                    awaitState { current -> current.models.contentState is ContentState.Content }
                assertEquals(SubmitState.Idle, loaded.submitState)
                val posts: List<String> =
                    environment
                        .requests()
                        .filter { request -> request.method == "POST" }
                        .map { request -> request.url.encodedPath }
                assertEquals(listOf("/api/webui/config/bot/section/bot"), posts, "只提交修改过的分区")
                val botBody: JsonObject =
                    ContractJson
                        .parseToJsonElement(
                            environment
                                .requests()
                                .first { request -> request.method == "POST" }
                                .body
                                ?.utf8()
                                .orEmpty(),
                        ).jsonObject
                assertEquals("麦子", botBody["nickname"]?.jsonPrimitive?.content)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveBotWithoutChangesAdvances() =
        wizardTest(setupStatusBody = FIRST_SETUP_CONFIGURED) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.saveBot()
                awaitState { current ->
                    current.step == SetupStep.Models && current.models.contentState is ContentState.Content
                }
                assertTrue(
                    environment.requests().none { request ->
                        request.method == "POST" && request.url.encodedPath.contains("/section/")
                    },
                    "没有修改时不应写入分区",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveBotValidationBlocksRequest() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            routes = RouteSetup(botSchema = false, botConfig = false, modelConfig = false),
        ) { environment, _, viewModel ->
            environment.routeBotSchema(body = botSchemaWithRequiredNickname())
            environment.routeBotConfig(body = botConfigWithoutNickname())
            viewModel.retry()
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive(""))
                viewModel.saveBot()
                val state: SetupWizardUiState = awaitState { current -> current.bot.validationFailed }
                assertTrue(state.bot.validationFailed)
                assertTrue(
                    environment.requests().none { request -> request.method == "POST" },
                    "本地校验失败时不应发出写入请求",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveModelsWritesFullConfigAndCompletes() =
        wizardTestWithCompletion { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.saveModels()
                val state: SetupWizardUiState = awaitState { current -> current.completed }
                assertTrue(state.completed)
                val submitted: JsonObject = lastModelSubmission(environment)
                val provider: JsonObject =
                    submitted
                        .getValue("api_providers")
                        .jsonArray
                        .single()
                        .jsonObject
                assertEquals("DeepSeek", provider["name"]?.jsonPrimitive?.content)
                assertEquals("sk-deepseek-test", provider["api_key"]?.jsonPrimitive?.content, "留空密钥复用已保存的值")
                val models: List<JsonObject> = submitted.getValue("models").jsonArray.map { element -> element.jsonObject }
                val planner: JsonObject = models.single { model -> model["name"]?.jsonPrimitive?.content == "deepseek-chat" }
                assertEquals("llm", planner["model_type"]?.jsonPrimitive?.content)
                assertEquals("DeepSeek", planner["api_provider"]?.jsonPrimitive?.content)
                val embedding: JsonObject = models.single { model -> model["model_type"]?.jsonPrimitive?.content == "embedding" }
                assertEquals("text-embedding", embedding["name"]?.jsonPrimitive?.content, "embedding 模型原样保留")
                val tasks: JsonObject = submitted.getValue("model_task_config").jsonObject
                assertEquals(
                    "deepseek-chat",
                    tasks
                        .getValue("utils")
                        .jsonObject
                        .getValue("model_list")
                        .jsonArray
                        .single()
                        .jsonPrimitive.content,
                    "utils 使用 planner 名",
                )
                assertEquals(
                    "deepseek-reasoner",
                    tasks
                        .getValue("replyer")
                        .jsonObject
                        .getValue("model_list")
                        .jsonArray
                        .single()
                        .jsonPrimitive.content,
                )
                assertTrue(
                    environment.requests().any { request ->
                        request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                    },
                    "模型保存后应标记首次配置完成",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun authTypeNoneOmitsApiKeyQuery() =
        wizardTestWithCompletion(modelConfigBody = modelConfigNoAuthConfig()) { environment, _, viewModel ->
            environment.routeModelsList(body = Fixtures.read("models", "list-by-url-private"), status = 400)
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.onProviderNameChange("本地推理")
                viewModel.onBaseUrlChange("http://127.0.0.1:11434/v1")
                viewModel.refreshModels()
                val state: SetupWizardUiState =
                    awaitState { current -> current.models.listState is ModelListUiState.Failed }
                assertTrue(state.models.manualModels, "列表请求失败后允许手动填写")
                val listRequest =
                    environment.requests().last { request -> request.url.encodedPath == "/api/webui/models/list-by-url" }
                assertNull(listRequest.url.queryParameter("api_key"), "auth_type = none 时不带 api_key 查询")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun reloadFailureTreatsSavedConfigAsWritten() =
        wizardTestWithCompletion(
            saveReturnsError = true,
        ) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.saveModels()
                val state: SetupWizardUiState = awaitState { current -> current.models.savedNotApplied }
                assertFalse(state.completed, "提示展示时尚未完成首次配置")
                assertTrue(
                    environment.requests().none { request ->
                        request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                    },
                    "用户确认提示前不应完成首次配置",
                )
                assertTrue(state.models.savedNotApplied)
                assertNull(state.pendingDiff, "按已保存处理时不应残留基线差异")
                viewModel.saveModels()
                var item: SetupWizardUiState = awaitItem()
                var sawDiff: Boolean = false
                while (!(item.submitState == SubmitState.Idle && item.models.savedNotApplied)) {
                    if (item.pendingDiff != null) {
                        sawDiff = true
                    }
                    item = awaitItem()
                }
                assertFalse(sawDiff, "重新读取后更新模型基线，再次保存不应再显示基线差异")
                viewModel.confirmSavedNotApplied()
                awaitState { current -> current.completed }
                assertTrue(
                    environment.requests().any { request ->
                        request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                    },
                    "确认后完成首次配置",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun reloadFailureWithDifferentConfigShowsError() =
        wizardTestWithCompletion(
            saveReturnsError = true,
            keepBaselineAfterSave = true,
            secondGetBody = modelConfigNoAuthConfig(),
        ) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.saveModels()
                val state: SetupWizardUiState = awaitState { current -> current.submitState is SubmitState.Failed }
                val failure = assertIs<SubmitState.Failed>(state.submitState)
                assertIs<ApiError.Http>(failure.error)
                assertFalse(state.completed)
                assertTrue(
                    environment.requests().none { request ->
                        request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                    },
                    "配置不一致时不应完成首次配置",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun baselineChangeRequiresConfirmation() =
        wizardTestWithCompletion(
            secondGetBody = modelConfigNoAuthConfig(),
        ) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.saveModels()
                val state: SetupWizardUiState = awaitState { current -> current.pendingDiff != null }
                val prompt = assertNotNull(state.pendingDiff)
                assertTrue(prompt.entries.isNotEmpty(), "基线变化应显示差异")
                assertTrue(prompt.entries.all { entry -> entry.labelRes != null }, "模型配置差异的标签来自字符串资源")
                assertTrue(
                    environment.requests().none { request -> request.method == "POST" },
                    "确认之前不应写入",
                )
                viewModel.confirmDiff()
                awaitState { current -> current.completed }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun matchingDraftIsRestored() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            beforeViewModel = { environment, draftStore ->
                val profileId: io.github.chinokou.maipanel.core.data.profile.ProfileId =
                    assertNotNull(
                        environment.profileStore.profiles
                            .first()
                            .firstOrNull()
                            ?.id,
                    )
                draftStore.write(
                    Draft(
                        profileId = profileId,
                        target = "setup/bot",
                        baselineFingerprint = botSectionBaseline().fingerprint(),
                        values = mapOf("bot.nickname" to JsonPrimitive("草稿昵称")),
                        updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
                    ),
                )
            },
        ) { _, _, viewModel ->
            viewModel.state.test {
                val state: SetupWizardUiState = awaitState { current -> current.bot.contentState is ContentState.Content }
                assertEquals(
                    "草稿昵称",
                    state.bot.botForm
                        ?.fieldState(FieldPath(listOf("bot", "nickname")))
                        ?.current
                        ?.jsonPrimitive
                        ?.content,
                    "基线指纹一致时直接恢复草稿",
                )
                assertNull(state.pendingDraft)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun changedBaselineShowsDraftDiffAndKeepApplies() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            beforeViewModel = { environment, draftStore ->
                val profileId: io.github.chinokou.maipanel.core.data.profile.ProfileId =
                    assertNotNull(
                        environment.profileStore.profiles
                            .first()
                            .firstOrNull()
                            ?.id,
                    )
                draftStore.write(
                    Draft(
                        profileId = profileId,
                        target = "setup/bot",
                        baselineFingerprint = "stale-fingerprint",
                        values = mapOf("bot.nickname" to JsonPrimitive("草稿昵称")),
                        updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
                    ),
                )
            },
        ) { _, _, viewModel ->
            viewModel.state.test {
                val prompted: SetupWizardUiState = awaitState { current -> current.pendingDraft != null }
                assertTrue(prompted.pendingDraft?.entries?.isNotEmpty() == true, "基线变化应显示草稿差异")
                viewModel.keepDraft()
                val applied: SetupWizardUiState = awaitState { current -> current.pendingDraft == null }
                assertEquals(
                    "草稿昵称",
                    applied.bot.botForm
                        ?.fieldState(FieldPath(listOf("bot", "nickname")))
                        ?.current
                        ?.jsonPrimitive
                        ?.content,
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun flushDraftWritesAfterDebounceAndAfterViewModelClear() =
        wizardTest(setupStatusBody = FIRST_SETUP_CONFIGURED) { _, draftStore, viewModel ->
            val testScope: TestScope = this
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(1_000L)
                mainDispatcherRule.testDispatcher.scheduler.runCurrent()
                val written: List<Draft> = draftStore.allDrafts()
                assertTrue(written.any { draft -> draft.target == "setup/bot" }, "输入停顿 1 秒后应写入草稿")

                viewModel.viewModelScope.cancel()
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("小麦"))
                viewModel.flushDraft()
                testScope.advanceUntilIdle()
                val afterClear: List<Draft> = draftStore.allDrafts()
                assertEquals(
                    "小麦",
                    afterClear
                        .first { draft -> draft.target == "setup/bot" }
                        .values["bot.nickname"]
                        ?.jsonPrimitive
                        ?.content,
                    "ViewModel 清除后 flushDraft 仍应写入",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun completeSetupMovesSessionToReady() =
        wizardTestWithCompletion { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.skipModels()
                val state: SetupWizardUiState = awaitState { current -> current.completed }
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported),
                    environment.controller.state.value,
                    "完成首次配置后会话应就绪",
                )
                assertTrue(state.completed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun embeddingModelSelectedAsPlannerBecomesLlm() =
        wizardTestWithCompletion { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.onPlannerModelChange("text-embedding")
                viewModel.saveModels()
                awaitState { current -> current.completed }
                val submitted: JsonObject = lastModelSubmission(environment)
                val models: List<JsonObject> = submitted.getValue("models").jsonArray.map { element -> element.jsonObject }
                assertEquals(
                    1,
                    models.count { model -> model["name"]?.jsonPrimitive?.content == "text-embedding" },
                    "同名模型复用既有条目，不新增重复项",
                )
                assertEquals(
                    "llm",
                    models
                        .single { model -> model["name"]?.jsonPrimitive?.content == "text-embedding" }["model_type"]
                        ?.jsonPrimitive
                        ?.content,
                    "原本是 embedding 的同名模型改成 planner 后类型变为 llm",
                )
                assertEquals(
                    "llm",
                    models
                        .single { model -> model["name"]?.jsonPrimitive?.content == "deepseek-chat" }["model_type"]
                        ?.jsonPrimitive
                        ?.content,
                    "planner 使用 llm 类型的模型",
                )
                assertEquals(
                    "llm",
                    models
                        .single { model -> model["name"]?.jsonPrimitive?.content == "deepseek-reasoner" }["model_type"]
                        ?.jsonPrimitive
                        ?.content,
                    "replyer 使用 llm 类型的模型",
                )
                val tasks: JsonObject = submitted.getValue("model_task_config").jsonObject
                assertEquals(
                    "text-embedding",
                    tasks
                        .getValue("utils")
                        .jsonObject
                        .getValue("model_list")
                        .jsonArray
                        .single()
                        .jsonPrimitive.content,
                )
                assertEquals(
                    "text-embedding",
                    tasks
                        .getValue("embedding")
                        .jsonObject
                        .getValue("model_list")
                        .jsonArray
                        .single()
                        .jsonPrimitive.content,
                    "embedding 任务原样保留",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun draftSkipsPasswordFields() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            routes = RouteSetup(botSchema = false, botConfig = false, modelConfig = false),
            beforeViewModel = { environment, _ ->
                environment.routeBotSchema(body = botSchemaWithPassword())
                environment.routeBotConfig(body = botConfigWithPassword())
            },
        ) { _, draftStore, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "api_key")), JsonPrimitive("new-secret"))
                mainDispatcherRule.testDispatcher.scheduler.advanceTimeBy(1_000L)
                mainDispatcherRule.testDispatcher.scheduler.runCurrent()
                val draft: Draft = draftStore.allDrafts().single { current -> current.target == "setup/bot" }
                assertEquals("麦子", draft.values["bot.nickname"]?.jsonPrimitive?.content)
                assertNull(draft.values["bot.api_key"], "密码字段的值不写入草稿")
                assertFalse(draft.values.toString().contains("new-secret"), "草稿中不出现密码原文")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun reloadFailureChecksTheUpdatedProviderEvenWhenItIsNotLast() =
        wizardTestWithCompletion(
            modelConfigBody = twoProviderConfig(),
            saveReturnsError = true,
            tamperAfterSave = { posted -> posted.replaceFirst("https://api.deepseek.com", "https://tampered.example") },
        ) { environment, _, viewModel ->
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                awaitState { current -> current.models.contentState is ContentState.Content }
                viewModel.saveModels()
                val state: SetupWizardUiState = awaitState { current -> current.submitState is SubmitState.Failed }
                assertFalse(state.completed)
                assertFalse(state.models.savedNotApplied)
                assertTrue(
                    environment.requests().none { request ->
                        request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                    },
                    "更新已有提供商且不是最后一项时，重新读取不一致不得按已保存继续",
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun saveBotBaselineChangeRequiresConfirmation() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            routes = RouteSetup(botConfig = false),
            beforeViewModel = { environment, _ ->
                environment.routeBotConfigSequence(
                    bodies =
                        listOf(
                            Fixtures.read("config", "bot-config"),
                            verifiedBotConfig(nickname = "麦子"),
                            verifiedBotConfig(nickname = "麦子"),
                            verifiedBotConfig(nickname = "麦子"),
                        ),
                )
            },
        ) { environment, _, viewModel ->
            environment.routeBotSection(section = "bot")
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                viewModel.saveBot()
                val prompted: SetupWizardUiState = awaitState { current -> current.pendingDiff != null }
                assertTrue(prompted.pendingDiff?.entries?.isNotEmpty() == true, "资料步骤的基线变化应显示差异")
                assertTrue(
                    environment.requests().none { request -> request.method == "POST" },
                    "确认之前不应写入",
                )
                viewModel.confirmDiff()
                awaitState { current ->
                    current.step == SetupStep.Models && current.models.contentState is ContentState.Content
                }
                val botBody: JsonObject =
                    ContractJson
                        .parseToJsonElement(
                            environment
                                .requests()
                                .first { request -> request.method == "POST" }
                                .body
                                ?.utf8()
                                .orEmpty(),
                        ).jsonObject
                assertEquals("麦子", botBody["nickname"]?.jsonPrimitive?.content)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun discardDraftDeletesStoredDraft() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            beforeViewModel = { environment, draftStore ->
                val profileId: io.github.chinokou.maipanel.core.data.profile.ProfileId =
                    assertNotNull(
                        environment.profileStore.profiles
                            .first()
                            .firstOrNull()
                            ?.id,
                    )
                draftStore.write(
                    Draft(
                        profileId = profileId,
                        target = "setup/bot",
                        baselineFingerprint = "stale-fingerprint",
                        values = mapOf("bot.nickname" to JsonPrimitive("草稿昵称")),
                        updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
                    ),
                )
            },
        ) { _, draftStore, viewModel ->
            val testScope: TestScope = this
            viewModel.state.test {
                awaitState { current -> current.pendingDraft != null }
                viewModel.discardDraft()
                val state: SetupWizardUiState = awaitState { current -> current.pendingDraft == null }
                assertTrue(state.bot.contentState is ContentState.Content)
                testScope.advanceUntilIdle()
                assertTrue(draftStore.allDrafts().isEmpty(), "放弃草稿后应删除本地草稿")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun modelDraftPromptShowsAndCanBeDiscarded() =
        wizardTest(
            setupStatusBody = FIRST_SETUP_CONFIGURED,
            beforeViewModel = { environment, draftStore ->
                val profileId: io.github.chinokou.maipanel.core.data.profile.ProfileId =
                    assertNotNull(
                        environment.profileStore.profiles
                            .first()
                            .firstOrNull()
                            ?.id,
                    )
                draftStore.write(
                    Draft(
                        profileId = profileId,
                        target = "setup/models",
                        baselineFingerprint = "stale-models",
                        values = mapOf("provider_name" to JsonPrimitive("草稿提供商")),
                        updatedAt = Instant.parse("2026-11-04T00:00:00Z"),
                    ),
                )
            },
        ) { _, draftStore, viewModel ->
            val testScope: TestScope = this
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.skipBot()
                val prompted: SetupWizardUiState = awaitState { current -> current.pendingDraft != null }
                assertTrue(prompted.pendingDraft?.entries?.isNotEmpty() == true, "模型步骤的草稿差异应显示字段")
                viewModel.discardDraft()
                awaitState { current -> current.pendingDraft == null }
                testScope.advanceUntilIdle()
                assertTrue(draftStore.allDrafts().none { draft -> draft.target == "setup/models" })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun botSection400ShowsHttpFailure() =
        wizardTest(setupStatusBody = FIRST_SETUP_CONFIGURED) { environment, _, viewModel ->
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                FakeResponse(status = 400, body = Fixtures.read("config", "validation-failed"))
            }
            viewModel.state.test {
                awaitState { current -> current.bot.contentState is ContentState.Content }
                viewModel.onBotFieldChange(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                viewModel.saveBot()
                val state: SetupWizardUiState = awaitState { current -> current.submitState is SubmitState.Failed }
                val failure = assertIs<SubmitState.Failed>(state.submitState)
                val error = assertIs<ApiError.Http>(failure.error)
                assertEquals(400, error.status)
                assertEquals("配置数据验证失败: models 不能为空", error.message)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun wizardTest(
        setupStatusBody: String,
        routes: RouteSetup = RouteSetup(),
        beforeViewModel: suspend (TestSessionEnvironment, InMemoryDraftStore) -> Unit = { _, _ -> },
        block: suspend TestScope.(TestSessionEnvironment, InMemoryDraftStore, SetupWizardViewModel) -> Unit,
    ) = runTest {
        val environment = TestSessionEnvironment(this)
        try {
            environment.routeHandshake(setupStatus = setupStatusBody)
            if (routes.botSchema) environment.routeBotSchema()
            if (routes.botConfig) environment.routeBotConfig()
            if (routes.modelConfig) environment.routeModelConfig(body = routes.modelConfigBody)
            environment.seedProfile()
            environment.controller.connect()
            val draftStore = InMemoryDraftStore()
            beforeViewModel(environment, draftStore)
            val viewModel = newViewModel(environment = environment, draftStore = draftStore, draftScope = this)
            block(environment, draftStore, viewModel)
        } finally {
            environment.close()
        }
    }

    private fun wizardTestWithCompletion(
        modelConfigBody: String = modelConfigConfig(),
        saveReturnsError: Boolean = false,
        keepBaselineAfterSave: Boolean = false,
        secondGetBody: String? = null,
        tamperAfterSave: ((String) -> String)? = null,
        block: suspend TestScope.(TestSessionEnvironment, InMemoryDraftStore, SetupWizardViewModel) -> Unit,
    ) = runTest {
        val environment = TestSessionEnvironment(this)
        try {
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheck()
            environment.routeSetupStatusSequence(
                bodies = listOf(FIRST_SETUP_CONFIGURED, Fixtures.read("auth", "setup-status-done")),
            )
            environment.routeBotSchema()
            environment.routeBotConfig()
            installDynamicModelRoutes(
                environment = environment,
                firstBody = modelConfigBody,
                secondBody = secondGetBody,
                saveReturnsError = saveReturnsError,
                keepBaselineAfterSave = keepBaselineAfterSave,
                tamperAfterSave = tamperAfterSave,
            )
            environment.routeCompleteSetup()
            environment.seedProfile()
            environment.controller.connect()
            val draftStore = InMemoryDraftStore()
            val viewModel = newViewModel(environment = environment, draftStore = draftStore, draftScope = this)
            block(environment, draftStore, viewModel)
        } finally {
            environment.close()
        }
    }

    private fun installDynamicModelRoutes(
        environment: TestSessionEnvironment,
        firstBody: String,
        secondBody: String?,
        saveReturnsError: Boolean,
        keepBaselineAfterSave: Boolean,
        tamperAfterSave: ((String) -> String)?,
    ) {
        var posted: String? = null
        var getCount: Int = 0
        environment.server.on("GET", "/api/webui/config/model") {
            val configured: String =
                if (keepBaselineAfterSave) {
                    when {
                        getCount <= 1 -> firstBody
                        secondBody != null -> secondBody
                        else -> firstBody
                    }
                } else {
                    posted?.let { value -> tamperAfterSave?.invoke(value) ?: value } ?: when {
                        getCount == 0 -> firstBody
                        secondBody != null -> secondBody
                        else -> firstBody
                    }
                }
            getCount += 1
            FakeResponse(body = """{"success": true, "config": $configured}""")
        }
        environment.server.on("POST", "/api/webui/config/model") {
            val request = environment.server.requests().last()
            posted = request.body?.utf8().orEmpty()
            if (saveReturnsError) {
                FakeResponse(status = 500, body = Fixtures.read("config", "model-reload-failed"))
            } else {
                FakeResponse(body = Fixtures.read("config", "model-saved"))
            }
        }
    }

    private fun newViewModel(
        environment: TestSessionEnvironment,
        draftStore: InMemoryDraftStore,
        draftScope: TestScope,
    ): SetupWizardViewModel =
        SetupWizardViewModel(
            repository = SetupRepository(sessionController = environment.controller, profileStore = environment.profileStore),
            maintenance =
                ConnectionMaintenanceController(
                    sessionController = environment.controller,
                    profileStore = environment.profileStore,
                    scope = draftScope,
                    logger = environment.logger,
                ),
            draftStore = draftStore,
            sessionController = environment.controller,
            draftScope = draftScope,
        )

    private suspend fun ReceiveTurbine<SetupWizardUiState>.awaitState(predicate: (SetupWizardUiState) -> Boolean): SetupWizardUiState {
        var item: SetupWizardUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private fun lastModelSubmission(environment: TestSessionEnvironment): JsonObject =
        environment
            .requests()
            .filter { request -> request.method == "POST" && request.url.encodedPath == "/api/webui/config/model" }
            .map { request -> ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject }
            .last()

    private fun verifiedBotConfig(nickname: String): String {
        val root: JsonObject = ContractJson.parseToJsonElement(Fixtures.read("config", "bot-config")).jsonObject
        val config: JsonObject = root.getValue("config").jsonObject
        val bot: JsonObject = JsonObject(config.getValue("bot").jsonObject + ("nickname" to JsonPrimitive(nickname)))
        val verified: JsonObject = JsonObject(config + ("bot" to bot))
        return """{"success": true, "config": $verified}"""
    }

    private fun botSectionBaseline(): JsonObject =
        ContractJson
            .parseToJsonElement(
                Fixtures.read("config", "bot-config"),
            ).jsonObject
            .getValue("config")
            .jsonObject
            .getValue("bot")
            .jsonObject

    private fun botSchemaWithRequiredNickname(): String =
        """{"success": true, "schema": {"className": "Config", "fields": [], "nested": {"bot": {"className": "BotConfig", "fields": [{"name": "nickname", "type": "string", "label": {"zh_CN": "昵称"}, "required": true}], "nested": {}}, "personality": {"className": "PersonalityConfig", "fields": [], "nested": {}}}}}"""

    private fun botConfigWithoutNickname(): String = """{"success": true, "config": {"bot": {}, "personality": {}}}"""

    private fun botSchemaWithPassword(): String =
        """{"success": true, "schema": {"className": "Config", "fields": [], "nested": {"bot": {"className": "BotConfig", "fields": [{"name": "nickname", "type": "string", "label": {"zh_CN": "昵称"}}, {"name": "api_key", "type": "string", "label": {"zh_CN": "密钥"}, "x-widget": "password"}], "nested": {}}, "personality": {"className": "PersonalityConfig", "fields": [], "nested": {}}}}}"""

    private fun botConfigWithPassword(): String =
        """{"success": true, "config": {"bot": {"nickname": "麦麦", "api_key": "old-secret"}, "personality": {}}}"""

    /** 两个提供商的模型配置：本次更新的 `DeepSeek` 不是数组最后一项。 */
    private fun twoProviderConfig(): String {
        val config: JsonObject =
            ContractJson
                .parseToJsonElement(Fixtures.read("config", "model-config"))
                .jsonObject
                .getValue("config")
                .jsonObject
        val extra: JsonObject =
            JsonObject(
                mapOf(
                    "name" to JsonPrimitive("Other"),
                    "base_url" to JsonPrimitive("https://other.example"),
                    "client_type" to JsonPrimitive("openai"),
                    "api_key" to JsonPrimitive("sk-other"),
                ),
            )
        val providers: JsonArray = JsonArray(config.getValue("api_providers").jsonArray + extra)
        return JsonObject(config + ("api_providers" to providers)).toString()
    }

    private data class RouteSetup(
        val botSchema: Boolean = true,
        val botConfig: Boolean = true,
        val modelConfig: Boolean = true,
        val modelConfigBody: String = Fixtures.read("config", "model-config"),
    )

    private companion object {
        private const val NEW_TOKEN: String = "Abcdefgh1!"
        private const val FIRST_SETUP_TEMPORARY: String =
            """{"is_first_setup": true, "token_source": "temporary", "requires_custom_token": true}"""
        private const val FIRST_SETUP_CONFIGURED: String =
            """{"is_first_setup": true, "token_source": "configured", "requires_custom_token": false}"""

        private fun modelConfigConfig(): String = configObjectOf("config", "model-config")

        private fun modelConfigNoAuthConfig(): String = configObjectOf("config", "model-config-no-auth")

        private fun configObjectOf(
            domain: String,
            name: String,
        ): String =
            ContractJson
                .parseToJsonElement(Fixtures.read(domain, name))
                .jsonObject
                .getValue("config")
                .toString()
    }
}
