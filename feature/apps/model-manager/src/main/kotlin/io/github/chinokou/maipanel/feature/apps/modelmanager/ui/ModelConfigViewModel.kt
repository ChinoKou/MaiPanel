package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.config.API_KEY
import io.github.chinokou.maipanel.core.contract.config.ApiProviderEntry
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.MODELS_SECTION
import io.github.chinokou.maipanel.core.contract.config.MODEL_TASK_CONFIG_SECTION
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionsDto
import io.github.chinokou.maipanel.core.contract.config.ModelEntry
import io.github.chinokou.maipanel.core.contract.config.ModelEntryParser
import io.github.chinokou.maipanel.core.contract.config.WEB_SECTION
import io.github.chinokou.maipanel.core.contract.config.WebServiceConfig
import io.github.chinokou.maipanel.core.contract.config.modelEntriesTyped
import io.github.chinokou.maipanel.core.contract.config.taskAssignments
import io.github.chinokou.maipanel.core.contract.config.taskAssignmentsTyped
import io.github.chinokou.maipanel.core.contract.config.toJsonObject
import io.github.chinokou.maipanel.core.contract.config.withTaskAssignments
import io.github.chinokou.maipanel.core.contract.models.ConnectionTestDto
import io.github.chinokou.maipanel.core.contract.models.ModelTestDto
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplate
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplates
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.viewState
import io.github.chinokou.maipanel.core.form.model.withSchemaDefaults
import io.github.chinokou.maipanel.core.form.model.withoutPasswordValues
import io.github.chinokou.maipanel.core.form.model.wrapInRoot
import io.github.chinokou.maipanel.core.form.schema.ConfigOverrides
import io.github.chinokou.maipanel.core.form.schema.SchemaOverrides
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.form.schema.schemaLanguageKey
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.MAX_WEB_PREVIEW_CHARS
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.MAX_WEB_TIMEOUT_SECONDS
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.MIN_WEB_PREVIEW_CHARS
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.MIN_WEB_TIMEOUT_SECONDS
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.McpBotSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelConfigRepository
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelConfigSnapshot
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelDraftSaveOutcome
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelMutation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelStatusRepository
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelWarning
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.TaskRuntimeModelSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_DEEPSEEK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_STEPSEARCH_MCP
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_CONNECTION_CUSTOM
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_CONNECTION_PROVIDER_PREFIX
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WebServiceDraft
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.addOrUpdateModel
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.addOrUpdateProvider
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.addOrUpdateWebService
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.assignTask
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.deleteModel
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.deleteProviderCascade
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.deleteWebService
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.isDeepSeekWebProvider
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.isValidWebBaseUrl
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.modelEntryOf
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.modelWarnings
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.normalizeDeepSeekWebUrl
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.providerDraftOf
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.snapshotOf
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.webConfigOrDefault
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.webServiceDraftOf
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.webServiceReferenced
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.withTaskAssignment
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.withWeb
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.withoutInvalidReferences
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * 模型管理页的 ViewModel（docs/ARCHITECTURE.md §7.1 与 §11.2）。
 *
 * 所有配置修改仅保留在内存变量 [draftDocument] 中，不写入本地磁盘，离开页面时丢弃；
 * 点击顶栏保存胶囊时按变更范围写入整份模型配置与 `web` 分节，成功后同步更新基线。
 */
@HiltViewModel
internal class ModelConfigViewModel
    @Inject
    constructor(
        private val repository: ModelConfigRepository,
        statusRepository: ModelStatusRepository,
    ) : ViewModel() {
        private val testResultTimeoutMillis: Long = DEFAULT_TEST_RESULT_TIMEOUT_MILLIS

        private val mutableState: MutableStateFlow<ModelConfigUiState> = MutableStateFlow(ModelConfigUiState())

        /** 页面状态。 */
        val state: StateFlow<ModelConfigUiState> = mutableState.asStateFlow()

        private val statusViewModel: ModelStatusViewModel = ModelStatusViewModel(statusRepository)
        private val connectionTestClearJobs: ConcurrentHashMap<String, Job> = ConcurrentHashMap()
        private val modelTestClearJobs: ConcurrentHashMap<String, Job> = ConcurrentHashMap()
        private val deferredClearModelTests: MutableSet<String> = ConcurrentHashMap.newKeySet()

        @Volatile
        private var providerEditorConnectionClearJob: Job? = null

        @Volatile
        private var modelPullFeedbackClearJob: Job? = null

        private var baselineDocument: ModelConfigDocument? = null
        private var draftDocument: ModelConfigDocument? = null
        private var snapshot: ModelConfigSnapshot? = null
        private var modelSchema: ConfigSchemaDto? = null
        private var providerForm: FormState? = null
        private var modelForm: FormState? = null
        private var providerOriginalName: String? = null
        private var modelOriginalName: String? = null
        private var webOriginalName: String? = null
        private var webApiKeyInput: Secret? = null
        private var webInitialCustomKeyEligible: Boolean = false
        private var webInitialCustomBaseUrl: String = ""
        private var webMcpLoadGeneration: Int = 0
        private var loadedClientTypes: List<ProviderClientTypeUi> = emptyList()
        private var loadStarted: Boolean = false
        private var saving: Boolean = false
        private var saveError: ApiError? = null
        private var justSaved: Boolean = false
        private var pendingExitAction: (() -> Unit)? = null

        init {
            load()
        }

        /** 读取模型配置、schema 与副本列表。 */
        fun load() {
            if (loadStarted) {
                return
            }
            loadStarted = true
            reloadFromServer(initialLoad = true)
        }

        /** 重新读取文档与副本列表；存在未保存修改时先弹出确认。 */
        fun refresh() {
            if (saving) {
                return
            }
            if (hasUnsavedChanges()) {
                mutableState.update { current -> current.copy(confirmLossAction = ModelLossAction.Refresh) }
                return
            }
            reloadFromServer(initialLoad = false)
        }

        private fun reloadFromServer(initialLoad: Boolean) {
            viewModelScope.launch {
                mutableState.update { current ->
                    if (initialLoad || current.content !is ContentState.Content) {
                        current.copy(content = ContentState.Loading)
                    } else {
                        current.copy(refreshing = true)
                    }
                }
                val fetchedSchema: ConfigSchemaDto =
                    modelSchema
                        ?: when (val result: ApiResult<ConfigSchemaDto> = repository.modelSchema()) {
                            is ApiResult.Failure -> {
                                mutableState.update { current ->
                                    current.copy(
                                        content = ContentState.Failed(result.error),
                                        refreshing = false,
                                    )
                                }
                                loadStarted = false
                                return@launch
                            }

                            is ApiResult.Success -> {
                                result.value
                            }
                        }
                modelSchema = fetchedSchema
                val document: ModelConfigDocument =
                    when (val result: ApiResult<ModelConfigDocument> = repository.load()) {
                        is ApiResult.Failure -> {
                            mutableState.update { current ->
                                val nextContent =
                                    if (current.content is ContentState.Content) {
                                        current.content
                                    } else {
                                        ContentState.Failed(result.error)
                                    }
                                current.copy(
                                    content = nextContent,
                                    refreshing = false,
                                    submitState = SubmitState.Failed(result.error),
                                )
                            }
                            if (mutableState.value.content !is ContentState.Content) {
                                loadStarted = false
                            }
                            return@launch
                        }

                        is ApiResult.Success -> {
                            result.value
                        }
                    }
                val versions: ModelConfigVersionsDto? = (repository.versions() as? ApiResult.Success)?.value
                fetchRegisteredClientTypes()
                resetDocuments(document)
                saving = false
                saveError = null
                justSaved = false
                providerForm = null
                modelForm = null
                providerOriginalName = null
                modelOriginalName = null
                webOriginalName = null
                webApiKeyInput = null
                webInitialCustomKeyEligible = false
                webInitialCustomBaseUrl = ""
                webMcpLoadGeneration++
                cancelEphemeralClearJobs()
                val loadedSnapshot: ModelConfigSnapshot? = snapshot
                val defaultExpanded: Set<String> = emptySet()
                mutableState.update { current ->
                    val preservedExpanded: Set<String> =
                        if (initialLoad) {
                            defaultExpanded
                        } else {
                            val existing =
                                current.expandedProviders.intersect(
                                    loadedSnapshot
                                        ?.providers
                                        .orEmpty()
                                        .map { it.name }
                                        .toSet(),
                                )
                            existing.ifEmpty { defaultExpanded }
                        }
                    current.copy(
                        refreshing = false,
                        selectedProvider = null,
                        expandedProviders = preservedExpanded,
                        invalidProviderModelsExpanded = true,
                        webSectionExpanded = !initialLoad && current.webSectionExpanded,
                        activeVersionLabel = versions?.activeVersion?.label.orEmpty(),
                        activeVersionValid = versions?.activeVersion?.valid ?: true,
                        versions = versions?.versions.orEmpty().map(::versionUi),
                        modelSearch = if (initialLoad) "" else current.modelSearch,
                        modelTypeFilter = if (initialLoad) null else current.modelTypeFilter,
                        providerEditor = null,
                        modelEditor = null,
                        webEditor = null,
                        webPreviewEditor = null,
                        taskInfo = null,
                        taskParamEditor = null,
                        taskModelPicker = null,
                        versionDialog = null,
                        pendingDelete = null,
                        pendingBatchDelete = emptySet(),
                        selectedModelTestName = null,
                        connectionTests = emptyMap(),
                        modelTests = emptyMap(),
                        unsavedSummaryOpen = false,
                        saveErrorDetail = null,
                        confirmLossAction = null,
                        submitState = SubmitState.Idle,
                    )
                }
                rebuild(markContentReady = true)
            }
        }

        // ------------------------------------------------------------ 保存与离开保护

        /** 将页面级内存草稿统一写入服务端。 */
        fun save() {
            if (saving) {
                return
            }
            val base: ModelConfigDocument = baselineDocument ?: return
            val draft: ModelConfigDocument = draftDocument ?: return
            val saveModel: Boolean = modelPartChanged(baseline = base, draft = draft)
            val saveWeb: Boolean = webPartChanged(baseline = base, draft = draft)
            if (!saveModel && !saveWeb) {
                return
            }
            saving = true
            saveError = null
            justSaved = false
            mutableState.update { current ->
                current.copy(
                    unsavedSummaryOpen = false,
                    saveErrorDetail = null,
                    feedback = null,
                    submitState = SubmitState.Idle,
                )
            }
            rebuild()

            viewModelScope.launch {
                try {
                    when (
                        val outcome: ModelDraftSaveOutcome =
                            repository.saveDraft(
                                draft = draft,
                                saveModelDocument = saveModel,
                                saveWebSection = saveWeb,
                            )
                    ) {
                        is ModelDraftSaveOutcome.Saved -> {
                            resetDocuments(outcome.document)
                            justSaved = true
                            saveError = null
                        }

                        is ModelDraftSaveOutcome.PartialWebFailed -> {
                            baselineDocument = outcome.savedModelDocument
                            draftDocument = outcome.savedModelDocument.withWeb(draft.webConfigOrDefault())
                            snapshot = draftDocument?.let(::snapshotOf)
                            justSaved = false
                            saveError = outcome.error
                        }

                        is ModelDraftSaveOutcome.Failed -> {
                            if (saveModel && handleSavedNotApplied(error = outcome.error, draft = draft)) {
                                justSaved = true
                                saveError = null
                            } else {
                                justSaved = false
                                saveError = outcome.error
                            }
                        }
                    }
                } finally {
                    saving = false
                    rebuild()
                }
            }
        }

        /** 放弃全部未保存内存修改，恢复到服务端基线。 */
        fun discardDraftChanges() {
            val base: ModelConfigDocument = baselineDocument ?: return
            resetDocuments(base)
            saveError = null
            justSaved = false
            cancelEphemeralClearJobs()
            mutableState.update { current ->
                current.copy(
                    providerEditor = null,
                    modelEditor = null,
                    webEditor = null,
                    webPreviewEditor = null,
                    taskInfo = null,
                    taskParamEditor = null,
                    taskModelPicker = null,
                    pendingDelete = null,
                    pendingBatchDelete = emptySet(),
                    selectedModelTestName = null,
                    connectionTests = emptyMap(),
                    modelTests = emptyMap(),
                    unsavedSummaryOpen = false,
                    saveErrorDetail = null,
                    violation = null,
                    feedback = null,
                    submitState = SubmitState.Idle,
                )
            }
            rebuild()
        }

        /** 点击顶栏状态胶囊文字区域：失败时弹出详细错误，未保存时打开待提交修改摘要。 */
        fun handleCapsuleStatusClick() {
            when (val capsule: ModelSaveCapsule = mutableState.value.saveCapsule) {
                is ModelSaveCapsule.Failed -> {
                    mutableState.update { current -> current.copy(saveErrorDetail = capsule.error) }
                }

                ModelSaveCapsule.Unsaved -> {
                    mutableState.update { current -> current.copy(unsavedSummaryOpen = true) }
                }

                else -> {}
            }
        }

        /** 关闭未保存修改摘要弹窗。 */
        fun dismissUnsavedSummary() {
            mutableState.update { current -> current.copy(unsavedSummaryOpen = false) }
        }

        /** 关闭保存失败详情弹窗。 */
        fun dismissSaveErrorDetail() {
            mutableState.update { current -> current.copy(saveErrorDetail = null) }
        }

        /** 请求离开模型管理模块；有未保存修改时先弹出确认，确认后丢弃草稿并离开。 */
        fun requestExit(action: () -> Unit) {
            if (saving) {
                return
            }
            if (!hasAnyUnsavedWork()) {
                action()
                return
            }
            pendingExitAction = action
            mutableState.update { current -> current.copy(confirmLossAction = ModelLossAction.Exit) }
        }

        /** 应用进入后台时若存在未保存修改则弹出确认。 */
        fun requestBackgroundLossCheck(onExit: () -> Unit) {
            if (saving || mutableState.value.confirmLossAction != null) {
                return
            }
            if (!hasAnyUnsavedWork()) {
                return
            }
            pendingExitAction = onExit
            mutableState.update { current -> current.copy(confirmLossAction = ModelLossAction.Exit) }
        }

        /** 确认放弃未保存修改并继续执行待办动作。 */
        fun confirmLoss() {
            val action: ModelLossAction = mutableState.value.confirmLossAction ?: return
            val exitCallback: (() -> Unit)? = pendingExitAction
            pendingExitAction = null
            mutableState.update { current -> current.copy(confirmLossAction = null) }
            discardDraftChanges()
            when (action) {
                ModelLossAction.Exit -> exitCallback?.invoke()
                ModelLossAction.Refresh -> reloadFromServer(initialLoad = false)
            }
        }

        /** 取消丢弃确认，继续留在本页编辑。 */
        fun cancelLoss() {
            pendingExitAction = null
            mutableState.update { current -> current.copy(confirmLossAction = null) }
        }

        // ------------------------------------------------------------ 两级导航与筛选

        /** 进入二级管理页（按厂商折叠卡片与联网搜索）。 */
        fun openLibrary(
            section: ModelLibrarySection = ModelLibrarySection.All,
            providerFilter: String? = null,
            clearProviderFilter: Boolean = false,
        ) {
            mutableState.update { current ->
                val nextExpanded: Set<String> =
                    if (!providerFilter.isNullOrBlank()) {
                        setOf(providerFilter)
                    } else if (clearProviderFilter) {
                        emptySet()
                    } else {
                        current.expandedProviders
                    }
                current.copy(
                    page = ModelConfigPage.Library,
                    librarySection = section,
                    selectedProvider = if (clearProviderFilter) null else providerFilter ?: current.selectedProvider,
                    expandedProviders = nextExpanded,
                    webSectionExpanded =
                        if (section == ModelLibrarySection.WebServices) true else current.webSectionExpanded,
                )
            }
            rebuild()
        }

        /** 切换二级管理页的区块筛选。 */
        fun selectLibrarySection(section: ModelLibrarySection) {
            mutableState.update { current -> current.copy(librarySection = section) }
        }

        /** 从二级管理页返回模型管理主页；保留页面内存草稿，清空临时测试状态特效。 */
        fun closeLibrary() {
            clearLibraryTests(switchToOverview = true)
        }

        /** 定位并高亮指定功能分配任务卡片；若当前位于二级管理页则先切回主页，不丢弃草稿。 */
        fun focusTask(taskName: String) {
            if (taskName.isBlank()) {
                return
            }
            mutableState.update { current ->
                current.copy(
                    page = ModelConfigPage.Overview,
                    focusTaskName = taskName,
                    focusTaskToken = current.focusTaskToken + 1,
                )
            }
        }

        /** 切换单个厂商折叠卡片的展开状态。 */
        fun toggleProviderExpanded(name: String) {
            mutableState.update { current ->
                val next: Set<String> =
                    if (name in current.expandedProviders) {
                        current.expandedProviders - name
                    } else {
                        current.expandedProviders + name
                    }
                current.copy(expandedProviders = next)
            }
        }

        /** 切换无效厂商归属模型卡片的展开状态。 */
        fun toggleInvalidProviderModelsExpanded() {
            mutableState.update { current ->
                current.copy(invalidProviderModelsExpanded = !current.invalidProviderModelsExpanded)
            }
        }

        /** 切换联网搜索服务卡片的展开状态。 */
        fun toggleWebSectionExpanded() {
            mutableState.update { current -> current.copy(webSectionExpanded = !current.webSectionExpanded) }
        }

        /** 选择提供商筛选；null 表示全部提供商。 */
        fun selectProvider(name: String?) {
            mutableState.update { current ->
                val nextExpanded: Set<String> =
                    if (name != null) current.expandedProviders + name else current.expandedProviders
                current.copy(selectedProvider = name, expandedProviders = nextExpanded)
            }
            rebuild()
        }

        /** 模型库的搜索词。 */
        fun updateModelSearch(text: String) {
            mutableState.update { current -> current.copy(modelSearch = text) }
            rebuild()
        }

        /** 模型类型筛选；null 表示全部。 */
        fun updateModelTypeFilter(type: String?) {
            mutableState.update { current -> current.copy(modelTypeFilter = type) }
            rebuild()
        }

        /** 清空模型搜索与类型筛选条件。 */
        fun clearModelFilters() {
            mutableState.update { current -> current.copy(modelSearch = "", modelTypeFilter = null) }
            rebuild()
        }

        /** 关闭页面级反馈或拉取提示条。 */
        fun dismissFeedback() {
            modelPullFeedbackClearJob?.cancel()
            modelPullFeedbackClearJob = null
            mutableState.update { current ->
                current.copy(
                    feedback = null,
                    submitState = SubmitState.Idle,
                    modelEditor = current.modelEditor?.copy(pullState = SubmitState.Idle),
                )
            }
        }

        // ------------------------------------------------------------ 提供商

        /** 打开提供商编辑页；[name] 为 null 时新建。 */
        fun openProviderEditor(name: String?) {
            val schema: ConfigSchemaDto = modelSchema ?: return
            val nested: ConfigSchemaDto = schema.nested[PROVIDER_SCHEMA] ?: return
            val current: ModelConfigSnapshot = snapshot ?: return
            val existing: ApiProviderEntry? =
                name?.let { providerName ->
                    current.document.apiProviders.firstOrNull { provider -> provider.name == providerName }
                }
            val raw: JsonObject = existing?.toJsonObject() ?: withSchemaDefaults(JsonObject(emptyMap()), nested)
            val sanitizedRaw: JsonObject = JsonObject(raw.withoutPasswordValues(nested) - API_KEY)
            providerForm =
                FormState(
                    baseline = wrapInRoot(PROVIDER_ROOT, sanitizedRaw),
                    fields =
                        formFieldsOf(
                            schema = nested,
                            root = FieldPath(listOf(PROVIDER_ROOT)),
                            language = schemaLanguageKey(),
                            overrides = modelSchemaOverrides(),
                        ),
                )
            providerOriginalName = name
            val currentBaseUrl: String = existing?.baseUrl?.trim().orEmpty()
            val currentClientType: String = existing?.clientType?.trim().orEmpty()
            val matchedTemplateId: String? =
                existing?.let {
                    ProviderTemplates.match(baseUrl = currentBaseUrl, clientType = currentClientType)?.id
                }
            val editor: ProviderEditorUiState =
                ProviderEditorUiState(
                    originalName = name,
                    form = providerForm?.viewState() ?: error("提供商表单没有建立"),
                    hasStoredKey = existing?.apiKey != null,
                    templates = templateList(),
                    selectedTemplateId = matchedTemplateId,
                    clientTypeOptions =
                        resolveClientTypeOptions(
                            templateId = matchedTemplateId,
                            currentClientType = currentClientType,
                        ),
                )
            mutableState.update { state -> state.copy(providerEditor = editor) }
            viewModelScope.launch {
                val refreshed = fetchRegisteredClientTypes() ?: return@launch
                if (refreshed.isEmpty() || providerOriginalName != name) {
                    return@launch
                }
                val liveClientType: String =
                    providerForm
                        ?.currentValue(FieldPath(listOf(PROVIDER_ROOT, "client_type")))
                        ?.let(::textOf)
                        .orEmpty()
                        .trim()
                updateProviderEditor { currentEditor ->
                    currentEditor.copy(
                        clientTypeOptions =
                            resolveClientTypeOptions(
                                templateId = currentEditor.selectedTemplateId,
                                currentClientType = liveClientType,
                            ),
                    )
                }
            }
        }

        /** 提供商的字段变化；受模板锁定的字段忽略直接改写，密码输入留在表单内。 */
        fun updateProviderField(
            path: FieldPath,
            value: JsonElement,
        ) {
            val form: FormState = providerForm ?: return
            val currentEditor: ProviderEditorUiState = mutableState.value.providerEditor ?: return
            val leafKey: String? = path.segments.lastOrNull()
            if (leafKey == "base_url" && currentEditor.isBaseUrlLocked) {
                return
            }
            val activeTemplate: ProviderTemplate? = currentEditor.selectedTemplateId?.let(ProviderTemplates::byId)
            if (leafKey == "client_type") {
                if (currentEditor.isClientTypeLocked) {
                    return
                }
                val candidateType: String = textOf(value).trim()
                val allowedByTemplate: Boolean =
                    activeTemplate == null || activeTemplate.supportsClientType(candidateType)
                if (!allowedByTemplate) {
                    return
                }
            }
            val nextForm: FormState = form.update(path, value)
            providerForm = nextForm
            val nextClientType: String =
                nextForm
                    .currentValue(FieldPath(listOf(PROVIDER_ROOT, "client_type")))
                    ?.let(::textOf)
                    .orEmpty()
                    .trim()
            val nextBaseUrl: String =
                nextForm
                    .currentValue(FieldPath(listOf(PROVIDER_ROOT, "base_url")))
                    ?.let(::textOf)
                    .orEmpty()
                    .trim()
            updateProviderEditor { editor ->
                val keptTemplateId: String? =
                    activeTemplate
                        ?.takeIf { template -> ProviderTemplates.matches(template, nextBaseUrl, nextClientType) }
                        ?.id
                editor.copy(
                    form = nextForm.viewState(),
                    selectedTemplateId = keptTemplateId,
                    clientTypeOptions =
                        resolveClientTypeOptions(
                            templateId = keptTemplateId,
                            currentClientType = nextClientType,
                        ),
                    violation = null,
                )
            }
        }

        /** 套用客户端模板：写入名称、基础地址、客户端类型与模板声明的鉴权参数；空串切回自定义提供商。 */
        fun applyProviderTemplate(templateId: String) {
            val form: FormState = providerForm ?: return
            providerEditorConnectionClearJob?.cancel()
            providerEditorConnectionClearJob = null
            if (templateId.isBlank()) {
                val currentClientType: String =
                    form
                        .currentValue(FieldPath(listOf(PROVIDER_ROOT, "client_type")))
                        ?.let(::textOf)
                        .orEmpty()
                        .trim()
                updateProviderEditor { editor ->
                    editor.copy(
                        selectedTemplateId = null,
                        clientTypeOptions =
                            resolveClientTypeOptions(
                                templateId = null,
                                currentClientType = currentClientType,
                            ),
                        connection = null,
                        violation = null,
                    )
                }
                return
            }
            val template: ProviderTemplate = ProviderTemplates.byId(templateId) ?: return
            var nextForm: FormState =
                form
                    .updateIfPresent(FieldPath(listOf(PROVIDER_ROOT, "name")), JsonPrimitive(template.providerName))
                    .updateIfPresent(FieldPath(listOf(PROVIDER_ROOT, "base_url")), JsonPrimitive(template.baseUrl))
                    .updateIfPresent(FieldPath(listOf(PROVIDER_ROOT, "client_type")), JsonPrimitive(template.clientType))
                    .updateIfPresent(FieldPath(listOf(PROVIDER_ROOT, "auth_type")), JsonPrimitive(template.authType))
            template.authHeaderName?.let { headerName ->
                nextForm =
                    nextForm.updateIfPresent(
                        FieldPath(listOf(PROVIDER_ROOT, "auth_header_name")),
                        JsonPrimitive(headerName),
                    )
            }
            template.authHeaderPrefix?.let { prefix ->
                nextForm =
                    nextForm.updateIfPresent(
                        FieldPath(listOf(PROVIDER_ROOT, "auth_header_prefix")),
                        JsonPrimitive(prefix),
                    )
            }
            template.authQueryName?.let { queryName ->
                nextForm =
                    nextForm.updateIfPresent(
                        FieldPath(listOf(PROVIDER_ROOT, "auth_query_name")),
                        JsonPrimitive(queryName),
                    )
            }
            providerForm = nextForm
            updateProviderEditor { editor ->
                editor.copy(
                    form = nextForm.viewState(),
                    selectedTemplateId = template.id,
                    clientTypeOptions =
                        resolveClientTypeOptions(
                            templateId = template.id,
                            currentClientType = template.clientType,
                        ),
                    connection = null,
                    violation = null,
                )
            }
        }

        /** 将提供商编辑应用到页面内存草稿；空密钥保留原值。 */
        fun saveProvider() {
            val form: FormState = providerForm ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            val rawSubmitted: JsonObject = form.toSubmission()[PROVIDER_ROOT] as? JsonObject ?: JsonObject(emptyMap())
            val submitted: JsonObject =
                form.stripClearedNullableKeys(
                    submitted = rawSubmitted,
                    root = PROVIDER_ROOT,
                    keys = PROVIDER_NULLABLE_KEYS,
                )
            val draft =
                try {
                    providerDraftOf(submitted, apiKey = null)
                } catch (_: kotlinx.serialization.SerializationException) {
                    updateProviderEditor { editor ->
                        editor.copy(submitState = SubmitState.Idle, violation = ConfigViolation.InvalidProviderInput)
                    }
                    return
                }
            when (
                val mutation: ModelMutation =
                    doc.addOrUpdateProvider(originalName = providerOriginalName, draft = draft)
            ) {
                is ModelMutation.Updated -> {
                    val savedName: String = draft.name.trim()
                    val previousName: String? = providerOriginalName
                    listOfNotNull(previousName, savedName).forEach { target ->
                        connectionTestClearJobs.remove(target)?.cancel()
                    }
                    mutableState.update { current ->
                        val updatedExpanded: Set<String> =
                            buildSet {
                                current.expandedProviders.forEach { expandedName ->
                                    if (expandedName == previousName) add(savedName) else add(expandedName)
                                }
                                add(savedName)
                            }
                        val clearedTests: Map<String, ConnectionTestUiState> =
                            current.connectionTests - listOfNotNull(previousName, savedName).toSet()
                        current.copy(expandedProviders = updatedExpanded, connectionTests = clearedTests)
                    }
                    applyDraft(mutation.document)
                    closeProviderEditor()
                }

                is ModelMutation.Rejected -> {
                    updateProviderEditor { editor -> editor.copy(submitState = SubmitState.Idle, violation = mutation.violation) }
                }
            }
        }

        /** 从提供商折叠卡测试一个已保存提供商的连接。 */
        fun testConnectionByName(name: String) {
            connectionTestClearJobs.remove(name)?.cancel()
            if (!isProviderSyncedWithBaseline(name)) {
                mutableState.update { current ->
                    current.copy(
                        connectionTests =
                            current.connectionTests + (
                                name to
                                    ConnectionTestUiState.Result(
                                        networkOk = false,
                                        apiKeyValid = null,
                                        latencyMillis = null,
                                        httpStatus = null,
                                        error = UNSAVED_TEST_BLOCKED_TEXT,
                                    )
                            ),
                    )
                }
                scheduleConnectionTestAutoClear(name)
                return
            }
            mutableState.update { current ->
                current.copy(connectionTests = current.connectionTests + (name to ConnectionTestUiState.Running))
            }
            viewModelScope.launch {
                val nextResult: ConnectionTestUiState =
                    when (val result: ApiResult<ConnectionTestDto> = repository.testConnection(name)) {
                        is ApiResult.Success -> {
                            connectionUi(result.value)
                        }

                        is ApiResult.Failure -> {
                            ConnectionTestUiState.Result(
                                networkOk = false,
                                apiKeyValid = null,
                                latencyMillis = null,
                                httpStatus = null,
                                error = failureText(result.error),
                            )
                        }
                    }
                scheduleConnectionTestAutoClear(name)
                mutableState.update { current ->
                    current.copy(connectionTests = current.connectionTests + (name to nextResult))
                }
            }
        }

        /** 测试当前编辑中的已保存提供商的连接。 */
        fun testProviderConnection() {
            val name: String = providerOriginalName ?: return
            providerEditorConnectionClearJob?.cancel()
            providerEditorConnectionClearJob = null
            val hasFormEdits: Boolean = providerForm?.modifiedPaths()?.isNotEmpty() == true
            if (hasFormEdits || !isProviderSyncedWithBaseline(name)) {
                updateProviderEditor { editor ->
                    editor.copy(
                        connection =
                            ConnectionTestUiState.Result(
                                networkOk = false,
                                apiKeyValid = null,
                                latencyMillis = null,
                                httpStatus = null,
                                error = UNSAVED_TEST_BLOCKED_TEXT,
                            ),
                    )
                }
                scheduleProviderEditorConnectionAutoClear()
                return
            }
            updateProviderEditor { editor -> editor.copy(connection = ConnectionTestUiState.Running) }
            viewModelScope.launch {
                val nextConnection: ConnectionTestUiState =
                    when (val result: ApiResult<ConnectionTestDto> = repository.testConnection(name)) {
                        is ApiResult.Success -> {
                            connectionUi(result.value)
                        }

                        is ApiResult.Failure -> {
                            ConnectionTestUiState.Result(false, null, null, null, failureText(result.error))
                        }
                    }
                scheduleProviderEditorConnectionAutoClear()
                updateProviderEditor { editor -> editor.copy(connection = nextConnection) }
            }
        }

        /** 关闭提供商二级编辑页。 */
        fun closeProviderEditor() {
            providerEditorConnectionClearJob?.cancel()
            providerEditorConnectionClearJob = null
            providerForm = null
            providerOriginalName = null
            mutableState.update { current -> current.copy(providerEditor = null) }
        }

        // ------------------------------------------------------------ 模型

        /** 打开模型二级编辑页；[name] 为 null 时新建并按 [preferredProvider] 预填提供商。 */
        fun openModelEditor(
            name: String?,
            preferredProvider: String? = null,
        ) {
            val schema: ConfigSchemaDto = modelSchema ?: return
            val nested: ConfigSchemaDto = schema.nested[MODEL_SCHEMA] ?: return
            val current: ModelConfigSnapshot = snapshot ?: return
            val raw: JsonObject =
                name?.let { modelName ->
                    current.document
                        .modelEntriesTyped()
                        .firstOrNull { model -> model.name == modelName }
                        ?.let(ModelEntryParser::encode)
                } ?: run {
                    val defaults: JsonObject = withSchemaDefaults(JsonObject(emptyMap()), nested)
                    val initialEntries: MutableMap<String, JsonElement> = defaults.toMutableMap()
                    val currentType: String = (initialEntries["model_type"] as? JsonPrimitive)?.content.orEmpty().trim()
                    if (currentType.isEmpty()) {
                        val allowedTypes: List<String> =
                            nested.fields
                                .firstOrNull { field -> field.name == "model_type" }
                                ?.options
                                .orEmpty()
                        val defaultType: String =
                            if ("llm" in allowedTypes || allowedTypes.isEmpty()) "llm" else allowedTypes.first()
                        initialEntries["model_type"] = JsonPrimitive(defaultType)
                    }
                    val targetProvider: String? =
                        preferredProvider?.takeIf { it.isNotBlank() }
                            ?: mutableState.value.selectedProvider
                            ?: mutableState.value.expandedProviders.firstOrNull()
                            ?: current.providers.firstOrNull()?.name
                    if (!targetProvider.isNullOrBlank()) {
                        initialEntries["api_provider"] = JsonPrimitive(targetProvider)
                    }
                    JsonObject(initialEntries)
                }
            modelForm =
                FormState(
                    baseline = wrapInRoot(MODEL_ROOT, raw.withoutPasswordValues(nested)),
                    fields =
                        formFieldsOf(
                            schema = nested,
                            root = FieldPath(listOf(MODEL_ROOT)),
                            language = schemaLanguageKey(),
                            overrides = modelSchemaOverrides(),
                        ),
                )
            modelOriginalName = name
            val editor: ModelEditorUiState =
                ModelEditorUiState(
                    originalName = name,
                    form = modelForm?.viewState() ?: error("模型表单没有建立"),
                    providers = current.providers.map { provider -> provider.name },
                )
            mutableState.update { state -> state.copy(modelEditor = editor) }
        }

        /** 模型的字段变化；切换所属提供商时清空之前拉取的远端列表。 */
        fun updateModelField(
            path: FieldPath,
            value: JsonElement,
        ) {
            val form: FormState = modelForm ?: return
            val providerChanged: Boolean =
                path == FieldPath(listOf(MODEL_ROOT, "api_provider")) &&
                    form.currentValue(path) != value
            if (providerChanged) {
                modelPullFeedbackClearJob?.cancel()
                modelPullFeedbackClearJob = null
            }
            modelForm = form.update(path, value)
            updateModelEditor { editor ->
                editor.copy(
                    form = modelForm?.viewState() ?: editor.form,
                    pulledModels = if (providerChanged) emptyList() else editor.pulledModels,
                    pullState = if (providerChanged) SubmitState.Idle else editor.pullState,
                    violation = null,
                )
            }
        }

        /** 按已保存的提供商拉取模型标识。 */
        fun pullModels() {
            val form: FormState = modelForm ?: return
            modelPullFeedbackClearJob?.cancel()
            modelPullFeedbackClearJob = null
            val providerName: String =
                form.currentValue(FieldPath(listOf(MODEL_ROOT, "api_provider")))?.let(::textOf).orEmpty()
            if (providerName.isEmpty()) {
                updateModelEditor { editor -> editor.copy(pullState = SubmitState.Failed(contractFailure("请先填写提供商"))) }
                scheduleModelPullFeedbackAutoClear()
                return
            }
            if (!isProviderSyncedWithBaseline(providerName)) {
                updateModelEditor { editor ->
                    editor.copy(pullState = SubmitState.Failed(contractFailure(UNSAVED_TEST_BLOCKED_TEXT)))
                }
                scheduleModelPullFeedbackAutoClear()
                return
            }
            updateModelEditor { editor -> editor.copy(pullState = SubmitState.Submitting) }
            viewModelScope.launch {
                val result: ApiResult<List<String>> = repository.listModels(providerName)
                scheduleModelPullFeedbackAutoClear()
                when (result) {
                    is ApiResult.Success -> {
                        updateModelEditor { editor -> editor.copy(pullState = SubmitState.Succeeded, pulledModels = result.value) }
                    }

                    is ApiResult.Failure -> {
                        updateModelEditor { editor -> editor.copy(pullState = SubmitState.Failed(result.error)) }
                    }
                }
            }
        }

        /** 选中一个拉取到的模型标识；显示名称为空时同步预填同一名称。 */
        fun selectPulledModel(identifier: String) {
            val form: FormState = modelForm ?: return
            val namePath = FieldPath(listOf(MODEL_ROOT, "name"))
            val currentName: String =
                form
                    .currentValue(namePath)
                    ?.let(::textOf)
                    .orEmpty()
                    .trim()
            var nextForm: FormState =
                form.updateIfPresent(FieldPath(listOf(MODEL_ROOT, "model_identifier")), JsonPrimitive(identifier))
            if (currentName.isEmpty()) {
                nextForm = nextForm.updateIfPresent(namePath, JsonPrimitive(identifier))
            }
            modelForm = nextForm
            updateModelEditor { editor -> editor.copy(form = nextForm.viewState(), violation = null) }
        }

        /** 将模型编辑应用到页面内存草稿；改名时任务引用一并更新。 */
        fun saveModel() {
            val form: FormState = modelForm ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            val rawSubmitted: JsonObject = form.toSubmission()[MODEL_ROOT] as? JsonObject ?: JsonObject(emptyMap())
            val submitted: JsonObject =
                form.stripClearedNullableKeys(
                    submitted = rawSubmitted,
                    root = MODEL_ROOT,
                    keys = MODEL_NULLABLE_KEYS,
                )
            val entry = modelEntryOf(submitted)
            when (
                val mutation: ModelMutation =
                    doc.addOrUpdateModel(originalName = modelOriginalName, model = entry)
            ) {
                is ModelMutation.Updated -> {
                    val savedName: String = entry.name.trim()
                    val previousName: String? = modelOriginalName
                    listOfNotNull(previousName, savedName).forEach { target ->
                        modelTestClearJobs.remove(target)?.cancel()
                        deferredClearModelTests.remove(target)
                    }
                    mutableState.update { current ->
                        val clearedTests: Map<String, ModelTestUiState> =
                            current.modelTests - listOfNotNull(previousName, savedName).toSet()
                        val expandedNext: Set<String> =
                            if (entry.apiProvider.isNotBlank()) {
                                current.expandedProviders + entry.apiProvider
                            } else {
                                current.expandedProviders
                            }
                        current.copy(
                            expandedProviders = expandedNext,
                            modelTests = clearedTests,
                        )
                    }
                    applyDraft(mutation.document)
                    closeModelEditor()
                }

                is ModelMutation.Rejected -> {
                    updateModelEditor { editor -> editor.copy(submitState = SubmitState.Idle, violation = mutation.violation) }
                }
            }
        }

        /** 关闭模型二级编辑页。 */
        fun closeModelEditor() {
            modelPullFeedbackClearJob?.cancel()
            modelPullFeedbackClearJob = null
            modelForm = null
            modelOriginalName = null
            mutableState.update { current -> current.copy(modelEditor = null) }
        }

        /** 测试单个已保存模型的能力。 */
        fun testModel(name: String) {
            modelTestClearJobs.remove(name)?.cancel()
            deferredClearModelTests.remove(name)
            if (!isModelSyncedWithBaseline(name)) {
                setModelTest(name, ModelTestUiState.Failed(UNSAVED_TEST_BLOCKED_TEXT))
                scheduleModelTestAutoClear(name)
                return
            }
            setModelTest(name, ModelTestUiState.Running)
            viewModelScope.launch {
                val nextState: ModelTestUiState =
                    when (val result: ApiResult<ModelTestDto> = repository.testModel(name)) {
                        is ApiResult.Success -> {
                            val dto: ModelTestDto = result.value
                            if (dto.success) {
                                ModelTestUiState.Success(
                                    latencyMillis = dto.latencyMillis,
                                    promptTokens = dto.promptTokens,
                                    completionTokens = dto.completionTokens,
                                    response = dto.response,
                                    reasoning = dto.reasoning,
                                    toolCalls = dto.toolCalls.map { call -> call.name },
                                    visualTested = dto.visualTested,
                                    toolCallOk = dto.toolCallOk,
                                    testKind = dto.testKind,
                                    embeddingDimension = dto.embeddingDimension,
                                    embeddingPairs =
                                        dto.embeddingPairs.map { pair ->
                                            EmbeddingPairUi(
                                                label = pair.label,
                                                similarity = pair.similarity,
                                            )
                                        },
                                )
                            } else {
                                ModelTestUiState.Failed(dto.error.orEmpty())
                            }
                        }

                        is ApiResult.Failure -> {
                            ModelTestUiState.Failed(failureText(result.error))
                        }
                    }
                scheduleModelTestAutoClear(name)
                setModelTest(name, nextState)
            }
        }

        /** 打开指定模型的测试结果详情弹窗。 */
        fun openModelTestDetail(modelName: String) {
            mutableState.update { current -> current.copy(selectedModelTestName = modelName) }
        }

        /** 关闭模型测试结果详情弹窗；若测试结果已到达消失时机则在弹窗关闭后清除。 */
        fun closeModelTestDetail() {
            var consumedDeferredName: String? = null
            rebuild { current ->
                consumedDeferredName = null
                val closedName: String? = current.selectedModelTestName
                if (closedName != null && closedName in deferredClearModelTests) {
                    consumedDeferredName = closedName
                    val activeState: ModelTestUiState? = current.modelTests[closedName]
                    if (activeState != null && activeState !is ModelTestUiState.Running) {
                        current.copy(
                            selectedModelTestName = null,
                            modelTests = current.modelTests - closedName,
                        )
                    } else {
                        current.copy(selectedModelTestName = null)
                    }
                } else {
                    current.copy(selectedModelTestName = null)
                }
            }
            consumedDeferredName?.let(deferredClearModelTests::remove)
        }

        // ------------------------------------------------------------ 任务分工

        /** 打开任务只读状态与用量信息弹窗。 */
        fun openTaskInfo(name: String) {
            val current: ModelConfigSnapshot = snapshot ?: return
            val task = current.tasks.firstOrNull { candidate -> candidate.name == name } ?: return
            val runtime: List<TaskRuntimeModelSummary> =
                if (name == TASK_PLANNER || name == TASK_REPLYER) {
                    current.document
                        .modelEntriesTyped()
                        .filter { model -> model.name in task.modelNames }
                        .map { model ->
                            TaskRuntimeModelSummary(
                                modelName = model.name,
                                modelIdentifier = model.modelIdentifier,
                                providerName = model.apiProvider,
                                modelType = model.modelType,
                            )
                        }
                } else {
                    emptyList()
                }
            val shouldLoadStatus: Boolean = name == TASK_EMBEDDING || task.modelNames.isNotEmpty()
            val info: TaskInfoUiState =
                TaskInfoUiState(
                    taskName = name,
                    modelNames = task.modelNames,
                    usageLoading = shouldLoadStatus && name != TASK_EMBEDDING,
                    runtime = runtime,
                )
            mutableState.update { state -> state.copy(taskInfo = info) }
            if (!shouldLoadStatus) {
                return
            }
            viewModelScope.launch {
                val status: ModelStatusUiState =
                    statusViewModel.load(
                        taskNames = if (name == TASK_EMBEDDING) emptyList() else listOf(name),
                        includeEmbedding = name == TASK_EMBEDDING,
                    )
                updateTaskInfo { currentInfo ->
                    if (currentInfo.taskName != name) {
                        currentInfo
                    } else {
                        currentInfo.copy(
                            usageLoading = false,
                            usage = status.usages[name],
                            expressionProgress = status.expression,
                            expressionFailed = status.expressionFailed,
                            memoryProgress = status.memory,
                            memoryFailed = status.memoryFailed,
                        )
                    }
                }
            }
        }

        /** 关闭任务只读信息弹窗。 */
        fun closeTaskInfo() {
            mutableState.update { current -> current.copy(taskInfo = null) }
        }

        /** 打开任务运行参数编辑浮层；web_search 无运行参数时忽略打开。 */
        fun openTaskParamEditor(name: String) {
            if (name == WEB_SEARCH_TASK) {
                return
            }
            val current: ModelConfigSnapshot = snapshot ?: return
            val task = current.tasks.firstOrNull { candidate -> candidate.name == name } ?: return
            val editor =
                TaskParamEditorUiState(
                    taskName = name,
                    selectionStrategy = resolveTaskSelectionStrategy(task.selectionStrategy),
                    temperature = snapTemperature((task.temperature ?: DEFAULT_TASK_TEMPERATURE.toDouble()).toFloat()),
                    maxTokensInput = (task.maxTokens ?: DEFAULT_TASK_MAX_TOKENS).toString(),
                    hardTimeoutInput = formatCompactNumber(task.hardTimeout ?: DEFAULT_TASK_HARD_TIMEOUT),
                )
            mutableState.update { state -> state.copy(taskParamEditor = editor) }
        }

        /** 修改任务参数：模型选择策略。 */
        fun updateTaskParamStrategy(strategy: String) {
            updateTaskParamEditor { editor ->
                editor.copy(
                    selectionStrategy = resolveTaskSelectionStrategy(strategy),
                    dirty = true,
                    paramError = null,
                    submitState = SubmitState.Idle,
                )
            }
        }

        /** 修改任务参数：温度滑块（按 0.1 步进取整）。 */
        fun updateTaskParamTemperature(value: Float) {
            val snapped: Float = if (value.isFinite()) snapTemperature(value) else value
            updateTaskParamEditor { editor ->
                editor.copy(
                    temperature = snapped,
                    dirty = true,
                    paramError = null,
                    submitState = SubmitState.Idle,
                )
            }
        }

        /** 修改任务参数：最大 Token 输入。 */
        fun updateTaskParamMaxTokens(value: String) {
            updateTaskParamEditor { editor ->
                editor.copy(
                    maxTokensInput = value,
                    dirty = true,
                    paramError = null,
                    submitState = SubmitState.Idle,
                )
            }
        }

        /** 修改任务参数：超时上限输入。 */
        fun updateTaskParamHardTimeout(value: String) {
            updateTaskParamEditor { editor ->
                editor.copy(
                    hardTimeoutInput = value,
                    dirty = true,
                    paramError = null,
                    submitState = SubmitState.Idle,
                )
            }
        }

        /** 校验并将任务运行参数写入页面内存草稿；保留任务已有模型列表。 */
        fun saveTaskParams() {
            val editor: TaskParamEditorUiState = mutableState.value.taskParamEditor ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            val existingTask = snapshot?.tasks?.firstOrNull { candidate -> candidate.name == editor.taskName }
            val parsedTemp: Double? =
                if (!editor.showTemperature) {
                    existingTask?.temperature
                } else {
                    if (!editor.temperature.isFinite() || editor.temperature < 0f || editor.temperature > 2f) {
                        updateTaskParamEditor { currentEditor ->
                            currentEditor.copy(paramError = TaskParamError.TemperatureRange, submitState = SubmitState.Idle)
                        }
                        return
                    }
                    (editor.temperature * TEMP_STEP_DIVISOR).roundToInt() / TEMP_STEP_DIVISOR.toDouble()
                }
            val parsedMaxTokens: Int? =
                if (!editor.showMaxTokens) {
                    existingTask?.maxTokens
                } else {
                    val tokens: Int? = editor.maxTokensInput.trim().toIntOrNull()
                    if (tokens == null || tokens <= 0) {
                        updateTaskParamEditor { currentEditor ->
                            currentEditor.copy(paramError = TaskParamError.MaxTokensRequired, submitState = SubmitState.Idle)
                        }
                        return
                    }
                    tokens
                }
            val parsedHardTimeout: Double? =
                if (!editor.showHardTimeout) {
                    existingTask?.hardTimeout
                } else {
                    val timeout: Double? = editor.hardTimeoutInput.trim().toDoubleOrNull()
                    if (timeout == null || !timeout.isFinite() || timeout < 1.0) {
                        updateTaskParamEditor { currentEditor ->
                            currentEditor.copy(paramError = TaskParamError.HardTimeoutRequired, submitState = SubmitState.Idle)
                        }
                        return
                    }
                    timeout
                }
            val resolvedStrategy: String? =
                if (editor.showSelectionStrategy) {
                    resolveTaskSelectionStrategy(editor.selectionStrategy)
                } else {
                    existingTask?.selectionStrategy
                }
            val currentModels: List<String> =
                doc
                    .taskAssignmentsTyped()
                    .firstOrNull { task -> task.taskName == editor.taskName }
                    ?.modelNames
                    .orEmpty()
            val updatedDocument: ModelConfigDocument =
                doc.withTaskAssignment(
                    taskName = editor.taskName,
                    modelNames = currentModels,
                    selectionStrategy = resolvedStrategy,
                    temperature = parsedTemp,
                    maxTokens = parsedMaxTokens,
                    hardTimeout = parsedHardTimeout,
                    updateTaskParams = true,
                )
            applyDraft(updatedDocument)
            closeTaskParamEditor()
        }

        /** 关闭任务运行参数编辑浮层。 */
        fun closeTaskParamEditor() {
            mutableState.update { current -> current.copy(taskParamEditor = null) }
        }

        /** 打开任务配置模型 / 联网服务弹窗。 */
        fun openTaskModelPicker(name: String) {
            val current: ModelConfigSnapshot = snapshot ?: return
            if (current.tasks.none { candidate -> candidate.name == name }) {
                return
            }
            mutableState.update { state -> state.copy(taskModelPicker = TaskModelPickerUiState(taskName = name)) }
        }

        /** 关闭任务配置模型弹窗。 */
        fun closeTaskModelPicker() {
            mutableState.update { current -> current.copy(taskModelPicker = null) }
        }

        /** 在配置模型弹窗中勾选或单选目标模型/联网服务，直接写入页面内存草稿。 */
        fun toggleTaskModelSelection(
            taskName: String,
            targetName: String,
        ) {
            val doc: ModelConfigDocument = draftDocument ?: return
            val existingModels: List<String> =
                doc
                    .taskAssignmentsTyped()
                    .firstOrNull { task -> task.taskName == taskName }
                    ?.modelNames
                    .orEmpty()
            if (taskName == WEB_SEARCH_TASK) {
                val nextNames: List<String> =
                    if (existingModels.singleOrNull() == targetName) emptyList() else listOf(targetName)
                when (val mutation: ModelMutation = doc.assignTask(taskName = taskName, modelNames = nextNames, updateTaskParams = false)) {
                    is ModelMutation.Updated -> applyDraft(mutation.document)
                    is ModelMutation.Rejected -> mutableState.update { state -> state.copy(violation = mutation.violation) }
                }
                return
            }
            val candidate: ModelEntry =
                doc.modelEntriesTyped().firstOrNull { entry -> entry.name == targetName } ?: return
            if (!isModelCompatibleWithTask(taskName = taskName, modelType = candidate.modelType)) {
                return
            }
            val nextNames: List<String> =
                if (taskSupportsSingleTarget(taskName)) {
                    if (existingModels.singleOrNull() == targetName) emptyList() else listOf(targetName)
                } else {
                    if (targetName in existingModels) {
                        existingModels.filterNot { name -> name == targetName }
                    } else {
                        existingModels + targetName
                    }
                }
            when (val mutation: ModelMutation = doc.assignTask(taskName = taskName, modelNames = nextNames, updateTaskParams = false)) {
                is ModelMutation.Updated -> applyDraft(mutation.document)
                is ModelMutation.Rejected -> mutableState.update { state -> state.copy(violation = mutation.violation) }
            }
        }

        /** 从指定任务列表中移除一条已选模型或联网服务（包括失效引用），直接更新草稿。 */
        fun removeTaskModel(
            taskName: String,
            targetName: String,
        ) {
            val doc: ModelConfigDocument = draftDocument ?: return
            val existingModels: List<String> =
                doc
                    .taskAssignmentsTyped()
                    .firstOrNull { task -> task.taskName == taskName }
                    ?.modelNames
                    .orEmpty()
            if (targetName !in existingModels) {
                return
            }
            val updatedNames: List<String> = existingModels.filterNot { name -> name == targetName }
            applyDraft(doc.withTaskAssignment(taskName = taskName, modelNames = updatedNames, updateTaskParams = false))
        }

        /** 跨任务批量移除已勾选的模型引用，直接更新页面内存草稿。 */
        fun removeTaskModels(selections: Set<TaskModelSelectionKey>) {
            if (selections.isEmpty()) {
                return
            }
            val doc: ModelConfigDocument = draftDocument ?: return
            val removedByTask: Map<String, Set<String>> =
                selections
                    .groupBy(
                        keySelector = { key -> key.taskName },
                        valueTransform = { key -> key.modelName },
                    ).mapValues { (_, names) -> names.toSet() }
            var changed = false
            val updatedTasks =
                doc.taskAssignmentsTyped().map { task ->
                    val targets: Set<String> = removedByTask[task.taskName].orEmpty()
                    if (targets.isEmpty()) {
                        task
                    } else {
                        val nextModels: List<String> = task.modelNames.filterNot { model -> model in targets }
                        if (nextModels != task.modelNames) {
                            changed = true
                            task.copy(modelNames = nextModels)
                        } else {
                            task
                        }
                    }
                }
            if (changed) {
                applyDraft(doc.withTaskAssignments(updatedTasks))
            }
        }

        /** 重排指定任务下的模型列表顺序，直接更新页面内存草稿。 */
        fun reorderTaskModels(
            taskName: String,
            orderedModelNames: List<String>,
        ) {
            val doc: ModelConfigDocument = draftDocument ?: return
            val existingModels: List<String> =
                doc
                    .taskAssignmentsTyped()
                    .firstOrNull { task -> task.taskName == taskName }
                    ?.modelNames
                    .orEmpty()
            if (orderedModelNames == existingModels || orderedModelNames.sorted() != existingModels.sorted()) {
                return
            }
            applyDraft(doc.withTaskAssignment(taskName = taskName, modelNames = orderedModelNames, updateTaskParams = false))
        }

        /** 一键清理无效的模型与联网服务引用，写入当前页面内存草稿。 */
        fun cleanInvalidReferences() {
            val doc: ModelConfigDocument = draftDocument ?: return
            val currentSnapshot: ModelConfigSnapshot = snapshot ?: return
            applyDraft(doc.withoutInvalidReferences(currentSnapshot))
        }

        // ------------------------------------------------------------ 联网服务

        /** 打开联网服务编辑浮层；[name] 为 null 时新建，正在使用的服务不允许打开编辑。 */
        fun openWebEditor(name: String?) {
            val current: ModelConfigSnapshot = snapshot ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            if (name != null && doc.webServiceReferenced(name)) {
                mutableState.update { state -> state.copy(violation = ConfigViolation.WebServiceInUse(name)) }
                return
            }
            val service: WebServiceConfig? = name?.let { serviceName -> current.web.services[serviceName] }
            val models: List<ModelEntry> = doc.modelEntriesTyped()
            val deepSeekProviders: List<DeepSeekWebProviderOptionUi> =
                doc.apiProviders
                    .filter { provider -> isDeepSeekWebProvider(provider, models) }
                    .map { provider ->
                        DeepSeekWebProviderOptionUi(
                            name = provider.name,
                            baseUrl = provider.baseUrl,
                            hasApiKey = provider.apiKey != null,
                        )
                    }
            val matchedProvider: ApiProviderEntry? =
                if (service != null) {
                    if (service.adapter == WEB_ADAPTER_DEEPSEEK) {
                        doc.apiProviders.firstOrNull { provider ->
                            deepSeekProviders.any { option -> option.name == provider.name } &&
                                provider.apiKey == service.apiKey &&
                                normalizeDeepSeekWebUrl(provider.baseUrl) == normalizeDeepSeekWebUrl(service.baseUrl)
                        }
                    } else {
                        null
                    }
                } else {
                    deepSeekProviders.firstOrNull()?.let { first ->
                        doc.apiProviders.firstOrNull { provider -> provider.name == first.name }
                    }
                }
            val adapter: String = service?.adapter ?: DEFAULT_ADAPTER
            val connectionSource: String =
                matchedProvider?.let { provider -> "$WEB_CONNECTION_PROVIDER_PREFIX${provider.name}" }
                    ?: WEB_CONNECTION_CUSTOM
            val hasStoredCustomKey: Boolean =
                service != null &&
                    service.adapter != WEB_ADAPTER_STEPSEARCH_MCP &&
                    matchedProvider == null &&
                    service.apiKey != null
            val initialBaseUrl: String = if (matchedProvider == null) service?.baseUrl.orEmpty() else ""

            webOriginalName = name
            webApiKeyInput = null
            webInitialCustomKeyEligible = hasStoredCustomKey
            webInitialCustomBaseUrl = initialBaseUrl
            webMcpLoadGeneration++

            val editor =
                WebEditorUiState(
                    originalName = name,
                    name = name.orEmpty(),
                    isAssigned = name != null && doc.webServiceReferenced(name),
                    adapter = adapter,
                    deepSeekProviders = deepSeekProviders,
                    connectionSource = connectionSource,
                    baseUrl = initialBaseUrl,
                    serverRef = service?.serverRef.orEmpty(),
                    timeout = formatWebTimeout(service?.timeoutSeconds ?: DEFAULT_TIMEOUT),
                    searchDepth = service?.searchDepth ?: DEFAULT_SEARCH_DEPTH,
                    extractDepth = service?.extractDepth ?: DEFAULT_EXTRACT_DEPTH,
                    category = service?.category.orEmpty(),
                    hasStoredKey = hasStoredCustomKey,
                    mcpServersLoading = adapter == WEB_ADAPTER_STEPSEARCH_MCP,
                )
            mutableState.update { state -> state.copy(webEditor = editor) }
            if (adapter == WEB_ADAPTER_STEPSEARCH_MCP) {
                loadWebMcpServers()
            }
        }

        /** 联网服务编辑浮层的字段变化。 */
        fun updateWebEditor(
            field: WebEditorField,
            value: String,
        ) {
            var shouldLoadMcp = false
            mutableState.update { state ->
                val editor: WebEditorUiState = state.webEditor ?: return@update state
                val updated: WebEditorUiState =
                    when (field) {
                        WebEditorField.OriginalName -> {
                            if (editor.isAssigned) {
                                return@update state
                            }
                            editor.copy(name = value)
                        }

                        WebEditorField.Adapter -> {
                            if (value == editor.adapter) {
                                editor
                            } else {
                                webApiKeyInput = null
                                webInitialCustomKeyEligible = false
                                webInitialCustomBaseUrl = ""
                                webMcpLoadGeneration++
                                val nextConnectionSource: String =
                                    if (value == WEB_ADAPTER_DEEPSEEK) {
                                        editor.deepSeekProviders.firstOrNull()?.let { provider ->
                                            "$WEB_CONNECTION_PROVIDER_PREFIX${provider.name}"
                                        } ?: WEB_CONNECTION_CUSTOM
                                    } else {
                                        WEB_CONNECTION_CUSTOM
                                    }
                                shouldLoadMcp = value == WEB_ADAPTER_STEPSEARCH_MCP
                                editor.copy(
                                    adapter = value,
                                    connectionSource = nextConnectionSource,
                                    baseUrl = "",
                                    serverRef = "",
                                    searchDepth = DEFAULT_SEARCH_DEPTH,
                                    extractDepth = DEFAULT_EXTRACT_DEPTH,
                                    category = "",
                                    hasStoredKey = false,
                                    mcpServerOptions = emptyList(),
                                    mcpServersLoading = shouldLoadMcp,
                                    mcpNoticeKind = null,
                                    mcpNoticeDetail = null,
                                    keyInputGeneration = editor.keyInputGeneration + 1,
                                )
                            }
                        }

                        WebEditorField.ConnectionSource -> {
                            if (value == editor.connectionSource) {
                                editor
                            } else {
                                webApiKeyInput = null
                                val restoreCustom: Boolean = value == WEB_CONNECTION_CUSTOM && webInitialCustomKeyEligible
                                editor.copy(
                                    connectionSource = value,
                                    baseUrl = if (restoreCustom) webInitialCustomBaseUrl else "",
                                    hasStoredKey = restoreCustom,
                                    keyInputGeneration = editor.keyInputGeneration + 1,
                                )
                            }
                        }

                        WebEditorField.BaseUrl -> {
                            editor.copy(baseUrl = value)
                        }

                        WebEditorField.ServerRef -> {
                            editor.copy(serverRef = value)
                        }

                        WebEditorField.Timeout -> {
                            editor.copy(timeout = value)
                        }

                        WebEditorField.SearchDepth -> {
                            editor.copy(searchDepth = value)
                        }

                        WebEditorField.ExtractDepth -> {
                            editor.copy(extractDepth = value)
                        }

                        WebEditorField.Category -> {
                            editor.copy(category = value)
                        }
                    }
                state.copy(webEditor = updated.copy(violation = null, dirty = true))
            }
            if (shouldLoadMcp) {
                loadWebMcpServers()
            }
        }

        /** 新输入的联网服务密钥；空输入表示保留原值。 */
        fun updateWebApiKey(value: String) {
            val existingInput: String? = webApiKeyInput?.let { "set" }
            val nextSecret: Secret? = value.takeIf { text -> text.isNotEmpty() }?.let(Secret::of)
            webApiKeyInput = nextSecret
            if (existingInput == null && nextSecret == null) {
                return
            }
            mutableState.update { state ->
                state.copy(webEditor = state.webEditor?.copy(violation = null, dirty = true))
            }
        }

        /** 将联网服务修改应用到页面内存草稿；按服务商校必填项并清理不相关字段。 */
        fun saveWebService() {
            val editor: WebEditorUiState = mutableState.value.webEditor ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            val web: io.github.chinokou.maipanel.core.contract.config.WebConfigDto = doc.webConfigOrDefault()
            val serviceName: String = editor.name.trim()
            if (serviceName.isEmpty() || (web.services.containsKey(serviceName) && serviceName != webOriginalName)) {
                rejectWebEditor(ConfigViolation.InvalidWebServiceName(serviceName))
                return
            }
            val originalName: String? = webOriginalName
            if (originalName != null && originalName != serviceName && doc.webServiceReferenced(originalName)) {
                rejectWebEditor(ConfigViolation.WebServiceInUse(originalName))
                return
            }

            val parsedTimeout: Double? = editor.timeout.trim().toDoubleOrNull()
            if (parsedTimeout == null ||
                !parsedTimeout.isFinite() ||
                parsedTimeout <= MIN_WEB_TIMEOUT_SECONDS ||
                parsedTimeout > MAX_WEB_TIMEOUT_SECONDS
            ) {
                rejectWebEditor(ConfigViolation.InvalidWebTimeout)
                return
            }

            val resolvedBaseUrl: String
            val resolvedServerRef: String
            val resolvedApiKey: Secret?
            if (editor.adapter == WEB_ADAPTER_STEPSEARCH_MCP) {
                resolvedServerRef = editor.serverRef.trim()
                if (resolvedServerRef.isEmpty()) {
                    rejectWebEditor(ConfigViolation.InvalidWebServerRef)
                    return
                }
                resolvedBaseUrl = ""
                resolvedApiKey = null
            } else {
                resolvedServerRef = ""
                val selectedProviderName: String? =
                    if (editor.adapter == WEB_ADAPTER_DEEPSEEK &&
                        editor.connectionSource.startsWith(WEB_CONNECTION_PROVIDER_PREFIX)
                    ) {
                        editor.connectionSource.removePrefix(WEB_CONNECTION_PROVIDER_PREFIX)
                    } else {
                        null
                    }
                if (selectedProviderName != null) {
                    val provider: ApiProviderEntry? =
                        doc.apiProviders.firstOrNull { item -> item.name == selectedProviderName }
                    val providerKey: Secret? = provider?.apiKey
                    if (provider == null || providerKey == null) {
                        rejectWebEditor(ConfigViolation.InvalidWebApiKey(fromProvider = true))
                        return
                    }
                    resolvedApiKey = providerKey
                    resolvedBaseUrl = provider.baseUrl.trim()
                } else {
                    val trimmedUrl: String = editor.baseUrl.trim()
                    if (!isValidWebBaseUrl(trimmedUrl)) {
                        rejectWebEditor(ConfigViolation.InvalidWebBaseUrl)
                        return
                    }
                    val storedHttpKey: Secret? =
                        if (editor.hasStoredKey) {
                            originalName
                                ?.let { previous -> web.services[previous] }
                                ?.takeIf { previous -> previous.adapter != WEB_ADAPTER_STEPSEARCH_MCP }
                                ?.apiKey
                        } else {
                            null
                        }
                    resolvedApiKey = webApiKeyInput ?: storedHttpKey
                    if (resolvedApiKey == null) {
                        rejectWebEditor(ConfigViolation.InvalidWebApiKey(fromProvider = false))
                        return
                    }
                    resolvedBaseUrl = trimmedUrl
                }
            }

            val draft: WebServiceDraft =
                webServiceDraftOf(
                    name = serviceName,
                    submitted = JsonObject(emptyMap()),
                    apiKey = resolvedApiKey,
                ).copy(
                    adapter = editor.adapter,
                    baseUrl = resolvedBaseUrl,
                    serverRef = resolvedServerRef,
                    timeoutSeconds = parsedTimeout,
                    searchDepth = editor.searchDepth,
                    extractDepth = editor.extractDepth,
                    category = editor.category,
                )
            when (val mutation: ModelMutation = doc.addOrUpdateWebService(originalName = originalName, draft = draft)) {
                is ModelMutation.Updated -> {
                    mutableState.update { current -> current.copy(webSectionExpanded = true) }
                    applyDraft(mutation.document)
                    closeWebEditor()
                }

                is ModelMutation.Rejected -> {
                    rejectWebEditor(mutation.violation)
                }
            }
        }

        /** 关闭联网服务编辑浮层。 */
        fun closeWebEditor() {
            webOriginalName = null
            webApiKeyInput = null
            webInitialCustomKeyEligible = false
            webInitialCustomBaseUrl = ""
            webMcpLoadGeneration++
            mutableState.update { current -> current.copy(webEditor = null) }
        }

        /** 打开全局网页预览上限弹窗。 */
        fun openWebPreviewEditor() {
            val current: ModelConfigSnapshot = snapshot ?: return
            mutableState.update { state ->
                state.copy(webPreviewEditor = WebPreviewEditorUiState(valueInput = current.web.previewChars.toString()))
            }
        }

        /** 更新全局网页预览上限输入。 */
        fun updateWebPreviewCharsInput(value: String) {
            val filtered: String = value.filter { ch -> ch.isDigit() }
            mutableState.update { state ->
                val editor: WebPreviewEditorUiState = state.webPreviewEditor ?: return@update state
                state.copy(webPreviewEditor = editor.copy(valueInput = filtered, violation = null))
            }
        }

        /** 校验并保存全局网页预览上限（500–12000 字）到页面内存草稿。 */
        fun saveWebPreviewChars() {
            val editor: WebPreviewEditorUiState = mutableState.value.webPreviewEditor ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            val parsed: Int? = editor.valueInput.trim().toIntOrNull()
            if (parsed == null || parsed !in MIN_WEB_PREVIEW_CHARS..MAX_WEB_PREVIEW_CHARS) {
                mutableState.update { state ->
                    state.copy(webPreviewEditor = editor.copy(violation = ConfigViolation.InvalidWebPreviewChars))
                }
                return
            }
            val updated: ModelConfigDocument = doc.withWeb(doc.webConfigOrDefault().copy(previewChars = parsed))
            mutableState.update { current -> current.copy(webSectionExpanded = true, webPreviewEditor = null) }
            applyDraft(updated)
        }

        /** 关闭全局网页预览上限弹窗。 */
        fun closeWebPreviewEditor() {
            mutableState.update { state -> state.copy(webPreviewEditor = null) }
        }

        private fun rejectWebEditor(violation: ConfigViolation) {
            mutableState.update { state ->
                state.copy(webEditor = state.webEditor?.copy(submitState = SubmitState.Idle, violation = violation))
            }
        }

        private fun loadWebMcpServers() {
            val expectedGeneration: Int = webMcpLoadGeneration
            viewModelScope.launch {
                val result: ApiResult<McpBotSummary> = repository.mcpSummary()
                if (expectedGeneration != webMcpLoadGeneration) {
                    return@launch
                }
                mutableState.update { state ->
                    val editor: WebEditorUiState = state.webEditor ?: return@update state
                    if (editor.adapter != WEB_ADAPTER_STEPSEARCH_MCP) {
                        return@update state
                    }
                    when (result) {
                        is ApiResult.Success -> {
                            val summary: McpBotSummary = result.value
                            val noticeKind: WebMcpNoticeKind? =
                                when {
                                    !summary.enabled -> WebMcpNoticeKind.Disabled
                                    summary.serverNames.isEmpty() -> WebMcpNoticeKind.NoServers
                                    else -> null
                                }
                            state.copy(
                                webEditor =
                                    editor.copy(
                                        mcpServerOptions = summary.serverNames,
                                        mcpServersLoading = false,
                                        mcpNoticeKind = noticeKind,
                                        mcpNoticeDetail = null,
                                    ),
                            )
                        }

                        is ApiResult.Failure -> {
                            state.copy(
                                webEditor =
                                    editor.copy(
                                        mcpServersLoading = false,
                                        mcpNoticeKind = WebMcpNoticeKind.LoadFailed,
                                        mcpNoticeDetail = failureText(result.error).takeIf { text -> text.isNotBlank() },
                                    ),
                            )
                        }
                    }
                }
            }
        }

        private fun formatWebTimeout(seconds: Double): String =
            if (seconds % 1.0 == 0.0) {
                seconds.toInt().toString()
            } else {
                seconds.toString()
            }

        // ------------------------------------------------------------ 删除

        /** 请求删除提供商、模型或联网服务；删除先弹窗确认，再应用到内存草稿。 */
        fun requestDelete(target: PendingDeleteUi) {
            val enriched: PendingDeleteUi = enrichPendingDelete(target)
            mutableState.update { current -> current.copy(pendingDelete = enriched) }
        }

        private fun enrichPendingDelete(target: PendingDeleteUi): PendingDeleteUi {
            if (target !is PendingDeleteUi.Provider) {
                return target
            }
            val doc: ModelConfigDocument = draftDocument ?: return target
            val affectedModels: List<String> =
                doc
                    .modelEntriesTyped()
                    .filter { model -> model.apiProvider == target.name }
                    .map { model -> model.name }
            val affectedModelSet: Set<String> = affectedModels.toSet()
            val affectedTasks: List<String> =
                if (affectedModelSet.isEmpty()) {
                    emptyList()
                } else {
                    val orderMap: Map<String, Int> =
                        snapshot
                            ?.tasks
                            ?.mapIndexed { index, task -> task.name to index }
                            ?.toMap()
                            .orEmpty()
                    doc
                        .taskAssignmentsTyped()
                        .filter { task ->
                            task.taskName != WEB_SEARCH_TASK &&
                                task.modelNames.any { modelName -> modelName in affectedModelSet }
                        }.map { task -> task.taskName }
                        .sortedBy { taskName -> orderMap[taskName] ?: Int.MAX_VALUE }
                }
            return target.copy(
                affectedModels = affectedModels,
                affectedTasks = affectedTasks,
            )
        }

        /** 取消删除。 */
        fun dismissDelete() {
            mutableState.update { current -> current.copy(pendingDelete = null) }
        }

        /** 确认删除，并把修改应用到内存草稿。 */
        fun confirmDelete() {
            val target: PendingDeleteUi = mutableState.value.pendingDelete ?: return
            val doc: ModelConfigDocument = draftDocument ?: return
            mutableState.update { current -> current.copy(pendingDelete = null) }
            val mutation: ModelMutation =
                when (target) {
                    is PendingDeleteUi.Provider -> doc.deleteProviderCascade(target.name)
                    is PendingDeleteUi.Model -> doc.deleteModel(target.name)
                    is PendingDeleteUi.WebService -> doc.deleteWebService(target.name)
                }
            when (mutation) {
                is ModelMutation.Updated -> {
                    applyDraft(mutation.document)
                }

                is ModelMutation.Rejected -> {
                    mutableState.update { state -> state.copy(violation = mutation.violation) }
                }
            }
        }

        /** 请求批量删除模型，进入确认弹窗。 */
        fun requestBatchDelete(names: Set<String>) {
            if (names.isEmpty()) {
                return
            }
            mutableState.update { current -> current.copy(pendingBatchDelete = names) }
        }

        /** 取消批量删除确认。 */
        fun dismissBatchDelete() {
            mutableState.update { current -> current.copy(pendingBatchDelete = emptySet()) }
        }

        /** 确认执行批量删除。 */
        fun confirmBatchDelete() {
            val targets: Set<String> = mutableState.value.pendingBatchDelete
            mutableState.update { current -> current.copy(pendingBatchDelete = emptySet()) }
            deleteModels(targets)
        }

        /** 批量从草稿中删除模型；任一模型仍被任务引用时保留该项并显示原因。 */
        fun deleteModels(names: Set<String>) {
            if (names.isEmpty()) {
                return
            }
            val startDoc: ModelConfigDocument = draftDocument ?: return
            var working: ModelConfigDocument = startDoc
            for (name in names) {
                when (val mutation: ModelMutation = working.deleteModel(name)) {
                    is ModelMutation.Updated -> {
                        working = mutation.document
                    }

                    is ModelMutation.Rejected -> {
                        if (working !== startDoc) {
                            applyDraft(working)
                        }
                        mutableState.update { current -> current.copy(violation = mutation.violation) }
                        return
                    }
                }
            }
            applyDraft(working)
        }

        /** 关闭被拒绝的操作提示。 */
        fun dismissViolation() {
            mutableState.update { current -> current.copy(violation = null) }
        }

        // ------------------------------------------------------------ 配置副本管理弹窗

        /** 打开整合后的配置副本管理弹窗，并后台刷新副本列表。 */
        fun openVersionHub() {
            mutableState.update { current ->
                current.copy(
                    versionHubOpen = true,
                    versionCreateError = null,
                )
            }
            viewModelScope.launch {
                reloadVersions(reportFailure = false)
            }
        }

        /** 关闭配置副本管理弹窗。 */
        fun closeVersionHub() {
            mutableState.update { current ->
                current.copy(
                    versionHubOpen = false,
                    versionCreateError = null,
                )
            }
        }

        /** 新建副本输入框变化。 */
        fun updateVersionCreateLabel(label: String) {
            mutableState.update { current ->
                current.copy(versionCreateLabel = label, versionCreateError = null)
            }
        }

        /** 在配置副本管理弹窗内把当前已保存配置保存为一个新副本。 */
        fun createVersionFromHub() {
            if (mutableState.value.versionCreating || hasUnsavedChanges()) {
                return
            }
            val label: String = mutableState.value.versionCreateLabel.trim()
            mutableState.update { current ->
                current.copy(versionCreating = true, versionCreateError = null)
            }
            viewModelScope.launch {
                when (val result: ApiResult<ModelConfigVersionDto> = repository.createVersion(label)) {
                    is ApiResult.Success -> {
                        reloadVersions(reportFailure = false)
                        mutableState.update { current ->
                            current.copy(
                                versionCreating = false,
                                versionCreateLabel = "",
                                versionCreateError = null,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current ->
                            current.copy(
                                versionCreating = false,
                                versionCreateError = failureText(result.error),
                            )
                        }
                    }
                }
            }
        }

        /** 打开副本二级操作对话框（切换 / 重命名 / 删除）。 */
        fun openVersionDialog(
            type: VersionDialogType,
            versionId: String? = null,
        ) {
            val version: VersionUi? = mutableState.value.versions.firstOrNull { candidate -> candidate.id == versionId }
            val dialog: VersionDialogUiState =
                VersionDialogUiState(
                    type = type,
                    versionId = versionId,
                    label = if (type == VersionDialogType.Rename) version?.label.orEmpty() else "",
                    archiveCurrent = true,
                )
            mutableState.update { current -> current.copy(versionDialog = dialog) }
        }

        /** 副本对话框的标签变化。 */
        fun updateVersionLabel(label: String) {
            mutableState.update { current -> current.copy(versionDialog = current.versionDialog?.copy(label = label)) }
        }

        /** 切换副本时是否归档当前配置。 */
        fun toggleArchiveCurrent(archive: Boolean) {
            mutableState.update { current -> current.copy(versionDialog = current.versionDialog?.copy(archiveCurrent = archive)) }
        }

        /** 关闭副本二级对话框。 */
        fun dismissVersionDialog() {
            mutableState.update { current -> current.copy(versionDialog = null) }
        }

        /** 提交副本二级对话框。 */
        fun submitVersionDialog() {
            val dialog: VersionDialogUiState = mutableState.value.versionDialog ?: return
            if (dialog.type == VersionDialogType.Activate && hasUnsavedChanges()) {
                return
            }
            mutableState.update { current -> current.copy(versionDialog = dialog.copy(submitState = SubmitState.Submitting, error = null)) }
            viewModelScope.launch {
                when (dialog.type) {
                    VersionDialogType.Create -> {
                        handleVersionResult(repository.createVersion(dialog.label))
                    }

                    VersionDialogType.Rename -> {
                        val id: String = dialog.versionId ?: return@launch
                        handleVersionResult(repository.renameVersion(id, dialog.label))
                    }

                    VersionDialogType.Delete -> {
                        val id: String = dialog.versionId ?: return@launch
                        when (val result: ApiResult<Unit> = repository.deleteVersion(id)) {
                            is ApiResult.Success -> finishVersionAction()
                            is ApiResult.Failure -> versionDialogFailed(result.error)
                        }
                    }

                    VersionDialogType.Activate -> {
                        val id: String = dialog.versionId ?: return@launch
                        when (val result = repository.activateVersion(id, dialog.archiveCurrent, dialog.label)) {
                            is ApiResult.Success -> {
                                resetDocuments(result.value)
                                saveError = null
                                justSaved = false
                                reloadVersions(reportFailure = true)
                                mutableState.update { current ->
                                    current.copy(
                                        versionDialog = null,
                                        versionHubOpen = false,
                                        feedback = ModelConfigFeedback.VersionActivated,
                                    )
                                }
                                rebuild()
                            }

                            is ApiResult.Failure -> {
                                versionDialogFailed(result.error)
                            }
                        }
                    }
                }
            }
        }

        private suspend fun handleVersionResult(result: ApiResult<ModelConfigVersionDto>) {
            when (result) {
                is ApiResult.Success -> finishVersionAction()
                is ApiResult.Failure -> versionDialogFailed(result.error)
            }
        }

        private suspend fun finishVersionAction() {
            reloadVersions(reportFailure = true)
            mutableState.update { current -> current.copy(versionDialog = null) }
        }

        private fun versionDialogFailed(error: ApiError) {
            mutableState.update { current ->
                current.copy(
                    versionDialog = current.versionDialog?.copy(submitState = SubmitState.Idle, error = failureText(error)),
                )
            }
        }

        private suspend fun reloadVersions(reportFailure: Boolean) {
            when (val result: ApiResult<ModelConfigVersionsDto> = repository.versions()) {
                is ApiResult.Success -> {
                    mutableState.update { current ->
                        current.copy(
                            activeVersionLabel = result.value.activeVersion.label,
                            activeVersionValid = result.value.activeVersion.valid,
                            versions = result.value.versions.map(::versionUi),
                        )
                    }
                }

                is ApiResult.Failure -> {
                    if (reportFailure) {
                        mutableState.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                    }
                }
            }
        }

        // ------------------------------------------------------------ 内部草稿与基线

        private fun resetDocuments(document: ModelConfigDocument) {
            baselineDocument = document
            draftDocument = document
            snapshot = snapshotOf(document)
        }

        private fun applyDraft(document: ModelConfigDocument) {
            draftDocument = document
            snapshot = snapshotOf(document)
            saveError = null
            justSaved = false
            mutableState.update { current ->
                current.copy(feedback = null, submitState = SubmitState.Idle)
            }
            rebuild()
        }

        private suspend fun handleSavedNotApplied(
            error: ApiError,
            draft: ModelConfigDocument,
        ): Boolean {
            if (error !is ApiError.Http || error.status != HTTP_INTERNAL_ERROR) {
                return false
            }
            when (val result: ApiResult<ModelConfigDocument> = repository.load()) {
                is ApiResult.Success -> {
                    val reloaded: ModelConfigDocument = result.value
                    val providerKeysMatch: Boolean =
                        reloaded.apiProviders.map { Triple(it.name, it.baseUrl, it.clientType) } ==
                            draft.apiProviders.map { Triple(it.name, it.baseUrl, it.clientType) }
                    val modelsMatch: Boolean = reloaded.modelEntriesTyped() == draft.modelEntriesTyped()
                    if (!providerKeysMatch || !modelsMatch) {
                        return false
                    }
                    resetDocuments(reloaded)
                    closeProviderEditor()
                    closeModelEditor()
                    closeWebEditor()
                    mutableState.update { current ->
                        current.copy(feedback = ModelConfigFeedback.SavedNotApplied(error.message))
                    }
                    return true
                }

                is ApiResult.Failure -> {
                    return false
                }
            }
        }

        private fun hasAnyUnsavedWork(): Boolean = hasUnsavedChanges() || mutableState.value.hasPendingSubEditorDraft

        private fun hasUnsavedChanges(): Boolean {
            val base: ModelConfigDocument = baselineDocument ?: return false
            val draft: ModelConfigDocument = draftDocument ?: return false
            return modelPartChanged(base, draft) || webPartChanged(base, draft)
        }

        private fun unsavedAreas(): List<ModelUnsavedArea> {
            val base: ModelConfigDocument = baselineDocument ?: return emptyList()
            val draft: ModelConfigDocument = draftDocument ?: return emptyList()
            return buildList {
                if (base.apiProviders != draft.apiProviders) {
                    add(ModelUnsavedArea.Providers)
                }
                if (base.rest[MODELS_SECTION] != draft.rest[MODELS_SECTION]) {
                    add(ModelUnsavedArea.Models)
                }
                if (base.rest[MODEL_TASK_CONFIG_SECTION] != draft.rest[MODEL_TASK_CONFIG_SECTION]) {
                    add(ModelUnsavedArea.Tasks)
                }
                if (webPartChanged(base, draft)) {
                    add(ModelUnsavedArea.WebServices)
                }
            }
        }

        private fun isProviderSyncedWithBaseline(name: String): Boolean {
            val base: ApiProviderEntry =
                baselineDocument?.apiProviders?.firstOrNull { provider -> provider.name == name } ?: return false
            val draft: ApiProviderEntry =
                draftDocument?.apiProviders?.firstOrNull { provider -> provider.name == name } ?: return false
            return base == draft
        }

        private fun isModelSyncedWithBaseline(name: String): Boolean {
            val baseModel =
                baselineDocument?.modelEntriesTyped()?.firstOrNull { model -> model.name == name } ?: return false
            val draftModel =
                draftDocument?.modelEntriesTyped()?.firstOrNull { model -> model.name == name } ?: return false
            if (baseModel != draftModel) {
                return false
            }
            return isProviderSyncedWithBaseline(draftModel.apiProvider)
        }

        private fun rebuild(
            markContentReady: Boolean = false,
            transform: (ModelConfigUiState) -> ModelConfigUiState = { it },
        ) {
            val current: ModelConfigSnapshot =
                snapshot ?: run {
                    mutableState.update(transform)
                    return
                }
            val providerNames: Set<String> = current.providers.map { provider -> provider.name }.toSet()
            val modelNames: Set<String> = current.models.map { model -> model.name }.toSet()
            val providersUi: List<ProviderUi> =
                current.providers.map { provider ->
                    ProviderUi(
                        name = provider.name,
                        modelCount = provider.modelCount,
                        clientType = provider.clientType,
                        baseUrl = provider.baseUrl,
                        hasApiKey = provider.hasApiKey,
                    )
                }
            val tasksUi: List<TaskUi> =
                current.tasks.map { task ->
                    TaskUi(
                        name = task.name,
                        modelNames = task.modelNames,
                        selectionStrategy = task.selectionStrategy,
                        temperature = task.temperature,
                        maxTokens = task.maxTokens,
                        hardTimeout = task.hardTimeout,
                    )
                }
            val warnings: List<ModelWarning> = modelWarnings(current)
            val dirty: Boolean = hasUnsavedChanges()
            val areas: List<ModelUnsavedArea> = if (dirty) unsavedAreas() else emptyList()
            val diff: DirtyModelDiff = computeDirtyDiff(baselineDocument, draftDocument)
            val capsule: ModelSaveCapsule =
                when {
                    saving -> ModelSaveCapsule.Submitting
                    saveError != null -> ModelSaveCapsule.Failed(saveError ?: error("保存错误缺失"))
                    dirty -> ModelSaveCapsule.Unsaved
                    justSaved -> ModelSaveCapsule.Saved
                    else -> ModelSaveCapsule.Synced
                }

            mutableState.update { rawUi ->
                val ui: ModelConfigUiState = transform(rawUi)
                val activeConnectionTests: Map<String, ConnectionTestUiState> =
                    ui.connectionTests.filterKeys { name -> name in providerNames }
                val activeModelTests: Map<String, ModelTestUiState> =
                    ui.modelTests.filterKeys { name -> name in modelNames }
                val search: String = ui.modelSearch.trim().lowercase(Locale.ROOT)
                val selectedProvider: String? =
                    ui.selectedProvider?.takeIf { name -> current.providers.any { provider -> provider.name == name } }
                val allModels: List<ModelUi> =
                    current.models.map { model ->
                        ModelUi(
                            name = model.name,
                            modelIdentifier = model.modelIdentifier,
                            providerName = model.providerName,
                            modelType = model.modelType,
                            visual = model.visual,
                            assignedTasks = model.assignedTasks,
                            priceIn = model.priceIn,
                            priceOut = model.priceOut,
                            testState = activeModelTests[model.name],
                        )
                    }
                val filteredModels: List<ModelUi> =
                    allModels
                        .filter { model -> selectedProvider == null || model.providerName == selectedProvider }
                        .filter { model ->
                            ui.modelTypeFilter == null || model.modelType == ui.modelTypeFilter
                        }.filter { model ->
                            search.isEmpty() ||
                                "${model.name} ${model.modelIdentifier} ${model.providerName}".lowercase(Locale.ROOT).contains(search)
                        }
                ui.copy(
                    content = if (markContentReady) ContentState.Content(Unit) else ui.content,
                    providers = providersUi,
                    allModels = allModels,
                    models = filteredModels,
                    tasks = tasksUi,
                    webServices = current.webServices,
                    webPreviewChars = current.web.previewChars,
                    warnings = warnings,
                    selectedProvider = selectedProvider,
                    expandedProviders = ui.expandedProviders.intersect(providerNames),
                    selectedModelTestName = ui.selectedModelTestName?.takeIf { name -> name in activeModelTests },
                    saveCapsule = capsule,
                    hasUnsavedChanges = dirty,
                    unsavedAreas = areas,
                    dirtyProviderConfigs = diff.dirtyProviderConfigs,
                    dirtyProviderChildren = diff.dirtyProviderChildren,
                    dirtyProviderRemovedModels = diff.dirtyProviderRemovedModels,
                    dirtyModels = diff.dirtyModels,
                    dirtyTasks = diff.dirtyTasks,
                    dirtyWebServices = diff.dirtyWebServices,
                    dirtyWebSectionMeta = diff.dirtyWebSectionMeta,
                    connectionTests = activeConnectionTests,
                    modelTests = activeModelTests,
                )
            }
        }

        private data class DirtyModelDiff(
            val dirtyProviderConfigs: Set<String> = emptySet(),
            val dirtyProviderChildren: Set<String> = emptySet(),
            val dirtyProviderRemovedModels: Set<String> = emptySet(),
            val dirtyModels: Set<String> = emptySet(),
            val dirtyTasks: Set<String> = emptySet(),
            val dirtyWebServices: Set<String> = emptySet(),
            val dirtyWebSectionMeta: Boolean = false,
        )

        private fun computeDirtyDiff(
            base: ModelConfigDocument?,
            draft: ModelConfigDocument?,
        ): DirtyModelDiff {
            if (base == null || draft == null) {
                return DirtyModelDiff()
            }
            val baseProvidersByName: Map<String, ApiProviderEntry> = base.apiProviders.associateBy { it.name }
            val dirtyProviderConfigs: Set<String> =
                draft.apiProviders
                    .filter { provider -> baseProvidersByName[provider.name] != provider }
                    .map { provider -> provider.name }
                    .toSet()

            val baseModels = base.modelEntriesTyped()
            val draftModels = draft.modelEntriesTyped()
            val baseModelsByName = baseModels.associateBy { it.name }
            val draftModelsByName = draftModels.associateBy { it.name }
            val dirtyModels: Set<String> =
                draftModels
                    .filter { model -> baseModelsByName[model.name] != model }
                    .map { model -> model.name }
                    .toSet()

            val draftProviderNames: Set<String> = draft.apiProviders.map { it.name }.toSet()
            val ownersWithChildChanges: MutableSet<String> =
                draftModels
                    .filter { model -> model.name in dirtyModels }
                    .map { model -> model.apiProvider }
                    .toMutableSet()
            val ownersWithRemovedModels: MutableSet<String> = mutableSetOf()
            baseModels.forEach { baseModel ->
                val draftModel = draftModelsByName[baseModel.name]
                if (draftModel == null || draftModel.apiProvider != baseModel.apiProvider) {
                    ownersWithRemovedModels += baseModel.apiProvider
                    ownersWithChildChanges += baseModel.apiProvider
                }
            }
            ownersWithChildChanges.retainAll(draftProviderNames)
            ownersWithRemovedModels.retainAll(draftProviderNames)

            val baseTasks = base.taskAssignments().orEmpty()
            val draftTasks = draft.taskAssignments().orEmpty()
            val dirtyTasks: Set<String> =
                (baseTasks.keys + draftTasks.keys)
                    .filterTo(mutableSetOf()) { key -> baseTasks[key] != draftTasks[key] }

            val baseWeb = base.webConfigOrDefault()
            val draftWeb = draft.webConfigOrDefault()
            val dirtyWebServices: Set<String> =
                draftWeb.services.keys.filterTo(mutableSetOf()) { name ->
                    baseWeb.services[name] != draftWeb.services[name]
                }
            val removedWebService: Boolean = baseWeb.services.keys.any { name -> name !in draftWeb.services }
            val dirtyWebSectionMeta: Boolean =
                baseWeb.previewChars != draftWeb.previewChars || removedWebService

            return DirtyModelDiff(
                dirtyProviderConfigs = dirtyProviderConfigs,
                dirtyProviderChildren = ownersWithChildChanges,
                dirtyProviderRemovedModels = ownersWithRemovedModels,
                dirtyModels = dirtyModels,
                dirtyTasks = dirtyTasks,
                dirtyWebServices = dirtyWebServices,
                dirtyWebSectionMeta = dirtyWebSectionMeta,
            )
        }

        private fun modelPartChanged(
            baseline: ModelConfigDocument,
            draft: ModelConfigDocument,
        ): Boolean =
            baseline.apiProviders != draft.apiProviders ||
                JsonObject(baseline.rest - WEB_SECTION) != JsonObject(draft.rest - WEB_SECTION)

        private fun webPartChanged(
            baseline: ModelConfigDocument,
            draft: ModelConfigDocument,
        ): Boolean = baseline.webConfigOrDefault() != draft.webConfigOrDefault()

        private fun updateProviderEditor(transform: (ProviderEditorUiState) -> ProviderEditorUiState) {
            mutableState.update { current -> current.copy(providerEditor = current.providerEditor?.let(transform)) }
        }

        private fun updateModelEditor(transform: (ModelEditorUiState) -> ModelEditorUiState) {
            mutableState.update { current -> current.copy(modelEditor = current.modelEditor?.let(transform)) }
        }

        private fun updateTaskInfo(transform: (TaskInfoUiState) -> TaskInfoUiState) {
            mutableState.update { current -> current.copy(taskInfo = current.taskInfo?.let(transform)) }
        }

        private fun updateTaskParamEditor(transform: (TaskParamEditorUiState) -> TaskParamEditorUiState) {
            mutableState.update { current -> current.copy(taskParamEditor = current.taskParamEditor?.let(transform)) }
        }

        private fun cancelEphemeralClearJobs() {
            connectionTestClearJobs.values.forEach { job -> job.cancel() }
            connectionTestClearJobs.clear()
            modelTestClearJobs.values.forEach { job -> job.cancel() }
            modelTestClearJobs.clear()
            deferredClearModelTests.clear()
            providerEditorConnectionClearJob?.cancel()
            providerEditorConnectionClearJob = null
            modelPullFeedbackClearJob?.cancel()
            modelPullFeedbackClearJob = null
        }

        private fun clearLibraryTests(switchToOverview: Boolean) {
            connectionTestClearJobs.values.forEach { job -> job.cancel() }
            connectionTestClearJobs.clear()
            modelTestClearJobs.values.forEach { job -> job.cancel() }
            modelTestClearJobs.clear()
            deferredClearModelTests.clear()
            rebuild { current ->
                current.copy(
                    page = if (switchToOverview) ModelConfigPage.Overview else current.page,
                    connectionTests = emptyMap(),
                    modelTests = emptyMap(),
                    selectedModelTestName = null,
                )
            }
        }

        private fun scheduleConnectionTestAutoClear(name: String) {
            connectionTestClearJobs.remove(name)?.cancel()
            var scheduledJob: Job? = null
            scheduledJob =
                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(testResultTimeoutMillis)
                    scheduledJob?.let { job -> connectionTestClearJobs.remove(name, job) }
                    mutableState.update { current ->
                        val currentState: ConnectionTestUiState? = current.connectionTests[name]
                        if (currentState != null && currentState !is ConnectionTestUiState.Running) {
                            current.copy(connectionTests = current.connectionTests - name)
                        } else {
                            current
                        }
                    }
                }
            connectionTestClearJobs[name] = scheduledJob
        }

        private fun scheduleProviderEditorConnectionAutoClear() {
            providerEditorConnectionClearJob?.cancel()
            var scheduledJob: Job? = null
            scheduledJob =
                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(testResultTimeoutMillis)
                    if (providerEditorConnectionClearJob === scheduledJob) {
                        providerEditorConnectionClearJob = null
                    }
                    updateProviderEditor { editor ->
                        val connectionState: ConnectionTestUiState? = editor.connection
                        if (connectionState != null && connectionState !is ConnectionTestUiState.Running) {
                            editor.copy(connection = null)
                        } else {
                            editor
                        }
                    }
                }
            providerEditorConnectionClearJob = scheduledJob
        }

        private fun scheduleModelTestAutoClear(name: String) {
            modelTestClearJobs.remove(name)?.cancel()
            var scheduledJob: Job? = null
            scheduledJob =
                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(testResultTimeoutMillis)
                    scheduledJob?.let { job -> modelTestClearJobs.remove(name, job) }
                    rebuild { current ->
                        val currentState: ModelTestUiState? = current.modelTests[name]
                        when {
                            currentState == null || currentState is ModelTestUiState.Running -> {
                                current
                            }

                            current.selectedModelTestName == name -> {
                                deferredClearModelTests += name
                                current
                            }

                            else -> {
                                deferredClearModelTests.remove(name)
                                current.copy(modelTests = current.modelTests - name)
                            }
                        }
                    }
                }
            modelTestClearJobs[name] = scheduledJob
        }

        private fun scheduleModelPullFeedbackAutoClear() {
            modelPullFeedbackClearJob?.cancel()
            var scheduledJob: Job? = null
            scheduledJob =
                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    delay(testResultTimeoutMillis)
                    if (modelPullFeedbackClearJob === scheduledJob) {
                        modelPullFeedbackClearJob = null
                    }
                    updateModelEditor { editor ->
                        val pullState: SubmitState = editor.pullState
                        if (pullState !is SubmitState.Submitting && pullState != SubmitState.Idle) {
                            editor.copy(pullState = SubmitState.Idle)
                        } else {
                            editor
                        }
                    }
                }
            modelPullFeedbackClearJob = scheduledJob
        }

        private fun setModelTest(
            name: String,
            testState: ModelTestUiState,
        ) {
            rebuild { current -> current.copy(modelTests = current.modelTests + (name to testState)) }
        }

        private fun templateList(): List<ProviderTemplateUi> =
            ProviderTemplates.all.map { template ->
                ProviderTemplateUi(
                    id = template.id,
                    displayName = template.displayName,
                    baseUrl = template.baseUrl,
                    clientType = template.clientType,
                    allowedClientTypes = template.allowedClientTypes,
                )
            }

        private suspend fun fetchRegisteredClientTypes(): List<ProviderClientTypeUi>? {
            val list = (repository.clientTypes() as? ApiResult.Success)?.value ?: return null
            val mapped: List<ProviderClientTypeUi> =
                list
                    .mapNotNull { item ->
                        val id: String = item.clientType.trim()
                        if (id.isEmpty()) {
                            null
                        } else {
                            ProviderClientTypeUi(
                                id = id,
                                ownerPluginId = item.ownerPluginId.trim().takeIf { it.isNotEmpty() },
                                description = item.description.trim().takeIf { it.isNotEmpty() },
                                builtin = item.builtin,
                            )
                        }
                    }.distinctBy { option -> option.id }
            if (mapped.isNotEmpty()) {
                loadedClientTypes = mapped
            }
            return mapped
        }

        private fun versionUi(dto: ModelConfigVersionDto): VersionUi =
            VersionUi(
                id = dto.id,
                label = dto.label,
                createdAtEpochSeconds = dto.createdAt,
                valid = dto.valid,
                error = dto.error,
                active = dto.active,
            )

        private fun connectionUi(dto: ConnectionTestDto): ConnectionTestUiState.Result =
            ConnectionTestUiState.Result(
                networkOk = dto.networkOk,
                apiKeyValid = dto.apiKeyValid,
                latencyMillis = dto.latencyMillis,
                httpStatus = dto.httpStatus,
                error = dto.error,
            )

        private fun failureText(error: ApiError): String =
            when (error) {
                is ApiError.Http -> error.message ?: "HTTP ${error.status}"
                is ApiError.Network -> "网络请求失败"
                is ApiError.Business -> error.message.orEmpty()
                is ApiError.Validation -> "输入有误"
                is ApiError.Unauthorized -> "登录状态已失效"
                is ApiError.RateLimited -> "请求过于频繁"
                is ApiError.Contract -> error.reason
            }

        private fun contractFailure(reason: String): ApiError =
            ApiError.Contract(
                io.github.chinokou.maipanel.core.common.result
                    .RequestSummary(method = "GET", pathTemplate = "/api/webui/models/list"),
                reason,
            )

        private fun textOf(element: JsonElement): String = (element as? JsonPrimitive)?.content.orEmpty()

        private fun resolveClientTypeOptions(
            templateId: String?,
            currentClientType: String,
        ): List<ProviderClientTypeUi> {
            val metadataById: Map<String, ProviderClientTypeUi> =
                buildMap {
                    ProviderEditorUiState.defaultClientTypeOptions().forEach { option ->
                        put(option.id, option)
                    }
                    ProviderTemplates.all.forEach { template ->
                        template.allowedClientTypes.forEach { allowedId ->
                            putIfAbsent(allowedId, ProviderClientTypeUi(id = allowedId, builtin = true))
                        }
                    }
                    loadedClientTypes.forEach { registered ->
                        put(registered.id, registered)
                    }
                }
            val template: ProviderTemplate? = templateId?.let(ProviderTemplates::byId)
            if (template != null) {
                return template.allowedClientTypes.distinct().map { id ->
                    metadataById[id] ?: ProviderClientTypeUi(id = id, builtin = true)
                }
            }
            return buildList {
                addAll(loadedClientTypes)
                ProviderEditorUiState.DEFAULT_PROVIDER_CLIENT_TYPES.forEach { builtinId ->
                    if (none { option -> option.id == builtinId }) {
                        add(metadataById.getValue(builtinId))
                    }
                }
                ProviderTemplates.all.forEach { item ->
                    item.allowedClientTypes.forEach { templateType ->
                        if (none { option -> option.id == templateType }) {
                            add(metadataById[templateType] ?: ProviderClientTypeUi(id = templateType, builtin = true))
                        }
                    }
                }
                val current: String = currentClientType.trim()
                if (current.isNotEmpty() && none { option -> option.id == current }) {
                    add(ProviderClientTypeUi(id = current))
                }
            }
        }

        private fun FormState.stripClearedNullableKeys(
            submitted: JsonObject,
            root: String,
            keys: Set<String>,
        ): JsonObject {
            var result: JsonObject = submitted
            keys.forEach { key ->
                val path = FieldPath(listOf(root, key))
                if (isModified(path)) {
                    val current: JsonElement? = currentValue(path)
                    val isEmpty = current == null || (current as? JsonPrimitive)?.content?.isBlank() == true
                    if (isEmpty) {
                        result = JsonObject(result - key)
                    }
                }
            }
            return result
        }

        private fun modelSchemaOverrides(): SchemaOverrides = MODEL_SCHEMA_OVERRIDES

        private fun FormState.updateIfPresent(
            path: FieldPath,
            value: JsonElement,
        ): FormState = if (fields.any { field -> field.path == path }) update(path, value) else this

        private companion object {
            private const val DEFAULT_TEST_RESULT_TIMEOUT_MILLIS: Long = 15_000L
            private const val TEMP_STEP_DIVISOR: Float = 10f

            private fun snapTemperature(value: Float): Float = (value * TEMP_STEP_DIVISOR).roundToInt() / TEMP_STEP_DIVISOR

            private const val PROVIDER_SCHEMA: String = "api_providers"
            private const val MODEL_SCHEMA: String = "models"
            private const val PROVIDER_ROOT: String = "provider"
            private const val MODEL_ROOT: String = "model"
            private const val HTTP_INTERNAL_ERROR: Int = 500
            private const val DEFAULT_ADAPTER: String = "deepseek"
            private const val DEFAULT_TIMEOUT: Double = 60.0
            private const val DEFAULT_SEARCH_DEPTH: String = "basic"
            private const val DEFAULT_EXTRACT_DEPTH: String = "basic"
            private const val UNSAVED_TEST_BLOCKED_TEXT: String = "该项存在未保存修改，请先点击右上角保存后再测试"
            private val PROVIDER_NULLABLE_KEYS: Set<String> = setOf("organization", "project")
            private val MODEL_NULLABLE_KEYS: Set<String> = setOf("temperature", "max_tokens")
            private val MODEL_SCHEMA_OVERRIDES: SchemaOverrides =
                SchemaOverrides(
                    correctedLabels =
                        ConfigOverrides.correctedLabels +
                            mapOf(
                                FieldPath(listOf(PROVIDER_ROOT, "name")) to
                                    mapOf("zh_CN" to "提供商名称", "en_US" to "Provider name"),
                                FieldPath(listOf(PROVIDER_ROOT, "base_url")) to
                                    mapOf("zh_CN" to "基础地址", "en_US" to "Base URL"),
                                FieldPath(listOf(PROVIDER_ROOT, API_KEY)) to
                                    mapOf("zh_CN" to "API 密钥", "en_US" to "API key"),
                                FieldPath(listOf(PROVIDER_ROOT, "client_type")) to
                                    mapOf("zh_CN" to "客户端类型", "en_US" to "Client type"),
                                FieldPath(listOf(PROVIDER_ROOT, "auth_type")) to
                                    mapOf("zh_CN" to "鉴权模式", "en_US" to "Auth mode"),
                                FieldPath(listOf(PROVIDER_ROOT, "auth_header_name")) to
                                    mapOf("zh_CN" to "请求头名称", "en_US" to "Header name"),
                                FieldPath(listOf(PROVIDER_ROOT, "auth_header_prefix")) to
                                    mapOf("zh_CN" to "请求头前缀", "en_US" to "Header prefix"),
                                FieldPath(listOf(PROVIDER_ROOT, "auth_query_name")) to
                                    mapOf("zh_CN" to "查询参数名", "en_US" to "Query parameter"),
                                FieldPath(listOf(PROVIDER_ROOT, "default_headers")) to
                                    mapOf("zh_CN" to "默认请求 Headers", "en_US" to "Default headers"),
                                FieldPath(listOf(PROVIDER_ROOT, "default_query")) to
                                    mapOf("zh_CN" to "默认查询 Query", "en_US" to "Default query params"),
                                FieldPath(listOf(PROVIDER_ROOT, "organization")) to
                                    mapOf("zh_CN" to "Organization", "en_US" to "Organization"),
                                FieldPath(listOf(PROVIDER_ROOT, "project")) to
                                    mapOf("zh_CN" to "Project", "en_US" to "Project"),
                                FieldPath(listOf(PROVIDER_ROOT, "model_list_endpoint")) to
                                    mapOf("zh_CN" to "模型列表端点路径", "en_US" to "Model list endpoint"),
                                FieldPath(listOf(PROVIDER_ROOT, "reasoning_parse_mode")) to
                                    mapOf("zh_CN" to "推理内容解析", "en_US" to "Reasoning parser"),
                                FieldPath(listOf(PROVIDER_ROOT, "tool_argument_parse_mode")) to
                                    mapOf("zh_CN" to "工具参数解析", "en_US" to "Tool-call parser"),
                                FieldPath(listOf(PROVIDER_ROOT, "max_retry")) to
                                    mapOf("zh_CN" to "最大尝试次数", "en_US" to "Max tries"),
                                FieldPath(listOf(PROVIDER_ROOT, "timeout")) to
                                    mapOf("zh_CN" to "超时（秒）", "en_US" to "Timeout (s)"),
                                FieldPath(listOf(PROVIDER_ROOT, "retry_interval")) to
                                    mapOf("zh_CN" to "重试间隔（秒）", "en_US" to "Retry interval (s)"),
                                FieldPath(listOf(MODEL_ROOT, "model_type")) to
                                    mapOf("zh_CN" to "模型类型", "en_US" to "Model type"),
                                FieldPath(listOf(MODEL_ROOT, "model_identifier")) to
                                    mapOf("zh_CN" to "模型标识符", "en_US" to "Model identifier"),
                                FieldPath(listOf(MODEL_ROOT, "name")) to
                                    mapOf("zh_CN" to "显示名称", "en_US" to "Display name"),
                                FieldPath(listOf(MODEL_ROOT, "api_provider")) to
                                    mapOf("zh_CN" to "所属提供商", "en_US" to "Provider"),
                                FieldPath(listOf(MODEL_ROOT, "price_in")) to
                                    mapOf("zh_CN" to "输入单价", "en_US" to "Input price"),
                                FieldPath(listOf(MODEL_ROOT, "cache_price_in")) to
                                    mapOf("zh_CN" to "缓存命中输入价", "en_US" to "Cached input price"),
                                FieldPath(listOf(MODEL_ROOT, "price_out")) to
                                    mapOf("zh_CN" to "输出单价", "en_US" to "Output price"),
                                FieldPath(listOf(MODEL_ROOT, "price_periods")) to
                                    mapOf("zh_CN" to "分时价格时段", "en_US" to "Time-of-day price periods"),
                                FieldPath(listOf(MODEL_ROOT, "temperature")) to
                                    mapOf("zh_CN" to "默认温度", "en_US" to "Default temperature"),
                                FieldPath(listOf(MODEL_ROOT, "send_temperature")) to
                                    mapOf("zh_CN" to "发送 temperature", "en_US" to "Send temperature"),
                                FieldPath(listOf(MODEL_ROOT, "max_tokens")) to
                                    mapOf("zh_CN" to "最大 Token 数", "en_US" to "Max tokens"),
                                FieldPath(listOf(MODEL_ROOT, "force_stream_mode")) to
                                    mapOf("zh_CN" to "强制流式输出", "en_US" to "Force streaming"),
                                FieldPath(listOf(MODEL_ROOT, "visual")) to
                                    mapOf("zh_CN" to "多模态视觉输入", "en_US" to "Vision support"),
                                FieldPath(listOf(MODEL_ROOT, "extra_params")) to
                                    mapOf("zh_CN" to "额外请求参数", "en_US" to "Extra parameters"),
                            ),
                    controls =
                        ConfigOverrides.controls +
                            mapOf(
                                FieldPath(listOf(PROVIDER_ROOT, API_KEY)) to FormControl.Password,
                            ),
                )
        }
    }

/** 联网服务编辑浮层的字段。 */
public enum class WebEditorField {
    /** 服务名称。 */
    OriginalName,

    /** 服务商适配器。 */
    Adapter,

    /** DeepSeek 连接配置来源。 */
    ConnectionSource,

    /** API 地址。 */
    BaseUrl,

    /** StepSearch 的 MCP 连接名。 */
    ServerRef,

    /** 超时秒数。 */
    Timeout,

    /** 搜索深度。 */
    SearchDepth,

    /** 提取深度。 */
    ExtractDepth,

    /** 分类。 */
    Category,
}
