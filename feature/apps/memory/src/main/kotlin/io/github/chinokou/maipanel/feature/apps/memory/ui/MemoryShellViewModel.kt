package io.github.chinokou.maipanel.feature.apps.memory.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfig
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteSelectorSpec
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEvidenceGraph
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryExploreRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryExploreSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactClaim
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactDraft
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGovernanceRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportBundleRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportTaskSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportUploadFile
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryNavigationTarget
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfilesRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordKind
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordsRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRuntimeRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySearchSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySection
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTimelineEvent
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTransferSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningTaskSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

/**
 * 长期记忆应用状态协调器。
 *
 * 负责顶层四视角切换与懒加载、持久化偏好读写、运行健康轮询、跨视角类型化定位路由、
 * 一次性启动参数消费、全局统一两阶段删除预览，以及导入/调优任务终态通知去重。
 */
@HiltViewModel
public class MemoryShellViewModel
    @Inject
    constructor(
        private val recordsRepository: MemoryRecordsRepository,
        private val profilesRepository: MemoryProfilesRepository,
        private val exploreRepository: MemoryExploreRepository,
        private val importBundleRepository: MemoryImportBundleRepository,
        private val governanceRepository: MemoryGovernanceRepository,
        private val runtimeRepository: MemoryRuntimeRepository,
        private val configStore: AppMemoryConfigStore,
        private val profileStore: ProfileStore,
        private val sessionController: SessionController,
        private val alertNotifier: RealtimeAlertNotifier,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val _state = MutableStateFlow(MemoryUiState())
        public val state: StateFlow<MemoryUiState> = _state.asStateFlow()

        private val recordSearchSeq = AtomicLong(0L)
        private val profileSearchSeq = AtomicLong(0L)
        private val timelineSeq = AtomicLong(0L)
        private val imagesSeq = AtomicLong(0L)
        private val graphSeq = AtomicLong(0L)

        private var importPollingJob: Job? = null
        private var tuningPollingJob: Job? = null
        private var runtimePollingJob: Job? = null

        private val seenActiveImportTaskIds: MutableSet<String> = LinkedHashSet()
        private val seenActiveTuningTaskIds: MutableSet<String> = LinkedHashSet()
        private val notifiedTerminalTaskIds: MutableSet<String> = LinkedHashSet()

        init {
            viewModelScope.launch(dispatchers.io) {
                val saved = configStore.config.first()
                applySavedConfig(saved)
                sessionController.readyProfileId.collect { readyId ->
                    if (readyId != null) {
                        refreshWorkbenchSummary()
                    }
                }
            }
        }

        private fun applySavedConfig(config: AppMemoryConfig) {
            val section = MemorySection.fromKey(config.lastSection)
            val graphViewMode =
                if (config.graphViewMode.equals("evidence", ignoreCase = true)) {
                    GraphCanvasViewMode.EvidenceGraph
                } else {
                    GraphCanvasViewMode.EntityGraph
                }
            _state.update { current ->
                current.copy(
                    section = section,
                    search =
                        current.search.copy(
                            includeInactive = config.recordIncludeInactive,
                            searchLimit = config.recordSearchLimit,
                        ),
                    explore =
                        current.explore.copy(
                            timelineQuickRange = config.timelineQuickRange,
                            timelinePageSize = config.timelinePageSize,
                            graphNodeLimit = config.graphNodeLimit,
                            graphViewMode = graphViewMode,
                            imageSearchThreshold = config.imageSearchThreshold,
                        ),
                    governance =
                        current.governance.copy(
                            showTuningRawToml = config.showTuningRawToml,
                        ),
                )
            }
        }

        // ------------------------------------------------------------------ 顶层导航、启动参数与反馈

        public fun showFeedback(
            message: String,
            isError: Boolean = false,
        ) {
            _state.update { it.copy(feedback = MemoryFeedbackBanner(message = message, isError = isError)) }
        }

        public fun dismissFeedback() {
            _state.update { it.copy(feedback = null) }
        }

        private fun pushSubPage(
            current: MemoryUiState,
            target: MemorySubPage,
        ): MemoryUiState {
            if (current.subPage == target) return current
            val nextHistory =
                if (target == MemorySubPage.None) {
                    emptyList()
                } else {
                    (current.subPageHistory + current.subPage).takeLast(16)
                }
            return current.copy(subPage = target, subPageHistory = nextHistory)
        }

        private fun popSubPage(current: MemoryUiState): MemoryUiState {
            val prev = current.subPageHistory.lastOrNull() ?: MemorySubPage.None
            val rest =
                if (current.subPageHistory.isNotEmpty()) {
                    current.subPageHistory.dropLast(1)
                } else {
                    emptyList()
                }
            return current.copy(subPage = prev, subPageHistory = rest)
        }

        /** 刷新一级工作台首页的轻量汇总指标（运行时、人物画像与统计、图片概览、情景队列、聊天流与导入队列）。 */
        public fun refreshWorkbenchSummary() {
            if (sessionController.activeSession.value == null) return
            _state.update { it.copy(workbenchLoading = true) }
            viewModelScope.launch(dispatchers.io) {
                val runtimeDeferred = async { runtimeRepository.runtimeConfig() }
                val personStatsDeferred = async { profilesRepository.personStats() }
                val profilesDeferred = async { profilesRepository.profiles(limit = 100) }
                val imageStatusDeferred = async { exploreRepository.imageStatus() }
                val episodeStatusDeferred = async { governanceRepository.episodeStatus() }
                val importTasksDeferred = async { importBundleRepository.tasks() }
                val chatTargetsDeferred = async { importBundleRepository.chatTargets() }

                val runtimeRes = runtimeDeferred.await()
                val personStats = (personStatsDeferred.await() as? ApiResult.Success)?.value
                val profilesList = (profilesDeferred.await() as? ApiResult.Success)?.value
                val imageStatus = (imageStatusDeferred.await() as? ApiResult.Success)?.value
                val episodeStatus = (episodeStatusDeferred.await() as? ApiResult.Success)?.value
                val importTasksRes = importTasksDeferred.await()
                val chatTargets = (chatTargetsDeferred.await() as? ApiResult.Success)?.value

                if (importTasksRes is ApiResult.Success) {
                    processImportTaskTerminalTransitions(importTasksRes.value.first)
                }
                _state.update { current ->
                    val runtimeOv = (runtimeRes as? ApiResult.Success)?.value ?: current.runtimeOverview
                    current.copy(
                        workbenchLoading = false,
                        runtimeOverview = runtimeOv,
                        runtime =
                            if (runtimeRes is ApiResult.Success) {
                                current.runtime.copy(overviewContent = ContentState.Content(runtimeRes.value))
                            } else {
                                current.runtime
                            },
                        search =
                            current.search.copy(
                                personStats = personStats ?: current.search.personStats,
                                profileCount = profilesList?.size ?: current.search.profileCount,
                            ),
                        explore =
                            current.explore.copy(
                                imageStatus = imageStatus ?: current.explore.imageStatus,
                                chatTargets = chatTargets ?: current.explore.chatTargets,
                            ),
                        governance =
                            current.governance.copy(
                                episodeStatus = episodeStatus ?: current.governance.episodeStatus,
                            ),
                        transfer =
                            if (importTasksRes is ApiResult.Success) {
                                current.transfer.copy(
                                    tasksContent = ContentState.Content(importTasksRes.value.first),
                                    settings = importTasksRes.value.second ?: current.transfer.settings,
                                )
                            } else {
                                current.transfer
                            },
                    )
                }
            }
        }

        public fun openRecordsSearch() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.RecordsSearch).copy(
                    section = MemorySection.Search,
                    search = current.search.copy(subTab = MemorySearchSubTab.Records),
                )
            }
            if (_state.value.search.recordsContent !is ContentState.Content) {
                searchRecords()
            }
            if (_state.value.explore.chatTargets
                    .isEmpty()
            ) {
                viewModelScope.launch(dispatchers.io) {
                    val chatRes = importBundleRepository.chatTargets()
                    if (chatRes is ApiResult.Success) {
                        _state.update { it.copy(explore = it.explore.copy(chatTargets = chatRes.value)) }
                    }
                }
            }
        }

        public fun openProfilesBrowser(mode: Int = _state.value.search.profilesMode) {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ProfilesBrowser).copy(
                    section = MemorySection.Search,
                    search = current.search.copy(subTab = MemorySearchSubTab.Profiles, profilesMode = mode),
                )
            }
            if (mode == 1) {
                if (_state.value.search.personListContent !is ContentState.Content) {
                    loadPersonDirectory()
                }
            } else {
                if (_state.value.search.profilesContent !is ContentState.Content) {
                    loadProfiles()
                }
            }
        }

        public fun setProfilesMode(mode: Int) {
            _state.update { it.copy(search = it.search.copy(profilesMode = mode)) }
            if (mode == 1) {
                if (_state.value.search.personListContent !is ContentState.Content) {
                    loadPersonDirectory()
                }
            } else {
                if (_state.value.search.profilesContent !is ContentState.Content) {
                    loadProfiles()
                }
            }
        }

        public fun openTimelineBrowser() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.TimelineBrowser).copy(
                    section = MemorySection.Explore,
                    explore = current.explore.copy(subTab = MemoryExploreSubTab.Timeline),
                )
            }
            loadTimelineWorkspace(force = false)
        }

        public fun openImagesBrowser() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ImagesBrowser).copy(
                    section = MemorySection.Explore,
                    explore = current.explore.copy(subTab = MemoryExploreSubTab.Images),
                )
            }
            loadImagesWorkspace(force = false)
        }

        public fun openImportQueue() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ImportQueue).copy(
                    section = MemorySection.Transfer,
                    transfer = current.transfer.copy(subTab = MemoryTransferSubTab.Queue),
                )
            }
            loadImportTasks()
        }

        private fun loadImportWizardMetadata() {
            viewModelScope.launch(dispatchers.io) {
                val settingsRes = importBundleRepository.settings()
                val aliasesRes = importBundleRepository.pathAliases()
                val chatsRes = importBundleRepository.chatTargets()
                _state.update { current ->
                    val settings = (settingsRes as? ApiResult.Success)?.value ?: current.transfer.settings
                    val aliases = (aliasesRes as? ApiResult.Success)?.value ?: settings.pathAliases
                    current.copy(
                        explore =
                            current.explore.copy(
                                chatTargets = (chatsRes as? ApiResult.Success)?.value ?: current.explore.chatTargets,
                            ),
                        transfer =
                            current.transfer.copy(
                                settings = settings,
                                pathAliases = aliases,
                                wizardSourceDb = current.transfer.wizardSourceDb.ifBlank { settings.maibotSourceDbDefault },
                            ),
                    )
                }
            }
        }

        private fun ensureSelectorsDataLoaded() {
            val needChats =
                _state.value.explore.chatTargets
                    .isEmpty()
            val needProfiles = _state.value.search.profilesContent !is ContentState.Content
            if (!needChats && !needProfiles) return
            viewModelScope.launch(dispatchers.io) {
                if (needChats) {
                    val chatsRes = importBundleRepository.chatTargets()
                    if (chatsRes is ApiResult.Success) {
                        _state.update { it.copy(explore = it.explore.copy(chatTargets = chatsRes.value)) }
                    }
                }
                if (needProfiles) {
                    val profRes = profilesRepository.profiles(limit = 80)
                    if (profRes is ApiResult.Success) {
                        _state.update {
                            if (it.search.profilesContent !is ContentState.Content) {
                                it.copy(search = it.search.copy(profilesContent = ContentState.Content(profRes.value)))
                            } else {
                                it
                            }
                        }
                    }
                }
            }
        }

        public fun openBundlesManager() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.BundlesManager).copy(
                    section = MemorySection.Transfer,
                    transfer = current.transfer.copy(subTab = MemoryTransferSubTab.Bundles),
                )
            }
            loadBundles()
        }

        public fun setImportTaskStatusFilter(status: String) {
            _state.update { it.copy(transfer = it.transfer.copy(taskStatusFilter = status)) }
        }

        public fun setImportTaskSourceFilter(source: String) {
            _state.update { it.copy(transfer = it.transfer.copy(taskSourceFilter = source)) }
        }

        public fun selectSection(section: MemorySection) {
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(lastSection = section.key) }
            }
            when (section) {
                MemorySection.Search -> {
                    openRecordsSearch()
                }

                MemorySection.Explore -> {
                    openTimelineBrowser()
                }

                MemorySection.Transfer -> {
                    openImportQueue()
                }

                MemorySection.Governance -> {
                    _state.update {
                        it.copy(
                            section = section,
                            subPage = MemorySubPage.None,
                            subPageHistory = emptyList(),
                        )
                    }
                }
            }
        }

        public fun closeSubPage() {
            val currentSub = _state.value.subPage
            if (currentSub == MemorySubPage.None) return
            _state.update { stateNow -> popSubPage(stateNow) }
        }

        public fun refreshCurrent() {
            refreshRuntimeHeader()
            when (val sub = _state.value.subPage) {
                MemorySubPage.None -> {
                    refreshWorkbenchSummary()
                }

                MemorySubPage.RecordsSearch -> {
                    searchRecords()
                }

                MemorySubPage.ProfilesBrowser -> {
                    if (_state.value.search.profilesMode == 1) {
                        loadPersonDirectory()
                    } else {
                        loadProfiles()
                    }
                }

                MemorySubPage.TimelineBrowser -> {
                    loadTimelineWorkspace(force = true)
                }

                MemorySubPage.ImagesBrowser -> {
                    loadImagesWorkspace(force = true)
                }

                MemorySubPage.ImportQueue -> {
                    loadImportTasks()
                }

                MemorySubPage.BundlesManager -> {
                    loadBundles()
                }

                is MemorySubPage.RecordDetail -> {
                    loadRecordDetail(sub.recordType, sub.recordId)
                }

                is MemorySubPage.ProfileDetail -> {
                    loadProfileDetail(sub.personId, forceRefresh = false)
                }

                is MemorySubPage.ImageDetail -> {
                    loadImageDetail(sub.assetId)
                }

                MemorySubPage.ImageMaintenance -> {
                    loadImageMaintenance()
                }

                MemorySubPage.GraphFull -> {
                    loadGraph()
                }

                is MemorySubPage.ImportTaskDetail -> {
                    loadImportTaskDetail(sub.taskId)
                }

                MemorySubPage.GovernanceCorrection -> {
                    loadCorrectionPlans()
                }

                MemorySubPage.GovernanceMaintenance -> {
                    loadLifecycleAndRecycleBin()
                }

                MemorySubPage.GovernanceEpisodes -> {
                    loadEpisodesWorkspace()
                }

                MemorySubPage.GovernanceFeedback -> {
                    loadFeedbacks()
                }

                MemorySubPage.GovernanceTuning -> {
                    loadTuningWorkspace()
                }

                MemorySubPage.GovernanceDelete -> {
                    loadDeleteWorkspace()
                }

                MemorySubPage.RuntimeOverview -> {
                    loadRuntimeWorkspace()
                }

                else -> {}
            }
        }

        /** 消费来自通知中心或跨应用跳转的一次性启动参数。 */
        public fun consumeLaunchArgs(args: Map<String, String>) {
            if (args.isEmpty()) return
            val sectionArg = args[MemoryConstants.LAUNCH_ARG_SECTION]?.lowercase()
            val taskId = args[MemoryConstants.LAUNCH_ARG_TASK_ID]?.takeIf { it.isNotBlank() }
            val personId = args[MemoryConstants.LAUNCH_ARG_PERSON_ID]?.takeIf { it.isNotBlank() }
            val paragraphHash = args[MemoryConstants.LAUNCH_ARG_PARAGRAPH_HASH]?.takeIf { it.isNotBlank() }
            when {
                personId != null -> navigateTo(MemoryNavigationTarget.OpenProfileDetail(personId))
                paragraphHash != null -> navigateTo(MemoryNavigationTarget.OpenGraphFocus(paragraphHash = paragraphHash))
                taskId != null && sectionArg == "tuning" -> navigateTo(MemoryNavigationTarget.OpenTuningTask(taskId))
                taskId != null -> navigateTo(MemoryNavigationTarget.OpenImportTask(taskId))
                sectionArg != null -> selectSection(MemorySection.fromKey(sectionArg))
            }
        }

        /** 统一跨视角类型化定位路由器。 */
        public fun navigateTo(target: MemoryNavigationTarget) {
            when (target) {
                is MemoryNavigationTarget.OpenRecordDetail -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.RecordDetail(target.recordType, target.recordId)).copy(
                            section = MemorySection.Search,
                            search = current.search.copy(subTab = MemorySearchSubTab.Records),
                        )
                    }
                    loadRecordDetail(target.recordType, target.recordId)
                }

                is MemoryNavigationTarget.OpenProfileDetail -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.ProfileDetail(target.personId)).copy(
                            section = MemorySection.Search,
                            search = current.search.copy(subTab = MemorySearchSubTab.Profiles),
                        )
                    }
                    loadProfileDetail(target.personId, forceRefresh = false)
                }

                is MemoryNavigationTarget.OpenGraphFocus -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GraphFull).copy(
                            section = MemorySection.Explore,
                            explore =
                                current.explore.copy(
                                    subTab = MemoryExploreSubTab.Graph,
                                    graphViewMode =
                                        if (target.paragraphHash != null) {
                                            GraphCanvasViewMode.EvidenceGraph
                                        } else {
                                            current.explore.graphViewMode
                                        },
                                    graphFocusNodeId = target.entityId,
                                    graphFocusToken = current.explore.graphFocusToken + 1,
                                ),
                        )
                    }
                    loadGraph()
                    when {
                        target.paragraphHash != null -> inspectGraphParagraph(target.paragraphHash)
                        target.entityId != null -> inspectGraphNode(target.entityId)
                        target.edgeSource != null && target.edgeTarget != null -> inspectGraphEdge(target.edgeSource, target.edgeTarget)
                    }
                }

                is MemoryNavigationTarget.OpenCorrectionWork -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceCorrection).copy(
                            section = MemorySection.Governance,
                            governance =
                                current.governance.copy(
                                    correctionRequestText = target.presetRequest ?: current.governance.correctionRequestText,
                                    correctionScope = target.scope ?: current.governance.correctionScope,
                                    correctionPersonId = target.personId ?: current.governance.correctionPersonId,
                                    correctionChatId = target.chatId ?: current.governance.correctionChatId,
                                    correctionTargetType = target.targetType ?: "",
                                    correctionTargetId = target.targetId ?: "",
                                ),
                        )
                    }
                    loadCorrectionPlans()
                    if (target.planId != null) {
                        loadCorrectionPlanDetail(target.planId)
                    }
                }

                is MemoryNavigationTarget.OpenMaintenanceWork -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceMaintenance).copy(
                            section = MemorySection.Governance,
                            governance = current.governance.copy(maintenanceTarget = target.targetId),
                        )
                    }
                    loadLifecycleAndRecycleBin(target.targetId)
                }

                is MemoryNavigationTarget.OpenEpisodeWork -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceEpisodes).copy(
                            section = MemorySection.Governance,
                            governance = current.governance.copy(episodeSource = target.source ?: current.governance.episodeSource),
                        )
                    }
                    loadEpisodesWorkspace()
                    if (target.episodeId != null) {
                        loadEpisodeDetail(target.episodeId)
                    }
                }

                is MemoryNavigationTarget.OpenFeedbackWork -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceFeedback).copy(
                            section = MemorySection.Governance,
                        )
                    }
                    loadFeedbacks()
                    loadFeedbackDetail(target.taskId)
                }

                is MemoryNavigationTarget.OpenDeleteWork -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceDelete).copy(
                            section = MemorySection.Governance,
                            governance =
                                current.governance.copy(
                                    deleteTab = if (target.operationId != null) 1 else 0,
                                    sourceQuery = target.sourceQuery ?: current.governance.sourceQuery,
                                ),
                        )
                    }
                    loadDeleteWorkspace()
                    if (target.operationId != null) {
                        loadDeleteOperationDetail(target.operationId)
                    }
                }

                is MemoryNavigationTarget.OpenImportTask -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.ImportTaskDetail(target.taskId)).copy(
                            section = MemorySection.Transfer,
                            transfer = current.transfer.copy(subTab = MemoryTransferSubTab.Queue),
                        )
                    }
                    loadImportTasks()
                    loadImportTaskDetail(target.taskId)
                }

                is MemoryNavigationTarget.OpenTuningTask -> {
                    _state.update { current ->
                        pushSubPage(current, MemorySubPage.GovernanceTuning).copy(
                            section = MemorySection.Governance,
                        )
                    }
                    loadTuningWorkspace()
                    loadTuningTaskDetail(target.taskId)
                }
            }
        }

        // ------------------------------------------------------------------ 轮询生命周期与任务终态通知

        public fun setPollingActive(active: Boolean) {
            if (!active) {
                importPollingJob?.cancel()
                importPollingJob = null
                tuningPollingJob?.cancel()
                tuningPollingJob = null
                runtimePollingJob?.cancel()
                runtimePollingJob = null
                return
            }
            startImportPollingIfNeeded()
            startTuningPollingIfNeeded()
            startRuntimePollingIfNeeded()
        }

        private fun startImportPollingIfNeeded() {
            if (importPollingJob?.isActive == true) return
            importPollingJob =
                viewModelScope.launch(dispatchers.io) {
                    while (isActive) {
                        val intervalMs =
                            _state.value.transfer.settings.pollIntervalMs
                                .toLong()
                                .coerceAtLeast(1_500L)
                        delay(intervalMs)
                        val tasks = (_state.value.transfer.tasksContent as? ContentState.Content)?.value.orEmpty()
                        val hasActive = tasks.any { it.isActive } || _state.value.subPage is MemorySubPage.ImportTaskDetail
                        if (hasActive) {
                            pollImportTasksSilently()
                            val detailPage = _state.value.subPage as? MemorySubPage.ImportTaskDetail
                            if (detailPage != null) {
                                refreshImportTaskDetailSilent(detailPage.taskId)
                            }
                        }
                    }
                }
        }

        private fun startTuningPollingIfNeeded() {
            if (tuningPollingJob?.isActive == true) return
            tuningPollingJob =
                viewModelScope.launch(dispatchers.io) {
                    while (isActive) {
                        val intervalMs =
                            _state.value.governance.tuningSettings.pollIntervalMs
                                .toLong()
                                .coerceAtLeast(2_000L)
                        delay(intervalMs)
                        val tasks = (_state.value.governance.tuningTasksContent as? ContentState.Content)?.value.orEmpty()
                        if (tasks.any { it.isActive }) {
                            pollTuningTasksSilently()
                        }
                    }
                }
        }

        private fun startRuntimePollingIfNeeded() {
            if (runtimePollingJob?.isActive == true) return
            runtimePollingJob =
                viewModelScope.launch(dispatchers.io) {
                    while (isActive) {
                        delay(MemoryConstants.RUNTIME_POLL_INTERVAL_MILLIS)
                        val ov = _state.value.runtimeOverview
                        if (ov != null && (ov.isMigrating || ov.isRecovering)) {
                            refreshRuntimeHeader()
                        }
                    }
                }
        }

        internal suspend fun pollImportTasksSilently() {
            when (val res = importBundleRepository.tasks()) {
                is ApiResult.Success -> {
                    val (items, settings) = res.value
                    processImportTaskTerminalTransitions(items)
                    _state.update { current ->
                        current.copy(
                            transfer =
                                current.transfer.copy(
                                    tasksContent = ContentState.Content(items),
                                    settings = settings ?: current.transfer.settings,
                                ),
                        )
                    }
                }

                is ApiResult.Failure -> {}
            }
        }

        internal suspend fun pollTuningTasksSilently() {
            when (val res = governanceRepository.tuningTasks()) {
                is ApiResult.Success -> {
                    val items = res.value
                    processTuningTaskTerminalTransitions(items)
                    _state.update { current ->
                        current.copy(
                            governance = current.governance.copy(tuningTasksContent = ContentState.Content(items)),
                        )
                    }
                    val selectedId =
                        _state.value.governance.selectedTuningTaskDetail
                            ?.summary
                            ?.taskId
                    if (selectedId != null && _state.value.subPage is MemorySubPage.GovernanceTuning) {
                        refreshTuningTaskDetailSilent(selectedId)
                    }
                }

                is ApiResult.Failure -> {}
            }
        }

        private suspend fun processImportTaskTerminalTransitions(items: List<MemoryImportTaskSummary>) {
            val activeProfileId =
                profileStore.currentProfileId
                    .first()
                    ?.value
                    .orEmpty()
            for (task in items) {
                if (task.isActive) {
                    seenActiveImportTaskIds.add(task.taskId)
                } else if (task.isTerminal && task.taskId in seenActiveImportTaskIds) {
                    seenActiveImportTaskIds.remove(task.taskId)
                    val alertKey = "memory_import_${task.taskId}_${task.status}"
                    if (notifiedTerminalTaskIds.add(alertKey)) {
                        val failed = task.status.equals("failed", ignoreCase = true)
                        val title = if (failed) "记忆导入任务失败" else "记忆导入任务已结束"
                        val body =
                            if (failed && task.taskError.isNotBlank()) {
                                "任务 ${task.taskId}：${task.taskError}"
                            } else {
                                "任务 ${task.taskId}（${task.source}）状态：${task.status}，完成 ${task.doneChunks}/${task.totalChunks} 分块"
                            }
                        alertNotifier.notify(
                            RealtimeAlert(
                                id = alertKey,
                                channelId = MemoryConstants.TASK_NOTIFICATION_CHANNEL_ID,
                                title = title,
                                body = body,
                                timestampEpochMillis = clock.now().toEpochMilli(),
                                sourceModuleId = MemoryConstants.APP_ID,
                                profileId = activeProfileId,
                                importance = if (failed) AlertImportance.High else AlertImportance.Default,
                                target =
                                    activeProfileId.takeIf { it.isNotBlank() }?.let { pid ->
                                        ApplicationNotificationTarget(
                                            appId = MemoryConstants.APP_ID,
                                            profileId = pid,
                                            args =
                                                mapOf(
                                                    MemoryConstants.LAUNCH_ARG_SECTION to MemorySection.Transfer.key,
                                                    MemoryConstants.LAUNCH_ARG_TASK_ID to task.taskId,
                                                ),
                                        )
                                    },
                            ),
                        )
                    }
                }
            }
        }

        private suspend fun processTuningTaskTerminalTransitions(items: List<MemoryTuningTaskSummary>) {
            val activeProfileId =
                profileStore.currentProfileId
                    .first()
                    ?.value
                    .orEmpty()
            for (task in items) {
                if (task.isActive) {
                    seenActiveTuningTaskIds.add(task.taskId)
                } else if (task.isTerminal && task.taskId in seenActiveTuningTaskIds) {
                    seenActiveTuningTaskIds.remove(task.taskId)
                    val alertKey = "memory_tuning_${task.taskId}_${task.status}"
                    if (notifiedTerminalTaskIds.add(alertKey)) {
                        val failed = task.status.equals("failed", ignoreCase = true)
                        val title = if (failed) "检索调优任务失败" else "检索调优任务已结束"
                        val body =
                            if (failed && task.taskError.isNotBlank()) {
                                "任务 ${task.taskId}：${task.taskError}"
                            } else {
                                "任务 ${task.taskId} 已${task.status}，最佳得分 ${"%.4f".format(task.bestScore)}"
                            }
                        alertNotifier.notify(
                            RealtimeAlert(
                                id = alertKey,
                                channelId = MemoryConstants.TASK_NOTIFICATION_CHANNEL_ID,
                                title = title,
                                body = body,
                                timestampEpochMillis = clock.now().toEpochMilli(),
                                sourceModuleId = MemoryConstants.APP_ID,
                                profileId = activeProfileId,
                                importance = if (failed) AlertImportance.High else AlertImportance.Default,
                                target =
                                    activeProfileId.takeIf { it.isNotBlank() }?.let { pid ->
                                        ApplicationNotificationTarget(
                                            appId = MemoryConstants.APP_ID,
                                            profileId = pid,
                                            args =
                                                mapOf(
                                                    MemoryConstants.LAUNCH_ARG_SECTION to "tuning",
                                                    MemoryConstants.LAUNCH_ARG_TASK_ID to task.taskId,
                                                ),
                                        )
                                    },
                            ),
                        )
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 全局统一两阶段删除预览

        public fun openDeletePreview(
            mode: String,
            selector: MemoryDeleteSelectorSpec,
        ) {
            _state.update {
                it.copy(
                    deletePreviewSheet =
                        MemoryDeletePreviewSheetState(
                            visible = true,
                            loading = true,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.previewDelete(mode = mode, selector = selector)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                deletePreviewSheet =
                                    it.deletePreviewSheet.copy(
                                        loading = false,
                                        preview = res.value,
                                        errorMessage = null,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update {
                            it.copy(
                                deletePreviewSheet =
                                    it.deletePreviewSheet.copy(
                                        loading = false,
                                        errorMessage = res.error.toDisplayMessage(),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun updateDeletePreviewReason(reason: String) {
            _state.update { it.copy(deletePreviewSheet = it.deletePreviewSheet.copy(reason = reason)) }
        }

        public fun dismissDeletePreviewSheet() {
            _state.update { it.copy(deletePreviewSheet = MemoryDeletePreviewSheetState()) }
        }

        public fun confirmExecuteDeletePreview() {
            val sheet = _state.value.deletePreviewSheet
            val preview = sheet.preview ?: return
            _state.update { it.copy(deletePreviewSheet = it.deletePreviewSheet.copy(executing = true, errorMessage = null)) }
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.executeDelete(preview.mode, preview.rawSelectorSpec, sheet.reason)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                deletePreviewSheet =
                                    it.deletePreviewSheet.copy(
                                        executing = false,
                                        lastReceipt = res.value,
                                    ),
                            )
                        }
                        showFeedback("已删除 ${res.value.deletedCount} 项，操作单号 ${res.value.operationId}")
                    }

                    is ApiResult.Failure -> {
                        _state.update {
                            it.copy(
                                deletePreviewSheet =
                                    it.deletePreviewSheet.copy(
                                        executing = false,
                                        errorMessage = res.error.toDisplayMessage(),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun restoreFromDeleteReceipt(operationId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.restoreDelete(operationId = operationId, reason = "操作后一键恢复")) {
                    is ApiResult.Success -> {
                        showFeedback("已恢复操作 $operationId")
                        dismissDeletePreviewSheet()
                        loadDeleteWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 视角一：检索、记录详情、事实账本与人物

        public fun selectSearchSubTab(subTab: MemorySearchSubTab) {
            _state.update { it.copy(search = it.search.copy(subTab = subTab)) }
            if (subTab == MemorySearchSubTab.Records) {
                if (_state.value.search.recordsContent !is ContentState.Content) searchRecords()
            } else {
                if (_state.value.search.profilesContent !is ContentState.Content) loadProfiles()
            }
        }

        public fun setAggregateMode(enabled: Boolean) {
            _state.update { it.copy(search = it.search.copy(aggregateMode = enabled)) }
        }

        public fun updateSearchQuery(query: String) {
            _state.update { it.copy(search = it.search.copy(query = query)) }
        }

        public fun updateAggregateFilter(
            chatId: String,
            personId: String,
        ) {
            _state.update { it.copy(search = it.search.copy(aggregateChatId = chatId, aggregatePersonId = personId)) }
        }

        public fun toggleRecordTypeFilter(kind: MemoryRecordKind) {
            val current = _state.value.search.selectedTypes
            val next = if (kind in current) current - kind else current + kind
            _state.update { it.copy(search = it.search.copy(selectedTypes = next)) }
            searchRecords()
        }

        public fun setIncludeInactive(include: Boolean) {
            _state.update { it.copy(search = it.search.copy(includeInactive = include)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(recordIncludeInactive = include) }
            }
            searchRecords()
        }

        public fun setSearchLimit(limit: Int) {
            val clamped = limit.coerceIn(10, 200)
            _state.update { it.copy(search = it.search.copy(searchLimit = clamped)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(recordSearchLimit = clamped) }
            }
            searchRecords()
        }

        public fun searchRecords() {
            val s = _state.value.search
            val seq = recordSearchSeq.incrementAndGet()
            if (s.aggregateMode) {
                _state.update { it.copy(search = it.search.copy(aggregateContent = ContentState.Loading)) }
                viewModelScope.launch(dispatchers.io) {
                    val res =
                        recordsRepository.aggregateQuery(
                            query = s.query,
                            limit = s.searchLimit,
                            chatId = s.aggregateChatId,
                            personId = s.aggregatePersonId,
                        )
                    if (seq != recordSearchSeq.get()) return@launch
                    _state.update {
                        it.copy(
                            search =
                                it.search.copy(
                                    aggregateContent = res.toContentState(),
                                ),
                        )
                    }
                }
            } else {
                _state.update { it.copy(search = it.search.copy(recordsContent = ContentState.Loading)) }
                viewModelScope.launch(dispatchers.io) {
                    val res =
                        recordsRepository.searchRecords(
                            query = s.query,
                            types = s.selectedTypes,
                            limit = s.searchLimit,
                            includeInactive = s.includeInactive,
                        )
                    if (seq != recordSearchSeq.get()) return@launch
                    _state.update {
                        it.copy(
                            search =
                                it.search.copy(
                                    recordsContent = res.toContentState(),
                                ),
                        )
                    }
                }
            }
        }

        public fun updateFactLedgerScope(
            scopeId: String,
            scopeType: String = _state.value.search.factLedgerScopeType,
        ) {
            _state.update { current ->
                current.copy(
                    search =
                        current.search.copy(
                            factLedgerScopeId = scopeId,
                            factLedgerScopeType = scopeType,
                            factLedgerItems = if (scopeId.isBlank()) emptyList() else current.search.factLedgerItems,
                        ),
                )
            }
        }

        public fun loadFactLedger(
            scopeId: String = _state.value.search.factLedgerScopeId,
            scopeType: String = _state.value.search.factLedgerScopeType,
        ) {
            val trimmed = scopeId.trim()
            if (trimmed.isEmpty()) {
                _state.update {
                    it.copy(
                        search =
                            it.search.copy(
                                factLedgerScopeId = "",
                                factLedgerScopeType = scopeType,
                                factLedgerItems = emptyList(),
                                factLedgerLoading = false,
                            ),
                    )
                }
                return
            }
            _state.update {
                it.copy(
                    search =
                        it.search.copy(
                            factLedgerScopeId = trimmed,
                            factLedgerScopeType = scopeType,
                            factLedgerLoading = true,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    recordsRepository.factClaims(
                        scopeId = trimmed,
                        scopeType = scopeType,
                        statuses = "active,conflicted,retracted",
                    )
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(search = it.search.copy(factLedgerItems = res.value, factLedgerLoading = false)) }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(search = it.search.copy(factLedgerLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun loadRecordDetail(
            recordType: String,
            recordId: String,
        ) {
            _state.update { it.copy(search = it.search.copy(detailContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res = recordsRepository.recordDetail(recordType = recordType, recordId = recordId)
                _state.update { it.copy(search = it.search.copy(detailContent = res.toContentState())) }
            }
        }

        public fun openNewFactEditor(
            presetScopeType: String = "person",
            presetScopeId: String = "",
        ) {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.FactEditor).copy(
                    search =
                        current.search.copy(
                            factDraft = MemoryFactDraft(scopeType = presetScopeType, scopeId = presetScopeId),
                            factDirty = false,
                            factSaving = false,
                        ),
                )
            }
            ensureSelectorsDataLoaded()
        }

        public fun openEditFactEditor(claim: MemoryFactClaim) {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.FactEditor).copy(
                    search =
                        current.search.copy(
                            factDraft =
                                MemoryFactDraft(
                                    claimId = claim.claimId,
                                    scopeType = claim.scopeType.ifBlank { "person" },
                                    scopeId = claim.scopeId,
                                    factKey = claim.factKey,
                                    valueText = claim.valueText,
                                    polarity = claim.polarity.ifBlank { "positive" },
                                    cardinality = claim.cardinality.ifBlank { "set" },
                                    stability = claim.stability.ifBlank { "stable" },
                                    profileSection = claim.profileSection.ifBlank { "stable_facts" },
                                    authority = claim.authority.ifBlank { "manual" },
                                    confidence = claim.confidence,
                                    validFromEpochSec = claim.validFromMillis?.let { it / 1000.0 },
                                    validToEpochSec = claim.validToMillis?.let { it / 1000.0 },
                                ),
                            factDirty = false,
                            factSaving = false,
                        ),
                )
            }
        }

        public fun updateFactDraft(transform: (MemoryFactDraft) -> MemoryFactDraft) {
            _state.update {
                it.copy(
                    search =
                        it.search.copy(
                            factDraft = transform(it.search.factDraft),
                            factDirty = true,
                        ),
                )
            }
        }

        public fun saveFactDraft() {
            val draft = _state.value.search.factDraft
            if (draft.scopeId.isBlank() || draft.factKey.isBlank() || draft.valueText.isBlank()) {
                showFeedback("请填写对象标识、事实键与事实值", isError = true)
                return
            }
            _state.update { it.copy(search = it.search.copy(factSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    if (draft.claimId == null) {
                        recordsRepository.createFactClaim(draft)
                    } else {
                        recordsRepository.updateFactClaim(draft.claimId, draft)
                    }
                _state.update { it.copy(search = it.search.copy(factSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        val savedId = res.value.claim?.claimId ?: draft.claimId
                        showFeedback(if (draft.claimId == null) "已创建事实" else "已保存事实修改")
                        _state.update { it.copy(search = it.search.copy(factDraft = MemoryFactDraft(), factDirty = false)) }
                        if (savedId != null) {
                            navigateTo(MemoryNavigationTarget.OpenRecordDetail("fact", savedId))
                        } else {
                            closeSubPage()
                        }
                        searchRecords()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun retractFact(
            claimId: String,
            reason: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = recordsRepository.retractFactClaim(claimId, reason)) {
                    is ApiResult.Success -> {
                        showFeedback("已撤回事实 $claimId")
                        loadRecordDetail("fact", claimId)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun restoreFact(
            claimId: String,
            reason: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = recordsRepository.restoreFactClaim(claimId, reason)) {
                    is ApiResult.Success -> {
                        showFeedback("已恢复事实 $claimId")
                        loadRecordDetail("fact", claimId)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 人物画像与基础人物档案

        public fun updateProfileSearch(
            keyword: String? = null,
            exactMode: Boolean? = null,
            platform: String? = null,
            userId: String? = null,
        ) {
            _state.update { current ->
                val s = current.search
                current.copy(
                    search =
                        s.copy(
                            profileSearchKeyword = keyword ?: s.profileSearchKeyword,
                            profileSearchExactMode = exactMode ?: s.profileSearchExactMode,
                            profileSearchPlatform = platform ?: s.profileSearchPlatform,
                            profileSearchUserId = userId ?: s.profileSearchUserId,
                        ),
                )
            }
        }

        public fun loadProfiles() {
            val s = _state.value.search
            val seq = profileSearchSeq.incrementAndGet()
            _state.update { it.copy(search = it.search.copy(profilesContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    if (s.profileSearchExactMode && (s.profileSearchPlatform.isNotBlank() || s.profileSearchUserId.isNotBlank())) {
                        profilesRepository.searchProfiles(
                            platform = s.profileSearchPlatform,
                            userId = s.profileSearchUserId,
                            limit = 100,
                        )
                    } else if (s.profileSearchKeyword.isNotBlank()) {
                        profilesRepository.searchProfiles(personKeyword = s.profileSearchKeyword, limit = 100)
                    } else {
                        profilesRepository.profiles(limit = 100)
                    }
                if (seq != profileSearchSeq.get()) return@launch
                _state.update { it.copy(search = it.search.copy(profilesContent = res.toContentState())) }
            }
        }

        public fun selectProfileDetailTab(tab: Int) {
            _state.update { it.copy(search = it.search.copy(profileDetailTab = tab)) }
        }

        public fun loadProfileDetail(
            personId: String,
            forceRefresh: Boolean,
        ) {
            _state.update {
                it.copy(
                    search =
                        it.search.copy(
                            profileDetailContent = ContentState.Loading,
                            profileBasicPerson = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val detailDeferred = async { profilesRepository.queryProfile(personId = personId, forceRefresh = forceRefresh) }
                val aliasesDeferred = async { profilesRepository.profileAliases(personId) }
                val evidenceDeferred = async { profilesRepository.profileEvidence(personId = personId, forceRefresh = false) }
                val basicPersonDeferred = async { profilesRepository.personDetail(personId) }

                val detailRes = detailDeferred.await()
                val aliasesRes = aliasesDeferred.await()
                val evidenceRes = evidenceDeferred.await()
                val basicPerson = (basicPersonDeferred.await() as? ApiResult.Success)?.value
                _state.update { current ->
                    val detail = (detailRes as? ApiResult.Success)?.value
                    val aliases = (aliasesRes as? ApiResult.Success)?.value
                    val evidence = (evidenceRes as? ApiResult.Success)?.value
                    current.copy(
                        search =
                            current.search.copy(
                                profileDetailContent = detailRes.toContentState(),
                                profileBasicPerson = basicPerson,
                                profileOverrideDraft = detail?.manualOverrideText ?: current.search.profileOverrideDraft,
                                profileAliases = aliases,
                                profileAliasesDraft = aliases?.manualAliases ?: emptyList(),
                                profileEvidence = evidence,
                            ),
                    )
                }
            }
        }

        public fun updateProfileOverrideDraft(text: String) {
            _state.update { it.copy(search = it.search.copy(profileOverrideDraft = text)) }
        }

        public fun saveProfileOverride(personId: String) {
            val text = _state.value.search.profileOverrideDraft
            _state.update { it.copy(search = it.search.copy(profileSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = profilesRepository.overrideProfile(personId, text)
                _state.update { it.copy(search = it.search.copy(profileSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已保存人工画像覆写")
                        loadProfileDetail(personId, forceRefresh = false)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteProfileOverride(personId: String) {
            _state.update { it.copy(search = it.search.copy(profileSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = profilesRepository.deleteProfileOverride(personId)
                _state.update { it.copy(search = it.search.copy(profileSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已恢复自动画像")
                        loadProfileDetail(personId, forceRefresh = false)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun updateProfileAliasesDraft(aliases: List<String>) {
            _state.update { it.copy(search = it.search.copy(profileAliasesDraft = aliases)) }
        }

        public fun saveProfileAliases(personId: String) {
            val list =
                _state.value.search.profileAliasesDraft
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            if (list.isEmpty()) {
                deleteProfileAliases(personId)
                return
            }
            _state.update { it.copy(search = it.search.copy(profileSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = profilesRepository.writeProfileAliases(personId, list)
                _state.update { it.copy(search = it.search.copy(profileSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                search =
                                    it.search.copy(
                                        profileAliases = res.value,
                                        profileAliasesDraft = res.value.manualAliases,
                                    ),
                            )
                        }
                        showFeedback("已更新人物别名")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteProfileAliases(personId: String) {
            _state.update { it.copy(search = it.search.copy(profileSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = profilesRepository.deleteProfileAliases(personId)
                _state.update { it.copy(search = it.search.copy(profileSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                search =
                                    it.search.copy(
                                        profileAliases = res.value,
                                        profileAliasesDraft = res.value.manualAliases,
                                    ),
                            )
                        }
                        showFeedback("已清空人工别名并恢复自动推导")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun correctProfileEvidence(
            personId: String,
            evidenceType: String,
            hash: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                val res =
                    profilesRepository.correctProfileEvidence(
                        personId = personId,
                        evidenceType = evidenceType,
                        hash = hash,
                        reason = "面板停用纠错",
                        refresh = true,
                    )
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已停用证据并触发画像刷新")
                        loadProfileDetail(personId, forceRefresh = false)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 人物基础档案（person/**）

        public fun openPersonDirectory() {
            openProfilesBrowser(mode = 1)
        }

        public fun updatePersonDirectoryFilter(
            search: String? = null,
            platform: String? = null,
            knownFilter: Boolean? = null,
            clearKnownFilter: Boolean = false,
        ) {
            _state.update { current ->
                val s = current.search
                current.copy(
                    search =
                        s.copy(
                            personSearch = search ?: s.personSearch,
                            personPlatformFilter = platform ?: s.personPlatformFilter,
                            personKnownFilter = if (clearKnownFilter) null else knownFilter ?: s.personKnownFilter,
                            personPage = 1,
                        ),
                )
            }
            loadPersonDirectory()
        }

        public fun loadPersonDirectory(page: Int = _state.value.search.personPage) {
            val s = _state.value.search
            _state.update { it.copy(search = it.search.copy(personPage = page, personListContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val statsRes = profilesRepository.personStats()
                val listRes =
                    profilesRepository.personList(
                        page = page,
                        pageSize = 30,
                        search = s.personSearch,
                        isKnown = s.personKnownFilter,
                        platform = s.personPlatformFilter,
                    )
                _state.update { current ->
                    current.copy(
                        search =
                            current.search.copy(
                                personStats = (statsRes as? ApiResult.Success)?.value ?: current.search.personStats,
                                personListContent = listRes.toContentState(),
                            ),
                    )
                }
            }
        }

        public fun toggleSelectPerson(personId: String) {
            _state.update { current ->
                val selected = current.search.selectedPersonIds
                val next = if (personId in selected) selected - personId else selected + personId
                current.copy(search = current.search.copy(selectedPersonIds = next))
            }
        }

        public fun clearSelectedPersons() {
            _state.update { current ->
                if (current.search.selectedPersonIds.isEmpty()) {
                    current
                } else {
                    current.copy(search = current.search.copy(selectedPersonIds = emptySet()))
                }
            }
        }

        public fun openEditBasicPerson(person: BasicPersonItem) {
            _state.update { it.copy(search = it.search.copy(editingPerson = person)) }
            viewModelScope.launch(dispatchers.io) {
                when (val detail = profilesRepository.personDetail(person.personId)) {
                    is ApiResult.Success -> {
                        detail.value?.let { fresh ->
                            _state.update { it.copy(search = it.search.copy(editingPerson = fresh)) }
                        }
                    }

                    is ApiResult.Failure -> {}
                }
            }
        }

        public fun dismissEditBasicPerson() {
            _state.update { it.copy(search = it.search.copy(editingPerson = null)) }
        }

        public fun saveBasicPerson(
            personId: String,
            personName: String,
            nameReason: String,
            nickname: String,
            memoryPoints: String,
            isKnown: Boolean,
        ) {
            _state.update { it.copy(search = it.search.copy(personSaving = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    profilesRepository.updatePerson(
                        personId = personId,
                        personName = personName.trim(),
                        nameReason = nameReason.trim(),
                        nickname = nickname.trim(),
                        memoryPoints = memoryPoints.trim(),
                        isKnown = isKnown,
                    )
                _state.update { it.copy(search = it.search.copy(personSaving = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(search = it.search.copy(editingPerson = null)) }
                        showFeedback("已更新人物基础档案")
                        loadPersonDirectory()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteBasicPerson(personId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = profilesRepository.deletePerson(personId)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                search =
                                    it.search.copy(
                                        editingPerson = null,
                                        selectedPersonIds = it.search.selectedPersonIds - personId,
                                    ),
                            )
                        }
                        showFeedback("已删除人物档案")
                        loadPersonDirectory()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun batchDeleteSelectedPersons() {
            val ids =
                _state.value.search.selectedPersonIds
                    .toList()
            if (ids.isEmpty()) return
            viewModelScope.launch(dispatchers.io) {
                when (val res = profilesRepository.batchDeletePersons(ids)) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(search = it.search.copy(selectedPersonIds = emptySet())) }
                        showFeedback("已删除 ${res.value.deletedCount} 条人物档案，失败 ${res.value.failedCount} 条")
                        loadPersonDirectory()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 视角二：时间线、图片记忆与图谱

        public fun selectExploreSubTab(subTab: MemoryExploreSubTab) {
            _state.update { it.copy(explore = it.explore.copy(subTab = subTab)) }
            when (subTab) {
                MemoryExploreSubTab.Timeline -> loadTimelineWorkspace(force = false)
                MemoryExploreSubTab.Images -> loadImagesWorkspace(force = false)
                MemoryExploreSubTab.Graph -> if (_state.value.explore.graphContent !is ContentState.Content) loadGraph()
            }
        }

        public fun loadTimelineWorkspace(force: Boolean = false) {
            val seq = timelineSeq.incrementAndGet()
            viewModelScope.launch(dispatchers.io) {
                var targets = _state.value.explore.chatTargets
                if (targets.isEmpty() || force) {
                    when (val chatRes = importBundleRepository.chatTargets()) {
                        is ApiResult.Success -> {
                            targets = chatRes.value
                            _state.update { it.copy(explore = it.explore.copy(chatTargets = targets)) }
                        }

                        is ApiResult.Failure -> {}
                    }
                }
                var chatId = _state.value.explore.selectedTimelineChatId
                if (chatId.isBlank()) {
                    chatId =
                        targets.firstOrNull { !it.chatId.contains("webui", ignoreCase = true) }?.chatId
                            ?: targets.firstOrNull()?.chatId.orEmpty()
                    _state.update { it.copy(explore = it.explore.copy(selectedTimelineChatId = chatId)) }
                }
                if (chatId.isBlank()) {
                    _state.update { it.copy(explore = it.explore.copy(timelineContent = ContentState.Empty)) }
                    return@launch
                }
                _state.update { it.copy(explore = it.explore.copy(timelineContent = ContentState.Loading)) }
                val ex = _state.value.explore
                val nowSec = clock.now().epochSecond.toDouble()
                val timeStart =
                    when (ex.timelineQuickRange) {
                        "24h" -> nowSec - 86_400.0
                        "7d" -> nowSec - 7 * 86_400.0
                        "30d" -> nowSec - 30 * 86_400.0
                        else -> null
                    }
                val res =
                    exploreRepository.timeline(
                        chatId = chatId,
                        timeStart = timeStart,
                        timeEnd = if (timeStart != null) nowSec else null,
                        types = ex.timelineCategoryFilter,
                        limit = ex.timelinePageSize,
                    )
                if (seq != timelineSeq.get()) return@launch
                _state.update { it.copy(explore = it.explore.copy(timelineContent = res.toContentState())) }
            }
        }

        public fun selectTimelineChat(chatId: String) {
            _state.update { it.copy(explore = it.explore.copy(selectedTimelineChatId = chatId)) }
            loadTimelineWorkspace()
        }

        public fun selectTimelineQuickRange(range: String) {
            _state.update { it.copy(explore = it.explore.copy(timelineQuickRange = range)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(timelineQuickRange = range) }
            }
            loadTimelineWorkspace()
        }

        public fun selectTimelineCategory(category: String) {
            _state.update { it.copy(explore = it.explore.copy(timelineCategoryFilter = category)) }
            loadTimelineWorkspace()
        }

        public fun selectTimelinePageSize(size: Int) {
            _state.update { it.copy(explore = it.explore.copy(timelinePageSize = size)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(timelinePageSize = size) }
            }
            loadTimelineWorkspace()
        }

        public fun openTimelineEventDetail(event: MemoryTimelineEvent?) {
            _state.update { it.copy(explore = it.explore.copy(selectedTimelineEvent = event)) }
        }

        // ------------------------------------------------------------------ 图片记忆

        public fun loadImagesWorkspace(
            offset: Int = 0,
            force: Boolean = false,
        ) {
            val seq = imagesSeq.incrementAndGet()
            val chatId = _state.value.explore.selectedImageChatId
            _state.update { it.copy(explore = it.explore.copy(imageOffset = offset, imagesContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val statusRes = exploreRepository.imageStatus()
                val chatsRes =
                    if (force ||
                        _state.value.explore.imageChats
                            .isEmpty()
                    ) {
                        exploreRepository.imageChats()
                    } else {
                        null
                    }
                val listRes = exploreRepository.images(limit = MemoryConstants.DEFAULT_IMAGE_PAGE_SIZE, offset = offset, chatId = chatId)
                if (seq != imagesSeq.get()) return@launch
                _state.update { current ->
                    current.copy(
                        explore =
                            current.explore.copy(
                                imageStatus = (statusRes as? ApiResult.Success)?.value ?: current.explore.imageStatus,
                                imageChats = (chatsRes as? ApiResult.Success)?.value ?: current.explore.imageChats,
                                imagesContent = listRes.toContentState(),
                            ),
                    )
                }
            }
        }

        public fun selectImageChatFilter(chatId: String) {
            _state.update { it.copy(explore = it.explore.copy(selectedImageChatId = chatId)) }
            loadImagesWorkspace(offset = 0)
        }

        public fun openImageDetail(assetId: String) {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ImageDetail(assetId)).copy(
                    explore = current.explore.copy(imageSearchResult = null, imageLightboxOpen = false),
                )
            }
            loadImageDetail(assetId)
        }

        public fun loadImageDetail(assetId: String) {
            _state.update { it.copy(explore = it.explore.copy(imageDetailContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.imageAsset(assetId)
                _state.update {
                    it.copy(
                        explore =
                            it.explore.copy(
                                imageDetailContent =
                                    when (res) {
                                        is ApiResult.Success -> {
                                            val data = res.value
                                            if (data != null) ContentState.Content(data) else ContentState.Empty
                                        }

                                        is ApiResult.Failure -> {
                                            ContentState.Failed(res.error)
                                        }
                                    },
                            ),
                    )
                }
            }
        }

        public fun setImageLightboxOpen(open: Boolean) {
            _state.update { it.copy(explore = it.explore.copy(imageLightboxOpen = open)) }
        }

        public fun updateImageSearchThreshold(threshold: Double) {
            val clamped = threshold.coerceIn(-1.0, 1.0)
            _state.update { it.copy(explore = it.explore.copy(imageSearchThreshold = clamped)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(imageSearchThreshold = clamped) }
            }
        }

        public fun searchSimilarImages(
            assetId: String,
            chatId: String? = null,
        ) {
            val threshold = _state.value.explore.imageSearchThreshold
            _state.update { it.copy(explore = it.explore.copy(imageSearching = true, imageSearchChatId = chatId.orEmpty())) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.searchImages(assetId = assetId, limit = 16, threshold = threshold, chatId = chatId)
                _state.update { it.copy(explore = it.explore.copy(imageSearching = false)) }
                when (res) {
                    is ApiResult.Success -> _state.update { it.copy(explore = it.explore.copy(imageSearchResult = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun deleteImageOccurrence(
            assetId: String,
            occurrenceId: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.deleteImageOccurrence(occurrenceId)) {
                    is ApiResult.Success -> {
                        if (res.value) {
                            showFeedback("已删除出现记录并同步释放图片资产")
                            closeSubPage()
                            loadImagesWorkspace(offset = 0)
                        } else {
                            showFeedback("已删除图片出现记录")
                            loadImageDetail(assetId)
                        }
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun addOrReviseImageObservation(
            assetId: String,
            occurrenceId: String,
            text: String,
            supersedesId: String?,
        ) {
            if (text.isBlank()) {
                showFeedback("图片说明不能为空", isError = true)
                return
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.createImageObservation(occurrenceId, text, supersedesId)) {
                    is ApiResult.Success -> {
                        showFeedback("已保存图片认知说明")
                        loadImageDetail(assetId)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun invalidateImageLink(
            assetId: String,
            linkId: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.invalidateImageLink(linkId)) {
                    is ApiResult.Success -> {
                        showFeedback("已使关联失效")
                        loadImageDetail(assetId)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun openImageMaintenance() {
            _state.update { current -> pushSubPage(current, MemorySubPage.ImageMaintenance) }
            loadImageMaintenance()
        }

        public fun loadImageMaintenance() {
            val ex = _state.value.explore
            viewModelScope.launch(dispatchers.io) {
                val statusRes = exploreRepository.imageStatus()
                val jobsRes = exploreRepository.imageJobs(limit = 50, offset = 0, status = ex.imageJobsStatusFilter)
                val wbRes = exploreRepository.imageWritebackJobs(limit = 50, offset = 0, status = ex.imageWritebackStatusFilter)
                _state.update { current ->
                    current.copy(
                        explore =
                            current.explore.copy(
                                imageStatus = (statusRes as? ApiResult.Success)?.value ?: current.explore.imageStatus,
                                imageJobsTotal = (jobsRes as? ApiResult.Success)?.value?.first ?: current.explore.imageJobsTotal,
                                imageJobs = (jobsRes as? ApiResult.Success)?.value?.second ?: current.explore.imageJobs,
                                imageWritebackTotal = (wbRes as? ApiResult.Success)?.value?.first ?: current.explore.imageWritebackTotal,
                                imageWritebackJobs = (wbRes as? ApiResult.Success)?.value?.second ?: current.explore.imageWritebackJobs,
                            ),
                    )
                }
            }
        }

        public fun filterImageMaintenanceQueues(
            jobStatus: String? = null,
            writebackStatus: String? = null,
        ) {
            _state.update { current ->
                current.copy(
                    explore =
                        current.explore.copy(
                            imageJobsStatusFilter = jobStatus ?: current.explore.imageJobsStatusFilter,
                            imageWritebackStatusFilter = writebackStatus ?: current.explore.imageWritebackStatusFilter,
                        ),
                )
            }
            loadImageMaintenance()
        }

        public fun runImageReindexRound() {
            _state.update { it.copy(explore = it.explore.copy(imageMaintenanceBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.reindexImages()
                _state.update { it.copy(explore = it.explore.copy(imageMaintenanceBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("本轮索引推进完成：领取 ${res.value.first} 条，处理 ${res.value.second} 条")
                        loadImageMaintenance()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun retryFailedImageJobs() {
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.retryImageJobs()) {
                    is ApiResult.Success -> {
                        showFeedback("已重置 ${res.value} 条失败嵌入/描述任务")
                        loadImageMaintenance()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun retryFailedImageWritebackJobs() {
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.retryImageWritebackJobs()) {
                    is ApiResult.Success -> {
                        showFeedback("已重置 ${res.value} 条失败写回任务")
                        loadImageMaintenance()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun runImageBackfill(
            preview: Boolean,
            beforeId: Int? = null,
            upperId: Int? = null,
        ) {
            _state.update { it.copy(explore = it.explore.copy(imageMaintenanceBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.backfillImages(limit = 500, beforeId = beforeId, upperId = upperId, preview = preview)
                _state.update { it.copy(explore = it.explore.copy(imageMaintenanceBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(explore = it.explore.copy(imageBackfillResult = res.value)) }
                        showFeedback(
                            if (preview) {
                                "预检扫描 ${res.value.scannedMessages} 条消息"
                            } else {
                                "回填完成：处理 ${res.value.processedMessages} 条，失败 ${res.value.failedMessages} 条"
                            },
                        )
                        if (!preview) loadImageMaintenance()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 知识图谱

        public fun openGraphFullScreen() {
            _state.update { current -> pushSubPage(current, MemorySubPage.GraphFull) }
            if (_state.value.explore.graphContent !is ContentState.Content) {
                loadGraph()
            }
        }

        public fun loadGraph(limit: Int = _state.value.explore.graphNodeLimit) {
            val seq = graphSeq.incrementAndGet()
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphNodeLimit = limit,
                            graphContent = ContentState.Loading,
                            graphSelectedPreviewNodeId = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(graphNodeLimit = limit) }
                var res = exploreRepository.graph(limit = limit)
                // 服务端按实体名 ASCII 序截取节点，当存在真实关系但前段切片未命中任何连线时，自动补拉完整连通关系集。
                val initial = (res as? ApiResult.Success)?.value
                if (
                    initial != null &&
                    initial.edges.isEmpty() &&
                    initial.totalEdges > 0 &&
                    initial.nodes.size < initial.totalNodes
                ) {
                    val expandedLimit = initial.totalNodes.coerceIn(limit, 6000)
                    val fullRes = exploreRepository.graph(limit = expandedLimit)
                    if (fullRes is ApiResult.Success) {
                        res = fullRes
                    }
                }
                if (seq != graphSeq.get()) return@launch
                _state.update { it.copy(explore = it.explore.copy(graphContent = res.toContentState())) }
            }
        }

        public fun setGraphConnectedOnly(connectedOnly: Boolean) {
            _state.update { it.copy(explore = it.explore.copy(graphConnectedOnly = connectedOnly)) }
        }

        public fun selectGraphPreviewNode(nodeId: String?) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphSelectedPreviewNodeId = nodeId,
                            graphFocusNodeId = nodeId ?: it.explore.graphFocusNodeId,
                        ),
                )
            }
        }

        public fun setGraphViewMode(mode: GraphCanvasViewMode) {
            _state.update { it.copy(explore = it.explore.copy(graphViewMode = mode)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update {
                    it.copy(graphViewMode = if (mode == GraphCanvasViewMode.EvidenceGraph) "evidence" else "entity")
                }
            }
        }

        public fun toggleGraphListMode() {
            _state.update { it.copy(explore = it.explore.copy(graphShowListMode = !it.explore.graphShowListMode)) }
        }

        public fun updateGraphSearchQuery(query: String) {
            _state.update { it.copy(explore = it.explore.copy(graphSearchQuery = query)) }
        }

        public fun searchGraph() {
            val query = _state.value.explore.graphSearchQuery
            val snapshot = (_state.value.explore.graphContent as? ContentState.Content)?.value
            _state.update { it.copy(explore = it.explore.copy(graphSearching = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.searchGraphWithFallback(query = query, limit = 50, loadedSnapshot = snapshot)
                _state.update { it.copy(explore = it.explore.copy(graphSearching = false)) }
                when (res) {
                    is ApiResult.Success -> _state.update { it.copy(explore = it.explore.copy(graphSearchResult = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun activateEvidenceGraph(
            graph: MemoryEvidenceGraph,
            label: String,
        ) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            activeEvidenceGraph = graph,
                            activeEvidenceLabel = label,
                            graphViewMode = GraphCanvasViewMode.EvidenceGraph,
                            graphShowListMode = false,
                            graphSelectedPreviewNodeId = null,
                        ),
                )
            }
        }

        public fun openNodeEvidenceGraph(nodeId: String) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphDetailLoading = true,
                            graphSelectedPreviewNodeId = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.nodeDetail(nodeId)) {
                    is ApiResult.Success -> {
                        val nodeDetail = res.value
                        val evGraph = nodeDetail?.evidenceGraph
                        if (evGraph != null && evGraph.nodes.isNotEmpty()) {
                            val label = nodeDetail.name.ifBlank { nodeId }
                            _state.update {
                                it.copy(
                                    explore =
                                        it.explore.copy(
                                            graphDetailLoading = false,
                                            activeEvidenceGraph = evGraph,
                                            activeEvidenceLabel = label,
                                            graphViewMode = GraphCanvasViewMode.EvidenceGraph,
                                            graphShowListMode = false,
                                        ),
                                )
                            }
                        } else {
                            _state.update { it.copy(explore = it.explore.copy(graphDetailLoading = false)) }
                            showFeedback("该实体暂无可展开的证据子图")
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(explore = it.explore.copy(graphDetailLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun inspectGraphNode(nodeId: String) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphDetailLoading = true,
                            selectedEdgeDetail = null,
                            selectedParagraphDetail = null,
                            graphFocusNodeId = nodeId,
                            graphFocusToken = it.explore.graphFocusToken + 1,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.nodeDetail(nodeId)) {
                    is ApiResult.Success -> {
                        val nodeDetail = res.value
                        val ev = nodeDetail?.evidenceGraph
                        val label = nodeDetail?.name.orEmpty().ifBlank { nodeId }
                        _state.update {
                            it.copy(
                                explore =
                                    it.explore.copy(
                                        graphDetailLoading = false,
                                        selectedNodeDetail = nodeDetail,
                                        activeEvidenceGraph = ev ?: it.explore.activeEvidenceGraph,
                                        activeEvidenceLabel =
                                            if (ev != null) {
                                                label
                                            } else {
                                                it.explore.activeEvidenceLabel
                                            },
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(explore = it.explore.copy(graphDetailLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun inspectGraphEdge(
            source: String,
            target: String,
        ) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphDetailLoading = true,
                            selectedNodeDetail = null,
                            selectedParagraphDetail = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.edgeDetail(source, target)) {
                    is ApiResult.Success -> {
                        _state.update {
                            val ev = res.value?.evidenceGraph
                            it.copy(
                                explore =
                                    it.explore.copy(
                                        graphDetailLoading = false,
                                        selectedEdgeDetail = res.value,
                                        activeEvidenceGraph = ev ?: it.explore.activeEvidenceGraph,
                                        activeEvidenceLabel =
                                            if (ev != null) {
                                                "$source → $target"
                                            } else {
                                                it.explore.activeEvidenceLabel
                                            },
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(explore = it.explore.copy(graphDetailLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun inspectGraphParagraph(paragraphHash: String) {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            graphDetailLoading = true,
                            selectedNodeDetail = null,
                            selectedEdgeDetail = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                when (val res = exploreRepository.paragraphDetail(paragraphHash)) {
                    is ApiResult.Success -> {
                        _state.update {
                            val ev = res.value?.evidenceGraph
                            it.copy(
                                explore =
                                    it.explore.copy(
                                        graphDetailLoading = false,
                                        selectedParagraphDetail = res.value,
                                        activeEvidenceGraph = ev ?: it.explore.activeEvidenceGraph,
                                        activeEvidenceLabel =
                                            if (ev != null) {
                                                "原文段落"
                                            } else {
                                                it.explore.activeEvidenceLabel
                                            },
                                        graphViewMode =
                                            if (ev != null) {
                                                GraphCanvasViewMode.EvidenceGraph
                                            } else {
                                                it.explore.graphViewMode
                                            },
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(explore = it.explore.copy(graphDetailLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun dismissGraphDetail() {
            _state.update {
                it.copy(
                    explore =
                        it.explore.copy(
                            selectedNodeDetail = null,
                            selectedEdgeDetail = null,
                            selectedParagraphDetail = null,
                        ),
                )
            }
        }

        public fun createGraphNode(
            name: String,
            reason: String,
        ) {
            if (name.isBlank()) {
                showFeedback("节点名称不能为空", isError = true)
                return
            }
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.createNode(name, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已新增节点「${res.value}」")
                        loadGraph()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun renameGraphNode(
            oldName: String,
            newName: String,
            reason: String,
        ) {
            if (newName.isBlank()) {
                showFeedback("新名称不能为空", isError = true)
                return
            }
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.renameNode(oldName, newName, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已重命名为「${res.value}」")
                        dismissGraphDetail()
                        loadGraph()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteGraphNodeDirect(
            name: String,
            reason: String,
        ) {
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.deleteNode(name, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已删除节点「$name」")
                        dismissGraphDetail()
                        loadGraph()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun createGraphEdge(
            subject: String,
            predicate: String,
            objectName: String,
            confidence: Double,
            reason: String,
        ) {
            if (subject.isBlank() || predicate.isBlank() || objectName.isBlank()) {
                showFeedback("主语、关系与宾语均不能为空", isError = true)
                return
            }
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.createEdge(subject, predicate, objectName, confidence, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已创建关系边")
                        loadGraph()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun updateGraphEdgeWeight(
            hash: String,
            subject: String,
            objectName: String,
            weight: Double,
            reason: String,
        ) {
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.updateEdgeWeight(hash, subject, objectName, weight, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已更新 ${res.value} 条关系权重")
                        loadGraph()
                        if (subject.isNotBlank() && objectName.isNotBlank()) {
                            inspectGraphEdge(subject, objectName)
                        }
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteGraphEdgeDirect(
            hash: String,
            subject: String,
            objectName: String,
            reason: String,
        ) {
            _state.update { it.copy(explore = it.explore.copy(graphMutating = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = exploreRepository.deleteEdge(hash, subject, objectName, reason)
                _state.update { it.copy(explore = it.explore.copy(graphMutating = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已删除关系边")
                        dismissGraphDetail()
                        loadGraph()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 视角三：导入队列、向导与记忆包

        public fun selectTransferSubTab(subTab: MemoryTransferSubTab) {
            _state.update { it.copy(transfer = it.transfer.copy(subTab = subTab)) }
            if (subTab == MemoryTransferSubTab.Queue) {
                loadImportTasks()
            } else {
                loadBundles()
            }
        }

        public fun loadImportTasks() {
            _state.update { it.copy(transfer = it.transfer.copy(tasksContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res = importBundleRepository.tasks()
                when (res) {
                    is ApiResult.Success -> {
                        val (items, settings) = res.value
                        processImportTaskTerminalTransitions(items)
                        _state.update { current ->
                            current.copy(
                                transfer =
                                    current.transfer.copy(
                                        tasksContent = ContentState.Content(items),
                                        settings = settings ?: current.transfer.settings,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(transfer = it.transfer.copy(tasksContent = ContentState.Failed(res.error))) }
                    }
                }
            }
        }

        public fun openImportGuide() {
            _state.update { it.copy(transfer = it.transfer.copy(guideSheetOpen = true)) }
            if (_state.value.transfer.guideMarkdown != null) return
            viewModelScope.launch(dispatchers.io) {
                when (val res = importBundleRepository.guide()) {
                    is ApiResult.Success -> _state.update { it.copy(transfer = it.transfer.copy(guideMarkdown = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun dismissImportGuide() {
            _state.update { it.copy(transfer = it.transfer.copy(guideSheetOpen = false)) }
        }

        public fun openImportTaskDetail(taskId: String) {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ImportTaskDetail(taskId)).copy(
                    transfer = current.transfer.copy(selectedTaskFileId = null, chunksPage = null),
                )
            }
            loadImportTaskDetail(taskId)
        }

        public fun loadImportTaskDetail(taskId: String) {
            _state.update { it.copy(transfer = it.transfer.copy(taskDetailContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                refreshImportTaskDetailSilent(taskId, showError = true)
            }
        }

        private suspend fun refreshImportTaskDetailSilent(
            taskId: String,
            showError: Boolean = false,
        ) {
            when (val res = importBundleRepository.task(taskId, includeChunks = false)) {
                is ApiResult.Success -> {
                    val detail = res.value
                    _state.update {
                        it.copy(
                            transfer =
                                it.transfer.copy(
                                    taskDetailContent = if (detail != null) ContentState.Content(detail) else ContentState.Empty,
                                ),
                        )
                    }
                }

                is ApiResult.Failure -> {
                    if (showError) {
                        _state.update { it.copy(transfer = it.transfer.copy(taskDetailContent = ContentState.Failed(res.error))) }
                    }
                }
            }
        }

        public fun loadImportFileChunks(
            taskId: String,
            fileId: String,
            offset: Int = 0,
        ) {
            _state.update { it.copy(transfer = it.transfer.copy(selectedTaskFileId = fileId, chunksLoading = true)) }
            viewModelScope.launch(dispatchers.io) {
                when (val res = importBundleRepository.taskChunks(taskId, fileId, offset = offset, limit = 50)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(transfer = it.transfer.copy(chunksPage = res.value, chunksLoading = false))
                        }
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(transfer = it.transfer.copy(chunksLoading = false)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun cancelImportTask(taskId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = importBundleRepository.cancelTask(taskId)) {
                    is ApiResult.Success -> {
                        showFeedback("已发送取消请求（当前状态：${res.value?.status.orEmpty()}）")
                        loadImportTaskDetail(taskId)
                        loadImportTasks()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun retryImportTask(
            taskId: String,
            fileConcurrency: Int?,
            chunkConcurrency: Int?,
        ) {
            viewModelScope.launch(dispatchers.io) {
                val res =
                    importBundleRepository.retryTask(
                        taskId = taskId,
                        fileConcurrency = fileConcurrency,
                        chunkConcurrency = chunkConcurrency,
                    )
                when (res) {
                    is ApiResult.Success -> {
                        val nextId = res.value?.taskId ?: taskId
                        seenActiveImportTaskIds.add(nextId)
                        showFeedback("已提交重试任务 $nextId")
                        openImportTaskDetail(nextId)
                        loadImportTasks()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun openImportWizard() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.ImportWizard).copy(
                    section = MemorySection.Transfer,
                    transfer = current.transfer.copy(wizardResolvedPath = null),
                )
            }
            loadImportWizardMetadata()
        }

        public fun updateImportWizard(transform: (MemoryTransferUiState) -> MemoryTransferUiState) {
            _state.update { it.copy(transfer = transform(it.transfer)) }
        }

        public fun addImportUploadFiles(files: List<MemoryImportUploadFile>) {
            _state.update { current ->
                current.copy(transfer = current.transfer.copy(wizardUploadFiles = current.transfer.wizardUploadFiles + files))
            }
        }

        public fun removeImportUploadFile(index: Int) {
            _state.update { current ->
                val list = current.transfer.wizardUploadFiles.filterIndexed { idx, _ -> idx != index }
                current.copy(transfer = current.transfer.copy(wizardUploadFiles = list))
            }
        }

        public fun checkWizardPath(
            alias: String,
            relativePath: String,
            mustExist: Boolean = true,
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = importBundleRepository.resolvePath(alias, relativePath, mustExist)) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(transfer = it.transfer.copy(wizardResolvedPath = res.value)) }
                        showFeedback("路径校验成功：${res.value.resolvedPath}")
                    }

                    is ApiResult.Failure -> {
                        _state.update { it.copy(transfer = it.transfer.copy(wizardResolvedPath = null)) }
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun submitImportWizard() {
            val tr = _state.value.transfer
            _state.update { it.copy(transfer = it.transfer.copy(wizardSubmitting = true, wizardUploadProgress = null)) }
            viewModelScope.launch(dispatchers.io) {
                val res: ApiResult<MemoryImportTaskSummary?> =
                    when (tr.wizardMode) {
                        ImportWizardMode.Paste -> {
                            importBundleRepository.createPasteTask(
                                content = tr.wizardContentText,
                                name = tr.wizardName,
                                inputMode = tr.wizardInputMode,
                                scopeType = tr.wizardScopeType,
                                chatId = tr.wizardChatId,
                                llmEnabled = tr.wizardLlmEnabled,
                                dedupePolicy = tr.wizardDedupePolicy,
                                fileConcurrency = null,
                                chunkConcurrency = null,
                                narrativeWindowSize = null,
                                narrativeOverlap = null,
                                factualTargetSize = null,
                            )
                        }

                        ImportWizardMode.Upload -> {
                            importBundleRepository.uploadFilesTask(
                                files = tr.wizardUploadFiles,
                                name = tr.wizardName,
                                inputMode = tr.wizardInputMode,
                                scopeType = tr.wizardScopeType,
                                chatId = tr.wizardChatId,
                                llmEnabled = tr.wizardLlmEnabled,
                                dedupePolicy = tr.wizardDedupePolicy,
                                fileConcurrency = null,
                                chunkConcurrency = null,
                                narrativeWindowSize = null,
                                narrativeOverlap = null,
                                factualTargetSize = null,
                                onProgress = { done, total ->
                                    _state.update { it.copy(transfer = it.transfer.copy(wizardUploadProgress = done to total)) }
                                },
                            )
                        }

                        ImportWizardMode.RawScan -> {
                            importBundleRepository.createRawScanTask(
                                alias = tr.wizardPathAlias,
                                relativePath = tr.wizardRelativePath,
                                recursive = tr.wizardRecursive,
                                inputMode = tr.wizardInputMode,
                                scopeType = tr.wizardScopeType,
                                chatId = tr.wizardChatId,
                                llmEnabled = tr.wizardLlmEnabled,
                                dedupePolicy = tr.wizardDedupePolicy,
                            )
                        }

                        ImportWizardMode.LpmmOpenie -> {
                            importBundleRepository.createLpmmOpenieTask(
                                alias = tr.wizardPathAlias,
                                relativePath = tr.wizardRelativePath,
                                includeAllJson = tr.wizardIncludeAllJson,
                                scopeType = tr.wizardScopeType,
                                chatId = tr.wizardChatId,
                                dedupePolicy = tr.wizardDedupePolicy,
                                llmEnabled = tr.wizardLlmEnabled,
                            )
                        }

                        ImportWizardMode.LpmmConvert -> {
                            importBundleRepository.createLpmmConvertTask(
                                alias = tr.wizardPathAlias,
                                relativePath = tr.wizardRelativePath,
                                targetAlias = tr.wizardTargetAlias,
                                targetRelativePath = tr.wizardTargetRelativePath,
                                dimension = null,
                                batchSize = null,
                            )
                        }

                        ImportWizardMode.TemporalBackfill -> {
                            importBundleRepository.createTemporalBackfillTask(
                                dryRun = tr.wizardDryRun,
                                noCreatedFallback = tr.wizardNoCreatedFallback,
                                limit = tr.wizardLimitText.trim().toIntOrNull(),
                            )
                        }

                        ImportWizardMode.MaiBotMigration -> {
                            importBundleRepository.createMaiBotMigrationTask(
                                sourceDb = tr.wizardSourceDb,
                                dryRun = tr.wizardDryRun,
                                verifyOnly = tr.wizardVerifyOnly,
                                startId = null,
                                endId = null,
                            )
                        }
                    }
                _state.update { it.copy(transfer = it.transfer.copy(wizardSubmitting = false, wizardUploadProgress = null)) }
                when (res) {
                    is ApiResult.Success -> {
                        val created = res.value
                        if (created != null) {
                            seenActiveImportTaskIds.add(created.taskId)
                            showFeedback("已创建导入任务 ${created.taskId}")
                            openImportTaskDetail(created.taskId)
                        } else {
                            showFeedback("导入任务已提交")
                            closeSubPage()
                        }
                        loadImportTasks()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 记忆包

        public fun loadBundles() {
            _state.update { it.copy(transfer = it.transfer.copy(bundlesContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res = importBundleRepository.bundles()
                _state.update { it.copy(transfer = it.transfer.copy(bundlesContent = res.toContentState())) }
            }
        }

        public fun openBundleExport() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.BundleExport).copy(transfer = current.transfer.copy(exportResult = null))
            }
        }

        public fun openBundleImport() {
            _state.update { current ->
                pushSubPage(current, MemorySubPage.BundleImport).copy(
                    transfer = current.transfer.copy(importBundlePreview = null, importBundleResult = null),
                )
            }
        }

        public fun runBundleExport(preview: Boolean) {
            val tr = _state.value.transfer
            _state.update { it.copy(transfer = it.transfer.copy(exportBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    importBundleRepository.exportBundle(
                        contentLevel = tr.exportContentLevel,
                        selectorType = tr.exportSelectorType,
                        selectorValue = tr.exportSelectorValue,
                        packageName = tr.exportPkgName.ifBlank { "MaiBot Memory Bundle" },
                        packageVersion = tr.exportPkgVersion.ifBlank { "1.0.0" },
                        packageId = tr.exportPkgId.ifBlank { "bundle-${clock.now().epochSecond}" },
                        packageDescription = tr.exportPkgDescription,
                        packageAuthor = tr.exportPkgAuthor,
                        includeVectors = tr.exportIncludeVectors,
                        includeImages = tr.exportIncludeImages,
                        includeImageRelated = tr.exportIncludeImageRelated,
                        preview = preview,
                    )
                _state.update { it.copy(transfer = it.transfer.copy(exportBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(transfer = it.transfer.copy(exportResult = res.value)) }
                        showFeedback(if (preview) "记忆包导出预览已就绪" else "记忆包已生成：${res.value.fileName}")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public suspend fun downloadBundleToTempFile(
            fileName: String,
            tempFile: File,
        ): ApiResult<File> {
            _state.update { it.copy(transfer = it.transfer.copy(bundleDownloadProgress = 0L to -1L)) }
            val res =
                importBundleRepository.downloadBundle(
                    fileName = fileName,
                    targetFile = tempFile,
                    onProgress = { done, total ->
                        _state.update { it.copy(transfer = it.transfer.copy(bundleDownloadProgress = done to total)) }
                    },
                )
            _state.update { it.copy(transfer = it.transfer.copy(bundleDownloadProgress = null)) }
            return when (res) {
                is ApiResult.Success -> ApiResult.Success(tempFile)
                is ApiResult.Failure -> res
            }
        }

        public fun previewPickedBundleFile(
            file: File,
            displayName: String,
        ) {
            _state.update {
                it.copy(
                    transfer =
                        it.transfer.copy(
                            importBundleFileName = displayName,
                            importBundleFilePath = file.absolutePath,
                            importBundlePreview = null,
                            importBundleResult = null,
                            importBundleBusy = true,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    importBundleRepository.importBundle(
                        bundleFile = file,
                        displayName = displayName,
                        preview = true,
                        scopeType = null,
                        chatId = null,
                        mode = null,
                    )
                _state.update { it.copy(transfer = it.transfer.copy(importBundleBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(transfer = it.transfer.copy(importBundlePreview = res.value)) }
                        showFeedback("记忆包预检完成")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun executeBundleInstall() {
            val tr = _state.value.transfer
            val file = File(tr.importBundleFilePath)
            if (!file.exists()) {
                showFeedback("请先重新选取记忆包文件", isError = true)
                return
            }
            _state.update { it.copy(transfer = it.transfer.copy(importBundleBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    importBundleRepository.importBundle(
                        bundleFile = file,
                        displayName = tr.importBundleFileName.ifBlank { file.name },
                        preview = false,
                        scopeType = tr.importBundleScopeType,
                        chatId = tr.importBundleChatId,
                        mode = tr.importBundleMode,
                    )
                _state.update { it.copy(transfer = it.transfer.copy(importBundleBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(transfer = it.transfer.copy(importBundleResult = res.value)) }
                        showFeedback(if (res.value.alreadyInstalled) "同版本记忆包已安装" else "记忆包安装完成")
                        loadBundles()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun uninstallBundle(installationId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = importBundleRepository.uninstallBundle(installationId)) {
                    is ApiResult.Success -> {
                        showFeedback(res.value.message.ifBlank { "已卸载记忆包" })
                        loadBundles()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 视角四：六大治理工作台

        public fun openGovernanceSubPage(subPage: MemorySubPage) {
            _state.update { current -> pushSubPage(current, subPage) }
            when (subPage) {
                MemorySubPage.GovernanceCorrection -> {
                    loadCorrectionPlans()
                    ensureSelectorsDataLoaded()
                }

                MemorySubPage.GovernanceMaintenance -> {
                    loadLifecycleAndRecycleBin()
                }

                MemorySubPage.GovernanceEpisodes -> {
                    loadEpisodesWorkspace()
                    ensureSelectorsDataLoaded()
                }

                MemorySubPage.GovernanceFeedback -> {
                    loadFeedbacks()
                }

                MemorySubPage.GovernanceTuning -> {
                    loadTuningWorkspace()
                }

                MemorySubPage.GovernanceDelete -> {
                    loadDeleteWorkspace()
                }

                else -> {}
            }
        }

        public fun updateGovernance(transform: (MemoryGovernanceUiState) -> MemoryGovernanceUiState) {
            _state.update { it.copy(governance = transform(it.governance)) }
        }

        // --- 内容修正 ---

        public fun loadCorrectionPlans() {
            _state.update { it.copy(governance = it.governance.copy(correctionPlansContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.correctionPlans(limit = 50)
                _state.update { it.copy(governance = it.governance.copy(correctionPlansContent = res.toContentState())) }
            }
        }

        public fun previewCorrectionPlan() {
            val g = _state.value.governance
            if (g.correctionRequestText.isBlank()) {
                showFeedback("请输入自然语言修正指令", isError = true)
                return
            }
            val usePersonId = g.correctionPersonLookupMode == "id"
            val effectivePersonId = if (usePersonId) g.correctionPersonId.trim() else ""
            val effectivePersonKeyword = if (!usePersonId) g.correctionPersonKeyword.trim() else ""
            if (g.correctionScope == "person_profile" && effectivePersonId.isBlank() && effectivePersonKeyword.isBlank()) {
                showFeedback("修正人物画像时请先选择或输入目标人物", isError = true)
                return
            }
            val targets =
                if (g.correctionTargetType.isNotBlank() && g.correctionTargetId.isNotBlank()) {
                    listOf(g.correctionTargetType to g.correctionTargetId)
                } else {
                    emptyList()
                }
            val limit =
                g.correctionCandidateLimit
                    .trim()
                    .toIntOrNull()
                    ?.takeIf { it > 0 }
            _state.update { it.copy(governance = it.governance.copy(correctionBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    governanceRepository.previewCorrection(
                        requestText = g.correctionRequestText,
                        scope = g.correctionScope,
                        personId = effectivePersonId.takeIf { it.isNotBlank() },
                        personKeyword = effectivePersonKeyword.takeIf { it.isNotBlank() },
                        chatId = g.correctionChatId.trim().takeIf { it.isNotBlank() },
                        targets = targets,
                        limit = limit,
                        reason = g.correctionReason.trim().takeIf { it.isNotBlank() },
                    )
                _state.update { it.copy(governance = it.governance.copy(correctionBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                governance =
                                    it.governance.copy(
                                        activeCorrectionPlan = res.value,
                                        correctionDetailSheetOpen = true,
                                    ),
                            )
                        }
                        loadCorrectionPlans()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun loadCorrectionPlanDetail(planId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.correctionPlan(planId)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                governance =
                                    it.governance.copy(
                                        activeCorrectionPlan = res.value,
                                        correctionDetailSheetOpen = true,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun dismissCorrectionDetailSheet() {
            _state.update { it.copy(governance = it.governance.copy(correctionDetailSheetOpen = false)) }
        }

        public fun executeCorrectionPlan(planId: String) {
            _state.update { it.copy(governance = it.governance.copy(correctionBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.executeCorrection(planId)
                _state.update { it.copy(governance = it.governance.copy(correctionBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                governance =
                                    it.governance.copy(
                                        activeCorrectionPlan = res.value.plan ?: it.governance.activeCorrectionPlan,
                                        lastExecutionSummary = res.value,
                                    ),
                            )
                        }
                        showFeedback("计划已执行：写入 ${res.value.storedCount} 项，标旧 ${res.value.supersededCount} 项")
                        loadCorrectionPlans()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun rollbackCorrectionPlan(
            planId: String,
            reason: String,
        ) {
            _state.update { it.copy(governance = it.governance.copy(correctionBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.rollbackCorrectionPlan(planId, reason)
                _state.update { it.copy(governance = it.governance.copy(correctionBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            val nextPlan = res.value.plan ?: it.governance.activeCorrectionPlan
                            it.copy(governance = it.governance.copy(activeCorrectionPlan = nextPlan))
                        }
                        showFeedback("已回滚计划：恢复目标 ${res.value.restoredTargetCount} 项")
                        loadCorrectionPlans()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // --- 状态维护与 V5 生命周期 ---

        public fun loadLifecycleAndRecycleBin(target: String = _state.value.governance.maintenanceTarget) {
            val useV5 = _state.value.governance.recycleUseV5
            _state.update { it.copy(governance = it.governance.copy(lifecycleContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val statusRes = governanceRepository.lifecycleStatus(target = target)
                val recycleRes = governanceRepository.recycleBin(useV5 = useV5, limit = 100)
                _state.update { current ->
                    current.copy(
                        governance =
                            current.governance.copy(
                                lifecycleContent = statusRes.toContentState(),
                                recycleItems = (recycleRes as? ApiResult.Success)?.value ?: current.governance.recycleItems,
                            ),
                    )
                }
            }
        }

        public fun toggleRecycleSource(useV5: Boolean) {
            _state.update { it.copy(governance = it.governance.copy(recycleUseV5 = useV5)) }
            loadLifecycleAndRecycleBin()
        }

        public fun runMaintenanceAction(
            action: String,
            explicitTarget: String? = null,
        ) {
            val g = _state.value.governance
            val target = (explicitTarget ?: g.maintenanceTarget).trim()
            if (target.isBlank()) {
                showFeedback("请输入关系哈希或关键词", isError = true)
                return
            }
            val hours = g.maintenanceProtectHours.trim().toDoubleOrNull()
            val strength = g.maintenanceStrength.trim().toDoubleOrNull() ?: 1.0
            _state.update { it.copy(governance = it.governance.copy(maintenanceBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    when (action) {
                        "reinforce" -> governanceRepository.reinforce(target)
                        "v5_reinforce" -> governanceRepository.v5Reinforce(target, strength, g.maintenanceReason)
                        "weaken" -> governanceRepository.weaken(target, strength, g.maintenanceReason)
                        "freeze" -> governanceRepository.freeze(target)
                        "protect" -> governanceRepository.protect(target, hours)
                        "remember_forever" -> governanceRepository.rememberForever(target, strength, g.maintenanceReason)
                        "forget" -> governanceRepository.forget(target, strength, g.maintenanceReason)
                        "restore" -> governanceRepository.restore(target)
                        else -> governanceRepository.v5Restore(target, g.maintenanceReason)
                    }
                _state.update { it.copy(governance = it.governance.copy(maintenanceBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("操作 ${res.value.action} 成功，影响 ${res.value.affectedCount} 条关系")
                        loadLifecycleAndRecycleBin(target)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // --- 情景记忆 ---

        public fun loadEpisodesWorkspace() {
            val g = _state.value.governance
            _state.update { it.copy(governance = it.governance.copy(episodesContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val statusRes = governanceRepository.episodeStatus()
                val listRes = governanceRepository.episodes(query = g.episodeQuery, source = g.episodeSource, limit = 60)
                _state.update { current ->
                    current.copy(
                        governance =
                            current.governance.copy(
                                episodeStatus = (statusRes as? ApiResult.Success)?.value ?: current.governance.episodeStatus,
                                episodesContent = listRes.toContentState(),
                            ),
                    )
                }
            }
        }

        public fun loadEpisodeDetail(episodeId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.episode(episodeId)) {
                    is ApiResult.Success -> _state.update { it.copy(governance = it.governance.copy(selectedEpisodeDetail = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun processPendingEpisodes() {
            _state.update { it.copy(governance = it.governance.copy(episodeBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.processPendingEpisodes()
                _state.update { it.copy(governance = it.governance.copy(episodeBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("待办推进完成：处理 ${res.value.processed} 来源，重建 ${res.value.rebuilt}，未完 ${res.value.unfinished}")
                        loadEpisodesWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun rebuildEpisodes(
            source: String,
            all: Boolean,
        ) {
            _state.update { it.copy(governance = it.governance.copy(episodeBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.rebuildEpisodes(source = source, all = all)
                _state.update { it.copy(governance = it.governance.copy(episodeBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("情景重建完成：产出 ${res.value.episodeCount} 条情景，失败 ${res.value.failed}")
                        loadEpisodesWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun checkEpisodeBackfill() {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.episodeBackfill()) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(governance = it.governance.copy(episodeBackfillInfo = res.value)) }
                        showFeedback("迁移回填待处理候选：${res.value.candidates} 条")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun discardEpisodeBackfill() {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.discardEpisodeBackfill()) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(governance = it.governance.copy(episodeBackfillInfo = res.value)) }
                        showFeedback("已丢弃 ${res.value.discarded} 条遗留回填任务")
                        loadEpisodesWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // --- 自动反馈纠错 ---

        public fun loadFeedbacks() {
            val g = _state.value.governance
            _state.update { it.copy(governance = it.governance.copy(feedbacksContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val res =
                    governanceRepository.feedbackCorrections(
                        limit = 50,
                        status = g.feedbackStatusFilter,
                        rollbackStatus = g.feedbackRollbackFilter,
                        query = g.feedbackQuery,
                    )
                _state.update { it.copy(governance = it.governance.copy(feedbacksContent = res.toContentState())) }
            }
        }

        public fun loadFeedbackDetail(taskId: Long) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.feedbackCorrection(taskId)) {
                    is ApiResult.Success -> _state.update { it.copy(governance = it.governance.copy(selectedFeedbackDetail = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun rollbackFeedbackCorrection(
            taskId: Long,
            reason: String,
        ) {
            _state.update { it.copy(governance = it.governance.copy(feedbackBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.rollbackFeedbackCorrection(taskId, reason)
                _state.update { it.copy(governance = it.governance.copy(feedbackBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已回退反馈纠错任务 #$taskId，恢复关系 ${res.value.second} 条")
                        loadFeedbackDetail(taskId)
                        loadFeedbacks()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // --- 检索调优 ---

        public fun loadTuningWorkspace() {
            _state.update { it.copy(governance = it.governance.copy(tuningTasksContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val settingsRes = governanceRepository.tuningSettings()
                val profileRes = governanceRepository.tuningProfile()
                val tasksRes = governanceRepository.tuningTasks()
                val tasksList = (tasksRes as? ApiResult.Success)?.value.orEmpty()
                tasksList.filter { it.isActive }.forEach { seenActiveTuningTaskIds.add(it.taskId) }
                _state.update { current ->
                    current.copy(
                        governance =
                            current.governance.copy(
                                tuningSettings = (settingsRes as? ApiResult.Success)?.value ?: current.governance.tuningSettings,
                                tuningProfile = (profileRes as? ApiResult.Success)?.value ?: current.governance.tuningProfile,
                                tuningTasksContent = tasksRes.toContentState(),
                            ),
                    )
                }
                if (_state.value.governance.selectedTuningTaskDetail == null && tasksList.isNotEmpty()) {
                    val autoTarget =
                        tasksList.firstOrNull { it.status.equals("completed", ignoreCase = true) }
                            ?: tasksList.first()
                    loadTuningTaskDetail(autoTarget.taskId)
                }
            }
        }

        public fun toggleTuningRawToml(show: Boolean) {
            _state.update { it.copy(governance = it.governance.copy(showTuningRawToml = show)) }
            viewModelScope.launch(dispatchers.io) {
                configStore.update { it.copy(showTuningRawToml = show) }
            }
        }

        public suspend fun exportTuningTomlText(): ApiResult<String> = governanceRepository.exportTuningProfile()

        public fun applyTuningProfileJson(
            rawJson: String,
            reason: String,
        ) {
            _state.update { it.copy(governance = it.governance.copy(tuningBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.applyTuningProfile(rawJson, reason)
                _state.update { it.copy(governance = it.governance.copy(tuningBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已热应用调优参数")
                        loadTuningWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun rollbackTuningProfile() {
            _state.update { it.copy(governance = it.governance.copy(tuningBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.rollbackTuningProfile()
                _state.update { it.copy(governance = it.governance.copy(tuningBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已回滚到上次应用前快照")
                        loadTuningWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun createTuningTask(
            objective: String,
            intensity: String,
            rounds: Int?,
            sampleSize: Int?,
            topKEval: Int?,
            llmEnabled: Boolean,
        ) {
            _state.update { it.copy(governance = it.governance.copy(tuningBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.createTuningTask(objective, intensity, rounds, sampleSize, topKEval, llmEnabled)
                _state.update { it.copy(governance = it.governance.copy(tuningBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        res.value?.taskId?.let { id ->
                            seenActiveTuningTaskIds.add(id)
                            showFeedback("已创建调优任务 $id")
                            loadTuningTaskDetail(id)
                        }
                        loadTuningWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun loadTuningTaskDetail(taskId: String) {
            viewModelScope.launch(dispatchers.io) {
                refreshTuningTaskDetailSilent(taskId, showError = true)
            }
        }

        private suspend fun refreshTuningTaskDetailSilent(
            taskId: String,
            showError: Boolean = false,
        ) {
            val detailRes = governanceRepository.tuningTask(taskId)
            val roundsRes = governanceRepository.tuningRounds(taskId, offset = 0, limit = 100)
            when (detailRes) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            governance =
                                it.governance.copy(
                                    selectedTuningTaskDetail = detailRes.value,
                                    selectedTuningRounds = (roundsRes as? ApiResult.Success)?.value ?: it.governance.selectedTuningRounds,
                                ),
                        )
                    }
                }

                is ApiResult.Failure -> {
                    if (showError) showFeedback(detailRes.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun cancelTuningTask(taskId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.cancelTuningTask(taskId)) {
                    is ApiResult.Success -> {
                        showFeedback("已发送调优取消请求")
                        loadTuningTaskDetail(taskId)
                        loadTuningWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun loadTuningReport(
            taskId: String,
            format: String = "md",
        ) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.tuningReport(taskId, format)) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                governance =
                                    it.governance.copy(
                                        selectedTuningReport = res.value,
                                        tuningReportFormat = format,
                                    ),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun applyBestTuning(
            taskId: String,
            persist: Boolean,
            validate: Boolean,
        ) {
            _state.update { it.copy(governance = it.governance.copy(tuningBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.applyBestTuning(taskId, persist, validate)
                _state.update { it.copy(governance = it.governance.copy(tuningBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        val persistMsg = if (res.value.first) "并已写回配置文件" else "（仅内存热应用）"
                        showFeedback("已应用最优参数$persistMsg")
                        loadTuningWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // --- 记忆抹除与删除历史回溯 ---

        public fun loadDeleteWorkspace() {
            _state.update {
                it.copy(
                    governance =
                        it.governance.copy(
                            sourcesContent = ContentState.Loading,
                            deleteOpsContent = ContentState.Loading,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val sourcesRes = recordsRepository.sources()
                val opsRes = governanceRepository.deleteOperations(limit = 50, mode = _state.value.governance.deleteOpsModeFilter)
                _state.update { current ->
                    current.copy(
                        governance =
                            current.governance.copy(
                                sourcesContent = sourcesRes.toContentState(),
                                deleteOpsContent = opsRes.toContentState(),
                            ),
                    )
                }
            }
        }

        public fun toggleSelectSource(source: String) {
            _state.update { current ->
                val sel = current.governance.selectedSources
                val next = if (source in sel) sel - source else sel + source
                current.copy(governance = current.governance.copy(selectedSources = next))
            }
        }

        public fun selectAllVisibleSources(sources: List<String>) {
            _state.update { it.copy(governance = it.governance.copy(selectedSources = sources.toSet())) }
        }

        public fun clearSelectedSources() {
            _state.update { it.copy(governance = it.governance.copy(selectedSources = emptySet())) }
        }

        public fun deleteSingleSourceDirect(source: String) {
            _state.update { it.copy(governance = it.governance.copy(deleteBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = recordsRepository.deleteSource(source)
                _state.update { it.copy(governance = it.governance.copy(deleteBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已抹除来源（操作单号 ${res.value.operationId}）")
                        loadDeleteWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun deleteSelectedSourcesDirect() {
            val sources =
                _state.value.governance.selectedSources
                    .toList()
            if (sources.isEmpty()) return
            _state.update { it.copy(governance = it.governance.copy(deleteBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = recordsRepository.deleteSources(sources)
                _state.update { it.copy(governance = it.governance.copy(deleteBusy = false, selectedSources = emptySet())) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已批量抹除 ${res.value.deletedSourceCount} 个来源")
                        loadDeleteWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun loadDeleteOperationDetail(operationId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = governanceRepository.deleteOperation(operationId)) {
                    is ApiResult.Success -> _state.update { it.copy(governance = it.governance.copy(selectedDeleteOpDetail = res.value)) }
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun restoreDeleteOperation(operationId: String) {
            _state.update { it.copy(governance = it.governance.copy(deleteBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.restoreDelete(operationId = operationId, reason = "删除历史恢复")
                _state.update { it.copy(governance = it.governance.copy(deleteBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        showFeedback("已恢复删除操作 $operationId")
                        loadDeleteWorkspace()
                        loadDeleteOperationDetail(operationId)
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun purgeDeletedMemories() {
            _state.update { it.copy(governance = it.governance.copy(deleteBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = governanceRepository.purgeDeleted()
                _state.update { it.copy(governance = it.governance.copy(deleteBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        val r = res.value
                        showFeedback("物理清理完成：关系 ${r.purgedRelations}、段落 ${r.purgedParagraphs}、实体 ${r.purgedEntities}")
                        loadDeleteWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        // ------------------------------------------------------------------ 运行状态、向量库与插件配置

        public fun refreshRuntimeHeader() {
            viewModelScope.launch(dispatchers.io) {
                when (val res = runtimeRepository.runtimeConfig()) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                runtimeOverview = res.value,
                                runtime = it.runtime.copy(overviewContent = ContentState.Content(res.value)),
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        if (_state.value.subPage is MemorySubPage.RuntimeOverview) {
                            _state.update { it.copy(runtime = it.runtime.copy(overviewContent = ContentState.Failed(res.error))) }
                        }
                    }
                }
            }
        }

        public fun openRuntimeOverview() {
            _state.update { current -> pushSubPage(current, MemorySubPage.RuntimeOverview) }
            loadRuntimeWorkspace()
        }

        public fun loadRuntimeWorkspace() {
            _state.update { it.copy(runtime = it.runtime.copy(overviewContent = ContentState.Loading)) }
            viewModelScope.launch(dispatchers.io) {
                val cfgRes = runtimeRepository.runtimeConfig()
                val autoSaveRes = runtimeRepository.autoSave()
                val spacesRes = runtimeRepository.vectorSpaces()
                _state.update { current ->
                    val overview =
                        (cfgRes as? ApiResult.Success)?.value?.let { ov ->
                            val asFlag = (autoSaveRes as? ApiResult.Success)?.value ?: ov.autoSave
                            ov.copy(autoSave = asFlag)
                        }
                    val syncedOverviewContent =
                        if (overview != null) {
                            ContentState.Content(overview)
                        } else {
                            cfgRes.toContentState()
                        }
                    current.copy(
                        runtimeOverview = overview ?: current.runtimeOverview,
                        runtime =
                            current.runtime.copy(
                                overviewContent = syncedOverviewContent,
                                vectorSpaces = (spacesRes as? ApiResult.Success)?.value ?: emptyList(),
                                vectorSpacesSupported = spacesRes is ApiResult.Success,
                            ),
                    )
                }
            }
        }

        public fun runSelfCheck(refresh: Boolean = true) {
            if (_state.value.runtime.selfChecking) return
            _state.update {
                it.copy(
                    runtime =
                        it.runtime.copy(
                            selfChecking = true,
                            selfCheckError = null,
                        ),
                )
            }
            viewModelScope.launch(dispatchers.io) {
                val res = if (refresh) runtimeRepository.refreshSelfCheck() else runtimeRepository.selfCheck()
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                runtime =
                                    it.runtime.copy(
                                        selfChecking = false,
                                        selfCheckReport = res.value,
                                        selfCheckError = null,
                                    ),
                            )
                        }
                        refreshRuntimeHeader()
                    }

                    is ApiResult.Failure -> {
                        _state.update {
                            it.copy(
                                runtime =
                                    it.runtime.copy(
                                        selfChecking = false,
                                        selfCheckError = res.error.toDisplayMessage(),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        public fun toggleAutoSave(enabled: Boolean) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = runtimeRepository.setAutoSave(enabled)) {
                    is ApiResult.Success -> {
                        showFeedback(if (res.value) "已开启自动保存（仅内存，需立即保存落盘）" else "已关闭自动保存（仅内存，需立即保存落盘）")
                        loadRuntimeWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun saveRuntimeState() {
            _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = runtimeRepository.saveRuntimeConfig()
                _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = false)) }
                when (res) {
                    is ApiResult.Success -> showFeedback("运行时状态已保存到 ${res.value}")
                    is ApiResult.Failure -> showFeedback(res.error.toDisplayMessage(), isError = true)
                }
            }
        }

        public fun deleteVectorSpace(spaceId: String) {
            viewModelScope.launch(dispatchers.io) {
                when (val res = runtimeRepository.deleteVectorSpace(spaceId)) {
                    is ApiResult.Success -> {
                        showFeedback("已删除向量空间 ${res.value}")
                        loadRuntimeWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun previewRebuildVectors() {
            _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = runtimeRepository.rebuildVectors(dryRun = true)
                _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(runtime = it.runtime.copy(rebuildDryRunPreview = res.value)) }
                        showFeedback("重建预检完成：预计重算 ${res.value.total} 条对象")
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }

        public fun executeRebuildVectors() {
            _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = true)) }
            viewModelScope.launch(dispatchers.io) {
                val res = runtimeRepository.rebuildVectors(dryRun = false)
                _state.update { it.copy(runtime = it.runtime.copy(runtimeBusy = false)) }
                when (res) {
                    is ApiResult.Success -> {
                        _state.update {
                            it.copy(
                                runtime =
                                    it.runtime.copy(
                                        rebuildDryRunPreview = null,
                                        lastRebuildResult = res.value,
                                    ),
                            )
                        }
                        showFeedback("全量向量重建完成：成功 ${res.value.done}，失败 ${res.value.failed}")
                        loadRuntimeWorkspace()
                    }

                    is ApiResult.Failure -> {
                        showFeedback(res.error.toDisplayMessage(), isError = true)
                    }
                }
            }
        }
    }

private fun <T> ApiResult<T>.toContentState(): ContentState<T> =
    when (this) {
        is ApiResult.Success -> ContentState.Content(value)
        is ApiResult.Failure -> ContentState.Failed(error)
    }

private fun ApiError.toDisplayMessage(): String =
    when (this) {
        is ApiError.Business -> message.orEmpty().ifBlank { "服务端业务操作失败" }
        is ApiError.Http -> message.orEmpty().ifBlank { "请求失败（HTTP $status）" }
        is ApiError.Validation -> message.orEmpty().ifBlank { "输入参数校验未通过" }
        is ApiError.Unauthorized -> "当前会话未授权，请重新登录"
        is ApiError.RateLimited -> "请求过于频繁，请稍后重试"
        is ApiError.Contract -> reason.ifBlank { "接口返回格式与预期不符" }
        is ApiError.Network -> "网络连接异常，请检查实例可达性"
    }
