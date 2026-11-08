package io.github.chinokou.maipanel.feature.connection.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.DraftScope
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ApiProviderEntry
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.models.ModelEntryDto
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplate
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplates
import io.github.chinokou.maipanel.core.data.draft.Draft
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.fingerprint
import io.github.chinokou.maipanel.core.form.model.textValue
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.MaintenanceOutcome
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.domain.setup.ProviderAuth
import io.github.chinokou.maipanel.feature.connection.domain.setup.SetupRepository
import io.github.chinokou.maipanel.feature.connection.domain.setup.applySetupEdits
import io.github.chinokou.maipanel.feature.connection.domain.setup.authOfProvider
import io.github.chinokou.maipanel.feature.connection.domain.setup.containsSubmitted
import io.github.chinokou.maipanel.feature.connection.domain.setup.providerAuthOf
import io.github.chinokou.maipanel.feature.connection.domain.setup.providerSecret
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.time.Instant
import java.util.Locale
import javax.inject.Inject

/**
 * 首次配置向导的 ViewModel（docs/ARCHITECTURE.md §10.1、§11.8）。
 *
 * 步骤条件来自会话状态：需要自定义令牌时先出现令牌步，首次配置未完成时出现资料与模型两步。
 * 表单值由 [FormState] 持有；模型配置的基线与密钥输入只在 ViewModel 内存中，不进入 UiState。
 * 草稿在输入停顿 1 秒、离开页面与进入后台时写入，[flushDraft] 的写入在注入的应用级作用域中启动。
 */
@HiltViewModel
internal class SetupWizardViewModel
    @Inject
    constructor(
        private val repository: SetupRepository,
        private val maintenance: ConnectionMaintenanceController,
        private val draftStore: DraftStore,
        private val sessionController: SessionController,
        @DraftScope private val draftScope: CoroutineScope,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<SetupWizardUiState> = MutableStateFlow(SetupWizardUiState())

        /** 页面状态。 */
        val state: StateFlow<SetupWizardUiState> = mutableState.asStateFlow()

        private var loadedProfileId: ProfileId? = null

        private var botLoadStarted: Boolean = false

        private var modelsLoadStarted: Boolean = false

        private var modelBaseline: ModelConfigDocument? = null

        private var modelBaselineJson: JsonObject? = null

        /** 模型提供商密钥的输入；为空表示不修改、复用已保存的值。 */
        private var providerApiKeyInput: Secret? = null

        private var listFetchJob: Job? = null

        private var draftDebounceJob: Job? = null

        private var pendingDraftValues: Map<String, JsonElement>? = null

        private var pendingDraftTargets: List<String> = emptyList()

        private var pendingAction: PendingAction? = null

        init {
            viewModelScope.launch {
                sessionController.state.collect { session -> onSession(session) }
            }
        }

        /** 提交访问令牌；成功后会话重新握手，步骤条件随之更新。 */
        fun submitToken(token: Secret) {
            val target: ProfileId? = loadedProfileId
            if (target == null) {
                updateToken { it.copy(submitState = SubmitState.Failed(contractFailure(TOKEN_UPDATE_SUMMARY, "当前没有正在配置的实例"))) }
                return
            }
            viewModelScope.launch {
                updateToken { it.copy(submitState = SubmitState.Submitting) }
                when (val outcome = maintenance.updateServerToken(target, token)) {
                    is MaintenanceOutcome.Completed -> {
                        updateToken { current ->
                            current.copy(
                                submitState =
                                    if (outcome.localSaveFailed) {
                                        SubmitState.Failed(contractFailure(TOKEN_UPDATE_SUMMARY, "令牌已生效，但未能保存到本机，请重试保存"))
                                    } else {
                                        SubmitState.Idle
                                    },
                            )
                        }
                    }

                    is MaintenanceOutcome.Failed -> {
                        updateToken { it.copy(submitState = SubmitState.Failed(outcome.error)) }
                    }

                    MaintenanceOutcome.TargetChanged -> {
                        updateToken { it.copy(submitState = SubmitState.Failed(contractFailure(TOKEN_UPDATE_SUMMARY, "实例已切换，令牌没有修改"))) }
                    }
                }
            }
        }

        /** 更换模板：写入提供商名称与基础地址，清空密钥输入。 */
        fun selectTemplate(templateId: String) {
            val template: ProviderTemplate = ProviderTemplates.byId(templateId) ?: return
            providerApiKeyInput = null
            updateModels { current ->
                current.copy(
                    selectedTemplateId = template.id,
                    providerName = template.providerName,
                    baseUrl = template.baseUrl,
                    keyInputGeneration = current.keyInputGeneration + 1,
                    manualModels = false,
                    modelOptions = emptyList(),
                    listState = ModelListUiState.Idle,
                )
            }
            scheduleListFetch()
        }

        /** 提供商名称变化；名称匹配已保存的提供商时，提交时复用其密钥与鉴权配置。 */
        fun onProviderNameChange(name: String) {
            updateModels { current -> current.copy(providerName = name) }
            scheduleDraftWrite()
        }

        /** 基础地址变化。 */
        fun onBaseUrlChange(baseUrl: String) {
            updateModels { current -> current.copy(baseUrl = baseUrl) }
            scheduleListFetch()
            scheduleDraftWrite()
        }

        /** 密钥输入变化；空输入表示不修改。 */
        fun onApiKeyChange(apiKey: Secret?) {
            providerApiKeyInput = apiKey
            scheduleListFetch()
            scheduleDraftWrite()
        }

        /** planner 模型标识符变化。 */
        fun onPlannerModelChange(model: String) {
            updateModels { current -> current.copy(plannerModel = model) }
            scheduleDraftWrite()
        }

        /** replyer 模型标识符变化。 */
        fun onReplyerModelChange(model: String) {
            updateModels { current -> current.copy(replyerModel = model) }
            scheduleDraftWrite()
        }

        /** Bot 资料表单的字段变化。 */
        fun onBotFieldChange(
            path: FieldPath,
            value: JsonElement,
        ) {
            val form: FormState = mutableState.value.bot.botForm ?: return
            updateBot { current -> current.copy(botForm = form.update(path, value), validationFailed = false) }
            scheduleDraftWrite()
        }

        /** 人格表单的字段变化。 */
        fun onPersonalityFieldChange(
            path: FieldPath,
            value: JsonElement,
        ) {
            val form: FormState = mutableState.value.bot.personalityForm ?: return
            updateBot { current -> current.copy(personalityForm = form.update(path, value), validationFailed = false) }
            scheduleDraftWrite()
        }

        /** 资料步骤的“下一步”：保存修改过的分区并前进；没有修改时直接前进。 */
        fun saveBot() {
            viewModelScope.launch { saveBotStep(confirmedBaseline = false) }
        }

        /** 资料步骤的“跳过”：不写入，直接进入下一步。 */
        fun skipBot() {
            viewModelScope.launch {
                deleteDrafts(TARGET_BOT, TARGET_PERSONALITY)
                advanceAfterBot()
            }
        }

        /** 模型步骤的“完成”：整份提交模型配置并完成首次配置。 */
        fun saveModels() {
            viewModelScope.launch { saveModelsStep(confirmedBaseline = false) }
        }

        /** 模型步骤的“跳过”：不写入，直接完成首次配置。 */
        fun skipModels() {
            viewModelScope.launch {
                deleteDrafts(TARGET_MODELS)
                completeSetup()
            }
        }

        /** 基线变化提示的“继续保存”。 */
        fun confirmDiff() {
            val action: PendingAction = pendingAction ?: return
            pendingAction = null
            updatePendingDiff(null)
            viewModelScope.launch {
                when (action) {
                    PendingAction.BotSave -> saveBotStep(confirmedBaseline = true)
                    PendingAction.ModelsSave -> saveModelsStep(confirmedBaseline = true)
                }
            }
        }

        /** 基线变化提示的“取消”。 */
        fun dismissDiff() {
            pendingAction = null
            updatePendingDiff(null)
        }

        /** 草稿差异提示的“保留草稿”。 */
        fun keepDraft() {
            val values: Map<String, JsonElement> = pendingDraftValues ?: return
            when (mutableState.value.step) {
                SetupStep.Bot -> {
                    val bot: FormState? = mutableState.value.bot.botForm
                    val personality: FormState? = mutableState.value.bot.personalityForm
                    updateBot { current ->
                        current.copy(
                            botForm = bot?.restoreDraft(values.filterKeys { key -> key.startsWith(BOT_PREFIX) }),
                            personalityForm = personality?.restoreDraft(values.filterKeys { key -> key.startsWith(PERSONALITY_PREFIX) }),
                        )
                    }
                }

                SetupStep.Models -> {
                    applyModelDraft(values)
                }

                SetupStep.Token -> {
                    Unit
                }
            }
            pendingDraftValues = null
            pendingDraftTargets = emptyList()
            mutableState.update { current -> current.copy(pendingDraft = null) }
            scheduleDraftWrite()
        }

        /** 草稿差异提示的“放弃草稿”。 */
        fun discardDraft() {
            val targets: List<String> = pendingDraftTargets
            pendingDraftValues = null
            pendingDraftTargets = emptyList()
            mutableState.update { current -> current.copy(pendingDraft = null) }
            viewModelScope.launch { deleteDrafts(*targets.toTypedArray()) }
        }

        /**
         * “已保存、运行时未生效”提示的确认。
         *
         * 服务端已写入配置但热重载失败时，先让用户看到提示，确认后再标记首次配置完成（docs/ARCHITECTURE.md §6.3 第 6 条）。
         */
        fun confirmSavedNotApplied() {
            if (!mutableState.value.models.savedNotApplied) {
                return
            }
            updateModels { current -> current.copy(savedNotApplied = false) }
            viewModelScope.launch { completeSetup() }
        }

        /** 重新读取当前步骤的内容。 */
        fun retry() {
            when (mutableState.value.step) {
                SetupStep.Bot -> {
                    botLoadStarted = false
                    loadBot()
                }

                SetupStep.Models -> {
                    modelsLoadStarted = false
                    loadModels()
                }

                SetupStep.Token -> {
                    Unit
                }
            }
        }

        /** 重新获取模型列表。 */
        fun refreshModels() {
            scheduleListFetch()
        }

        /** 关闭提交结果提示。 */
        fun dismissFeedback() {
            mutableState.update { current -> current.copy(submitState = SubmitState.Idle) }
        }

        /**
         * 立即写入草稿；Route 在进入后台与离开页面时调用。
         *
         * 写入在注入的应用级作用域中启动，ViewModel 清除后仍然执行。
         */
        fun flushDraft() {
            draftScope.launch { writeDrafts() }
        }

        private suspend fun onSession(session: SessionState) {
            val setup: SessionState.SetupRequired? = session as? SessionState.SetupRequired
            val profileId: ProfileId? = repository.currentProfileId()
            if (profileId != loadedProfileId) {
                loadedProfileId = profileId
                botLoadStarted = false
                modelsLoadStarted = false
            }
            val steps: List<SetupStep> = stepsOf(setup)
            val current: SetupWizardUiState = mutableState.value
            val nextStep: SetupStep =
                if (current.step in steps) current.step else steps.firstOrNull() ?: SetupStep.Token
            mutableState.update { state ->
                state.copy(
                    customTokenRequired = setup?.customTokenRequired ?: false,
                    firstSetup = setup?.firstSetup ?: false,
                    steps = steps,
                    step = nextStep,
                    completed = session is SessionState.Ready,
                )
            }
            if (setup != null) {
                ensureStepLoaded(nextStep)
            }
        }

        private fun stepsOf(setup: SessionState.SetupRequired?): List<SetupStep> {
            if (setup == null) {
                return emptyList()
            }
            return buildList {
                if (setup.customTokenRequired) {
                    add(SetupStep.Token)
                }
                if (setup.firstSetup) {
                    add(SetupStep.Bot)
                    add(SetupStep.Models)
                }
            }
        }

        private fun ensureStepLoaded(step: SetupStep) {
            when (step) {
                SetupStep.Token -> {
                    Unit
                }

                SetupStep.Bot -> {
                    if (!botLoadStarted) {
                        botLoadStarted = true
                        loadBot()
                    }
                }

                SetupStep.Models -> {
                    if (!modelsLoadStarted) {
                        modelsLoadStarted = true
                        loadModels()
                    }
                }
            }
        }

        private fun loadBot() {
            viewModelScope.launch {
                updateBot { current ->
                    current.copy(contentState = ContentState.Loading, validationFailed = false)
                }
                val schema: ConfigSchemaDto =
                    when (val result: ApiResult<ConfigSchemaDto> = repository.botSchema()) {
                        is ApiResult.Failure -> {
                            updateBot { current -> current.copy(contentState = ContentState.Failed(result.error)) }
                            return@launch
                        }

                        is ApiResult.Success -> {
                            result.value
                        }
                    }
                val config: JsonObject =
                    when (val result = repository.botConfig()) {
                        is ApiResult.Failure -> {
                            updateBot { current -> current.copy(contentState = ContentState.Failed(result.error)) }
                            return@launch
                        }

                        is ApiResult.Success -> {
                            result.value.config
                        }
                    }
                val botBaseline: JsonObject = config[BOT_SECTION].asObject()
                val personalityBaseline: JsonObject = config[PERSONALITY_SECTION].asObject()
                val language: String = schemaLanguage()
                var botForm: FormState =
                    FormState(
                        baseline = botBaseline,
                        fields = formFieldsOf(schema.nested[BOT_SECTION] ?: ConfigSchemaDto(), FieldPath(listOf(BOT_SECTION)), language),
                    )
                var personalityForm: FormState =
                    FormState(
                        baseline = personalityBaseline,
                        fields =
                            formFieldsOf(
                                schema.nested[PERSONALITY_SECTION] ?: ConfigSchemaDto(),
                                FieldPath(listOf(PERSONALITY_SECTION)),
                                language,
                            ),
                    )
                val profileId: ProfileId? = repository.currentProfileId()
                val draftValues: MutableMap<String, JsonElement> = mutableMapOf()
                val targets: MutableList<String> = mutableListOf()
                if (profileId != null) {
                    val botDraft: Draft? = draftStore.read(profileId, TARGET_BOT)
                    if (botDraft != null) {
                        if (botDraft.baselineFingerprint == botBaseline.fingerprint()) {
                            botForm = botForm.restoreDraft(botDraft.values)
                        } else {
                            draftValues.putAll(botDraft.values)
                            targets += TARGET_BOT
                        }
                    }
                    val personalityDraft: Draft? = draftStore.read(profileId, TARGET_PERSONALITY)
                    if (personalityDraft != null) {
                        if (personalityDraft.baselineFingerprint == personalityBaseline.fingerprint()) {
                            personalityForm = personalityForm.restoreDraft(personalityDraft.values)
                        } else {
                            draftValues.putAll(personalityDraft.values)
                            targets += TARGET_PERSONALITY
                        }
                    }
                }
                val entries: List<FieldDiff> =
                    buildList {
                        addAll(draftDiffEntries(form = botForm, values = draftValues.filterKeys { key -> key.startsWith(BOT_PREFIX) }))
                        addAll(
                            draftDiffEntries(
                                form = personalityForm,
                                values = draftValues.filterKeys { key -> key.startsWith(PERSONALITY_PREFIX) },
                            ),
                        )
                    }
                updateBot { current ->
                    current.copy(
                        contentState = ContentState.Content(Unit),
                        botForm = botForm,
                        personalityForm = personalityForm,
                    )
                }
                if (entries.isNotEmpty()) {
                    pendingDraftValues = draftValues
                    pendingDraftTargets = targets
                    mutableState.update { current -> current.copy(pendingDraft = DraftPromptUiState(entries = entries)) }
                }
            }
        }

        private fun loadModels() {
            viewModelScope.launch {
                updateModels { current ->
                    current.copy(contentState = ContentState.Loading, validationFailed = false)
                }
                val document: ModelConfigDocument =
                    when (val result: ApiResult<ModelConfigDocument> = repository.modelConfig()) {
                        is ApiResult.Failure -> {
                            updateModels { current -> current.copy(contentState = ContentState.Failed(result.error)) }
                            return@launch
                        }

                        is ApiResult.Success -> {
                            result.value
                        }
                    }
                modelBaseline = document
                modelBaselineJson = encodeDocument(document)
                val templates: List<ProviderTemplateUi> =
                    ProviderTemplates.all.map { template ->
                        ProviderTemplateUi(
                            id = template.id,
                            displayName = template.displayName,
                            providerName = template.providerName,
                            baseUrl = template.baseUrl,
                        )
                    }
                val defaultTemplate: ProviderTemplate? = ProviderTemplates.all.firstOrNull()
                val existingProviders: List<ProviderSummaryUi> =
                    document.apiProviders.map { provider ->
                        val auth: ProviderAuth = providerAuthOf(provider)
                        ProviderSummaryUi(
                            name = provider.name,
                            hasApiKey = provider.apiKey != null,
                            authType = auth.authType,
                            authHeaderName = auth.authHeaderName,
                            authHeaderPrefix = auth.authHeaderPrefix,
                            authQueryName = auth.authQueryName,
                        )
                    }
                val initialPlanner: String = taskModels(document = document, task = TASK_PLANNER).firstOrNull().orEmpty()
                val initialReplyer: String = taskModels(document = document, task = TASK_REPLYER).firstOrNull().orEmpty()
                updateModels { current ->
                    current.copy(
                        contentState = ContentState.Content(Unit),
                        templates = templates,
                        selectedTemplateId = defaultTemplate?.id,
                        providerName = defaultTemplate?.providerName.orEmpty(),
                        baseUrl = defaultTemplate?.baseUrl.orEmpty(),
                        existingProviders = existingProviders,
                        plannerModel = initialPlanner,
                        replyerModel = initialReplyer,
                        modelOptions = emptyList(),
                        manualModels = false,
                        listState = ModelListUiState.Idle,
                        savedNotApplied = false,
                    )
                }
                val profileId: ProfileId? = repository.currentProfileId()
                val draft: Draft? = profileId?.let { id -> draftStore.read(id, TARGET_MODELS) }
                if (draft != null) {
                    val currentFingerprint: String? = modelBaselineJson?.fingerprint()
                    if (draft.baselineFingerprint == currentFingerprint) {
                        applyModelDraft(draft.values)
                    } else {
                        pendingDraftValues = draft.values
                        pendingDraftTargets = listOf(TARGET_MODELS)
                        val entries: List<FieldDiff> = modelDraftDiffEntries(draft.values)
                        mutableState.update { current -> current.copy(pendingDraft = DraftPromptUiState(entries = entries)) }
                    }
                }
            }
        }

        private suspend fun saveBotStep(confirmedBaseline: Boolean) {
            val botForm: FormState = mutableState.value.bot.botForm ?: return
            val personalityForm: FormState = mutableState.value.bot.personalityForm ?: return
            if (botForm.hasLocalErrors() || personalityForm.hasLocalErrors()) {
                updateBot { current -> current.copy(validationFailed = true) }
                return
            }
            updateBot { current -> current.copy(validationFailed = false) }
            mutableState.update { current -> current.copy(submitState = SubmitState.Submitting) }
            if (!confirmedBaseline) {
                val latest: JsonObject =
                    when (val result = repository.botConfig()) {
                        is ApiResult.Failure -> {
                            mutableState.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                            return
                        }

                        is ApiResult.Success -> {
                            result.value.config
                        }
                    }
                val latestBot: JsonObject = latest[BOT_SECTION].asObject()
                val latestPersonality: JsonObject = latest[PERSONALITY_SECTION].asObject()
                if (latestBot.fingerprint() != botForm.baseline.fingerprint() ||
                    latestPersonality.fingerprint() != personalityForm.baseline.fingerprint()
                ) {
                    val rebasedBot: FormState = botForm.rebase(latestBot)
                    val rebasedPersonality: FormState = personalityForm.rebase(latestPersonality)
                    val entries: List<FieldDiff> = rebasedBot.diffEntries() + rebasedPersonality.diffEntries()
                    updateBot { current -> current.copy(botForm = rebasedBot, personalityForm = rebasedPersonality) }
                    pendingAction = PendingAction.BotSave
                    mutableState.update { current ->
                        current.copy(
                            submitState = SubmitState.Idle,
                            pendingDiff = DiffPromptUiState(entries = entries),
                        )
                    }
                    return
                }
            }
            val botSubmission: JsonObject = botForm.toSubmission().section(BOT_SECTION)
            val personalitySubmission: JsonObject = personalityForm.toSubmission().section(PERSONALITY_SECTION)
            if (botForm.modifiedPaths().isNotEmpty()) {
                val result: ApiResult<Unit> = repository.updateBotSection(BOT_SECTION, botSubmission)
                if (result is ApiResult.Failure) {
                    mutableState.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                    return
                }
            }
            if (personalityForm.modifiedPaths().isNotEmpty()) {
                val result: ApiResult<Unit> = repository.updateBotSection(PERSONALITY_SECTION, personalitySubmission)
                if (result is ApiResult.Failure) {
                    mutableState.update { current -> current.copy(submitState = SubmitState.Failed(result.error)) }
                    return
                }
            }
            val verifyResult = repository.botConfig()
            val verified: JsonObject =
                when (verifyResult) {
                    is ApiResult.Failure -> {
                        mutableState.update { current -> current.copy(submitState = SubmitState.Failed(verifyResult.error)) }
                        return
                    }

                    is ApiResult.Success -> {
                        verifyResult.value.config
                    }
                }
            val botOk: Boolean = containsSubmitted(actual = verified[BOT_SECTION] ?: JsonObject(emptyMap()), submitted = botSubmission)
            val personalityOk: Boolean =
                containsSubmitted(
                    actual = verified[PERSONALITY_SECTION] ?: JsonObject(emptyMap()),
                    submitted = personalitySubmission,
                )
            if (!botOk || !personalityOk) {
                mutableState.update { current ->
                    current.copy(submitState = SubmitState.Failed(contractFailure(BOT_CONFIG_SUMMARY, "保存后读取的主配置与提交不一致")))
                }
                return
            }
            deleteDrafts(TARGET_BOT, TARGET_PERSONALITY)
            mutableState.update { current -> current.copy(submitState = SubmitState.Idle) }
            advanceAfterBot()
        }

        private suspend fun saveModelsStep(confirmedBaseline: Boolean) {
            val current: ModelsStepUiState = mutableState.value.models
            val template: ProviderTemplate? = ProviderTemplates.byId(current.selectedTemplateId.orEmpty())
            val providerName: String = current.providerName.trim()
            val baseUrl: String = current.baseUrl.trim()
            val planner: String = current.plannerModel.trim()
            val replyer: String = current.replyerModel.trim()
            val validationFailed: Boolean =
                template == null ||
                    providerName.isEmpty() ||
                    baseUrl.isEmpty() ||
                    planner.isEmpty() ||
                    replyer.isEmpty() ||
                    (
                        !current.manualModels && current.modelOptions.isNotEmpty() &&
                            (planner !in current.modelOptions || replyer !in current.modelOptions)
                    )
            if (validationFailed) {
                updateModels { state -> state.copy(validationFailed = true) }
                return
            }
            updateModels { state -> state.copy(validationFailed = false) }
            val selectedTemplate: ProviderTemplate = template
            val baseline: ModelConfigDocument = modelBaseline ?: return
            mutableState.update { state -> state.copy(submitState = SubmitState.Submitting) }
            val latest: ModelConfigDocument =
                when (val result: ApiResult<ModelConfigDocument> = repository.modelConfig()) {
                    is ApiResult.Failure -> {
                        mutableState.update { state -> state.copy(submitState = SubmitState.Failed(result.error)) }
                        return
                    }

                    is ApiResult.Success -> {
                        result.value
                    }
                }
            if (!confirmedBaseline && latest != baseline) {
                pendingAction = PendingAction.ModelsSave
                mutableState.update { state ->
                    state.copy(
                        submitState = SubmitState.Idle,
                        pendingDiff =
                            DiffPromptUiState(
                                entries =
                                    modelConfigDiffEntries(baseline = baseline, latest = latest),
                            ),
                    )
                }
                return
            }
            val existingProvider: ApiProviderEntry? = latest.apiProviders.firstOrNull { provider -> provider.name == providerName }
            val apiKey: Secret? = providerApiKeyInput ?: existingProvider?.apiKey
            val document: ModelConfigDocument =
                applySetupEdits(
                    base = latest,
                    providerName = providerName,
                    baseUrl = baseUrl,
                    clientType = selectedTemplate.clientType,
                    apiKey = apiKey,
                    plannerModel = planner,
                    replyerModel = replyer,
                )
            val submitResult: ApiResult<Unit> = repository.updateModelConfig(document)
            if (submitResult is ApiResult.Failure) {
                val error: ApiError = submitResult.error
                if (error is ApiError.Http && error.status == HTTP_INTERNAL_ERROR) {
                    val reloaded: ModelConfigDocument? =
                        reloadConsistentModelConfig(submitted = document, providerName = providerName)
                    if (reloaded != null) {
                        modelBaseline = reloaded
                        modelBaselineJson = encodeDocument(reloaded)
                        updateModels { state -> state.copy(savedNotApplied = true) }
                        deleteDrafts(TARGET_MODELS)
                        mutableState.update { state -> state.copy(submitState = SubmitState.Idle) }
                        return
                    }
                }
                mutableState.update { state -> state.copy(submitState = SubmitState.Failed(error)) }
                return
            }
            val verified: Boolean = verifyModelDocument(submitted = document)
            if (!verified) {
                mutableState.update { state ->
                    state.copy(submitState = SubmitState.Failed(contractFailure(MODEL_CONFIG_SUMMARY, "保存后读取的模型配置与提交不一致")))
                }
                return
            }
            deleteDrafts(TARGET_MODELS)
            completeSetup()
        }

        private suspend fun completeSetup() {
            mutableState.update { state -> state.copy(submitState = SubmitState.Submitting) }
            when (val result: ApiResult<Unit> = maintenance.completeSetupWizard()) {
                is ApiResult.Success -> {
                    mutableState.update { state -> state.copy(submitState = SubmitState.Idle) }
                }

                is ApiResult.Failure -> {
                    mutableState.update { state -> state.copy(submitState = SubmitState.Failed(result.error)) }
                }
            }
        }

        private suspend fun advanceAfterBot() {
            val nextStep: SetupStep? = mutableState.value.steps.firstOrNull { step -> step == SetupStep.Models }
            if (nextStep == null) {
                completeSetup()
                return
            }
            mutableState.update { state -> state.copy(step = SetupStep.Models, submitState = SubmitState.Idle) }
            ensureStepLoaded(SetupStep.Models)
        }

        private suspend fun verifyModelDocument(submitted: ModelConfigDocument): Boolean {
            val read: ApiResult<ModelConfigDocument> = repository.modelConfig()
            val document: ModelConfigDocument = (read as? ApiResult.Success)?.value ?: return false
            val submittedJson: JsonObject = encodeDocument(submitted)
            val readJson: JsonObject = encodeDocument(document)
            return containsSubmitted(actual = readJson, submitted = submittedJson)
        }

        /**
         * 热重载失败后重新读取；提交的提供商与全部提交模型项都与提交一致时返回重新读取的配置。
         *
         * 调用方用返回值更新模型基线，用户再次保存时不会按旧基线比较（docs/ARCHITECTURE.md §6.3 第 6 条）。
         */
        private suspend fun reloadConsistentModelConfig(
            submitted: ModelConfigDocument,
            providerName: String,
        ): ModelConfigDocument? {
            val read: ApiResult<ModelConfigDocument> = repository.modelConfig()
            val document: ModelConfigDocument = (read as? ApiResult.Success)?.value ?: return null
            val expected: ApiProviderEntry =
                submitted.apiProviders.firstOrNull { candidate -> candidate.name == providerName } ?: return null
            val provider: ApiProviderEntry =
                document.apiProviders.firstOrNull { candidate -> candidate.name == providerName } ?: return null
            if (provider.baseUrl != expected.baseUrl || provider.clientType != expected.clientType) {
                return null
            }
            val submittedModels: List<JsonElement> = submitted.rest[MODELS].asArray()
            val readModels: List<JsonElement> = document.rest[MODELS].asArray()
            val allModelsMatch: Boolean =
                submittedModels.all { submittedModel ->
                    val name: String = submittedModel.modelName() ?: return@all false
                    readModels.any { candidate -> candidate.modelName() == name && candidate == submittedModel }
                }
            return document.takeIf { allModelsMatch }
        }

        private fun scheduleListFetch() {
            val current: ModelsStepUiState = mutableState.value.models
            val template: ProviderTemplate = ProviderTemplates.byId(current.selectedTemplateId.orEmpty()) ?: return
            val providerName: String = current.providerName.trim()
            val baseUrl: String = current.baseUrl.trim()
            val existing: ApiProviderEntry? = modelBaseline?.apiProviders?.firstOrNull { provider -> provider.name == providerName }
            val auth: ProviderAuth =
                existing?.let(::providerAuthOf) ?: ProviderAuth(
                    authType = template.authType,
                    authHeaderName = template.authHeaderName,
                    authHeaderPrefix = template.authHeaderPrefix,
                    authQueryName = template.authQueryName,
                )
            val apiKey: Secret? = providerApiKeyInput ?: existing?.apiKey
            if (baseUrl.isEmpty() || (apiKey == null && auth.authType != AUTH_TYPE_NONE)) {
                return
            }
            listFetchJob?.cancel()
            listFetchJob =
                viewModelScope.launch {
                    delay(MODEL_LIST_DEBOUNCE_MILLIS)
                    updateModels { state -> state.copy(listState = ModelListUiState.Loading) }
                    val result: ApiResult<List<String>> =
                        when (
                            val models: ApiResult<List<ModelEntryDto>> =
                                repository.listModels(
                                    template = template,
                                    baseUrl = baseUrl,
                                    apiKey = apiKey,
                                    authType = auth.authType,
                                    authHeaderName = auth.authHeaderName,
                                    authHeaderPrefix = auth.authHeaderPrefix,
                                    authQueryName = auth.authQueryName,
                                )
                        ) {
                            is ApiResult.Success -> {
                                ApiResult.Success(models.value.map { entry -> entry.id })
                            }

                            is ApiResult.Failure -> {
                                ApiResult.Failure(models.error)
                            }
                        }
                    when (result) {
                        is ApiResult.Success -> {
                            updateModels { state ->
                                state.copy(
                                    listState = ModelListUiState.Loaded(count = result.value.size),
                                    modelOptions = result.value,
                                    manualModels = false,
                                    plannerModel = state.plannerModel.ifEmpty { result.value.firstOrNull().orEmpty() },
                                    replyerModel = state.replyerModel.ifEmpty { result.value.firstOrNull().orEmpty() },
                                )
                            }
                        }

                        is ApiResult.Failure -> {
                            updateModels { state ->
                                state.copy(
                                    listState = ModelListUiState.Failed(),
                                    manualModels = true,
                                    modelOptions = emptyList(),
                                )
                            }
                        }
                    }
                }
        }

        private fun scheduleDraftWrite() {
            draftDebounceJob?.cancel()
            draftDebounceJob =
                viewModelScope.launch {
                    delay(DRAFT_DEBOUNCE_MILLIS)
                    writeDrafts()
                }
        }

        private suspend fun writeDrafts() {
            val profileId: ProfileId = repository.currentProfileId() ?: return
            val current: SetupWizardUiState = mutableState.value
            when (current.step) {
                SetupStep.Token -> Unit
                SetupStep.Bot -> writeBotDrafts(profileId = profileId, state = current.bot)
                SetupStep.Models -> writeModelsDraft(profileId = profileId, state = current.models)
            }
        }

        private suspend fun writeBotDrafts(
            profileId: ProfileId,
            state: BotStepUiState,
        ) {
            val botForm: FormState? = state.botForm
            val personalityForm: FormState? = state.personalityForm
            if (botForm != null) {
                writeDraft(
                    profileId = profileId,
                    target = TARGET_BOT,
                    form = botForm,
                )
            }
            if (personalityForm != null) {
                writeDraft(
                    profileId = profileId,
                    target = TARGET_PERSONALITY,
                    form = personalityForm,
                )
            }
        }

        private suspend fun writeDraft(
            profileId: ProfileId,
            target: String,
            form: FormState,
        ) {
            val modified: List<FieldPath> = form.modifiedPaths()
            if (modified.isEmpty()) {
                draftStore.delete(profileId, target)
                return
            }
            val values: Map<String, JsonElement> =
                modified
                    .mapNotNull { path ->
                        val field = form.fields.firstOrNull { candidate -> candidate.path == path }
                        if (field == null || field.control is FormControl.Password) {
                            null
                        } else {
                            path.toString() to (form.currentValue(path) ?: return@mapNotNull null)
                        }
                    }.toMap()
            draftStore.write(
                Draft(
                    profileId = profileId,
                    target = target,
                    baselineFingerprint = form.baseline.fingerprint(),
                    values = values,
                    updatedAt = Instant.now(),
                ),
            )
        }

        private suspend fun writeModelsDraft(
            profileId: ProfileId,
            state: ModelsStepUiState,
        ) {
            val values: Map<String, JsonElement> =
                buildMap {
                    state.selectedTemplateId?.let { id -> put(KEY_TEMPLATE, JsonPrimitive(id)) }
                    if (state.providerName.isNotEmpty()) {
                        put(KEY_PROVIDER_NAME, JsonPrimitive(state.providerName))
                    }
                    if (state.baseUrl.isNotEmpty()) {
                        put(KEY_BASE_URL, JsonPrimitive(state.baseUrl))
                    }
                    if (state.plannerModel.isNotEmpty()) {
                        put(KEY_PLANNER, JsonPrimitive(state.plannerModel))
                    }
                    if (state.replyerModel.isNotEmpty()) {
                        put(KEY_REPLYER, JsonPrimitive(state.replyerModel))
                    }
                }
            if (values.isEmpty()) {
                draftStore.delete(profileId, TARGET_MODELS)
                return
            }
            draftStore.write(
                Draft(
                    profileId = profileId,
                    target = TARGET_MODELS,
                    baselineFingerprint = modelBaselineJson?.fingerprint().orEmpty(),
                    values = values,
                    updatedAt = Instant.now(),
                ),
            )
        }

        private suspend fun deleteDrafts(vararg targets: String) {
            val profileId: ProfileId = repository.currentProfileId() ?: return
            targets.forEach { target ->
                try {
                    draftStore.delete(profileId, target)
                } catch (_: IOException) {
                    // 草稿清理失败不阻断向导的推进。
                }
            }
        }

        private fun applyModelDraft(values: Map<String, JsonElement>) {
            updateModels { state ->
                state.copy(
                    selectedTemplateId = values[KEY_TEMPLATE]?.textValue()?.takeIf { it.isNotEmpty() } ?: state.selectedTemplateId,
                    providerName = values[KEY_PROVIDER_NAME]?.textValue() ?: state.providerName,
                    baseUrl = values[KEY_BASE_URL]?.textValue() ?: state.baseUrl,
                    plannerModel = values[KEY_PLANNER]?.textValue() ?: state.plannerModel,
                    replyerModel = values[KEY_REPLYER]?.textValue() ?: state.replyerModel,
                )
            }
        }

        private fun draftDiffEntries(
            form: FormState,
            values: Map<String, JsonElement>,
        ): List<FieldDiff> =
            values.mapNotNull { (key, draftValue) ->
                val path: FieldPath = pathOf(key) ?: return@mapNotNull null
                val field = form.fields.firstOrNull { candidate -> candidate.path == path } ?: return@mapNotNull null
                if (field.control is FormControl.Password) {
                    return@mapNotNull null
                }
                val currentValue: JsonElement? = form.currentValue(path)
                if (currentValue == draftValue) {
                    null
                } else {
                    FieldDiff(path = path, label = field.label, baseline = currentValue, current = draftValue)
                }
            }

        private fun modelDraftDiffEntries(values: Map<String, JsonElement>): List<FieldDiff> {
            val state: ModelsStepUiState = mutableState.value.models
            val currentValues: Map<String, String> =
                mapOf(
                    KEY_TEMPLATE to state.selectedTemplateId.orEmpty(),
                    KEY_PROVIDER_NAME to state.providerName,
                    KEY_BASE_URL to state.baseUrl,
                    KEY_PLANNER to state.plannerModel,
                    KEY_REPLYER to state.replyerModel,
                )
            return values.mapNotNull { (key, draftValue) ->
                val draftText: String = draftValue.textValue()
                val currentText: String = currentValues[key].orEmpty()
                if (draftText == currentText) {
                    null
                } else {
                    FieldDiff(
                        path = FieldPath(listOf(key)),
                        label = "",
                        baseline = JsonPrimitive(currentText),
                        current = JsonPrimitive(draftText),
                        labelRes = modelDraftLabelRes(key),
                    )
                }
            }
        }

        private fun modelDraftLabelRes(key: String): Int? =
            when (key) {
                KEY_TEMPLATE -> R.string.connection_setup_diff_label_template
                KEY_PROVIDER_NAME -> R.string.connection_setup_diff_label_provider_name
                KEY_BASE_URL -> R.string.connection_setup_diff_label_base_url
                KEY_PLANNER -> R.string.connection_setup_diff_label_planner_model
                KEY_REPLYER -> R.string.connection_setup_diff_label_replyer_model
                else -> null
            }

        private fun modelConfigDiffEntries(
            baseline: ModelConfigDocument,
            latest: ModelConfigDocument,
        ): List<FieldDiff> {
            val entries: MutableList<FieldDiff> = mutableListOf()
            val baselineProviders: Set<String> = baseline.apiProviders.map { provider -> provider.name }.toSet()
            val latestProviders: Set<String> = latest.apiProviders.map { provider -> provider.name }.toSet()
            if (baselineProviders != latestProviders) {
                entries +=
                    FieldDiff(
                        path = FieldPath(listOf("api_providers")),
                        label = "",
                        labelRes = R.string.connection_setup_diff_label_provider_list,
                        baseline = JsonPrimitive(baselineProviders.sorted().joinToString(separator = "、")),
                        current = JsonPrimitive(latestProviders.sorted().joinToString(separator = "、")),
                    )
            }
            val baselineModels: List<String> = baseline.rest[MODELS].asArray().mapNotNull { element -> element.modelName() }
            val latestModels: List<String> = latest.rest[MODELS].asArray().mapNotNull { element -> element.modelName() }
            if (baselineModels != latestModels) {
                entries +=
                    FieldDiff(
                        path = FieldPath(listOf("models")),
                        label = "",
                        labelRes = R.string.connection_setup_diff_label_model_list,
                        baseline = JsonPrimitive(baselineModels.joinToString(separator = "、")),
                        current = JsonPrimitive(latestModels.joinToString(separator = "、")),
                    )
            }
            if (baseline.rest[MODEL_TASK_CONFIG] != latest.rest[MODEL_TASK_CONFIG]) {
                entries +=
                    FieldDiff(
                        path = FieldPath(listOf("model_task_config")),
                        label = "",
                        labelRes = R.string.connection_setup_diff_label_task_config,
                        baseline = baseline.rest[MODEL_TASK_CONFIG],
                        current = latest.rest[MODEL_TASK_CONFIG],
                    )
            }
            if (entries.isEmpty() && baseline != latest) {
                entries +=
                    FieldDiff(
                        path = FieldPath(listOf("config")),
                        label = "",
                        labelRes = R.string.connection_setup_diff_label_model_config,
                        baseline = null,
                        current = null,
                        changedOnly = true,
                    )
            }
            return entries
        }

        private fun updatePendingDiff(prompt: DiffPromptUiState?) {
            mutableState.update { current -> current.copy(pendingDiff = prompt) }
        }

        private fun updateToken(transform: (TokenStepUiState) -> TokenStepUiState) {
            mutableState.update { current -> current.copy(token = transform(current.token)) }
        }

        private fun updateBot(transform: (BotStepUiState) -> BotStepUiState) {
            mutableState.update { current -> current.copy(bot = transform(current.bot)) }
        }

        private fun updateModels(transform: (ModelsStepUiState) -> ModelsStepUiState) {
            mutableState.update { current -> current.copy(models = transform(current.models)) }
        }

        private fun contractFailure(
            summary: RequestSummary,
            reason: String,
        ): ApiError = ApiError.Contract(summary, reason)

        private fun schemaLanguage(): String = Locale.getDefault().toLanguageTag().replace('-', '_')

        private fun encodeDocument(document: ModelConfigDocument): JsonObject =
            ContractJson.parseToJsonElement(ContractJson.encodeToString(ModelConfigDocument.serializer(), document)).jsonObject

        private fun pathOf(key: String): FieldPath? =
            try {
                FieldPath.parse(key)
            } catch (_: IllegalArgumentException) {
                null
            }

        private fun JsonElement?.asObject(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())

        private fun JsonElement?.asArray(): JsonArray = this as? JsonArray ?: JsonArray(emptyList())

        private fun JsonObject.section(section: String): JsonObject = this[section].asObject()

        private fun taskModels(
            document: ModelConfigDocument,
            task: String,
        ): List<String> {
            val tasks: JsonObject = document.rest[MODEL_TASK_CONFIG].asObject()
            val config: JsonObject = tasks[task].asObject()
            return config[MODEL_LIST].asArray().mapNotNull { element -> (element as? JsonPrimitive)?.content }
        }

        private fun JsonElement.modelName(): String? =
            (this as? JsonObject)?.get(NAME)?.let { element -> (element as? JsonPrimitive)?.content }

        private sealed interface PendingAction {
            data object BotSave : PendingAction

            data object ModelsSave : PendingAction
        }

        private companion object {
            private const val BOT_SECTION: String = "bot"
            private const val PERSONALITY_SECTION: String = "personality"
            private const val BOT_PREFIX: String = "bot."
            private const val PERSONALITY_PREFIX: String = "personality."
            private const val TARGET_BOT: String = "setup/bot"
            private const val TARGET_PERSONALITY: String = "setup/personality"
            private const val TARGET_MODELS: String = "setup/models"
            private const val DRAFT_DEBOUNCE_MILLIS: Long = 1_000L
            private const val MODEL_LIST_DEBOUNCE_MILLIS: Long = 600L
            private const val HTTP_INTERNAL_ERROR: Int = 500
            private const val AUTH_TYPE_NONE: String = "none"
            private const val MODELS: String = "models"
            private const val MODEL_TASK_CONFIG: String = "model_task_config"
            private const val MODEL_LIST: String = "model_list"
            private const val NAME: String = "name"
            private const val TASK_PLANNER: String = "planner"
            private const val TASK_REPLYER: String = "replyer"
            private const val KEY_TEMPLATE: String = "template"
            private const val KEY_PROVIDER_NAME: String = "provider_name"
            private const val KEY_BASE_URL: String = "base_url"
            private const val KEY_PLANNER: String = "planner"
            private const val KEY_REPLYER: String = "replyer"
            private val BOT_CONFIG_SUMMARY: RequestSummary =
                RequestSummary(method = "GET", pathTemplate = "/api/webui/config/bot")
            private val MODEL_CONFIG_SUMMARY: RequestSummary =
                RequestSummary(method = "GET", pathTemplate = "/api/webui/config/model")
            private val TOKEN_UPDATE_SUMMARY: RequestSummary =
                RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/update")
        }
    }
