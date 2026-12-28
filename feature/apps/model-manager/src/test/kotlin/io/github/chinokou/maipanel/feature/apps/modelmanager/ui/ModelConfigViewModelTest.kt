package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelConfigRepository
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelStatusRepository
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelWarning
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.snapshotOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型配置页的 ViewModel（docs/ARCHITECTURE.md §11.2）。 */
class ModelConfigViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsProvidersModelsWarningsAndDefaultExpandedState() =
        modelTest { _, viewModel ->
            val state: ModelConfigUiState =
                await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            assertEquals(setOf("DeepSeek", "Local"), state.providers.map { provider -> provider.name }.toSet())
            assertEquals(4, state.models.size)
            assertTrue(state.expandedProviders.isEmpty())
            assertEquals(ModelSaveCapsule.Synced, state.saveCapsule)
            assertFalse(state.hasUnsavedChanges)
            assertTrue(state.warnings.any { warning -> warning is ModelWarning.TaskWithoutModels })
        }

    @Test
    fun providerEditorStagesDraftInMemoryUntilTopSaveClicked() =
        modelTest { environment, viewModel ->
            environment.routeModelSave(body = Fixtures.read("config", "model-saved"))
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            viewModel.openProviderEditor("DeepSeek")
            val editor: ProviderEditorUiState =
                await("打开提供商编辑") { viewModel.state.value.providerEditor }
            assertTrue(editor.hasStoredKey)
            assertNull(editor.form.fieldState(FieldPath(listOf("provider", "api_key")))?.current, "已存密钥不显示")

            viewModel.updateProviderField(FieldPath(listOf("provider", "name")), JsonPrimitive("DeepSeek2"))
            viewModel.saveProvider()

            val staged: ModelConfigUiState =
                await("应用提供商到内存草稿") {
                    viewModel.state.value.takeIf { it.providerEditor == null && it.hasUnsavedChanges }
                }
            assertEquals(ModelSaveCapsule.Unsaved, staged.saveCapsule)
            assertTrue(ModelUnsavedArea.Providers in staged.unsavedAreas)
            assertTrue("DeepSeek2" in staged.dirtyProviderConfigs)
            assertTrue("DeepSeek2" in staged.expandedProviders)
            assertTrue(
                environment.requests().none { recorded -> recorded.method == "POST" },
                "应用浮层前不应发送写请求",
            )

            // 未保存草稿拦截测试，避免服务端测试读到旧配置。
            viewModel.testConnectionByName("DeepSeek2")
            val blockedTest = viewModel.state.value.connectionTests["DeepSeek2"] as? ConnectionTestUiState.Result
            assertNotNull(blockedTest)
            assertFalse(blockedTest.networkOk)

            viewModel.save()
            val saved: ModelConfigUiState =
                await("整份保存成功") {
                    viewModel.state.value.takeIf {
                        !it.hasUnsavedChanges && it.saveCapsule == ModelSaveCapsule.Saved
                    }
                }
            assertFalse(saved.hasUnsavedChanges)
            assertTrue(saved.dirtyProviderConfigs.isEmpty())

            val request =
                environment.requests().lastOrNull { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model"
                } ?: error("没有整份写入")
            val body: JsonObject = ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
            assertTrue(body["api_providers"].toString().contains("DeepSeek2"))
        }

    @Test
    fun embeddingTaskShowsBothVectorProgresses() =
        modelTest { environment, viewModel ->
            environment.routeExpressionVectorProgress()
            environment.routeMemoryRuntimeConfig()
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            viewModel.openTaskInfo("embedding")
            val info: TaskInfoUiState =
                await("任务只读状态弹窗") {
                    viewModel.state.value.taskInfo
                        ?.takeIf { it.expressionProgress != null && it.memoryProgress != null }
                }
            assertTrue(info.isEmbedding)
            assertTrue(!info.showUsage)
            assertEquals("text-embedding", info.modelNames.single())
            viewModel.closeTaskInfo()
            assertNull(viewModel.state.value.taskInfo)
        }

    @Test
    fun webEditorStagesDraftAndSaveCommitsOnlyWebSection() =
        modelTest { environment, viewModel ->
            environment.routeModelSection(section = "web", body = Fixtures.read("config", "section-saved"))
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            viewModel.openWebPreviewEditor()
            await("打开全局预览上限弹窗") { viewModel.state.value.webPreviewEditor }
            viewModel.updateWebPreviewCharsInput("5000")
            viewModel.saveWebPreviewChars()
            await("应用预览上限") { viewModel.state.value.takeIf { it.webPreviewEditor == null && it.webPreviewChars == 5000 } }

            viewModel.openWebEditor(null)
            await("打开新建联网服务") { viewModel.state.value.webEditor }
            viewModel.updateWebEditor(WebEditorField.OriginalName, "search-extra")
            viewModel.updateWebEditor(WebEditorField.Adapter, "tavily")
            viewModel.updateWebApiKey("tvly-extra-secret")
            viewModel.saveWebService()
            await("新建联网服务入草稿") { viewModel.state.value.takeIf { it.webEditor == null } }

            viewModel.openWebEditor("search-extra")
            val reopened: WebEditorUiState = await("再次打开未分配联网服务") { viewModel.state.value.webEditor }
            assertEquals("tavily", reopened.adapter)
            assertTrue(reopened.hasStoredKey)
            viewModel.updateWebEditor(WebEditorField.SearchDepth, "advanced")
            viewModel.saveWebService()

            val staged: ModelConfigUiState =
                await("联网服务进入草稿") {
                    viewModel.state.value.takeIf { it.webEditor == null && it.hasUnsavedChanges }
                }
            assertEquals(listOf(ModelUnsavedArea.WebServices), staged.unsavedAreas)
            assertTrue(staged.webSectionExpanded)
            assertTrue(environment.requests().none { recorded -> recorded.method == "POST" })

            viewModel.save()
            await("保存联网服务") {
                viewModel.state.value.takeIf { !it.hasUnsavedChanges && it.saveCapsule == ModelSaveCapsule.Saved }
            }

            assertTrue(
                environment.requests().none { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model"
                },
                "只修改 web 时无需整份写入模型配置",
            )
            val request =
                environment.requests().lastOrNull { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model/section/web"
                } ?: error("没有联网服务写入")
            val body: JsonObject = ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
            assertEquals(5000, body["preview_chars"]?.jsonPrimitive?.content?.toInt())
            assertEquals(
                "advanced",
                body["services"]
                    ?.jsonObject
                    ?.get("search-extra")
                    ?.jsonObject
                    ?.get("search_depth")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun deleteReferencedModelIsRejectedInDraftWithReason() =
        modelTest { _, viewModel ->
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            viewModel.requestDelete(PendingDeleteUi.Model(name = "deepseek-reasoner"))
            viewModel.confirmDelete()
            val state: ModelConfigUiState = await("删除被拒绝") { viewModel.state.value.takeIf { it.violation != null } }
            assertIs<ConfigViolation.ModelInUse>(state.violation)
            assertFalse(state.hasUnsavedChanges)
        }

    @Test
    fun twoLevelNavigationPreservesDraftAndExitRequiresLossConfirmation() =
        modelTest { _, viewModel ->
            val overview: ModelConfigUiState =
                await("读取模型管理页") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            assertEquals(ModelConfigPage.Overview, overview.page)
            assertEquals(4, overview.allModels.size)
            assertEquals("replyer", overview.tasks.first().name, "任务按核心优先级排序")

            viewModel.openLibrary(
                section = ModelLibrarySection.All,
                providerFilter = "Local",
                clearProviderFilter = false,
            )
            val library: ModelConfigUiState =
                await("进入二级管理页") {
                    viewModel.state.value.takeIf { it.page == ModelConfigPage.Library }
                }
            assertEquals(setOf("Local"), library.expandedProviders)

            viewModel.openModelEditor(name = null, preferredProvider = "Local")
            val editor: ModelEditorUiState = await("新建模型预填厂商") { viewModel.state.value.modelEditor }
            assertEquals(
                "Local",
                (editor.form.fieldState(FieldPath(listOf("model", "api_provider")))?.current as? JsonPrimitive)?.content,
            )
            viewModel.closeModelEditor()

            // 在页面内切换回概览不会丢弃未保存修改；触发退出才弹确认。
            viewModel.openTaskParamEditor("planner")
            await("打开任务参数编辑") { viewModel.state.value.taskParamEditor }
            viewModel.updateTaskParamStrategy("random")
            viewModel.saveTaskParams()
            val afterTaskDraft = await("任务改动入草稿") { viewModel.state.value.takeIf { it.taskParamEditor == null } }
            assertTrue(afterTaskDraft.hasUnsavedChanges)

            viewModel.closeLibrary()
            val backOverview = viewModel.state.value
            assertEquals(ModelConfigPage.Overview, backOverview.page)
            assertTrue(backOverview.hasUnsavedChanges)

            // 存在未保存修改时刷新会进入丢弃确认。
            viewModel.refresh()
            assertEquals(ModelLossAction.Refresh, viewModel.state.value.confirmLossAction)
            viewModel.cancelLoss()
            assertNull(viewModel.state.value.confirmLossAction)

            var exited = false
            viewModel.requestExit { exited = true }
            assertFalse(exited)
            assertEquals(ModelLossAction.Exit, viewModel.state.value.confirmLossAction)

            viewModel.cancelLoss()
            assertFalse(exited)
            assertTrue(viewModel.state.value.hasUnsavedChanges)
            viewModel.requestExit { exited = true }
            viewModel.confirmLoss()
            assertTrue(exited)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
        }

    @Test
    fun webSearchTaskAndParamsValidateAndStageIntoDraftAndSave() =
        modelTest { environment, viewModel ->
            environment.routeModelSave(body = Fixtures.read("config", "model-saved"))
            await("读取模型管理") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // web_search 没有运行参数配置项，参数编辑打开请求会被直接忽略。
            viewModel.openTaskParamEditor("web_search")
            assertNull(viewModel.state.value.taskParamEditor)

            // web_search 支持打开配置弹窗并单选切换或取消联网服务。
            viewModel.openTaskModelPicker("web_search")
            val webPicker: TaskModelPickerUiState = await("打开联网服务选择弹窗") { viewModel.state.value.taskModelPicker }
            assertTrue(webPicker.isWebSearch)
            assertTrue(webPicker.isSingleSelect)
            viewModel.toggleTaskModelSelection("web_search", "search-main")
            assertTrue(
                viewModel.state.value.tasks
                    .first { it.name == "web_search" }
                    .modelNames
                    .isEmpty(),
            )
            viewModel.toggleTaskModelSelection("web_search", "search-main")
            assertEquals(
                listOf("search-main"),
                viewModel.state.value.tasks
                    .first { it.name == "web_search" }
                    .modelNames,
            )
            viewModel.closeTaskModelPicker()
            assertNull(viewModel.state.value.taskModelPicker)

            viewModel.openTaskParamEditor("planner")
            await("打开 planner 参数编辑") { viewModel.state.value.taskParamEditor }
            viewModel.updateTaskParamTemperature(3.5f)
            viewModel.saveTaskParams()
            val errorEditor: TaskParamEditorUiState =
                await("温度超界校验") {
                    viewModel.state.value.taskParamEditor
                        ?.takeIf { it.paramError == TaskParamError.TemperatureRange }
                }
            assertNotNull(errorEditor)

            // max_tokens 与超时上限均不允许留空或非正数。
            viewModel.updateTaskParamTemperature(0.84f)
            viewModel.updateTaskParamMaxTokens("")
            viewModel.saveTaskParams()
            await("max_tokens 必填校验") {
                viewModel.state.value.taskParamEditor
                    ?.takeIf { it.paramError == TaskParamError.MaxTokensRequired }
            }
            viewModel.updateTaskParamMaxTokens("4096")
            viewModel.updateTaskParamHardTimeout("0")
            viewModel.saveTaskParams()
            await("超时上限最小 1 秒校验") {
                viewModel.state.value.taskParamEditor
                    ?.takeIf { it.paramError == TaskParamError.HardTimeoutRequired }
            }

            viewModel.updateTaskParamStrategy("random")
            viewModel.updateTaskParamTemperature(0.84f)
            viewModel.updateTaskParamMaxTokens("4096")
            viewModel.updateTaskParamHardTimeout("120")
            viewModel.saveTaskParams()

            val staged: ModelConfigUiState =
                await("任务参数写入草稿") {
                    viewModel.state.value.takeIf { it.taskParamEditor == null && it.hasUnsavedChanges }
                }
            assertTrue(ModelUnsavedArea.Tasks in staged.unsavedAreas)
            assertTrue("planner" in staged.dirtyTasks)

            viewModel.save()
            val saved: ModelConfigUiState =
                await("保存任务参数") {
                    viewModel.state.value.takeIf { !it.hasUnsavedChanges && it.saveCapsule == ModelSaveCapsule.Saved }
                }
            assertFalse(saved.hasUnsavedChanges)
            assertTrue(saved.dirtyTasks.isEmpty())
        }

    @Test
    fun connectionTestAndModelTestRunWhenSyncedAndBlockWhenDirty() =
        modelTest { environment, viewModel ->
            environment.routeTestConnectionByName()
            environment.routeTestModel()
            await("读取模型管理") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.testConnectionByName("DeepSeek")
            val withConn: ModelConfigUiState =
                await("记录厂商连通测试") {
                    viewModel.state.value.takeIf { it.connectionTests["DeepSeek"] is ConnectionTestUiState.Result }
                }
            assertNull(withConn.connectionTests["Local"])

            viewModel.testModel("deepseek-chat")
            val withModelTest: ModelConfigUiState =
                await("记录模型能力测试") {
                    viewModel.state.value.takeIf { it.modelTests["deepseek-chat"] is ModelTestUiState.Success }
                }
            val result = assertIs<ModelTestUiState.Success>(withModelTest.modelTests["deepseek-chat"])
            assertTrue(result.latencyMillis != null || result.response.isNotEmpty() || result.visualTested || result.promptTokens >= 0)

            // 在内存草稿中修改模型后，在点击保存前阻止测试继续请求旧配置。
            viewModel.openModelEditor("deepseek-chat")
            await("打开模型编辑") { viewModel.state.value.modelEditor }
            viewModel.updateModelField(FieldPath(listOf("model", "model_identifier")), JsonPrimitive("deepseek-v3"))
            viewModel.saveModel()
            val dirtyModelState: ModelConfigUiState =
                await("模型修改进入草稿") {
                    viewModel.state.value.takeIf { it.modelEditor == null && it.hasUnsavedChanges }
                }
            assertTrue("deepseek-chat" in dirtyModelState.dirtyModels)
            assertTrue("DeepSeek" in dirtyModelState.dirtyProviderChildren)
            assertFalse("DeepSeek" in dirtyModelState.dirtyProviderConfigs)

            viewModel.testModel("deepseek-chat")
            val blockedModelTest = viewModel.state.value.modelTests["deepseek-chat"]
            assertIs<ModelTestUiState.Failed>(blockedModelTest)
        }

    @Test
    fun versionHubGuardsUnsavedDraftBeforeCreateAndSwitch() =
        modelTest { _, viewModel ->
            await("读取模型管理") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.openVersionHub()
            assertTrue(viewModel.state.value.versionHubOpen)

            viewModel.openTaskParamEditor("planner")
            await("打开任务参数编辑") { viewModel.state.value.taskParamEditor }
            viewModel.updateTaskParamStrategy("sequential")
            viewModel.saveTaskParams()
            await("任务改动进入草稿") { viewModel.state.value.takeIf { it.taskParamEditor == null && it.hasUnsavedChanges } }

            viewModel.updateVersionCreateLabel("backup-v1")
            viewModel.createVersionFromHub()
            assertFalse(viewModel.state.value.versionCreating, "有未保存修改时禁止创建副本")

            viewModel.discardDraftChanges()
            assertFalse(viewModel.state.value.hasUnsavedChanges)
            viewModel.closeVersionHub()
            assertFalse(viewModel.state.value.versionHubOpen)
        }

    @Test
    fun dirtyDiffTracksAddedAndDeletedModelsAndWebEdits() =
        modelTest { _, viewModel ->
            await("读取模型管理") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // 修改首个存在未引用模型的提供商下草稿：删除其中一条未分配任务的模型。
            val removableModel: ModelUi =
                viewModel.state.value.allModels
                    .first { model -> model.assignedTasks.isEmpty() }
            viewModel.requestDelete(PendingDeleteUi.Model(removableModel.name))
            viewModel.confirmDelete()
            val afterDelete: ModelConfigUiState =
                await("删除未引用模型进入草稿") {
                    viewModel.state.value.takeIf { it.pendingDelete == null && it.hasUnsavedChanges }
                }
            assertTrue(removableModel.providerName in afterDelete.dirtyProviderRemovedModels)
            assertTrue(removableModel.providerName in afterDelete.dirtyProviderChildren)

            // 修改联网服务配置并验证逐项未保存追踪。
            viewModel.openWebEditor(null)
            await("打开联网服务编辑") { viewModel.state.value.webEditor }
            viewModel.updateWebEditor(WebEditorField.OriginalName, "duckduckgo-extra")
            viewModel.saveWebService()
            val afterWeb: ModelConfigUiState =
                await("新增联网服务进入草稿") {
                    viewModel.state.value.takeIf { it.webEditor == null && "duckduckgo-extra" in it.dirtyWebServices }
                }
            assertTrue(ModelUnsavedArea.WebServices in afterWeb.unsavedAreas)
            assertFalse(afterWeb.dirtyWebSectionMeta)

            viewModel.discardDraftChanges()
            val reset: ModelConfigUiState = viewModel.state.value
            assertFalse(reset.hasUnsavedChanges)
            assertTrue(reset.dirtyProviderRemovedModels.isEmpty())
            assertTrue(reset.dirtyWebServices.isEmpty())
        }

    @Test
    fun providerEditorTracksTemplateLocksRegisteredClientTypesAndPasswordControl() =
        modelTest { environment, viewModel ->
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // 模拟插件后续注册并经 /api/webui/models/client-types 下发新的客户端类型。
            environment.routeClientTypes()
            viewModel.openProviderEditor("DeepSeek")
            val deepSeekEditor: ProviderEditorUiState =
                await("打开 DeepSeek 编辑") { viewModel.state.value.providerEditor }
            assertEquals("deepseek", deepSeekEditor.selectedTemplateId)
            assertTrue(deepSeekEditor.isBaseUrlLocked)
            assertFalse(deepSeekEditor.isClientTypeLocked)
            assertEquals(listOf("openai", "openai_responses"), deepSeekEditor.clientTypeOptions.map { it.id })
            assertEquals(
                FormControl.Password,
                deepSeekEditor.form
                    .fieldView(FieldPath(listOf("provider", "api_key")))
                    ?.field
                    ?.control,
            )

            // 使用模板时禁止修改基础地址，但 DeepSeek 允许切换 openai_responses。
            viewModel.updateProviderField(FieldPath(listOf("provider", "base_url")), JsonPrimitive("https://custom.invalid/v1"))
            assertEquals(
                "https://api.deepseek.com",
                viewModel.state.value.providerEditor
                    ?.form
                    ?.fieldState(
                        FieldPath(listOf("provider", "base_url")),
                    )?.current
                    ?.jsonPrimitive
                    ?.content,
            )
            viewModel.updateProviderField(FieldPath(listOf("provider", "client_type")), JsonPrimitive("openai_responses"))
            val deepSeekResponses: ProviderEditorUiState =
                await("DeepSeek 切换至 Responses 协议") {
                    viewModel.state.value.providerEditor?.takeIf {
                        it.form
                            .fieldState(FieldPath(listOf("provider", "client_type")))
                            ?.current
                            ?.jsonPrimitive
                            ?.content ==
                            "openai_responses"
                    }
                }
            assertEquals("deepseek", deepSeekResponses.selectedTemplateId)

            // 套用单一协议模板 Gemini 后同时锁定基础地址与客户端类型。
            viewModel.applyProviderTemplate("gemini")
            val geminiApplied: ProviderEditorUiState =
                await("套用 Gemini 模板") {
                    viewModel.state.value.providerEditor
                        ?.takeIf { it.selectedTemplateId == "gemini" }
                }
            assertTrue(geminiApplied.isBaseUrlLocked)
            assertTrue(geminiApplied.isClientTypeLocked)
            assertEquals(listOf("gemini"), geminiApplied.clientTypeOptions.map { it.id })
            assertEquals(
                "https://generativelanguage.googleapis.com/v1beta",
                geminiApplied.form
                    .fieldState(FieldPath(listOf("provider", "base_url")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
            viewModel.updateProviderField(FieldPath(listOf("provider", "client_type")), JsonPrimitive("openai"))
            assertEquals(
                "gemini",
                viewModel.state.value.providerEditor
                    ?.form
                    ?.fieldState(
                        FieldPath(listOf("provider", "client_type")),
                    )?.current
                    ?.jsonPrimitive
                    ?.content,
            )

            // 切回自定义提供商后解锁基础地址，并展示含插件在内的全部已注册客户端类型。
            viewModel.applyProviderTemplate("")
            val customEditor: ProviderEditorUiState =
                await("切回自定义提供商") {
                    viewModel.state.value.providerEditor?.takeIf {
                        it.selectedTemplateId == null &&
                            it.clientTypeOptions.any { option -> option.id == "sample_plugin_client" }
                    }
                }
            assertFalse(customEditor.isBaseUrlLocked)
            assertFalse(customEditor.isClientTypeLocked)
            val pluginOption = customEditor.clientTypeOptions.first { it.id == "sample_plugin_client" }
            assertEquals("sample_plugin", pluginOption.ownerPluginId)
            assertEquals("示例插件注册的客户端", pluginOption.description)

            viewModel.updateProviderField(FieldPath(listOf("provider", "base_url")), JsonPrimitive("https://plugin.invalid/v1"))
            viewModel.updateProviderField(FieldPath(listOf("provider", "client_type")), JsonPrimitive("sample_plugin_client"))
            val updatedCustom: ProviderEditorUiState =
                viewModel.state.value.providerEditor ?: error("缺少提供商编辑状态")
            assertEquals(
                "https://plugin.invalid/v1",
                updatedCustom.form
                    .fieldState(FieldPath(listOf("provider", "base_url")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "sample_plugin_client",
                updatedCustom.form
                    .fieldState(FieldPath(listOf("provider", "client_type")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun modelEditorPullPrefillsBlankNameWithoutOverwritingCustomAlias() =
        modelTest { environment, viewModel ->
            environment.routeModelsListByName()
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.openModelEditor(name = null, preferredProvider = "DeepSeek")
            await("打开新建模型页") { viewModel.state.value.modelEditor }

            viewModel.pullModels()
            val pulledEditor: ModelEditorUiState =
                await("拉取可用模型列表") {
                    viewModel.state.value.modelEditor
                        ?.takeIf { it.pulledModels.isNotEmpty() }
                }
            assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), pulledEditor.pulledModels)

            viewModel.selectPulledModel("deepseek-chat")
            val autoNamed: ModelEditorUiState = viewModel.state.value.modelEditor ?: error("缺少模型编辑状态")
            assertEquals(
                "deepseek-chat",
                autoNamed.form
                    .fieldState(FieldPath(listOf("model", "model_identifier")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "deepseek-chat",
                autoNamed.form
                    .fieldState(FieldPath(listOf("model", "name")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )

            viewModel.updateModelField(FieldPath(listOf("model", "name")), JsonPrimitive("custom-alias"))
            viewModel.selectPulledModel("deepseek-reasoner")
            val preservedAlias: ModelEditorUiState = viewModel.state.value.modelEditor ?: error("缺少模型编辑状态")
            assertEquals(
                "deepseek-reasoner",
                preservedAlias.form
                    .fieldState(FieldPath(listOf("model", "model_identifier")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "custom-alias",
                preservedAlias.form
                    .fieldState(FieldPath(listOf("model", "name")))
                    ?.current
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun newModelDefaultsTypeAndChangingProviderClearsPulledModels() =
        modelTest { environment, viewModel ->
            environment.routeModelsListByName()
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.openModelEditor(name = null, preferredProvider = "DeepSeek")
            val opened: ModelEditorUiState = await("打开新建模型页") { viewModel.state.value.modelEditor }
            val modelTypeState = opened.form.fieldState(FieldPath(listOf("model", "model_type")))
            assertEquals("llm", modelTypeState?.current?.jsonPrimitive?.content)
            assertNull(modelTypeState?.localError)

            viewModel.pullModels()
            await("拉取可用模型列表") {
                viewModel.state.value.modelEditor
                    ?.takeIf { it.pulledModels.isNotEmpty() }
            }

            viewModel.updateModelField(FieldPath(listOf("model", "api_provider")), JsonPrimitive("OtherProvider"))
            val switched: ModelEditorUiState = viewModel.state.value.modelEditor ?: error("缺少模型编辑状态")
            assertTrue(switched.pulledModels.isEmpty())
            assertEquals(SubmitState.Idle, switched.pullState)
        }

    @Test
    fun webEditorAdaptsFieldsByAdapterValidatesAndLoadsMcpServers() =
        modelTest { environment, viewModel ->
            environment.routeModelSection(section = "web", body = Fixtures.read("config", "section-saved"))
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // 使用中的联网服务禁止进入编辑，触发 WebServiceInUse 拒绝提示。
            viewModel.openWebEditor("search-main")
            val rejected: ModelConfigUiState =
                await("使用中的联网服务禁止编辑") { viewModel.state.value.takeIf { it.violation != null } }
            assertNull(rejected.webEditor)
            assertIs<ConfigViolation.WebServiceInUse>(rejected.violation)
            viewModel.dismissViolation()

            // 新建时默认选中检测到的 DeepSeek 提供商，切换自定义后校验密钥、地址与超时范围。
            viewModel.openWebEditor(null)
            val newDeepSeek: WebEditorUiState = await("打开新建联网服务") { viewModel.state.value.webEditor }
            assertEquals("deepseek", newDeepSeek.adapter)
            assertEquals("provider:DeepSeek", newDeepSeek.connectionSource)
            assertEquals("DeepSeek", newDeepSeek.selectedDeepSeekProvider?.name)

            viewModel.updateWebEditor(WebEditorField.OriginalName, "custom-search")
            viewModel.updateWebEditor(WebEditorField.ConnectionSource, "custom")
            viewModel.saveWebService()
            assertEquals(
                ConfigViolation.InvalidWebApiKey(fromProvider = false),
                viewModel.state.value.webEditor
                    ?.violation,
            )

            viewModel.updateWebApiKey("sk-custom-key")
            viewModel.updateWebEditor(WebEditorField.BaseUrl, "https://example.com/path?token=1")
            viewModel.saveWebService()
            assertEquals(
                ConfigViolation.InvalidWebBaseUrl,
                viewModel.state.value.webEditor
                    ?.violation,
            )

            viewModel.updateWebEditor(WebEditorField.BaseUrl, "https://api.deepseek.com")
            viewModel.updateWebEditor(WebEditorField.Timeout, "301")
            viewModel.saveWebService()
            assertEquals(
                ConfigViolation.InvalidWebTimeout,
                viewModel.state.value.webEditor
                    ?.violation,
            )

            // 切到 stepsearch_mcp 时拉取已启用 MCP 候选服务名，清掉 HTTP 协议字段并在保存时不带密钥。
            environment.routeBotConfig(
                body =
                    """
                    {
                      "success": true,
                      "config": {
                        "mcp": {
                          "enable": false,
                          "servers": [
                            {"name": "stepsearch", "enabled": true},
                            {"name": "disabled-srv", "enabled": false}
                          ]
                        }
                      }
                    }
                    """.trimIndent(),
            )
            viewModel.updateWebEditor(WebEditorField.Adapter, "stepsearch_mcp")
            val mcpEditor: WebEditorUiState =
                await("加载 MCP 连接列表") {
                    viewModel.state.value.webEditor
                        ?.takeIf { !it.mcpServersLoading }
                }
            assertEquals(listOf("stepsearch"), mcpEditor.mcpServerOptions)
            assertEquals(WebMcpNoticeKind.Disabled, mcpEditor.mcpNoticeKind)
            assertEquals("", mcpEditor.baseUrl)
            assertFalse(mcpEditor.hasStoredKey)

            viewModel.updateWebEditor(WebEditorField.Timeout, "60")
            viewModel.saveWebService()
            assertEquals(
                ConfigViolation.InvalidWebServerRef,
                viewModel.state.value.webEditor
                    ?.violation,
            )

            viewModel.updateWebEditor(WebEditorField.ServerRef, "stepsearch")
            viewModel.saveWebService()
            await("保存 StepSearch MCP 服务") {
                viewModel.state.value.takeIf { it.webEditor == null && "custom-search" in it.dirtyWebServices }
            }

            viewModel.save()
            await("提交 web 分节") {
                viewModel.state.value.takeIf { !it.hasUnsavedChanges && it.saveCapsule == ModelSaveCapsule.Saved }
            }
            val webBody: JsonObject =
                environment
                    .requests()
                    .last { recorded ->
                        recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model/section/web"
                    }.let { req -> ContractJson.parseToJsonElement(req.body?.utf8().orEmpty()).jsonObject }
            val mcpService: JsonObject =
                webBody["services"]?.jsonObject?.get("custom-search")?.jsonObject ?: error("缺少保存的 MCP 服务")
            assertEquals("stepsearch_mcp", mcpService["adapter"]?.jsonPrimitive?.content)
            assertEquals("stepsearch", mcpService["server_ref"]?.jsonPrimitive?.content)
            assertEquals("", mcpService["base_url"]?.jsonPrimitive?.content)
            assertTrue("api_key" !in mcpService)

            // 预览字数上限单独在分节弹窗中校验 500–12000 范围。
            viewModel.openWebPreviewEditor()
            viewModel.updateWebPreviewCharsInput("100")
            viewModel.saveWebPreviewChars()
            assertEquals(
                ConfigViolation.InvalidWebPreviewChars,
                viewModel.state.value.webPreviewEditor
                    ?.violation,
            )
            viewModel.updateWebPreviewCharsInput("6000")
            viewModel.saveWebPreviewChars()
            assertNull(viewModel.state.value.webPreviewEditor)
            assertEquals(6000, viewModel.state.value.webPreviewChars)
        }

    @Test
    fun taskModelPickerEnforcesCompatibilitySingleSelectBatchDeleteAndReorder() =
        modelTest { _, viewModel ->
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // 非嵌入任务忽略嵌入模型，且支持多选直接更新任务模型列表与重排、跨任务批量移除、单项移除。
            viewModel.openTaskModelPicker("replyer")
            await("打开 replyer 配置模型弹窗") { viewModel.state.value.taskModelPicker }
            viewModel.toggleTaskModelSelection("replyer", "text-embedding")
            assertEquals(
                listOf("deepseek-reasoner"),
                viewModel.state.value.tasks
                    .first { it.name == "replyer" }
                    .modelNames,
                "非嵌入任务不应写入嵌入模型",
            )
            viewModel.toggleTaskModelSelection("replyer", "deepseek-chat")
            assertEquals(
                listOf("deepseek-reasoner", "deepseek-chat"),
                viewModel.state.value.tasks
                    .first { it.name == "replyer" }
                    .modelNames,
            )

            // 嵌入任务屏蔽文本生成模型，点击已选中嵌入模型可取消，再点击可直接设为唯一项。
            viewModel.openTaskModelPicker("embedding")
            viewModel.toggleTaskModelSelection("embedding", "deepseek-chat")
            assertEquals(
                listOf("text-embedding"),
                viewModel.state.value.tasks
                    .first { it.name == "embedding" }
                    .modelNames,
                "嵌入任务不应写入文本生成模型",
            )
            viewModel.toggleTaskModelSelection("embedding", "text-embedding")
            assertTrue(
                viewModel.state.value.tasks
                    .first { it.name == "embedding" }
                    .modelNames
                    .isEmpty(),
            )
            viewModel.toggleTaskModelSelection("embedding", "text-embedding")
            assertEquals(
                listOf("text-embedding"),
                viewModel.state.value.tasks
                    .first { it.name == "embedding" }
                    .modelNames,
            )
            viewModel.closeTaskModelPicker()

            // 重排顺序直接写入草稿。
            viewModel.reorderTaskModels("replyer", listOf("deepseek-chat", "deepseek-reasoner"))
            assertEquals(
                listOf("deepseek-chat", "deepseek-reasoner"),
                viewModel.state.value.tasks
                    .first { it.name == "replyer" }
                    .modelNames,
            )

            // 跨任务多选批量删除仅移除目标任务下被勾选的模型引用。
            viewModel.removeTaskModels(
                setOf(
                    TaskModelSelectionKey(taskName = "replyer", modelName = "deepseek-chat"),
                    TaskModelSelectionKey(taskName = "planner", modelName = "deepseek-chat"),
                ),
            )
            assertEquals(
                listOf("deepseek-reasoner"),
                viewModel.state.value.tasks
                    .first { it.name == "replyer" }
                    .modelNames,
            )
            assertTrue(
                viewModel.state.value.tasks
                    .first { it.name == "planner" }
                    .modelNames
                    .isEmpty(),
            )

            // 单项左滑移除直接移除模型。
            viewModel.removeTaskModel("replyer", "deepseek-reasoner")
            assertTrue(
                viewModel.state.value.tasks
                    .first { it.name == "replyer" }
                    .modelNames
                    .isEmpty(),
            )
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testAndPullHighlightsClearOnLibraryExitAndTimeout() =
        modelTest { environment, viewModel ->
            environment.routeTestConnectionByName()
            environment.routeTestModel()
            environment.routeModelsListByName()
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
            val scheduler = mainDispatcherRule.testDispatcher.scheduler

            // 测试成功状态在 15 秒超时后自动清理。
            viewModel.openLibrary()
            viewModel.testConnectionByName("DeepSeek")
            await("记录厂商连通测试") {
                viewModel.state.value.connectionTests["DeepSeek"] as? ConnectionTestUiState.Result
            }
            scheduler.advanceTimeBy(14_999L)
            scheduler.runCurrent()
            assertNotNull(viewModel.state.value.connectionTests["DeepSeek"])
            scheduler.advanceTimeBy(2L)
            scheduler.runCurrent()
            assertNull(viewModel.state.value.connectionTests["DeepSeek"])

            // 提供商编辑页连接测试也在 15 秒超时后清除，返回后立刻取消。
            viewModel.openProviderEditor("DeepSeek")
            await("打开提供商编辑") { viewModel.state.value.providerEditor }
            viewModel.testProviderConnection()
            await("提供商编辑页连接测试结果") {
                viewModel.state.value.providerEditor
                    ?.connection as? ConnectionTestUiState.Result
            }
            scheduler.advanceTimeBy(15_001L)
            scheduler.runCurrent()
            assertNull(
                viewModel.state.value.providerEditor
                    ?.connection,
            )
            viewModel.closeProviderEditor()

            // 返回上一级立即清理尚未消失的测试状态。
            viewModel.testModel("deepseek-chat")
            await("记录模型测试") {
                viewModel.state.value.modelTests["deepseek-chat"] as? ModelTestUiState.Success
            }
            viewModel.closeLibrary()
            assertEquals(ModelConfigPage.Overview, viewModel.state.value.page)
            assertTrue(
                viewModel.state.value.modelTests
                    .isEmpty(),
            )

            // 模型测试详情弹窗打开期间保留，关闭后立刻清理。
            viewModel.openLibrary()
            viewModel.testModel("deepseek-chat")
            await("再次记录模型测试") {
                viewModel.state.value.modelTests["deepseek-chat"] as? ModelTestUiState.Success
            }
            viewModel.openModelTestDetail("deepseek-chat")
            scheduler.advanceTimeBy(15_001L)
            scheduler.runCurrent()
            assertNotNull(viewModel.state.value.modelTests["deepseek-chat"], "详情弹窗打开期间不应强行关闭")
            viewModel.closeModelTestDetail()
            assertNull(viewModel.state.value.modelTests["deepseek-chat"])

            // 拉取模型反馈条 15 秒超时后自动恢复 Idle，但保留拉取结果供选用。
            viewModel.openModelEditor(name = null, preferredProvider = "DeepSeek")
            await("打开新建模型页") { viewModel.state.value.modelEditor }
            viewModel.pullModels()
            await("拉取模型成功反馈") {
                viewModel.state.value.modelEditor
                    ?.takeIf { it.pullState == SubmitState.Succeeded }
            }
            scheduler.advanceTimeBy(15_001L)
            scheduler.runCurrent()
            val clearedPullEditor: ModelEditorUiState = viewModel.state.value.modelEditor ?: error("缺少模型编辑状态")
            assertEquals(SubmitState.Idle, clearedPullEditor.pullState)
            assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), clearedPullEditor.pulledModels)
        }

    @Test
    fun taskOrderAdvancedClassificationAndFloatHardTimeoutAreParsedCorrectly() =
        runBlocking {
            val environment = TestSessionEnvironment()
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                environment.routeModelSchema()
                environment.routeModelVersions()

                val rawConfig =
                    ContractJson.parseToJsonElement(
                        """
                        {
                          "inner": { "version": "test" },
                          "api_providers": [],
                          "models": [],
                          "web": { "preview_chars": 4000, "services": {} },
                          "model_task_config": {
                            "web_search": { "model_list": [] },
                            "image_embedding": { "model_list": [], "hard_timeout": 60.0 },
                            "embedding": { "model_list": [], "hard_timeout": 60.0 },
                            "voice": { "model_list": [] },
                            "vlm": { "model_list": [] },
                            "emoji": { "model_list": [] },
                            "fast_model": { "model_list": [] },
                            "learner": { "model_list": [] },
                            "utils": { "model_list": [] },
                            "memory": { "model_list": [] },
                            "planner": { "model_list": [] },
                            "replyer": {
                              "model_list": [],
                              "selection_strategy": "balance",
                              "temperature": 0.9,
                              "max_tokens": 8192,
                              "hard_timeout": 240.0
                            }
                          }
                        }
                        """.trimIndent(),
                    ) as JsonObject
                val doc: ModelConfigDocument =
                    ContractJson.decodeFromJsonElement(ModelConfigDocument.serializer(), rawConfig)
                val snap = snapshotOf(doc)
                assertEquals(
                    listOf(
                        "replyer",
                        "planner",
                        "memory",
                        "utils",
                        "learner",
                        "fast_model",
                        "emoji",
                        "vlm",
                        "voice",
                        "embedding",
                        "image_embedding",
                        "web_search",
                    ),
                    snap.tasks.map { it.name },
                )
                val replyer = snap.tasks.first { it.name == "replyer" }
                assertEquals(240.0, replyer.hardTimeout)
                assertEquals(0.9, replyer.temperature)
                assertEquals(8192, replyer.maxTokens)

                // 高级功能分类仅包含 6 个受高级开关控制的任务。
                assertEquals(
                    setOf("memory", "learner", "fast_model", "emoji", "voice", "image_embedding"),
                    snap.tasks
                        .filter { isAdvancedTask(it.name) }
                        .map { it.name }
                        .toSet(),
                )

                // 通过真实 ViewModel 路径加载浮点 hard_timeout 并预填到编辑浮层中。
                environment.routeModelConfig(
                    body =
                        ContractJson.encodeToString(
                            JsonObject.serializer(),
                            JsonObject(
                                mapOf(
                                    "success" to JsonPrimitive(true),
                                    "config" to rawConfig,
                                ),
                            ),
                        ),
                )
                val viewModel =
                    ModelConfigViewModel(
                        repository = ModelConfigRepository(environment.controller),
                        statusRepository = ModelStatusRepository(environment.controller),
                    )
                await("加载浮点超时配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }
                viewModel.openTaskParamEditor("replyer")
                val editor: TaskParamEditorUiState = await("打开 replyer 参数编辑") { viewModel.state.value.taskParamEditor }
                assertEquals("balance", editor.selectionStrategy)
                assertEquals("240", editor.hardTimeoutInput)
                assertEquals("8192", editor.maxTokensInput)
                assertEquals(0.9f, editor.temperature)
                assertEquals("balance", resolveTaskSelectionStrategy(null))
                assertEquals("balance", resolveTaskSelectionStrategy(""))
                assertEquals("random", resolveTaskSelectionStrategy("random"))
                assertEquals("1.0", formatTemperatureDisplay(1.0))
                assertEquals("0.0", formatTemperatureDisplay(0.0))
                assertEquals("2.0", formatTemperatureDisplay(2.0))
                assertEquals("0.7", formatTemperatureDisplay(0.7))
                assertEquals("0.75", formatTemperatureDisplay(0.75))
            } finally {
                environment.close()
            }
        }

    @Test
    fun advancedToggleHidesConfiguredAdvancedTasksIncludingVoice() {
        val sampleTasks: List<TaskUi> =
            listOf(
                TaskUi(name = "replyer", modelNames = listOf("deepseek-chat")),
                TaskUi(name = "memory", modelNames = listOf("deepseek-chat")),
                TaskUi(name = "vlm", modelNames = emptyList()),
                TaskUi(name = "voice", modelNames = listOf("whisper-large")),
                TaskUi(name = "embedding", modelNames = listOf("bge-m3")),
                TaskUi(name = "image_embedding", modelNames = listOf("clip")),
                TaskUi(name = "web_search", modelNames = emptyList()),
            )

        val basicVisible: List<String> =
            filterVisibleTasks(tasks = sampleTasks, showAdvancedTasks = false).map { task -> task.name }
        assertEquals(listOf("replyer", "vlm", "embedding", "web_search"), basicVisible)

        val allVisible: List<String> =
            filterVisibleTasks(tasks = sampleTasks, showAdvancedTasks = true).map { task -> task.name }
        assertEquals(
            listOf("replyer", "memory", "vlm", "voice", "embedding", "image_embedding", "web_search"),
            allVisible,
        )
    }

    @Test
    fun deleteProviderCascadeUpdatesDraftAndTaskListsWithoutImmediateSave() =
        modelTest { environment, viewModel ->
            environment.routeModelSave(body = Fixtures.read("config", "model-saved"))
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            // 先给 replyer 追加另一个提供商的模型，验证级联移除只去掉被删除提供商下的模型。
            viewModel.toggleTaskModelSelection("replyer", "local-llm")
            await("replyer 追加 local-llm") {
                viewModel.state.value.tasks
                    .firstOrNull { task -> task.name == "replyer" }
                    ?.takeIf { task -> "local-llm" in task.modelNames }
            }

            viewModel.requestDelete(PendingDeleteUi.Provider(name = "DeepSeek"))
            val pendingState: ModelConfigUiState =
                await("打开提供商删除确认弹窗") { viewModel.state.value.takeIf { it.pendingDelete != null } }
            val pendingProvider = assertIs<PendingDeleteUi.Provider>(pendingState.pendingDelete)
            assertEquals("DeepSeek", pendingProvider.name)
            assertEquals(listOf("deepseek-chat", "deepseek-reasoner", "text-embedding"), pendingProvider.affectedModels)
            assertEquals(listOf("replyer", "planner", "utils", "embedding"), pendingProvider.affectedTasks)

            viewModel.confirmDelete()
            val afterCascade: ModelConfigUiState =
                await("级联删除确认写入草稿") {
                    viewModel.state.value.takeIf {
                        it.pendingDelete == null &&
                            it.providers.none { provider ->
                                provider.name == "DeepSeek"
                            }
                    }
                }

            assertTrue(afterCascade.hasUnsavedChanges)
            assertEquals(ModelSaveCapsule.Unsaved, afterCascade.saveCapsule)
            assertTrue(
                environment.requests().none { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model"
                },
                "确认删除弹窗仅更新内存草稿，不应立即提交保存",
            )
            assertEquals(listOf("Local"), afterCascade.providers.map { provider -> provider.name })
            assertEquals(listOf("local-llm"), afterCascade.allModels.map { model -> model.name })
            val tasksByName = afterCascade.tasks.associateBy { task -> task.name }
            assertEquals(listOf("local-llm"), tasksByName["replyer"]?.modelNames)
            assertEquals(emptyList(), tasksByName["planner"]?.modelNames)
            assertEquals(emptyList(), tasksByName["utils"]?.modelNames)
            assertEquals(emptyList(), tasksByName["embedding"]?.modelNames)
            assertEquals(listOf("search-main"), tasksByName["web_search"]?.modelNames)

            // 取消删除其余提供商时，草稿与弹窗状态应保持一致并可随后手动点击保存提交。
            viewModel.requestDelete(PendingDeleteUi.Provider(name = "Local"))
            val pendingLocal = assertIs<PendingDeleteUi.Provider>(viewModel.state.value.pendingDelete)
            assertEquals(listOf("local-llm"), pendingLocal.affectedModels)
            assertEquals(listOf("replyer"), pendingLocal.affectedTasks)
            viewModel.dismissDelete()
            assertEquals(
                listOf("Local"),
                viewModel.state.value.providers
                    .map { provider -> provider.name },
            )

            viewModel.save()
            await("手动保存级联删除后的配置") {
                viewModel.state.value.takeIf { it.saveCapsule == ModelSaveCapsule.Saved }
            }
            val saveRequest =
                environment.requests().lastOrNull { recorded ->
                    recorded.method == "POST" && recorded.url.encodedPath == "/api/webui/config/model"
                } ?: error("未触发保存请求")
            val body: JsonObject = ContractJson.parseToJsonElement(saveRequest.body?.utf8().orEmpty()).jsonObject
            assertEquals(
                "[\"local-llm\"]",
                body["model_task_config"]
                    ?.jsonObject
                    ?.get("replyer")
                    ?.jsonObject
                    ?.get("model_list")
                    ?.toString(),
            )
            assertEquals(
                "[]",
                body["model_task_config"]
                    ?.jsonObject
                    ?.get("planner")
                    ?.jsonObject
                    ?.get("model_list")
                    ?.toString(),
            )
        }

    @Test
    fun exitRequestGuardsUnsavedSubEditorDraftAndConfirmDiscardsSubEditor() =
        modelTest { _, viewModel ->
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.openProviderEditor("DeepSeek")
            await("打开 DeepSeek 编辑") { viewModel.state.value.providerEditor }
            viewModel.updateProviderField(FieldPath(listOf("provider", "client_type")), JsonPrimitive("openai_responses"))
            assertTrue(viewModel.state.value.hasPendingSubEditorDraft)

            var exited = false
            viewModel.requestExit { exited = true }
            assertFalse(exited)
            assertEquals(ModelLossAction.Exit, viewModel.state.value.confirmLossAction)

            viewModel.cancelLoss()
            assertFalse(exited)
            assertTrue(viewModel.state.value.hasPendingSubEditorDraft)

            viewModel.requestExit { exited = true }
            viewModel.confirmLoss()
            assertTrue(exited)
            assertNull(viewModel.state.value.providerEditor)
            assertFalse(viewModel.state.value.hasPendingSubEditorDraft)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
        }

    @Test
    fun focusTaskReturnsToOverviewAndAdvancesFocusToken() =
        modelTest { _, viewModel ->
            await("读取模型配置") { viewModel.state.value.takeIf { it.content is ContentState.Content } }

            viewModel.openLibrary(ModelLibrarySection.Models)
            assertEquals(ModelConfigPage.Library, viewModel.state.value.page)

            viewModel.focusTask(TASK_VLM)
            assertEquals(ModelConfigPage.Overview, viewModel.state.value.page)
            assertEquals(TASK_VLM, viewModel.state.value.focusTaskName)
            assertEquals(1L, viewModel.state.value.focusTaskToken)

            viewModel.focusTask(TASK_VLM)
            assertEquals(2L, viewModel.state.value.focusTaskToken)
        }

    private fun modelTest(block: suspend (TestSessionEnvironment, ModelConfigViewModel) -> Unit) =
        runBlocking {
            val environment = TestSessionEnvironment()
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                environment.routeModelSchema()
                environment.routeModelConfig(body = Fixtures.read("config", "model-config-full"))
                environment.routeModelVersions()
                val viewModel =
                    ModelConfigViewModel(
                        repository = ModelConfigRepository(environment.controller),
                        statusRepository = ModelStatusRepository(environment.controller),
                    )
                block(environment, viewModel)
            } finally {
                environment.close()
            }
        }
}
