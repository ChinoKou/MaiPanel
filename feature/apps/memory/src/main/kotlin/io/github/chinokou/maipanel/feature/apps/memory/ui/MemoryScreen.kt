package io.github.chinokou.maipanel.feature.apps.memory.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.PageChange
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.R
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryBundleInstalledItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteSelectorSpec
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEvidenceGraph
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactClaim
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactDraft
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryNavigationTarget
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordKind
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTimelineEvent
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryVectorSpaceItem
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryDeletePreviewSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryGraphFullScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryImageDetailScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryImageMaintenanceScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryImagesFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryImagesScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryTimelineFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.MemoryTimelineScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryCorrectionFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryCorrectionScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryDeleteFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryDeleteScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryEpisodesFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryEpisodesScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryFeedbackFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryFeedbackScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryMaintenanceScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.governance.MemoryTuningScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.runtime.MemoryRuntimeScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryFactEditorScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryProfileDetailScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryProfilesFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryProfilesScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryRecordDetailScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryRecordsFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.MemoryRecordsScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.search.PersonDirectoryFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryBundleExportScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryBundleImportScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryBundlesScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryImportFilterSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryImportGuideSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryImportQueueScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryImportTaskDetailScreen
import io.github.chinokou.maipanel.feature.apps.memory.ui.transfer.MemoryImportWizardScreen

internal class MemoryScreenCallbacks(
    // 一级工作台入口
    val onOpenRecordsSearch: () -> Unit,
    val onOpenProfilesBrowser: () -> Unit,
    val onSelectProfilesMode: (Int) -> Unit,
    val onOpenTimelineBrowser: () -> Unit,
    val onOpenImagesBrowser: () -> Unit,
    val onOpenGraphFullScreen: () -> Unit,
    val onOpenImportCenter: () -> Unit,
    val onOpenImportWizard: () -> Unit,
    val onOpenBundlesManager: () -> Unit,
    val onOpenGovernanceSubPage: (MemorySubPage) -> Unit,
    val onOpenRuntime: () -> Unit,
    // 全局导航与反馈
    val onCloseSubPage: () -> Unit,
    val onRefresh: () -> Unit,
    val onDismissFeedback: () -> Unit,
    val onNavigate: (MemoryNavigationTarget) -> Unit,
    // 全局删除预览
    val onRequestDeletePreview: (mode: String, selector: MemoryDeleteSelectorSpec) -> Unit,
    val onDeletePreviewReasonChange: (String) -> Unit,
    val onDismissDeletePreview: () -> Unit,
    val onRequestExecuteDeletePreview: (summary: String, totalItems: Int) -> Unit,
    val onRestoreDeleteReceipt: (String) -> Unit,
    // 检索与人物
    val onOpenNewFact: (scopeType: String, scopeId: String) -> Unit,
    val onSetAggregateMode: (Boolean) -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onAggregateFilterChange: (chatId: String, personId: String) -> Unit,
    val onToggleRecordType: (MemoryRecordKind) -> Unit,
    val onIncludeInactiveChange: (Boolean) -> Unit,
    val onSearchRecords: () -> Unit,
    val onUpdateFactLedgerScope: (scopeId: String, scopeType: String) -> Unit,
    val onLoadFactLedger: (scopeId: String, scopeType: String) -> Unit,
    val onUpdateProfileSearch: (keyword: String?, exactMode: Boolean?, platform: String?, userId: String?) -> Unit,
    val onSearchProfiles: () -> Unit,
    val onEditFact: (MemoryFactClaim) -> Unit,
    val onRetractFact: (claimId: String, factKey: String) -> Unit,
    val onRestoreFact: (claimId: String) -> Unit,
    val onUpdateFactDraft: ((MemoryFactDraft) -> MemoryFactDraft) -> Unit,
    val onSaveFactDraft: () -> Unit,
    val onSelectProfileDetailTab: (Int) -> Unit,
    val onForceRefreshProfile: (String) -> Unit,
    val onProfileOverrideDraftChange: (String) -> Unit,
    val onSaveProfileOverride: (String) -> Unit,
    val onDeleteProfileOverride: (String) -> Unit,
    val onProfileAliasesDraftChange: (List<String>) -> Unit,
    val onSaveProfileAliases: (String) -> Unit,
    val onDeleteProfileAliases: (String) -> Unit,
    val onCorrectProfileEvidence: (personId: String, evidenceType: String, hash: String, summary: String) -> Unit,
    val onPersonSearchChange: (String) -> Unit,
    val onPersonKnownFilterChange: (Boolean?) -> Unit,
    val onPersonPlatformFilterChange: (String) -> Unit,
    val onPersonPageChange: (Int) -> Unit,
    val onToggleSelectPerson: (String) -> Unit,
    val onClearSelectedPersons: () -> Unit,
    val onBatchDeletePersons: () -> Unit,
    val onOpenEditBasicPerson: (BasicPersonItem) -> Unit,
    val onDismissEditBasicPerson: () -> Unit,
    val onSaveBasicPerson: (
        personId: String,
        name: String,
        reason: String,
        nickname: String,
        memoryPoints: String,
        isKnown: Boolean,
    ) -> Unit,
    val onDeleteBasicPerson: (BasicPersonItem) -> Unit,
    // 时间线、图片与图谱
    val onSelectTimelineChat: (String) -> Unit,
    val onSelectTimelineRange: (String) -> Unit,
    val onSelectTimelineCategory: (String) -> Unit,
    val onSelectTimelinePageSize: (Int) -> Unit,
    val onOpenTimelineEvent: (MemoryTimelineEvent?) -> Unit,
    val onSelectImageChat: (String) -> Unit,
    val onOpenImageDetail: (String) -> Unit,
    val onOpenImageMaintenance: () -> Unit,
    val onLoadImagesOffset: (Int) -> Unit,
    val onSetImageLightbox: (Boolean) -> Unit,
    val onDeleteImageOccurrence: (assetId: String, occurrenceId: String, chatName: String) -> Unit,
    val onAddImageObservation: (assetId: String, occurrenceId: String, text: String, supersedesId: String?) -> Unit,
    val onInvalidateImageLink: (assetId: String, linkId: String) -> Unit,
    val onUpdateImageThreshold: (Double) -> Unit,
    val onSearchSimilarImages: (assetId: String, chatId: String?) -> Unit,
    val onImageReindexRound: () -> Unit,
    val onFilterImageQueues: (jobStatus: String?, writebackStatus: String?) -> Unit,
    val onRetryImageJobs: () -> Unit,
    val onRetryImageWritebackJobs: () -> Unit,
    val onRunImageBackfill: (preview: Boolean, beforeId: Int?, upperId: Int?) -> Unit,
    val onGraphSearchQueryChange: (String) -> Unit,
    val onGraphSearch: () -> Unit,
    val onSetGraphViewMode: (GraphCanvasViewMode) -> Unit,
    val onSetGraphConnectedOnly: (Boolean) -> Unit,
    val onToggleGraphListMode: () -> Unit,
    val onSelectGraphLimit: (Int) -> Unit,
    val onSelectGraphPreviewNode: (String?) -> Unit,
    val onOpenNodeEvidenceGraph: (String) -> Unit,
    val onActivateEvidenceGraph: (MemoryEvidenceGraph, String) -> Unit,
    val onInspectGraphNode: (String) -> Unit,
    val onInspectGraphEdge: (String, String) -> Unit,
    val onInspectGraphParagraph: (String) -> Unit,
    val onDismissGraphDetail: () -> Unit,
    val onCreateGraphNode: (name: String, reason: String) -> Unit,
    val onRenameGraphNode: (oldName: String, newName: String, reason: String) -> Unit,
    val onDeleteGraphNodeDirect: (name: String, reason: String) -> Unit,
    val onCreateGraphEdge: (subject: String, predicate: String, objectName: String, confidence: Double, reason: String) -> Unit,
    val onUpdateGraphEdgeWeight: (hash: String, subject: String, objectName: String, weight: Double, reason: String) -> Unit,
    val onDeleteGraphEdgeDirect: (hash: String, subject: String, objectName: String, reason: String) -> Unit,
    // 导入与记忆包
    val onSelectImportTaskStatusFilter: (String) -> Unit,
    val onSelectImportTaskSourceFilter: (String) -> Unit,
    val onOpenImportGuide: () -> Unit,
    val onDismissImportGuide: () -> Unit,
    val onOpenImportTaskDetail: (String) -> Unit,
    val onLoadImportFileChunks: (taskId: String, fileId: String, offset: Int) -> Unit,
    val onCancelImportTask: (String) -> Unit,
    val onRetryImportTask: (taskId: String, fileConc: Int?, chunkConc: Int?) -> Unit,
    val onUpdateTransfer: ((MemoryTransferUiState) -> MemoryTransferUiState) -> Unit,
    val onPickImportUploadFiles: () -> Unit,
    val onRemoveImportUploadFile: (Int) -> Unit,
    val onCheckWizardPath: (alias: String, relativePath: String, mustExist: Boolean) -> Unit,
    val onSubmitImportWizard: () -> Unit,
    val onOpenBundleExport: () -> Unit,
    val onOpenBundleImport: () -> Unit,
    val onUninstallBundle: (MemoryBundleInstalledItem) -> Unit,
    val onRunBundleExport: (preview: Boolean) -> Unit,
    val onDownloadBundleAndSave: (fileName: String) -> Unit,
    val onPickBundleFile: () -> Unit,
    val onExecuteBundleInstall: () -> Unit,
    // 治理与维护
    val onUpdateGovernance: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    val onPreviewCorrection: () -> Unit,
    val onSelectCorrectionPlan: (String) -> Unit,
    val onDismissCorrectionDetail: () -> Unit,
    val onExecuteCorrectionPlan: (String) -> Unit,
    val onRollbackCorrectionPlan: (planId: String, reason: String) -> Unit,
    val onQueryLifecycleStatus: () -> Unit,
    val onRunMaintenanceAction: (action: String, explicitTarget: String?) -> Unit,
    val onToggleRecycleV5: (Boolean) -> Unit,
    val onSearchEpisodes: () -> Unit,
    val onProcessPendingEpisodes: () -> Unit,
    val onRebuildEpisodesSource: (String) -> Unit,
    val onRebuildAllEpisodes: () -> Unit,
    val onCheckEpisodeBackfill: () -> Unit,
    val onDiscardEpisodeBackfill: (Int) -> Unit,
    val onOpenEpisodeDetail: (String) -> Unit,
    val onDismissEpisodeDetail: () -> Unit,
    val onSearchFeedbacks: () -> Unit,
    val onOpenFeedbackDetail: (Long) -> Unit,
    val onDismissFeedbackDetail: () -> Unit,
    val onRollbackFeedback: (taskId: Long, reason: String) -> Unit,
    val onToggleTuningRawToml: (Boolean) -> Unit,
    val onExportTuningToml: () -> Unit,
    val onApplyTuningProfileJson: (rawJson: String, reason: String) -> Unit,
    val onRollbackTuningProfile: () -> Unit,
    val onCreateTuningTask: (
        objective: String,
        intensity: String,
        rounds: Int?,
        sampleSize: Int?,
        topKEval: Int?,
        llmEnabled: Boolean,
    ) -> Unit,
    val onSelectTuningTask: (String) -> Unit,
    val onCancelTuningTask: (String) -> Unit,
    val onLoadTuningReport: (taskId: String, format: String) -> Unit,
    val onApplyBestTuning: (taskId: String, persist: Boolean, validate: Boolean) -> Unit,
    val onDismissTuningReport: () -> Unit,
    val onToggleSelectSource: (String) -> Unit,
    val onSelectAllSources: (List<String>) -> Unit,
    val onClearSelectedSources: () -> Unit,
    val onOpenDeleteOpDetail: (String) -> Unit,
    val onDismissDeleteOpDetail: () -> Unit,
    val onRestoreDeleteOp: (String) -> Unit,
    val onPurgeDeleted: () -> Unit,
    // 运行诊断
    val onRunSelfCheck: () -> Unit,
    val onToggleAutoSave: (Boolean) -> Unit,
    val onSaveRuntimeState: () -> Unit,
    val onDeleteVectorSpace: (MemoryVectorSpaceItem) -> Unit,
    val onPreviewRebuildVectors: () -> Unit,
    val onExecuteRebuildVectors: (total: Long) -> Unit,
)

/** 长期记忆主工作台与全层级专页宿主。 */
@Composable
internal fun MemoryScreen(
    state: MemoryUiState,
    onBack: (() -> Unit)?,
    callbacks: MemoryScreenCallbacks,
) {
    var recordsSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var recordsFilterOpen by remember { mutableStateOf(false) }
    var profilesSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var profilesFilterOpen by remember { mutableStateOf(false) }
    var personSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var personFilterOpen by remember { mutableStateOf(false) }
    var timelineFilterOpen by remember { mutableStateOf(false) }
    var imagesFilterOpen by remember { mutableStateOf(false) }
    var imageMaintenanceFilterOpen by remember { mutableStateOf(false) }
    var graphSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var graphSettingsOpen by remember { mutableStateOf(false) }
    var graphAddOpen by remember { mutableStateOf(false) }
    var importFilterOpen by remember { mutableStateOf(false) }
    var correctionSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var correctionFilterOpen by remember { mutableStateOf(false) }
    var maintenanceSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var episodesSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var episodesFilterOpen by remember { mutableStateOf(false) }
    var episodesToolsOpen by remember { mutableStateOf(false) }
    var feedbackSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var feedbackFilterOpen by remember { mutableStateOf(false) }
    var tuningAdvancedOpen by remember { mutableStateOf(false) }
    var deleteSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var deleteFilterOpen by remember { mutableStateOf(false) }
    var deletePurgeOpen by remember { mutableStateOf(false) }

    val inSubPage = state.subPage != MemorySubPage.None
    val title = subPageTitle(state) ?: stringResource(R.string.memory_area_title)
    val isCurrentRefreshing = isSubPageRefreshing(state)

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = title,
                onBack = if (inSubPage) callbacks.onCloseSubPage else onBack,
                actions = {
                    when (state.subPage) {
                        MemorySubPage.None -> {
                            MaiRefreshIconButton(
                                refreshing = state.workbenchLoading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.RecordsSearch -> {
                            val hasSearch = state.search.query.isNotBlank()
                            val hasFilters =
                                state.search.aggregateMode ||
                                    state.search.selectedTypes.isNotEmpty() ||
                                    state.search.includeInactive ||
                                    state.search.factLedgerScopeId.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索记忆",
                                tint = if (hasSearch || recordsSearchExpanded) MaiColor.accent else null,
                                onClick = { recordsSearchExpanded = !recordsSearchExpanded },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选与模式",
                                tint = if (hasFilters) MaiColor.accent else null,
                                onClick = { recordsFilterOpen = true },
                            )
                        }

                        MemorySubPage.ProfilesBrowser -> {
                            if (state.search.profilesMode == 0) {
                                val hasSearch = state.search.profileSearchKeyword.isNotBlank()
                                val hasExact = state.search.profileSearchExactMode
                                MaiIconButton(
                                    icon = MaiIcons.Action.search,
                                    contentDescription = "搜索人物画像",
                                    tint = if (hasSearch || profilesSearchExpanded) MaiColor.accent else null,
                                    onClick = { profilesSearchExpanded = !profilesSearchExpanded },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.filter,
                                    contentDescription = "精确账号查询",
                                    tint = if (hasExact) MaiColor.accent else null,
                                    onClick = { profilesFilterOpen = true },
                                )
                            } else {
                                val hasPersonSearch = state.search.personSearch.isNotBlank()
                                val hasPersonFilter =
                                    state.search.personKnownFilter != null || state.search.personPlatformFilter.isNotBlank()
                                MaiIconButton(
                                    icon = MaiIcons.Action.search,
                                    contentDescription = "搜索联系人",
                                    tint = if (hasPersonSearch || personSearchExpanded) MaiColor.accent else null,
                                    onClick = { personSearchExpanded = !personSearchExpanded },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.filter,
                                    contentDescription = "筛选联系人",
                                    tint = if (hasPersonFilter) MaiColor.accent else null,
                                    onClick = { personFilterOpen = true },
                                )
                            }
                            MaiRefreshIconButton(
                                refreshing =
                                    if (state.search.profilesMode == 1) {
                                        state.search.personListContent is ContentState.Loading
                                    } else {
                                        state.search.profilesContent is ContentState.Loading
                                    },
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.TimelineBrowser -> {
                            val hasFilters =
                                state.explore.timelineQuickRange != "7d" ||
                                    state.explore.timelineCategoryFilter != "all" ||
                                    state.explore.timelinePageSize != 30
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选时间流",
                                tint = if (hasFilters) MaiColor.accent else null,
                                onClick = { timelineFilterOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.explore.timelineContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.ImagesBrowser -> {
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "按聊天筛选",
                                tint = if (state.explore.selectedImageChatId.isNotBlank()) MaiColor.accent else null,
                                onClick = { imagesFilterOpen = true },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Domain.tools,
                                contentDescription = "图片后台维护",
                                onClick = callbacks.onOpenImageMaintenance,
                            )
                            MaiRefreshIconButton(
                                refreshing = state.explore.imagesContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GraphFull -> {
                            val hasSearch = state.explore.graphSearchQuery.isNotBlank()
                            val hasCustomView =
                                state.explore.graphViewMode == GraphCanvasViewMode.EvidenceGraph ||
                                    !state.explore.graphConnectedOnly
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索全库实体与关系",
                                tint = if (hasSearch || graphSearchExpanded) MaiColor.accent else null,
                                onClick = { graphSearchExpanded = !graphSearchExpanded },
                            )
                            MaiIconButton(
                                icon = if (state.explore.graphShowListMode) MaiIcons.Domain.memory else MaiIcons.Domain.logs,
                                contentDescription = if (state.explore.graphShowListMode) "切回图谱画布" else "切到关系排行列表",
                                tint = if (state.explore.graphShowListMode) MaiColor.accent else null,
                                onClick = callbacks.onToggleGraphListMode,
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "图谱筛选与新增",
                                tint = if (hasCustomView) MaiColor.accent else null,
                                onClick = { graphSettingsOpen = true },
                            )
                        }

                        MemorySubPage.ImageMaintenance -> {
                            val hasFilter =
                                state.explore.imageJobsStatusFilter.isNotBlank() ||
                                    state.explore.imageWritebackStatusFilter.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选维护队列",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { imageMaintenanceFilterOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.explore.imageMaintenanceBusy,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.ImportQueue -> {
                            val hasFilter =
                                state.transfer.taskStatusFilter != "all" || state.transfer.taskSourceFilter != "all"
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选导入任务",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { importFilterOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.transfer.tasksContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.ImportWizard -> {
                            MaiIconButton(
                                icon = MaiIcons.Status.info,
                                contentDescription = "导入指南",
                                onClick = callbacks.onOpenImportGuide,
                            )
                        }

                        MemorySubPage.FactEditor -> {
                            // 表单编辑页顶栏保持干净
                        }

                        MemorySubPage.GovernanceCorrection -> {
                            val hasSearch = state.governance.correctionPlanQuery.isNotBlank()
                            val hasFilter =
                                state.governance.correctionPlanStatusFilter.isNotBlank() ||
                                    state.governance.correctionPlanScopeFilter.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索历史计划",
                                tint = if (hasSearch || correctionSearchExpanded) MaiColor.accent else null,
                                onClick = { correctionSearchExpanded = !correctionSearchExpanded },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选历史计划",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { correctionFilterOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.governance.correctionPlansContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GovernanceMaintenance -> {
                            val hasSearch = state.governance.maintenanceTarget.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "查找关系",
                                tint = if (hasSearch || maintenanceSearchExpanded) MaiColor.accent else null,
                                onClick = { maintenanceSearchExpanded = !maintenanceSearchExpanded },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.governance.lifecycleContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GovernanceEpisodes -> {
                            val hasSearch = state.governance.episodeQuery.isNotBlank()
                            val hasFilter = state.governance.episodeSource.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索情景故事",
                                tint = if (hasSearch || episodesSearchExpanded) MaiColor.accent else null,
                                onClick = { episodesSearchExpanded = !episodesSearchExpanded },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "按来源筛选",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { episodesFilterOpen = true },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Domain.tools,
                                contentDescription = "情景维护工具",
                                onClick = { episodesToolsOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.governance.episodesContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GovernanceFeedback -> {
                            val hasSearch = state.governance.feedbackQuery.isNotBlank()
                            val hasFilter =
                                state.governance.feedbackStatusFilter.isNotBlank() ||
                                    state.governance.feedbackRollbackFilter.isNotBlank()
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索自动反馈纠错",
                                tint = if (hasSearch || feedbackSearchExpanded) MaiColor.accent else null,
                                onClick = { feedbackSearchExpanded = !feedbackSearchExpanded },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选反馈纠错",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { feedbackFilterOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.governance.feedbacksContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GovernanceTuning -> {
                            MaiIconButton(
                                icon = MaiIcons.Domain.tools,
                                contentDescription = "检索参数高级操作",
                                onClick = { tuningAdvancedOpen = true },
                            )
                            MaiRefreshIconButton(
                                refreshing = state.governance.tuningTasksContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.GovernanceDelete -> {
                            val hasSearch =
                                if (state.governance.deleteTab == 0) {
                                    state.governance.sourceQuery.isNotBlank()
                                } else {
                                    state.governance.deleteOpsQuery.isNotBlank()
                                }
                            val hasFilter =
                                if (state.governance.deleteTab == 0) {
                                    state.governance.sourceKindFilter != "all"
                                } else {
                                    state.governance.deleteOpsModeFilter.isNotBlank() ||
                                        state.governance.deleteOpsStatusFilter.isNotBlank()
                                }
                            MaiIconButton(
                                icon = MaiIcons.Action.search,
                                contentDescription = "搜索",
                                tint = if (hasSearch || deleteSearchExpanded) MaiColor.accent else null,
                                onClick = { deleteSearchExpanded = !deleteSearchExpanded },
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.filter,
                                contentDescription = "筛选",
                                tint = if (hasFilter) MaiColor.accent else null,
                                onClick = { deleteFilterOpen = true },
                            )
                            if (state.governance.deleteTab == 1) {
                                MaiIconButton(
                                    icon = MaiIcons.Domain.tools,
                                    contentDescription = "彻底物理清理",
                                    onClick = { deletePurgeOpen = true },
                                )
                            }
                            MaiRefreshIconButton(
                                refreshing =
                                    state.governance.sourcesContent is ContentState.Loading ||
                                        state.governance.deleteOpsContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        MemorySubPage.BundlesManager -> {
                            MaiIconButton(
                                icon = MaiIcons.Action.download,
                                contentDescription = "导出记忆包",
                                onClick = callbacks.onOpenBundleExport,
                            )
                            MaiIconButton(
                                icon = MaiIcons.Action.attachFile,
                                contentDescription = "安装记忆包",
                                onClick = callbacks.onOpenBundleImport,
                            )
                            MaiRefreshIconButton(
                                refreshing = state.transfer.bundlesContent is ContentState.Loading,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }

                        else -> {
                            MaiRefreshIconButton(
                                refreshing = isCurrentRefreshing,
                                onClick = callbacks.onRefresh,
                                contentDescription = "刷新",
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
        ) {
            state.feedback?.let { fb ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                ) {
                    MaiInlineFeedbackStrip(
                        text = fb.message,
                        status = if (fb.isError) MaiStatus.Danger else MaiStatus.Success,
                        actionLabel = "知道了",
                        onAction = callbacks.onDismissFeedback,
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                MaiPageHost(
                    targetState = state.subPage,
                    label = "MemorySubPage",
                    direction = { from, to ->
                        when {
                            to.depth > from.depth -> PageChange.Enter
                            to.depth < from.depth -> PageChange.Return
                            else -> PageChange.Replace
                        }
                    },
                ) { subPage ->
                    when (subPage) {
                        MemorySubPage.None -> {
                            MemoryWorkbenchPane(
                                state = state,
                                onRefresh = callbacks.onRefresh,
                                onOpenRecordsSearch = { expandSearch ->
                                    recordsSearchExpanded = expandSearch
                                    callbacks.onOpenRecordsSearch()
                                },
                                onOpenNewFact = { callbacks.onOpenNewFact("person", "") },
                                onOpenProfilesBrowser = callbacks.onOpenProfilesBrowser,
                                onOpenTimelineBrowser = callbacks.onOpenTimelineBrowser,
                                onOpenImagesBrowser = callbacks.onOpenImagesBrowser,
                                onOpenGraphFull = callbacks.onOpenGraphFullScreen,
                                onOpenImportCenter = callbacks.onOpenImportCenter,
                                onOpenBundlesManager = callbacks.onOpenBundlesManager,
                                onOpenGovernanceSubPage = callbacks.onOpenGovernanceSubPage,
                                onOpenRuntimeOverview = callbacks.onOpenRuntime,
                                bottomInset = innerPadding.calculateBottomPadding(),
                            )
                        }

                        MemorySubPage.RecordsSearch -> {
                            MemoryRecordsScreen(
                                state = state.search,
                                searchDrawerExpanded = recordsSearchExpanded,
                                onQueryChange = callbacks.onSearchQueryChange,
                                onSearchRecords = callbacks.onSearchRecords,
                                onOpenRecordDetail = { t, id ->
                                    callbacks.onNavigate(MemoryNavigationTarget.OpenRecordDetail(t, id))
                                },
                            )
                        }

                        MemorySubPage.ProfilesBrowser -> {
                            MemoryProfilesScreen(
                                state = state.search,
                                searchDrawerExpanded = profilesSearchExpanded,
                                personSearchDrawerExpanded = personSearchExpanded,
                                onSelectMode = callbacks.onSelectProfilesMode,
                                onUpdateProfileSearch = callbacks.onUpdateProfileSearch,
                                onSearchProfiles = callbacks.onSearchProfiles,
                                onOpenProfileDetail = { pid ->
                                    callbacks.onNavigate(MemoryNavigationTarget.OpenProfileDetail(pid))
                                },
                                onPersonSearchChange = callbacks.onPersonSearchChange,
                                onPersonPageChange = callbacks.onPersonPageChange,
                                onToggleSelectPerson = callbacks.onToggleSelectPerson,
                                onClearSelectedPersons = callbacks.onClearSelectedPersons,
                                onBatchDeletePersons = callbacks.onBatchDeletePersons,
                                onOpenEditBasicPerson = callbacks.onOpenEditBasicPerson,
                                onDismissEditBasicPerson = callbacks.onDismissEditBasicPerson,
                                onSaveBasicPerson = callbacks.onSaveBasicPerson,
                                onDeleteBasicPerson = callbacks.onDeleteBasicPerson,
                                onRetryPersonDirectory = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.TimelineBrowser -> {
                            MemoryTimelineScreen(
                                state = state.explore,
                                onSelectChat = callbacks.onSelectTimelineChat,
                                onOpenEvent = callbacks.onOpenTimelineEvent,
                                onNavigate = callbacks.onNavigate,
                                onRefresh = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.ImagesBrowser -> {
                            MemoryImagesScreen(
                                state = state.explore,
                                onOpenDetail = callbacks.onOpenImageDetail,
                                onLoadOffset = callbacks.onLoadImagesOffset,
                            )
                        }

                        MemorySubPage.ImportQueue -> {
                            MemoryImportQueueScreen(
                                state = state.transfer,
                                onOpenNewImport = callbacks.onOpenImportWizard,
                                onOpenTaskDetail = callbacks.onOpenImportTaskDetail,
                                onRefresh = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.BundlesManager -> {
                            MemoryBundlesScreen(
                                state = state.transfer,
                                onUninstallBundle = callbacks.onUninstallBundle,
                                onRefresh = callbacks.onRefresh,
                            )
                        }

                        is MemorySubPage.RecordDetail -> {
                            MemoryRecordDetailScreen(
                                content = state.search.detailContent,
                                onRetry = callbacks.onRefresh,
                                onNavigate = callbacks.onNavigate,
                                onEditFact = callbacks.onEditFact,
                                onRetractFact = callbacks.onRetractFact,
                                onRestoreFact = callbacks.onRestoreFact,
                                onRequestDeletePreview = callbacks.onRequestDeletePreview,
                            )
                        }

                        MemorySubPage.FactEditor -> {
                            val profileList = (state.search.profilesContent as? ContentState.Content)?.value.orEmpty()
                            val personList = (state.search.personListContent as? ContentState.Content)?.value?.items.orEmpty()
                            MemoryFactEditorScreen(
                                draft = state.search.factDraft,
                                chatTargets = state.explore.chatTargets,
                                profiles = profileList,
                                persons = personList,
                                saving = state.search.factSaving,
                                onUpdateDraft = callbacks.onUpdateFactDraft,
                                onSave = callbacks.onSaveFactDraft,
                            )
                        }

                        is MemorySubPage.ProfileDetail -> {
                            MemoryProfileDetailScreen(
                                personId = subPage.personId,
                                content = state.search.profileDetailContent,
                                basicPerson = state.search.profileBasicPerson,
                                selectedTab = state.search.profileDetailTab,
                                overrideDraft = state.search.profileOverrideDraft,
                                aliases = state.search.profileAliases,
                                aliasesDraft = state.search.profileAliasesDraft,
                                evidence = state.search.profileEvidence,
                                saving = state.search.profileSaving,
                                onSelectTab = callbacks.onSelectProfileDetailTab,
                                onForceRefresh = { callbacks.onForceRefreshProfile(subPage.personId) },
                                onOverrideDraftChange = callbacks.onProfileOverrideDraftChange,
                                onSaveOverride = { callbacks.onSaveProfileOverride(subPage.personId) },
                                onDeleteOverride = { callbacks.onDeleteProfileOverride(subPage.personId) },
                                onAliasesDraftChange = callbacks.onProfileAliasesDraftChange,
                                onSaveAliases = { callbacks.onSaveProfileAliases(subPage.personId) },
                                onDeleteAliases = { callbacks.onDeleteProfileAliases(subPage.personId) },
                                onCorrectEvidence = { type, hash, summary ->
                                    callbacks.onCorrectProfileEvidence(subPage.personId, type, hash, summary)
                                },
                                onOpenNewFactForPerson = { callbacks.onOpenNewFact("person", subPage.personId) },
                                onOpenRecordDetail = { rawType, id ->
                                    callbacks.onNavigate(MemoryNavigationTarget.OpenRecordDetail(rawType, id))
                                },
                                onRetry = callbacks.onRefresh,
                            )
                        }

                        is MemorySubPage.ImageDetail -> {
                            MemoryImageDetailScreen(
                                assetId = subPage.assetId,
                                state = state.explore,
                                onRetry = callbacks.onRefresh,
                                onOpenLightbox = callbacks.onSetImageLightbox,
                                onDeleteOccurrence = { occId, chatName ->
                                    callbacks.onDeleteImageOccurrence(subPage.assetId, occId, chatName)
                                },
                                onAddObservation = { occId, text, supId ->
                                    callbacks.onAddImageObservation(subPage.assetId, occId, text, supId)
                                },
                                onInvalidateLink = { linkId -> callbacks.onInvalidateImageLink(subPage.assetId, linkId) },
                                onUpdateThreshold = callbacks.onUpdateImageThreshold,
                                onSearchSimilar = { chatId -> callbacks.onSearchSimilarImages(subPage.assetId, chatId) },
                                onOpenHitAsset = callbacks.onOpenImageDetail,
                                onOpenRecordDetail = { rawType, id ->
                                    callbacks.onNavigate(MemoryNavigationTarget.OpenRecordDetail(rawType, id))
                                },
                            )
                        }

                        MemorySubPage.ImageMaintenance -> {
                            MemoryImageMaintenanceScreen(
                                state = state.explore,
                                filterSheetOpen = imageMaintenanceFilterOpen,
                                onDismissFilterSheet = { imageMaintenanceFilterOpen = false },
                                onReindexRound = callbacks.onImageReindexRound,
                                onFilterQueues = callbacks.onFilterImageQueues,
                                onRetryImageJobs = callbacks.onRetryImageJobs,
                                onRetryWritebackJobs = callbacks.onRetryImageWritebackJobs,
                                onRunBackfill = callbacks.onRunImageBackfill,
                            )
                        }

                        MemorySubPage.GraphFull -> {
                            MemoryGraphFullScreen(
                                state = state.explore,
                                searchDrawerExpanded = graphSearchExpanded,
                                settingsSheetOpen = graphSettingsOpen,
                                addSheetOpen = graphAddOpen,
                                onOpenAddSheet = { graphAddOpen = true },
                                onDismissSettingsSheet = { graphSettingsOpen = false },
                                onDismissAddSheet = { graphAddOpen = false },
                                onSetViewMode = callbacks.onSetGraphViewMode,
                                onSetConnectedOnly = callbacks.onSetGraphConnectedOnly,
                                onToggleListMode = callbacks.onToggleGraphListMode,
                                onSelectLimit = callbacks.onSelectGraphLimit,
                                onSelectPreviewNode = callbacks.onSelectGraphPreviewNode,
                                onOpenNodeEvidenceGraph = callbacks.onOpenNodeEvidenceGraph,
                                onActivateEvidenceGraph = callbacks.onActivateEvidenceGraph,
                                onSearchQueryChange = callbacks.onGraphSearchQueryChange,
                                onSearch = callbacks.onGraphSearch,
                                onInspectNode = callbacks.onInspectGraphNode,
                                onInspectEdge = callbacks.onInspectGraphEdge,
                                onInspectParagraph = callbacks.onInspectGraphParagraph,
                                onDismissDetail = callbacks.onDismissGraphDetail,
                                onCreateNode = callbacks.onCreateGraphNode,
                                onRenameNode = callbacks.onRenameGraphNode,
                                onDeleteNodeDirect = callbacks.onDeleteGraphNodeDirect,
                                onCreateEdge = callbacks.onCreateGraphEdge,
                                onUpdateEdgeWeight = callbacks.onUpdateGraphEdgeWeight,
                                onDeleteEdgeDirect = callbacks.onDeleteGraphEdgeDirect,
                                onRequestDeletePreview = callbacks.onRequestDeletePreview,
                                onRetry = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.ImportWizard -> {
                            MemoryImportWizardScreen(
                                state = state.transfer,
                                chatTargets = state.explore.chatTargets,
                                onUpdate = callbacks.onUpdateTransfer,
                                onPickUploadFiles = callbacks.onPickImportUploadFiles,
                                onRemoveUploadFile = callbacks.onRemoveImportUploadFile,
                                onCheckPath = callbacks.onCheckWizardPath,
                                onSubmit = callbacks.onSubmitImportWizard,
                            )
                        }

                        is MemorySubPage.ImportTaskDetail -> {
                            MemoryImportTaskDetailScreen(
                                taskId = subPage.taskId,
                                state = state.transfer,
                                onRetryLoad = callbacks.onRefresh,
                                onSelectFileChunks = { fileId, offset ->
                                    callbacks.onLoadImportFileChunks(subPage.taskId, fileId, offset)
                                },
                                onCancelTask = { callbacks.onCancelImportTask(subPage.taskId) },
                                onRetryTask = { fc, cc -> callbacks.onRetryImportTask(subPage.taskId, fc, cc) },
                            )
                        }

                        MemorySubPage.BundleExport -> {
                            MemoryBundleExportScreen(
                                state = state.transfer,
                                chatTargets = state.explore.chatTargets,
                                onUpdate = callbacks.onUpdateTransfer,
                                onRunExport = callbacks.onRunBundleExport,
                                onDownloadAndSave = callbacks.onDownloadBundleAndSave,
                            )
                        }

                        MemorySubPage.BundleImport -> {
                            MemoryBundleImportScreen(
                                state = state.transfer,
                                chatTargets = state.explore.chatTargets,
                                onPickBundleFile = callbacks.onPickBundleFile,
                                onUpdate = callbacks.onUpdateTransfer,
                                onExecuteInstall = callbacks.onExecuteBundleInstall,
                            )
                        }

                        MemorySubPage.GovernanceCorrection -> {
                            val profileList = (state.search.profilesContent as? ContentState.Content)?.value.orEmpty()
                            val personList = (state.search.personListContent as? ContentState.Content)?.value?.items.orEmpty()
                            MemoryCorrectionScreen(
                                state = state.governance,
                                searchDrawerExpanded = correctionSearchExpanded,
                                chatTargets = state.explore.chatTargets,
                                profiles = profileList,
                                persons = personList,
                                onUpdate = callbacks.onUpdateGovernance,
                                onPreviewPlan = callbacks.onPreviewCorrection,
                                onSelectPlan = callbacks.onSelectCorrectionPlan,
                                onDismissDetailSheet = callbacks.onDismissCorrectionDetail,
                                onExecutePlan = callbacks.onExecuteCorrectionPlan,
                                onRollbackPlan = callbacks.onRollbackCorrectionPlan,
                                onRetryPlans = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.GovernanceMaintenance -> {
                            MemoryMaintenanceScreen(
                                state = state.governance,
                                searchDrawerExpanded = maintenanceSearchExpanded,
                                onUpdate = callbacks.onUpdateGovernance,
                                onQueryStatus = callbacks.onQueryLifecycleStatus,
                                onRunAction = callbacks.onRunMaintenanceAction,
                                onToggleRecycleV5 = callbacks.onToggleRecycleV5,
                            )
                        }

                        MemorySubPage.GovernanceEpisodes -> {
                            MemoryEpisodesScreen(
                                state = state.governance,
                                searchDrawerExpanded = episodesSearchExpanded,
                                toolsSheetOpen = episodesToolsOpen,
                                onDismissToolsSheet = { episodesToolsOpen = false },
                                onUpdate = callbacks.onUpdateGovernance,
                                onSearch = callbacks.onSearchEpisodes,
                                onProcessPending = callbacks.onProcessPendingEpisodes,
                                onRebuildSource = callbacks.onRebuildEpisodesSource,
                                onRebuildAll = callbacks.onRebuildAllEpisodes,
                                onCheckBackfill = callbacks.onCheckEpisodeBackfill,
                                onDiscardBackfill = callbacks.onDiscardEpisodeBackfill,
                                onOpenDetail = callbacks.onOpenEpisodeDetail,
                                onDismissDetail = callbacks.onDismissEpisodeDetail,
                            )
                        }

                        MemorySubPage.GovernanceFeedback -> {
                            MemoryFeedbackScreen(
                                state = state.governance,
                                searchDrawerExpanded = feedbackSearchExpanded,
                                onUpdate = callbacks.onUpdateGovernance,
                                onSearch = callbacks.onSearchFeedbacks,
                                onOpenDetail = callbacks.onOpenFeedbackDetail,
                                onDismissDetail = callbacks.onDismissFeedbackDetail,
                                onRollback = callbacks.onRollbackFeedback,
                            )
                        }

                        MemorySubPage.GovernanceTuning -> {
                            MemoryTuningScreen(
                                state = state.governance,
                                advancedSheetOpen = tuningAdvancedOpen,
                                onDismissAdvancedSheet = { tuningAdvancedOpen = false },
                                onToggleRawToml = callbacks.onToggleTuningRawToml,
                                onExportToml = callbacks.onExportTuningToml,
                                onApplyProfileJson = callbacks.onApplyTuningProfileJson,
                                onRollbackProfile = callbacks.onRollbackTuningProfile,
                                onCreateTask = callbacks.onCreateTuningTask,
                                onSelectTask = callbacks.onSelectTuningTask,
                                onCancelTask = callbacks.onCancelTuningTask,
                                onLoadReport = callbacks.onLoadTuningReport,
                                onApplyBest = callbacks.onApplyBestTuning,
                                onDismissReport = callbacks.onDismissTuningReport,
                                onRetry = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.GovernanceDelete -> {
                            MemoryDeleteScreen(
                                state = state.governance,
                                searchDrawerExpanded = deleteSearchExpanded,
                                purgeSheetOpen = deletePurgeOpen,
                                onDismissPurgeSheet = { deletePurgeOpen = false },
                                onUpdate = callbacks.onUpdateGovernance,
                                onToggleSelectSource = callbacks.onToggleSelectSource,
                                onSelectAllSources = callbacks.onSelectAllSources,
                                onClearSelectedSources = callbacks.onClearSelectedSources,
                                onPreviewDeleteSources = { sources ->
                                    callbacks.onRequestDeletePreview("source", MemoryDeleteSelectorSpec.Sources(sources))
                                },
                                onOpenDeleteOpDetail = callbacks.onOpenDeleteOpDetail,
                                onDismissDeleteOpDetail = callbacks.onDismissDeleteOpDetail,
                                onRestoreDeleteOp = callbacks.onRestoreDeleteOp,
                                onPurgeDeleted = callbacks.onPurgeDeleted,
                                onRetry = callbacks.onRefresh,
                            )
                        }

                        MemorySubPage.RuntimeOverview -> {
                            MemoryRuntimeScreen(
                                state = state.runtime,
                                onRetry = callbacks.onRefresh,
                                onRunSelfCheck = callbacks.onRunSelfCheck,
                                onToggleAutoSave = callbacks.onToggleAutoSave,
                                onSaveRuntimeState = callbacks.onSaveRuntimeState,
                                onDeleteVectorSpace = callbacks.onDeleteVectorSpace,
                                onPreviewRebuild = callbacks.onPreviewRebuildVectors,
                                onExecuteRebuild = callbacks.onExecuteRebuildVectors,
                            )
                        }
                    }
                }
            }
        }
    }

    // 各专页筛选浮层与全局浮层（挂载在根部以确保任意入口均可响应）
    MemoryRecordsFilterSheet(
        visible = recordsFilterOpen,
        state = state.search,
        chatTargets = state.explore.chatTargets,
        onDismiss = { recordsFilterOpen = false },
        onSetAggregateMode = callbacks.onSetAggregateMode,
        onToggleRecordType = callbacks.onToggleRecordType,
        onIncludeInactiveChange = callbacks.onIncludeInactiveChange,
        onAggregateFilterChange = callbacks.onAggregateFilterChange,
        onUpdateFactLedgerScope = callbacks.onUpdateFactLedgerScope,
        onLoadFactLedger = callbacks.onLoadFactLedger,
        onApplySearch = callbacks.onSearchRecords,
    )

    MemoryProfilesFilterSheet(
        visible = profilesFilterOpen,
        state = state.search,
        onDismiss = { profilesFilterOpen = false },
        onUpdateProfileSearch = callbacks.onUpdateProfileSearch,
        onSearchProfiles = callbacks.onSearchProfiles,
    )

    PersonDirectoryFilterSheet(
        visible = personFilterOpen,
        stats = state.search.personStats,
        knownFilter = state.search.personKnownFilter,
        platformFilter = state.search.personPlatformFilter,
        onKnownFilterChange = callbacks.onPersonKnownFilterChange,
        onPlatformFilterChange = callbacks.onPersonPlatformFilterChange,
        onDismiss = { personFilterOpen = false },
    )

    MemoryTimelineFilterSheet(
        visible = timelineFilterOpen,
        state = state.explore,
        onDismiss = { timelineFilterOpen = false },
        onSelectRange = callbacks.onSelectTimelineRange,
        onSelectCategory = callbacks.onSelectTimelineCategory,
        onSelectPageSize = callbacks.onSelectTimelinePageSize,
    )

    MemoryImagesFilterSheet(
        visible = imagesFilterOpen,
        state = state.explore,
        onDismiss = { imagesFilterOpen = false },
        onSelectChat = callbacks.onSelectImageChat,
    )

    MemoryImportFilterSheet(
        visible = importFilterOpen,
        statusFilter = state.transfer.taskStatusFilter,
        sourceFilter = state.transfer.taskSourceFilter,
        onSelectStatus = callbacks.onSelectImportTaskStatusFilter,
        onSelectSource = callbacks.onSelectImportTaskSourceFilter,
        onDismiss = { importFilterOpen = false },
    )

    MemoryCorrectionFilterSheet(
        visible = correctionFilterOpen,
        statusFilter = state.governance.correctionPlanStatusFilter,
        scopeFilter = state.governance.correctionPlanScopeFilter,
        onSelectStatus = { s -> callbacks.onUpdateGovernance { it.copy(correctionPlanStatusFilter = s) } },
        onSelectScope = { s -> callbacks.onUpdateGovernance { it.copy(correctionPlanScopeFilter = s) } },
        onDismiss = { correctionFilterOpen = false },
    )

    MemoryEpisodesFilterSheet(
        visible = episodesFilterOpen,
        sourceFilter = state.governance.episodeSource,
        chatTargets = state.explore.chatTargets,
        onSourceChange = { s -> callbacks.onUpdateGovernance { it.copy(episodeSource = s) } },
        onApply = callbacks.onSearchEpisodes,
        onDismiss = { episodesFilterOpen = false },
    )

    MemoryFeedbackFilterSheet(
        visible = feedbackFilterOpen,
        statusFilter = state.governance.feedbackStatusFilter,
        rollbackFilter = state.governance.feedbackRollbackFilter,
        onSelectStatus = { s -> callbacks.onUpdateGovernance { it.copy(feedbackStatusFilter = s) } },
        onSelectRollback = { s -> callbacks.onUpdateGovernance { it.copy(feedbackRollbackFilter = s) } },
        onApply = callbacks.onSearchFeedbacks,
        onDismiss = { feedbackFilterOpen = false },
    )

    MemoryDeleteFilterSheet(
        visible = deleteFilterOpen,
        deleteTab = state.governance.deleteTab,
        sourceKindFilter = state.governance.sourceKindFilter,
        deleteOpsModeFilter = state.governance.deleteOpsModeFilter,
        deleteOpsStatusFilter = state.governance.deleteOpsStatusFilter,
        onSelectSourceKind = { s -> callbacks.onUpdateGovernance { it.copy(sourceKindFilter = s) } },
        onSelectOpsMode = { s -> callbacks.onUpdateGovernance { it.copy(deleteOpsModeFilter = s) } },
        onSelectOpsStatus = { s -> callbacks.onUpdateGovernance { it.copy(deleteOpsStatusFilter = s) } },
        onDismiss = { deleteFilterOpen = false },
    )

    MemoryImportGuideSheet(
        visible = state.transfer.guideSheetOpen,
        guideMarkdown = state.transfer.guideMarkdown,
        onDismiss = callbacks.onDismissImportGuide,
    )

    MemoryDeletePreviewSheet(
        state = state.deletePreviewSheet,
        onReasonChange = callbacks.onDeletePreviewReasonChange,
        onDismiss = callbacks.onDismissDeletePreview,
        onRequestExecute = callbacks.onRequestExecuteDeletePreview,
        onRestoreReceipt = callbacks.onRestoreDeleteReceipt,
    )
}

private fun isSubPageRefreshing(state: MemoryUiState): Boolean =
    when (state.subPage) {
        MemorySubPage.None -> {
            state.workbenchLoading
        }

        MemorySubPage.RecordsSearch -> {
            if (state.search.aggregateMode) {
                state.search.aggregateContent is ContentState.Loading
            } else {
                state.search.recordsContent is ContentState.Loading
            }
        }

        MemorySubPage.ProfilesBrowser -> {
            if (state.search.profilesMode == 1) {
                state.search.personListContent is ContentState.Loading
            } else {
                state.search.profilesContent is ContentState.Loading
            }
        }

        MemorySubPage.TimelineBrowser -> {
            state.explore.timelineContent is ContentState.Loading
        }

        MemorySubPage.ImagesBrowser -> {
            state.explore.imagesContent is ContentState.Loading
        }

        MemorySubPage.GraphFull -> {
            state.explore.graphContent is ContentState.Loading
        }

        MemorySubPage.ImportQueue -> {
            state.transfer.tasksContent is ContentState.Loading
        }

        MemorySubPage.BundlesManager -> {
            state.transfer.bundlesContent is ContentState.Loading
        }

        is MemorySubPage.RecordDetail -> {
            state.search.detailContent is ContentState.Loading
        }

        is MemorySubPage.ProfileDetail -> {
            state.search.profileDetailContent is ContentState.Loading
        }

        is MemorySubPage.ImageDetail -> {
            state.explore.imageDetailContent is ContentState.Loading
        }

        is MemorySubPage.ImportTaskDetail -> {
            state.transfer.taskDetailContent is ContentState.Loading
        }

        MemorySubPage.GovernanceCorrection -> {
            state.governance.correctionPlansContent is ContentState.Loading
        }

        MemorySubPage.GovernanceMaintenance -> {
            state.governance.lifecycleContent is ContentState.Loading
        }

        MemorySubPage.GovernanceEpisodes -> {
            state.governance.episodesContent is ContentState.Loading
        }

        MemorySubPage.GovernanceFeedback -> {
            state.governance.feedbacksContent is ContentState.Loading
        }

        MemorySubPage.GovernanceTuning -> {
            state.governance.tuningTasksContent is ContentState.Loading
        }

        MemorySubPage.GovernanceDelete -> {
            state.governance.sourcesContent is ContentState.Loading ||
                state.governance.deleteOpsContent is ContentState.Loading
        }

        MemorySubPage.RuntimeOverview -> {
            state.runtime.overviewContent is ContentState.Loading
        }

        else -> {
            false
        }
    }

@Composable
private fun subPageTitle(state: MemoryUiState): String? =
    when (state.subPage) {
        MemorySubPage.None -> null
        MemorySubPage.RecordsSearch -> "记忆搜索"
        MemorySubPage.ProfilesBrowser -> "人物印象"
        MemorySubPage.TimelineBrowser -> "记忆动态"
        MemorySubPage.ImagesBrowser -> "图片记忆"
        MemorySubPage.ImportQueue -> "导入中心"
        MemorySubPage.BundlesManager -> "记忆包管理"
        is MemorySubPage.RecordDetail -> "记忆详情"
        MemorySubPage.FactEditor -> if (state.search.factDraft.claimId == null) "新增事实" else "编辑事实"
        is MemorySubPage.ProfileDetail -> "人物详情"
        is MemorySubPage.ImageDetail -> "图片详情"
        MemorySubPage.ImageMaintenance -> "图片索引维护"
        MemorySubPage.GraphFull -> "知识图谱"
        MemorySubPage.ImportWizard -> stringResource(R.string.memory_action_new_import)
        is MemorySubPage.ImportTaskDetail -> "导入任务详情"
        MemorySubPage.BundleExport -> "导出记忆包"
        MemorySubPage.BundleImport -> "安装记忆包"
        MemorySubPage.GovernanceCorrection -> "自然语言纠错"
        MemorySubPage.GovernanceMaintenance -> stringResource(R.string.memory_gov_maintenance)
        MemorySubPage.GovernanceEpisodes -> "情景故事"
        MemorySubPage.GovernanceFeedback -> stringResource(R.string.memory_gov_feedback)
        MemorySubPage.GovernanceTuning -> stringResource(R.string.memory_gov_tuning)
        MemorySubPage.GovernanceDelete -> "记忆抹除"
        MemorySubPage.RuntimeOverview -> stringResource(R.string.memory_action_runtime)
    }
