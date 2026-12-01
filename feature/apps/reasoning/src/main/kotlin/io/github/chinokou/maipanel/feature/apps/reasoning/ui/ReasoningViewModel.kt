package io.github.chinokou.maipanel.feature.apps.reasoning.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningImageEndpoint
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfig
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayToolDef
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedStructuredPrompt
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.PromptRecordTarget
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRepository
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayRunOutcome
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayToolMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.util.UUID
import javax.inject.Inject

/**
 * 推理过程应用视图模型（docs/ARCHITECTURE.md §11.1）。
 *
 * 负责 5 组推理阶段目录、按会话/动作/关键词分页检索、单次 LLM 请求结构化与 HTML 快照查看、
 * 工具调用正反追踪、昵称匿名化导出以及串行批量重放。
 */
@HiltViewModel
public class ReasoningViewModel
    @Inject
    constructor(
        private val profileStore: ProfileStore,
        private val configStore: AppReasoningConfigStore,
        private val reasoningRepository: ReasoningRepository,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val recordsStateFlow: MutableStateFlow<ReasoningRecordsUiState> = MutableStateFlow(ReasoningRecordsUiState())
        private val replayStateFlow: MutableStateFlow<ReasoningReplayUiState> = MutableStateFlow(ReasoningReplayUiState())
        private val feedbackFlow: MutableStateFlow<ReasoningFeedbackUi?> = MutableStateFlow(null)
        private val lightboxFlow: MutableStateFlow<ReasoningLightboxUi?> = MutableStateFlow(null)

        private var replayJob: Job? = null
        private var lastLoadedProfileId: ProfileId? = null

        private val currentProfileFlow: Flow<BackendProfile?> =
            combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                currentId?.let { id -> profiles.firstOrNull { it.id == id } }
            }.distinctUntilChanged()

        public val state: StateFlow<ReasoningUiState> =
            combine(
                currentProfileFlow,
                configStore.config.distinctUntilChanged(),
                combine(recordsStateFlow, replayStateFlow, feedbackFlow, lightboxFlow) { r, rep, fb, lb ->
                    RecordsAndOverlays(r, rep, fb, lb)
                },
            ) { profile, config, recOverlay ->
                ReasoningUiState(
                    hasActiveProfile = profile != null,
                    profileId = profile?.id,
                    profileDisplayName = profile?.displayName.orEmpty(),
                    config = config,
                    records = recOverlay.records,
                    replay = recOverlay.replay,
                    feedback = recOverlay.feedback,
                    lightbox = recOverlay.lightbox,
                )
            }.flowOn(dispatchers.default)
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = ReasoningUiState(),
                )

        init {
            viewModelScope.launch(dispatchers.io) {
                combine(currentProfileFlow, reasoningRepository.readyProfileId) { profile, readyId ->
                    profile?.takeIf { it.id == readyId }
                }.distinctUntilChanged().collectLatest { profile ->
                    if (profile == null) {
                        lastLoadedProfileId = null
                        replayJob?.cancel()
                        recordsStateFlow.value = ReasoningRecordsUiState()
                        replayStateFlow.value = ReasoningReplayUiState()
                    } else if (profile.id != lastLoadedProfileId) {
                        val switchedFromPrevious: Boolean = lastLoadedProfileId != null
                        lastLoadedProfileId = profile.id
                        if (switchedFromPrevious) {
                            replayJob?.cancel()
                            recordsStateFlow.value = ReasoningRecordsUiState()
                            replayStateFlow.value = ReasoningReplayUiState()
                        }
                        loadReasoningStagesNow()
                    }
                }
            }
        }

        /** 处理外部直达参数（支持来自麦麦聊天的单条请求直达及返回原会话记忆）。 */
        public fun applyLaunchArgs(
            stage: String?,
            sessionId: String?,
            stem: String?,
            returnToApp: String? = null,
            returnSessionId: String? = null,
            returnTabId: String? = null,
        ) {
            val cleanStage: String = stage?.trim().orEmpty()
            val cleanSession: String = sessionId?.trim().orEmpty()
            val cleanStem: String = stem?.trim().orEmpty()
            val returnTarget: ReasoningReturnTarget? =
                returnToApp?.trim()?.takeIf(String::isNotEmpty)?.let { appId ->
                    ReasoningReturnTarget(
                        appId = appId,
                        sessionId = returnSessionId?.trim()?.takeIf(String::isNotEmpty),
                        tabId = returnTabId?.trim()?.takeIf(String::isNotEmpty),
                    )
                }
            if (cleanStage.isNotEmpty() && cleanSession.isNotEmpty() && cleanStem.isNotEmpty()) {
                jumpToPromptRecord(
                    target = PromptRecordTarget(stage = cleanStage, session = cleanSession, stem = cleanStem),
                    returnTarget = returnTarget,
                )
            } else if (cleanStage.isNotEmpty()) {
                openStageFiles(
                    stage = cleanStage,
                    session = cleanSession.ifBlank { "auto" },
                    returnTarget = returnTarget,
                )
            } else if (returnTarget != null) {
                recordsStateFlow.update { it.copy(returnTarget = returnTarget) }
            }
        }

        /** 构造返回来源应用原会话的目的地，并清除本次跨应用返回标记。 */
        public fun buildReturnDestination(): AppDestination? {
            val target: ReasoningReturnTarget = recordsStateFlow.value.returnTarget ?: return null
            recordsStateFlow.update { it.copy(returnTarget = null) }
            val args: Map<String, String> =
                buildMap {
                    target.tabId?.takeIf(String::isNotBlank)?.let { put(AppLaunchKeys.TAB_ID, it) }
                    target.sessionId?.takeIf(String::isNotBlank)?.let { put(AppLaunchKeys.SESSION_ID, it) }
                }
            return AppDestination(appId = target.appId, args = args)
        }

        /** 根据当前所处子页面刷新对应数据。 */
        public fun refreshCurrentPage() {
            val current: ReasoningRecordsUiState = recordsStateFlow.value
            when (current.subPage) {
                ReasoningSubPage.StageCatalog -> {
                    loadReasoningStages()
                }

                ReasoningSubPage.FileBrowser -> {
                    fetchFilesPage(page = current.page)
                }

                ReasoningSubPage.FileDetail -> {
                    current.selectedRecord?.let { selectRecord(it, openDetailPage = false) }
                }

                ReasoningSubPage.ReplayWorkbench -> {}
            }
        }

        public fun loadReasoningStages() {
            if (reasoningRepository.readyProfileId.value == null) return
            viewModelScope.launch(dispatchers.io) {
                loadReasoningStagesNow()
            }
        }

        private suspend fun loadReasoningStagesNow() {
            recordsStateFlow.update { it.copy(loadingStages = true) }
            try {
                when (val res = reasoningRepository.loadStages()) {
                    is ApiResult.Success -> {
                        val groups = ReasoningSchemaParser.buildStageGroups(res.value)
                        recordsStateFlow.update { it.copy(loadingStages = false, stageGroups = groups) }
                    }

                    is ApiResult.Failure -> {
                        recordsStateFlow.update { it.copy(loadingStages = false) }
                        showError(res.error)
                    }
                }
            } finally {
                recordsStateFlow.update { it.copy(loadingStages = false) }
            }
        }

        public fun clearReasoningStage(stage: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = reasoningRepository.deleteStage(stage)) {
                    is ApiResult.Success -> {
                        showInfo("已清空阶段「${ReasoningSchemaParser.formatStageName(stage)}」，共删除 ${res.value} 个文件")
                        loadReasoningStages()
                    }

                    is ApiResult.Failure -> {
                        showError(res.error)
                    }
                }
            }
        }

        public fun openStageFiles(
            stage: String,
            session: String = "auto",
            targetStem: String? = null,
            returnTarget: ReasoningReturnTarget? = null,
        ) {
            recordsStateFlow.update {
                it.copy(
                    subPage = ReasoningSubPage.FileBrowser,
                    returnTarget = returnTarget ?: it.returnTarget,
                    selectedStage = stage,
                    selectedStageLabel = ReasoningSchemaParser.formatStageName(stage),
                    selectedSession = session,
                    page = 1,
                    loadingFiles = true,
                    selectedRecord = null,
                    parsedPrompt = null,
                )
            }
            fetchFilesPage(page = 1, targetStem = targetStem, autoOpenStem = targetStem)
        }

        public fun updateRecordFilters(
            session: String = recordsStateFlow.value.selectedSession,
            action: String = recordsStateFlow.value.actionFilter,
            search: String = recordsStateFlow.value.searchQuery,
        ) {
            recordsStateFlow.update {
                it.copy(selectedSession = session, actionFilter = action, searchQuery = search, page = 1)
            }
            fetchFilesPage(page = 1)
        }

        public fun updatePageSize(pageSize: Int) {
            val clamped: Int = pageSize.coerceIn(10, 200)
            if (recordsStateFlow.value.pageSize == clamped) return
            recordsStateFlow.update { it.copy(pageSize = clamped, page = 1) }
            fetchFilesPage(page = 1)
        }

        public fun goToRecordsPage(page: Int) {
            val safe: Int = page.coerceAtLeast(1)
            recordsStateFlow.update { it.copy(page = safe) }
            fetchFilesPage(page = safe)
        }

        public fun selectRecord(
            record: ReasoningRecordSummary,
            openDetailPage: Boolean = true,
        ) {
            recordsStateFlow.update {
                it.copy(
                    subPage = if (openDetailPage) ReasoningSubPage.FileDetail else it.subPage,
                    selectedRecord = record,
                    detailTab = ReasoningDetailTab.Overview,
                    loadingDetail = true,
                    parsedPrompt = null,
                    detailPromptTokens = null,
                    detailCompletionTokens = null,
                    detailTotalTokens = null,
                    detailCacheHitTokens = null,
                    detailCacheMissTokens = null,
                    messageAvatars = emptyMap(),
                    plainTextContent = null,
                    htmlSnapshotContent = null,
                    loadingHtml = false,
                    toolCallTargets = emptyMap(),
                    sourceRecordTarget = null,
                    detailError = null,
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val jsonPath: String? = record.jsonPath
                if (!jsonPath.isNullOrBlank()) {
                    when (val fileRes = reasoningRepository.loadFile(jsonPath)) {
                        is ApiResult.Success -> {
                            var parsed: ParsedStructuredPrompt? = ReasoningSchemaParser.parseStructuredPrompt(fileRes.value.content)
                            val extras: List<String> = record.relatedJsonPaths.filter { it != jsonPath }
                            if (parsed != null && extras.isNotEmpty()) {
                                val extraJsons: List<String> =
                                    coroutineScope {
                                        extras
                                            .map { path ->
                                                async {
                                                    when (val r = reasoningRepository.loadFile(path)) {
                                                        is ApiResult.Success -> r.value.content
                                                        is ApiResult.Failure -> null
                                                    }
                                                }
                                            }.awaitAll()
                                            .filterNotNull()
                                    }
                                parsed = ReasoningSchemaParser.mergeJargonLearningPayloads(parsed, extraJsons)
                            }
                            val resolvedPromptTokens: Int? = parsed?.promptTokens ?: fileRes.value.promptTokens ?: record.promptTokens
                            val resolvedCompletionTokens: Int? =
                                parsed?.completionTokens ?: fileRes.value.completionTokens ?: record.completionTokens
                            val resolvedTotalTokens: Int? = parsed?.totalTokens ?: fileRes.value.totalTokens ?: record.totalTokens
                            recordsStateFlow.update {
                                it.copy(
                                    loadingDetail = false,
                                    parsedPrompt = parsed,
                                    detailPromptTokens = resolvedPromptTokens,
                                    detailCompletionTokens = resolvedCompletionTokens,
                                    detailTotalTokens = resolvedTotalTokens,
                                    detailCacheHitTokens = parsed?.cacheHitTokens,
                                    detailCacheMissTokens = parsed?.cacheMissTokens,
                                    messageAvatars = fileRes.value.messageAvatars,
                                )
                            }
                            if (parsed != null) {
                                resolveBidirectionalToolLinks(record = record, prompt = parsed)
                            }
                        }

                        is ApiResult.Failure -> {
                            recordsStateFlow.update { it.copy(loadingDetail = false, detailError = errorSummary(fileRes.error)) }
                        }
                    }
                } else if (!record.textPath.isNullOrBlank()) {
                    when (val textRes = reasoningRepository.loadFile(record.textPath)) {
                        is ApiResult.Success -> {
                            recordsStateFlow.update {
                                it.copy(
                                    loadingDetail = false,
                                    detailTab = ReasoningDetailTab.PlainText,
                                    plainTextContent = textRes.value.content,
                                    detailPromptTokens = textRes.value.promptTokens ?: record.promptTokens,
                                    detailCompletionTokens = textRes.value.completionTokens ?: record.completionTokens,
                                    detailTotalTokens = textRes.value.totalTokens ?: record.totalTokens,
                                )
                            }
                        }

                        is ApiResult.Failure -> {
                            recordsStateFlow.update { it.copy(loadingDetail = false, detailError = errorSummary(textRes.error)) }
                        }
                    }
                } else if (!record.htmlPath.isNullOrBlank()) {
                    recordsStateFlow.update {
                        it.copy(
                            loadingDetail = false,
                            detailTab = ReasoningDetailTab.HtmlSnapshot,
                            detailPromptTokens = record.promptTokens,
                            detailCompletionTokens = record.completionTokens,
                            detailTotalTokens = record.totalTokens,
                            loadingHtml = true,
                        )
                    }
                    loadHtmlContentIntoState(record.htmlPath)
                } else {
                    recordsStateFlow.update { it.copy(loadingDetail = false, detailError = "该记录没有可展示的数据文件") }
                }
            }
        }

        public fun switchDetailTab(tab: ReasoningDetailTab) {
            recordsStateFlow.update { it.copy(detailTab = tab) }
            val record: ReasoningRecordSummary = recordsStateFlow.value.selectedRecord ?: return
            when (tab) {
                ReasoningDetailTab.PlainText -> {
                    if (recordsStateFlow.value.plainTextContent == null && !record.textPath.isNullOrBlank()) {
                        viewModelScope.launch(dispatchers.io) {
                            when (val res = reasoningRepository.loadFile(record.textPath)) {
                                is ApiResult.Success -> recordsStateFlow.update { it.copy(plainTextContent = res.value.content) }
                                is ApiResult.Failure -> showError(res.error)
                            }
                        }
                    }
                }

                ReasoningDetailTab.HtmlSnapshot -> {
                    if (recordsStateFlow.value.htmlSnapshotContent == null && !record.htmlPath.isNullOrBlank()) {
                        viewModelScope.launch(dispatchers.io) {
                            recordsStateFlow.update { it.copy(loadingHtml = true) }
                            loadHtmlContentIntoState(record.htmlPath)
                        }
                    }
                }

                ReasoningDetailTab.Overview,
                ReasoningDetailTab.Context,
                ReasoningDetailTab.Tools,
                -> {}
            }
        }

        private suspend fun loadHtmlContentIntoState(htmlPath: String) {
            when (val res = reasoningRepository.loadHtml(htmlPath)) {
                is ApiResult.Success -> {
                    recordsStateFlow.update { it.copy(loadingHtml = false, htmlSnapshotContent = res.value) }
                }

                is ApiResult.Failure -> {
                    when (val fallback = reasoningRepository.loadPromptPreview(htmlPath)) {
                        is ApiResult.Success -> {
                            recordsStateFlow.update { it.copy(loadingHtml = false, htmlSnapshotContent = fallback.value) }
                        }

                        is ApiResult.Failure -> {
                            recordsStateFlow.update { it.copy(loadingHtml = false) }
                            showError(res.error)
                        }
                    }
                }
            }
        }

        public fun jumpToPromptRecord(
            target: PromptRecordTarget,
            returnTarget: ReasoningReturnTarget? = null,
        ) {
            openStageFiles(
                stage = target.stage,
                session = target.session,
                targetStem = target.stem,
                returnTarget = returnTarget,
            )
        }

        public fun navigateBackInRecords(): Boolean {
            val current: ReasoningRecordsUiState = recordsStateFlow.value
            return when (current.subPage) {
                ReasoningSubPage.ReplayWorkbench -> {
                    if (replayStateFlow.value.activeTab != ReplayWorkbenchTab.Overview) {
                        replayStateFlow.update { it.copy(activeTab = ReplayWorkbenchTab.Overview) }
                        true
                    } else {
                        replayJob?.cancel()
                        recordsStateFlow.update { it.copy(subPage = ReasoningSubPage.FileDetail) }
                        true
                    }
                }

                ReasoningSubPage.FileDetail -> {
                    recordsStateFlow.update { it.copy(subPage = ReasoningSubPage.FileBrowser) }
                    true
                }

                ReasoningSubPage.FileBrowser -> {
                    recordsStateFlow.update { it.copy(subPage = ReasoningSubPage.StageCatalog) }
                    if (current.stageGroups.isEmpty()) loadReasoningStages()
                    true
                }

                ReasoningSubPage.StageCatalog -> {
                    false
                }
            }
        }

        public fun updateEraseNicknameOnExport(erase: Boolean) {
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(eraseNicknameOnExport = erase) }
            }
        }

        /** 生成用于导出的 JSON 字符串（根据开关自动做昵称匿名化替换）。 */
        public fun buildExportJsonContent(): Pair<String, String>? {
            val rec: ReasoningRecordSummary = recordsStateFlow.value.selectedRecord ?: return null
            val prompt: ParsedStructuredPrompt = recordsStateFlow.value.parsedPrompt ?: return null
            val anonymize: Boolean = state.value.config.eraseNicknameOnExport
            val json: String =
                if (anonymize) {
                    ReasoningSchemaParser.eraseNicknamesInJson(prompt.normalizedJson)
                } else {
                    prompt.normalizedJson
                }
            val suffix: String = if (anonymize) "_anon" else ""
            val fileName: String = "${rec.stage}_${rec.stem}$suffix.json"
            return fileName to json
        }

        /** 生成用于剪贴板复制的 JSON 字符串（遵循脱敏开关设置）。 */
        public fun buildCopyJsonText(): String? {
            val prompt: ParsedStructuredPrompt = recordsStateFlow.value.parsedPrompt ?: return null
            return if (state.value.config.eraseNicknameOnExport) {
                ReasoningSchemaParser.eraseNicknamesInJson(prompt.normalizedJson)
            } else {
                prompt.normalizedJson
            }
        }

        /** 进入推理重放工作台。 */
        public fun openReplayWorkbench() {
            val rec: ReasoningRecordSummary = recordsStateFlow.value.selectedRecord ?: return
            val prompt: ParsedStructuredPrompt = recordsStateFlow.value.parsedPrompt ?: return
            val editableItems = ReasoningSchemaParser.createEditableReplayItems(prompt.requestItems)
            val editableTools = ReasoningSchemaParser.createEditableReplayToolDefs(prompt.toolDefinitions)
            val initialModel: String = prompt.modelName.ifBlank { rec.modelName }
            replayStateFlow.value =
                ReasoningReplayUiState(
                    sourcePath = rec.jsonPath,
                    stage = rec.stage,
                    selectedModel = initialModel,
                    initialModel = initialModel,
                    activeTab = ReplayWorkbenchTab.Overview,
                    items = editableItems,
                    initialItems = editableItems,
                    toolMode = ReplayToolMode.InheritSource,
                    tools = editableTools,
                    initialTools = editableTools,
                )
            recordsStateFlow.update { it.copy(subPage = ReasoningSubPage.ReplayWorkbench) }
            viewModelScope.launch(dispatchers.io) {
                val modelsRes = reasoningRepository.loadAvailableModelNames()
                if (modelsRes is ApiResult.Success) {
                    replayStateFlow.update { cur ->
                        val chosen: String =
                            cur.selectedModel.ifBlank { modelsRes.value.firstOrNull().orEmpty() }
                        cur.copy(
                            availableModels = modelsRes.value,
                            selectedModel = chosen,
                            initialModel = cur.initialModel.ifBlank { chosen },
                        )
                    }
                }
            }
        }

        public fun switchReplayTab(tab: ReplayWorkbenchTab) {
            replayStateFlow.update { it.copy(activeTab = tab) }
        }

        public fun updateReplayModel(model: String) {
            replayStateFlow.update { it.copy(selectedModel = model, dirty = true) }
        }

        public fun updateReplayTemperature(text: String) {
            replayStateFlow.update { it.copy(temperatureText = text, dirty = true) }
        }

        public fun updateReplayMaxTokens(text: String) {
            replayStateFlow.update { it.copy(maxTokensText = text, dirty = true) }
        }

        public fun updateReplayRepeatCount(count: Int) {
            replayStateFlow.update { it.copy(repeatCount = count.coerceIn(1, 20)) }
        }

        public fun resetReplayParams() {
            replayStateFlow.update { cur ->
                cur.copy(
                    selectedModel = cur.initialModel,
                    temperatureText = "",
                    maxTokensText = "",
                    repeatCount = 1,
                    errorMessage = null,
                )
            }
        }

        public fun resetReplayItems() {
            replayStateFlow.update { cur ->
                cur.copy(
                    items = cur.initialItems,
                    dirty = cur.selectedModel != cur.initialModel || cur.toolMode != ReplayToolMode.InheritSource,
                    errorMessage = null,
                )
            }
        }

        public fun toggleReplayItemEnabled(itemId: String) {
            replayStateFlow.update { cur ->
                cur.copy(
                    dirty = true,
                    errorMessage = null,
                    items = cur.items.map { item -> if (item.id == itemId) item.copy(enabled = !item.enabled) else item },
                )
            }
        }

        public fun saveEditedReplayItem(updated: EditableReplayItem) {
            replayStateFlow.update { cur ->
                val exists: Boolean = cur.items.any { it.id == updated.id }
                val nextItems: List<EditableReplayItem> =
                    if (exists) {
                        cur.items.map { item -> if (item.id == updated.id) updated else item }
                    } else {
                        cur.items + updated
                    }
                cur.copy(dirty = true, errorMessage = null, items = nextItems)
            }
        }

        public fun insertReplayItemAt(
            item: EditableReplayItem,
            insertIndex: Int,
        ) {
            val newId = item.id.ifBlank { "custom-${UUID.randomUUID().toString().take(6)}" }
            val normalized: EditableReplayItem =
                item.copy(id = newId).let { base ->
                    if (base.jsonMode) {
                        base
                    } else {
                        base.copy(rawJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(base))
                    }
                }
            replayStateFlow.update { cur ->
                val nextItems: MutableList<EditableReplayItem> = cur.items.toMutableList()
                val safeIndex: Int = insertIndex.coerceIn(0, nextItems.size)
                nextItems.add(safeIndex, normalized)
                cur.copy(dirty = true, errorMessage = null, items = nextItems)
            }
        }

        public fun insertReplayItem(
            itemType: String,
            anchorItemId: String? = null,
            insertBefore: Boolean = false,
        ): EditableReplayItem {
            val newId = "custom-${UUID.randomUUID().toString().take(6)}"
            val created: EditableReplayItem = ReasoningSchemaParser.createTemplateReplayItem(itemType = itemType, id = newId)
            replayStateFlow.update { cur ->
                val nextItems: MutableList<EditableReplayItem> = cur.items.toMutableList()
                val anchorIdx: Int = if (anchorItemId != null) nextItems.indexOfFirst { it.id == anchorItemId } else -1
                if (anchorIdx >= 0) {
                    val targetIdx: Int = if (insertBefore) anchorIdx else anchorIdx + 1
                    nextItems.add(targetIdx, created)
                } else {
                    nextItems.add(created)
                }
                cur.copy(dirty = true, errorMessage = null, items = nextItems)
            }
            return created
        }

        public fun duplicateReplayItem(itemId: String) {
            val newId = "copy-${UUID.randomUUID().toString().take(6)}"
            replayStateFlow.update { cur ->
                val idx: Int = cur.items.indexOfFirst { it.id == itemId }
                if (idx < 0) return@update cur
                val src = cur.items[idx]
                val duplicated: EditableReplayItem =
                    src.copy(id = newId).let { base ->
                        if (base.jsonMode) {
                            base
                        } else {
                            base.copy(rawJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(base))
                        }
                    }
                val nextItems: MutableList<EditableReplayItem> = cur.items.toMutableList()
                nextItems.add(idx + 1, duplicated)
                cur.copy(dirty = true, errorMessage = null, items = nextItems)
            }
        }

        public fun moveReplayItem(
            itemId: String,
            delta: Int,
        ) {
            if (delta == 0) return
            replayStateFlow.update { cur ->
                val list = cur.items.toMutableList()
                val idx: Int = list.indexOfFirst { it.id == itemId }
                if (idx < 0) return@update cur
                val target: Int = (idx + delta).coerceIn(0, list.lastIndex)
                if (target == idx) return@update cur
                val moved = list.removeAt(idx)
                list.add(target, moved)
                cur.copy(dirty = true, items = list)
            }
        }

        public fun reorderReplayItems(orderedIds: List<String>) {
            replayStateFlow.update { cur ->
                val byId: Map<String, EditableReplayItem> = cur.items.associateBy { it.id }
                val seen: MutableSet<String> = LinkedHashSet(orderedIds.size)
                val reordered: MutableList<EditableReplayItem> = ArrayList(cur.items.size)
                orderedIds.forEach { id ->
                    val hit = byId[id]
                    if (hit != null && seen.add(id)) {
                        reordered += hit
                    }
                }
                cur.items.forEach { item ->
                    if (item.id !in seen) {
                        reordered += item
                    }
                }
                cur.copy(dirty = true, items = reordered)
            }
        }

        public fun removeReplayItem(itemId: String) {
            replayStateFlow.update { it.copy(dirty = true, errorMessage = null, items = it.items.filterNot { item -> item.id == itemId }) }
        }

        public fun updateReplayToolMode(mode: ReplayToolMode) {
            replayStateFlow.update { it.copy(toolMode = mode, dirty = true, errorMessage = null) }
        }

        public fun toggleReplayToolEnabled(toolId: String) {
            replayStateFlow.update { cur ->
                val nextMode: ReplayToolMode =
                    if (cur.toolMode == ReplayToolMode.InheritSource) ReplayToolMode.Custom else cur.toolMode
                cur.copy(
                    dirty = true,
                    toolMode = nextMode,
                    tools = cur.tools.map { tool -> if (tool.id == toolId) tool.copy(enabled = !tool.enabled) else tool },
                )
            }
        }

        public fun saveEditedReplayTool(updated: EditableReplayToolDef) {
            replayStateFlow.update { cur ->
                val exists: Boolean = cur.tools.any { it.id == updated.id }
                val nextTools: List<EditableReplayToolDef> =
                    if (exists) {
                        cur.tools.map { tool -> if (tool.id == updated.id) updated else tool }
                    } else {
                        cur.tools + updated
                    }
                val nextMode: ReplayToolMode =
                    if (cur.toolMode == ReplayToolMode.InheritSource) ReplayToolMode.Custom else cur.toolMode
                cur.copy(dirty = true, errorMessage = null, toolMode = nextMode, tools = nextTools)
            }
        }

        public fun addBlankReplayTool(): EditableReplayToolDef {
            val newId = UUID.randomUUID().toString().take(6)
            val created: EditableReplayToolDef = ReasoningSchemaParser.createTemplateReplayToolDef(newId)
            replayStateFlow.update { cur ->
                cur.copy(
                    dirty = true,
                    toolMode = ReplayToolMode.Custom,
                    tools = cur.tools + created,
                )
            }
            return created
        }

        public fun removeReplayTool(toolId: String) {
            replayStateFlow.update { cur ->
                cur.copy(
                    dirty = true,
                    toolMode = ReplayToolMode.Custom,
                    tools = cur.tools.filterNot { it.id == toolId },
                )
            }
        }

        public fun appendOutcomeOutputsToReplay(runIndex: Int) {
            val cur = replayStateFlow.value
            val outcome = cur.outcomes.firstOrNull { it.runIndex == runIndex } ?: return
            if (outcome.outputItems.isEmpty()) return
            val appended: List<EditableReplayItem> =
                ReasoningSchemaParser.createEditableReplayItems(outcome.outputItems).mapIndexed { idx, item ->
                    val uniqueId = "out-$runIndex-${idx + 1}-${UUID.randomUUID().toString().take(4)}"
                    val renamed = item.copy(id = uniqueId)
                    if (renamed.jsonMode) {
                        renamed
                    } else {
                        renamed.copy(rawJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(renamed))
                    }
                }
            replayStateFlow.update {
                it.copy(
                    items = it.items + appended,
                    dirty = true,
                    activeTab = ReplayWorkbenchTab.Compose,
                )
            }
            showInfo("已将第 #$runIndex 次输出（${appended.size} 项）追加到编排")
        }

        public fun discardReplayDraftAndLeave() {
            replayJob?.cancel()
            replayStateFlow.update { it.copy(dirty = false, running = false) }
            recordsStateFlow.update { it.copy(subPage = ReasoningSubPage.FileDetail) }
        }

        public fun runReplayBatch() {
            val cur: ReasoningReplayUiState = replayStateFlow.value
            if (cur.running || cur.items.isEmpty() || cur.selectedModel.isBlank()) return
            val requestObjects: List<JsonObject>
            val toolDefObjects: List<JsonObject>?
            try {
                requestObjects = ReasoningSchemaParser.buildReplayRequestJsonObjects(cur.items)
                toolDefObjects = ReasoningSchemaParser.buildReplayToolDefinitionObjects(cur.toolMode, cur.tools)
            } catch (err: IllegalArgumentException) {
                replayStateFlow.update { it.copy(errorMessage = err.message ?: "重放配置无效") }
                return
            }
            val temp: Double? =
                cur.temperatureText
                    .trim()
                    .takeIf(String::isNotEmpty)
                    ?.toDoubleOrNull()
                    ?.coerceIn(0.0, 2.0)
            val maxTokens: Int? =
                cur.maxTokensText
                    .trim()
                    .takeIf(String::isNotEmpty)
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
            val totalRuns: Int = cur.repeatCount.coerceIn(1, 20)

            replayJob?.cancel()
            replayJob =
                viewModelScope.launch(dispatchers.io) {
                    replayStateFlow.update {
                        it.copy(
                            running = true,
                            activeTab = ReplayWorkbenchTab.Overview,
                            currentRunIndex = 0,
                            outcomes = emptyList(),
                            errorMessage = null,
                        )
                    }
                    for (runIdx in 1..totalRuns) {
                        if (!isActive) break
                        replayStateFlow.update { it.copy(currentRunIndex = runIdx) }
                        when (
                            val res =
                                reasoningRepository.executeReplay(
                                    sourcePath = cur.sourcePath,
                                    stage = cur.stage,
                                    modelName = cur.selectedModel,
                                    requestItems = requestObjects,
                                    toolDefinitions = toolDefObjects,
                                    temperature = temp,
                                    maxTokens = maxTokens,
                                    runIndex = runIdx,
                                )
                        ) {
                            is ApiResult.Success -> {
                                replayStateFlow.update { it.copy(outcomes = it.outcomes + res.value) }
                            }

                            is ApiResult.Failure -> {
                                val errMsg: String = errorSummary(res.error)
                                replayStateFlow.update {
                                    it.copy(
                                        outcomes =
                                            it.outcomes +
                                                ReplayRunOutcome(
                                                    runIndex = runIdx,
                                                    success = false,
                                                    modelName = cur.selectedModel,
                                                    durationMs = null,
                                                    promptTokens = null,
                                                    completionTokens = null,
                                                    totalTokens = null,
                                                    cacheHitTokens = null,
                                                    errorMessage = errMsg,
                                                    outputItems = emptyList(),
                                                    attempts = emptyList(),
                                                ),
                                    )
                                }
                            }
                        }
                    }
                    replayStateFlow.update { it.copy(running = false) }
                }
        }

        public fun cancelReplayBatch() {
            replayJob?.cancel()
            replayStateFlow.update { it.copy(running = false) }
        }

        public fun openLightbox(
            source: MediaSource,
            title: String,
        ) {
            lightboxFlow.value = ReasoningLightboxUi(source = source, title = title)
        }

        public fun closeLightbox() {
            lightboxFlow.value = null
        }

        public fun showFeedback(
            message: String,
            isError: Boolean = false,
        ) {
            feedbackFlow.value = ReasoningFeedbackUi(message = message, isError = isError)
        }

        public fun dismissFeedback() {
            feedbackFlow.value = null
        }

        public fun reasoningImageSource(path: String): MediaSource.SessionPath =
            MediaSource.SessionPath(
                path = ReasoningImageEndpoint.pathTemplate,
                query = listOf("path" to path),
            )

        override fun onCleared() {
            super.onCleared()
            replayJob?.cancel()
        }

        private fun fetchFilesPage(
            page: Int,
            targetStem: String? = null,
            autoOpenStem: String? = null,
        ) {
            val cur = recordsStateFlow.value
            viewModelScope.launch(dispatchers.io) {
                recordsStateFlow.update { it.copy(loadingFiles = true) }
                when (
                    val res =
                        reasoningRepository.loadFiles(
                            stage = cur.selectedStage,
                            session = cur.selectedSession,
                            action = cur.actionFilter,
                            search = cur.searchQuery,
                            targetStem = targetStem,
                            page = page,
                            pageSize = cur.pageSize,
                        )
                ) {
                    is ApiResult.Success -> {
                        val data = res.value
                        recordsStateFlow.update {
                            it.copy(
                                loadingFiles = false,
                                page = data.page,
                                total = data.total,
                                sessions = data.sessions,
                                resolvedSession = data.selectedSession.ifBlank { it.resolvedSession },
                                records = data.items,
                            )
                        }
                        if (!autoOpenStem.isNullOrBlank()) {
                            val hit = data.items.firstOrNull { it.stem == autoOpenStem }
                            if (hit != null) {
                                selectRecord(hit, openDetailPage = true)
                            }
                        }
                    }

                    is ApiResult.Failure -> {
                        recordsStateFlow.update { it.copy(loadingFiles = false) }
                        showError(res.error)
                    }
                }
            }
        }

        private fun resolveBidirectionalToolLinks(
            record: ReasoningRecordSummary,
            prompt: ParsedStructuredPrompt,
        ) {
            val callIds: List<String> =
                prompt.outputItems.mapNotNull { it.toolCall?.callId?.takeIf(String::isNotBlank) }.distinct()
            if (callIds.isNotEmpty() && record.stem.all(Char::isDigit)) {
                viewModelScope.launch(dispatchers.io) {
                    val res =
                        reasoningRepository.findToolCallRecords(
                            session = record.sessionId,
                            sourceStem = record.stem,
                            sourceStage = record.stage,
                            callIds = callIds,
                        )
                    if (res is ApiResult.Success) {
                        recordsStateFlow.update { it.copy(toolCallTargets = res.value) }
                    }
                }
            }
            val headerCallId: String? = prompt.headerCallId
            if (!headerCallId.isNullOrBlank() && record.stem.all(Char::isDigit)) {
                viewModelScope.launch(dispatchers.io) {
                    val res =
                        reasoningRepository.findToolCallSource(
                            session = record.sessionId,
                            stage = record.stage,
                            stem = record.stem,
                            callId = headerCallId,
                        )
                    if (res is ApiResult.Success) {
                        recordsStateFlow.update { it.copy(sourceRecordTarget = res.value) }
                    }
                }
            }
        }

        private fun showInfo(message: String) {
            feedbackFlow.value = ReasoningFeedbackUi(message = message, isError = false)
        }

        private fun showError(error: ApiError) {
            feedbackFlow.value = ReasoningFeedbackUi(message = errorSummary(error), isError = true)
        }

        private fun errorSummary(error: ApiError): String =
            when (error) {
                is ApiError.Business -> error.message?.takeIf(String::isNotBlank) ?: "服务端拒绝了此次请求"
                is ApiError.Http -> error.message?.takeIf(String::isNotBlank) ?: "请求失败（HTTP ${error.status}）"
                is ApiError.Network -> "网络连接失败，请检查实例状态"
                is ApiError.RateLimited -> "请求过于频繁，请稍后再试"
                is ApiError.Unauthorized -> "登录会话已失效"
                is ApiError.Validation -> error.fieldErrors.firstOrNull()?.message ?: "提交的参数不合法"
                is ApiError.Contract -> "响应数据格式异常（${error.request.pathTemplate}）"
            }

        private data class RecordsAndOverlays(
            val records: ReasoningRecordsUiState,
            val replay: ReasoningReplayUiState,
            val feedback: ReasoningFeedbackUi?,
            val lightbox: ReasoningLightboxUi?,
        )
    }
