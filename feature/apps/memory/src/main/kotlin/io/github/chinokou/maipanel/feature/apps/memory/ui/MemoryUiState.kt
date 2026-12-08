package io.github.chinokou.maipanel.feature.apps.memory.ui

import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonPage
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonStats
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryAggregateResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryBundleExportResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryBundleImportResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryBundleInstalledItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryCorrectionExecutionSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryCorrectionPlanDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryCorrectionPlanSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteExecuteReceipt
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteOperationSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeletePreview
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEpisodeBackfillInfo
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEpisodeDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEpisodeItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEpisodeQueueStatus
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEvidenceGraph
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryExploreSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactClaim
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactDraft
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFeedbackDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFeedbackSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphEdgeDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphNodeDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphParagraphDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphSearchResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphSnapshot
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageAssetDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageBackfillResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageChatOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageJobItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageListResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageSearchResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageStatusSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageWritebackJobItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportChunksPage
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportPathAliases
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportResolvedPath
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportSettings
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportTaskDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportTaskSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportUploadFile
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryLifecycleOverview
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileAliases
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileEvidencePage
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordKind
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordSearchResult
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecycleBinItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRuntimeOverview
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySearchSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySection
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySelfCheckReport
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemorySourceItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTimelineEvent
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTimelinePage
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTransferSubTab
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningProfileOverview
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningRoundsPage
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningSettings
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningTaskDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTuningTaskSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryVectorRebuildSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryVectorSpaceItem

/** 长期记忆页面路由状态（一级工作台首页 -> 二级专页 -> 三级详情与编辑页）。 */
public sealed interface MemorySubPage {
    public val depth: Int
        get() =
            when (this) {
                None -> 0

                RecordsSearch,
                ProfilesBrowser,
                TimelineBrowser,
                ImagesBrowser,
                GraphFull,
                ImportWizard,
                ImportQueue,
                BundlesManager,
                GovernanceCorrection,
                GovernanceMaintenance,
                GovernanceEpisodes,
                GovernanceFeedback,
                GovernanceTuning,
                GovernanceDelete,
                RuntimeOverview,
                -> 1

                is RecordDetail,
                FactEditor,
                is ProfileDetail,
                is ImageDetail,
                ImageMaintenance,
                is ImportTaskDetail,
                BundleExport,
                BundleImport,
                -> 2
            }

    /** 一级统一工作台首页。 */
    public data object None : MemorySubPage

    /** 二级：记忆记录与语义聚合检索。 */
    public data object RecordsSearch : MemorySubPage

    /** 二级：人物画像浏览与查询。 */
    public data object ProfilesBrowser : MemorySubPage

    /** 二级：记忆流时间线。 */
    public data object TimelineBrowser : MemorySubPage

    /** 二级：图片记忆画廊。 */
    public data object ImagesBrowser : MemorySubPage

    /** 二级：导入任务队列。 */
    public data object ImportQueue : MemorySubPage

    /** 二级：已安装记忆包管理。 */
    public data object BundlesManager : MemorySubPage

    public data class RecordDetail(
        public val recordType: String,
        public val recordId: String,
    ) : MemorySubPage

    public data object FactEditor : MemorySubPage

    public data class ProfileDetail(
        public val personId: String,
    ) : MemorySubPage

    public data class ImageDetail(
        public val assetId: String,
    ) : MemorySubPage

    public data object ImageMaintenance : MemorySubPage

    public data object GraphFull : MemorySubPage

    public data object ImportWizard : MemorySubPage

    public data class ImportTaskDetail(
        public val taskId: String,
    ) : MemorySubPage

    public data object BundleExport : MemorySubPage

    public data object BundleImport : MemorySubPage

    public data object GovernanceCorrection : MemorySubPage

    public data object GovernanceMaintenance : MemorySubPage

    public data object GovernanceEpisodes : MemorySubPage

    public data object GovernanceFeedback : MemorySubPage

    public data object GovernanceTuning : MemorySubPage

    public data object GovernanceDelete : MemorySubPage

    public data object RuntimeOverview : MemorySubPage
}

public data class MemoryFeedbackBanner(
    public val message: String,
    public val isError: Boolean = false,
)

/** 全局统一两阶段删除预览浮层状态。 */
public data class MemoryDeletePreviewSheetState(
    public val visible: Boolean = false,
    public val loading: Boolean = false,
    public val executing: Boolean = false,
    public val preview: MemoryDeletePreview? = null,
    public val reason: String = "",
    public val errorMessage: String? = null,
    public val lastReceipt: MemoryDeleteExecuteReceipt? = null,
)

// ------------------------------------------------------------------ 视角一：检索与人物

public data class MemorySearchUiState(
    public val subTab: MemorySearchSubTab = MemorySearchSubTab.Records,
    public val aggregateMode: Boolean = false,
    public val query: String = "",
    public val selectedTypes: Set<MemoryRecordKind> = emptySet(),
    public val includeInactive: Boolean = false,
    public val searchLimit: Int = MemoryConstants.DEFAULT_RECORD_SEARCH_LIMIT,
    public val aggregateChatId: String = "",
    public val aggregatePersonId: String = "",
    public val recordsContent: ContentState<MemoryRecordSearchResult> = ContentState.Loading,
    public val aggregateContent: ContentState<MemoryAggregateResult>? = null,
    public val factLedgerScopeId: String = "",
    public val factLedgerScopeType: String = "person",
    public val factLedgerItems: List<MemoryFactClaim> = emptyList(),
    public val factLedgerLoading: Boolean = false,
    public val profilesMode: Int = 0,
    public val profileCount: Int? = null,
    public val profileSearchKeyword: String = "",
    public val profileSearchExactMode: Boolean = false,
    public val profileSearchPlatform: String = "",
    public val profileSearchUserId: String = "",
    public val profilesContent: ContentState<List<MemoryProfileSummary>> = ContentState.Loading,
    public val detailContent: ContentState<MemoryRecordDetail> = ContentState.Loading,
    public val factDraft: MemoryFactDraft = MemoryFactDraft(),
    public val factDirty: Boolean = false,
    public val factSaving: Boolean = false,
    public val profileDetailContent: ContentState<MemoryProfileDetail> = ContentState.Loading,
    public val profileBasicPerson: BasicPersonItem? = null,
    public val profileDetailTab: Int = 0,
    public val profileOverrideDraft: String = "",
    public val profileAliases: MemoryProfileAliases? = null,
    public val profileAliasesDraft: List<String> = emptyList(),
    public val profileEvidence: MemoryProfileEvidencePage? = null,
    public val profileSaving: Boolean = false,
    public val personStats: BasicPersonStats = BasicPersonStats(),
    public val personSearch: String = "",
    public val personPlatformFilter: String = "",
    public val personKnownFilter: Boolean? = null,
    public val personPage: Int = 1,
    public val personListContent: ContentState<BasicPersonPage> = ContentState.Loading,
    public val selectedPersonIds: Set<String> = emptySet(),
    public val editingPerson: BasicPersonItem? = null,
    public val personSaving: Boolean = false,
)

// ------------------------------------------------------------------ 视角二：流与图

public enum class GraphCanvasViewMode {
    EntityGraph,
    EvidenceGraph,
}

public data class MemoryExploreUiState(
    public val subTab: MemoryExploreSubTab = MemoryExploreSubTab.Timeline,
    // 时间线
    public val chatTargets: List<MemoryChatTargetOption> = emptyList(),
    public val selectedTimelineChatId: String = "",
    public val timelineQuickRange: String = "7d",
    public val timelineCategoryFilter: String = "all",
    public val timelinePageSize: Int = 30,
    public val timelineContent: ContentState<MemoryTimelinePage> = ContentState.Loading,
    public val selectedTimelineEvent: MemoryTimelineEvent? = null,
    // 图片记忆
    public val imageStatus: MemoryImageStatusSummary? = null,
    public val imageChats: List<MemoryImageChatOption> = emptyList(),
    public val selectedImageChatId: String = "",
    public val imageOffset: Int = 0,
    public val imagesContent: ContentState<MemoryImageListResult> = ContentState.Loading,
    public val imageDetailContent: ContentState<MemoryImageAssetDetail> = ContentState.Loading,
    public val imageLightboxOpen: Boolean = false,
    public val imageSearchThreshold: Double = 0.72,
    public val imageSearchChatId: String = "",
    public val imageSearchResult: MemoryImageSearchResult? = null,
    public val imageSearching: Boolean = false,
    public val imageJobsStatusFilter: String = "",
    public val imageJobs: List<MemoryImageJobItem> = emptyList(),
    public val imageJobsTotal: Int = 0,
    public val imageWritebackStatusFilter: String = "",
    public val imageWritebackJobs: List<MemoryImageWritebackJobItem> = emptyList(),
    public val imageWritebackTotal: Int = 0,
    public val imageBackfillResult: MemoryImageBackfillResult? = null,
    public val imageMaintenanceBusy: Boolean = false,
    // 图谱
    public val graphNodeLimit: Int = MemoryConstants.DEFAULT_GRAPH_NODE_LIMIT,
    public val graphConnectedOnly: Boolean = true,
    public val graphViewMode: GraphCanvasViewMode = GraphCanvasViewMode.EntityGraph,
    public val graphShowListMode: Boolean = false,
    public val graphSelectedPreviewNodeId: String? = null,
    public val graphContent: ContentState<MemoryGraphSnapshot> = ContentState.Loading,
    public val graphSearchQuery: String = "",
    public val graphSearchResult: MemoryGraphSearchResult? = null,
    public val graphSearching: Boolean = false,
    public val graphFocusNodeId: String? = null,
    public val graphFocusToken: Int = 0,
    public val activeEvidenceGraph: MemoryEvidenceGraph? = null,
    public val activeEvidenceLabel: String = "",
    public val selectedNodeDetail: MemoryGraphNodeDetail? = null,
    public val selectedEdgeDetail: MemoryGraphEdgeDetail? = null,
    public val selectedParagraphDetail: MemoryGraphParagraphDetail? = null,
    public val graphDetailLoading: Boolean = false,
    public val graphMutating: Boolean = false,
)

// ------------------------------------------------------------------ 视角三：导入与包

public enum class ImportWizardMode(
    public val title: String,
) {
    Paste("粘贴文本"),
    Upload("上传文件"),
    RawScan("目录扫描"),
    LpmmOpenie("LPMM OpenIE"),
    LpmmConvert("LPMM 转换"),
    TemporalBackfill("时间信息回填"),
    MaiBotMigration("MaiBot 旧库迁移"),
}

public data class MemoryTransferUiState(
    public val subTab: MemoryTransferSubTab = MemoryTransferSubTab.Queue,
    public val settings: MemoryImportSettings = MemoryImportSettings(),
    public val pathAliases: MemoryImportPathAliases = MemoryImportPathAliases(),
    public val guideMarkdown: String? = null,
    public val guideSheetOpen: Boolean = false,
    public val taskStatusFilter: String = "all",
    public val taskSourceFilter: String = "all",
    public val tasksContent: ContentState<List<MemoryImportTaskSummary>> = ContentState.Loading,
    public val taskDetailContent: ContentState<MemoryImportTaskDetail> = ContentState.Loading,
    public val selectedTaskFileId: String? = null,
    public val chunksPage: MemoryImportChunksPage? = null,
    public val chunksLoading: Boolean = false,
    // 新建导入向导
    public val wizardMode: ImportWizardMode = ImportWizardMode.Paste,
    public val wizardContentText: String = "",
    public val wizardName: String = "",
    public val wizardInputMode: String = "text",
    public val wizardScopeType: String = "global",
    public val wizardChatId: String = "",
    public val wizardPathAlias: String = "raw",
    public val wizardRelativePath: String = "",
    public val wizardTargetAlias: String = "converted",
    public val wizardTargetRelativePath: String = "",
    public val wizardRecursive: Boolean = true,
    public val wizardIncludeAllJson: Boolean = false,
    public val wizardSourceDb: String = "",
    public val wizardDryRun: Boolean = true,
    public val wizardVerifyOnly: Boolean = false,
    public val wizardNoCreatedFallback: Boolean = false,
    public val wizardLimitText: String = "",
    public val wizardLlmEnabled: Boolean = true,
    public val wizardDedupePolicy: String = "content_hash",
    public val wizardUploadFiles: List<MemoryImportUploadFile> = emptyList(),
    public val wizardResolvedPath: MemoryImportResolvedPath? = null,
    public val wizardUploadProgress: Pair<Long, Long>? = null,
    public val wizardSubmitting: Boolean = false,
    // 记忆包
    public val bundlesContent: ContentState<List<MemoryBundleInstalledItem>> = ContentState.Loading,
    public val exportContentLevel: String = "knowledge",
    public val exportSelectorType: String = "all",
    public val exportSelectorValue: String = "",
    public val exportPkgName: String = "",
    public val exportPkgVersion: String = "1.0.0",
    public val exportPkgId: String = "",
    public val exportPkgDescription: String = "",
    public val exportPkgAuthor: String = "",
    public val exportIncludeVectors: Boolean = false,
    public val exportIncludeImages: Boolean = true,
    public val exportIncludeImageRelated: Boolean = true,
    public val exportResult: MemoryBundleExportResult? = null,
    public val exportBusy: Boolean = false,
    public val bundleDownloadProgress: Pair<Long, Long>? = null,
    public val importBundleFileName: String = "",
    public val importBundleFilePath: String = "",
    public val importBundlePreview: MemoryBundleImportResult? = null,
    public val importBundleScopeType: String = "global",
    public val importBundleChatId: String = "",
    public val importBundleMode: String = "merge",
    public val importBundleResult: MemoryBundleImportResult? = null,
    public val importBundleBusy: Boolean = false,
)

// ------------------------------------------------------------------ 视角四：检修与治理

public data class MemoryGovernanceUiState(
    // 内容修正
    public val correctionRequestText: String = "",
    public val correctionScope: String = "memory",
    public val correctionPersonLookupMode: String = "keyword",
    public val correctionPersonId: String = "",
    public val correctionPersonKeyword: String = "",
    public val correctionChatId: String = "",
    public val correctionCandidateLimit: String = "20",
    public val correctionReason: String = "",
    public val correctionTargetType: String = "",
    public val correctionTargetId: String = "",
    public val correctionPlanQuery: String = "",
    public val correctionPlanStatusFilter: String = "",
    public val correctionPlanScopeFilter: String = "",
    public val correctionPlansContent: ContentState<List<MemoryCorrectionPlanSummary>> = ContentState.Loading,
    public val activeCorrectionPlan: MemoryCorrectionPlanDetail? = null,
    public val correctionDetailSheetOpen: Boolean = false,
    public val lastExecutionSummary: MemoryCorrectionExecutionSummary? = null,
    public val correctionBusy: Boolean = false,
    // 状态维护与 V5
    public val maintenanceTab: Int = 0,
    public val maintenanceTarget: String = "",
    public val maintenanceProtectHours: String = "24",
    public val maintenanceStrength: String = "1.0",
    public val maintenanceReason: String = "",
    public val lifecycleContent: ContentState<MemoryLifecycleOverview> = ContentState.Loading,
    public val recycleUseV5: Boolean = true,
    public val recycleItems: List<MemoryRecycleBinItem> = emptyList(),
    public val maintenanceBusy: Boolean = false,
    // 情景记忆
    public val episodeStatus: MemoryEpisodeQueueStatus = MemoryEpisodeQueueStatus(),
    public val episodeQuery: String = "",
    public val episodeSource: String = "",
    public val episodesContent: ContentState<List<MemoryEpisodeItem>> = ContentState.Loading,
    public val selectedEpisodeDetail: MemoryEpisodeDetail? = null,
    public val episodeBackfillInfo: MemoryEpisodeBackfillInfo? = null,
    public val episodeBusy: Boolean = false,
    // 自动反馈纠错
    public val feedbackQuery: String = "",
    public val feedbackStatusFilter: String = "",
    public val feedbackRollbackFilter: String = "",
    public val feedbacksContent: ContentState<List<MemoryFeedbackSummary>> = ContentState.Loading,
    public val selectedFeedbackDetail: MemoryFeedbackDetail? = null,
    public val feedbackBusy: Boolean = false,
    // 检索调优
    public val tuningSettings: MemoryTuningSettings = MemoryTuningSettings(),
    public val tuningProfile: MemoryTuningProfileOverview? = null,
    public val showTuningRawToml: Boolean = false,
    public val tuningTasksContent: ContentState<List<MemoryTuningTaskSummary>> = ContentState.Loading,
    public val selectedTuningTaskDetail: MemoryTuningTaskDetail? = null,
    public val selectedTuningRounds: MemoryTuningRoundsPage? = null,
    public val selectedTuningReport: String? = null,
    public val tuningReportFormat: String = "md",
    public val tuningBusy: Boolean = false,
    // 抹除与历史回溯
    public val deleteTab: Int = 0,
    public val sourceKindFilter: String = "all",
    public val sourceQuery: String = "",
    public val sourcesContent: ContentState<List<MemorySourceItem>> = ContentState.Loading,
    public val selectedSources: Set<String> = emptySet(),
    public val deleteOpsQuery: String = "",
    public val deleteOpsModeFilter: String = "",
    public val deleteOpsStatusFilter: String = "",
    public val deleteOpsContent: ContentState<List<MemoryDeleteOperationSummary>> = ContentState.Loading,
    public val selectedDeleteOpDetail: MemoryDeleteOperationSummary? = null,
    public val deleteBusy: Boolean = false,
)

// ------------------------------------------------------------------ 运行诊断

public data class MemoryRuntimeUiState(
    public val overviewContent: ContentState<MemoryRuntimeOverview> = ContentState.Loading,
    public val selfCheckReport: MemorySelfCheckReport? = null,
    public val selfChecking: Boolean = false,
    public val selfCheckError: String? = null,
    public val vectorSpaces: List<MemoryVectorSpaceItem> = emptyList(),
    public val vectorSpacesSupported: Boolean = true,
    public val rebuildDryRunPreview: MemoryVectorRebuildSummary? = null,
    public val lastRebuildResult: MemoryVectorRebuildSummary? = null,
    public val runtimeBusy: Boolean = false,
)

/** 长期记忆应用完整顶层状态。 */
public data class MemoryUiState(
    public val section: MemorySection = MemorySection.Search,
    public val subPage: MemorySubPage = MemorySubPage.None,
    public val subPageHistory: List<MemorySubPage> = emptyList(),
    public val workbenchLoading: Boolean = false,
    public val runtimeOverview: MemoryRuntimeOverview? = null,
    public val feedback: MemoryFeedbackBanner? = null,
    public val deletePreviewSheet: MemoryDeletePreviewSheetState = MemoryDeletePreviewSheetState(),
    public val search: MemorySearchUiState = MemorySearchUiState(),
    public val explore: MemoryExploreUiState = MemoryExploreUiState(),
    public val transfer: MemoryTransferUiState = MemoryTransferUiState(),
    public val governance: MemoryGovernanceUiState = MemoryGovernanceUiState(),
    public val runtime: MemoryRuntimeUiState = MemoryRuntimeUiState(),
) {
    public val needsLeaveGuard: Boolean
        get() = subPage is MemorySubPage.FactEditor && search.factDirty
}
