package io.github.chinokou.maipanel.feature.apps.learning.ui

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
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.PageChange
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortOrder
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterMemberItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionQuickReviewMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpaceItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCompleteFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonConflictMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningSection
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningTargetKind
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportDialogState
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiCacheMaintenanceScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiDetailSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiFilterSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiLibraryPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiUploadScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.emoji.EmojiWorkbenchPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionClusterDetailScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionClusterScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionEditorScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionExportDialog
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionFilterSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionJsonImportScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionListPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionQuickReviewScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionReviewLogsScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.ExpressionWorkbenchPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.expression.LegacyExpressionImportScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonEditorScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonExportDialog
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonFilterSheet
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonImportScreen
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonListPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.jargon.JargonWorkbenchPane
import io.github.chinokou.maipanel.feature.apps.learning.ui.textlearning.TextLearningScreen

/** 学习应用画面回调集合。 */
internal data class LearningScreenCallbacks(
    val onSelectSection: (LearningSection) -> Unit,
    val onCloseSubPage: () -> Unit,
    val onShowFeedback: (String, Boolean) -> Unit,
    val onDismissFeedback: () -> Unit,
    val onRefreshCurrent: () -> Unit,
    // 表达
    val onOpenExpressionBrowser: () -> Unit,
    val onSelectExpressionScope: (LearningScopeMode, String?, Int?) -> Unit,
    val onResetExpressionFilters: () -> Unit,
    val onExpressionSearchChange: (String) -> Unit,
    val onExpressionSortChange: (ExpressionSortBy) -> Unit,
    val onExpressionReviewFilterChange: (ExpressionReviewFilter) -> Unit,
    val onExpressionIncludeLegacyChange: (Boolean) -> Unit,
    val onToggleExpressionStar: (ExpressionItem) -> Unit,
    val onOpenNewExpression: () -> Unit,
    val onOpenEditExpression: (ExpressionItem) -> Unit,
    val onOpenEditExpressionById: (Long) -> Unit,
    val onCloseExpressionEditor: () -> Unit,
    val onDeleteExpression: (ExpressionItem) -> Unit,
    val onToggleExpressionSelect: (Long) -> Unit,
    val onSelectAllExpressions: () -> Unit,
    val onClearExpressionSelection: () -> Unit,
    val onBatchApproveExpressions: () -> Unit,
    val onBatchDeleteExpressions: () -> Unit,
    val onClearChatExpressions: () -> Unit,
    val onGoToExpressionPage: (Int) -> Unit,
    val onSelectExpressionPageSize: (Int) -> Unit,
    val onOpenExpressionExport: () -> Unit,
    val onDismissExpressionExport: () -> Unit,
    val onCancelExpressionExport: () -> Unit,
    val onExportExpressions: (mode: String, chatId: String?, groupIndex: Int?) -> Unit,
    val onOpenExpressionQuickReview: () -> Unit,
    val onSwitchQuickReviewMode: (ExpressionQuickReviewMode) -> Unit,
    val onQuickReviewApprove: () -> Unit,
    val onQuickReviewReject: () -> Unit,
    val onQuickReviewPrevious: () -> Unit,
    val onQuickReviewNext: () -> Unit,
    val onOpenExpressionReviewLogs: () -> Unit,
    val onRefreshReviewLogs: () -> Unit,
    val onUpdateReviewLogsFilter: (Boolean?, String?) -> Unit,
    val onRescueReviewLog: (String) -> Unit,
    val onOpenExpressionClusters: () -> Unit,
    val onRefreshClusters: () -> Unit,
    val onClustersSearchChange: (String) -> Unit,
    val onOpenClusterDetail: (ExpressionClusterInfo) -> Unit,
    val onRefreshClusterDetail: () -> Unit,
    val onClusterDetailSearchChange: (String) -> Unit,
    val onToggleClusterMemberStar: (ExpressionClusterMemberItem) -> Unit,
    val onDeleteVectorSpace: (ExpressionVectorSpaceItem) -> Unit,
    val onUpdateExpressionEditor: (Boolean, String, String, String, Boolean) -> Unit,
    val onSaveExpressionEditor: () -> Unit,
    val onDeleteEditingExpression: () -> Unit,
    val onOpenExpressionJsonImport: () -> Unit,
    val onPickExpressionImportFile: () -> Unit,
    val onUpdateExpressionImportTarget: (Boolean, String) -> Unit,
    val onExecuteExpressionJsonImport: () -> Unit,
    val onOpenLegacyImport: () -> Unit,
    val onUpdateLegacyPath: (String) -> Unit,
    val onPreviewLegacyByPath: () -> Unit,
    val onPickLegacyDbFile: () -> Unit,
    val onToggleLegacyMapping: (String, String) -> Unit,
    val onExecuteLegacyImport: () -> Unit,
    // 黑话
    val onOpenJargonBrowser: () -> Unit,
    val onSelectJargonScope: (LearningScopeMode, String?, Int?, Boolean) -> Unit,
    val onResetJargonFilters: () -> Unit,
    val onJargonSearchChange: (String) -> Unit,
    val onJargonSortChange: (JargonSortBy) -> Unit,
    val onJargonStatusChange: (JargonStatusFilter) -> Unit,
    val onJargonCompleteChange: (JargonCompleteFilter) -> Unit,
    val onOpenNewJargon: () -> Unit,
    val onOpenEditJargon: (JargonItem) -> Unit,
    val onCloseJargonEditor: () -> Unit,
    val onToggleJargonSelect: (Long) -> Unit,
    val onSelectAllJargons: () -> Unit,
    val onClearJargonSelection: () -> Unit,
    val onBatchSetJargon: (Boolean) -> Unit,
    val onBatchDeleteJargons: () -> Unit,
    val onGoToJargonPage: (Int) -> Unit,
    val onSelectJargonPageSize: (Int) -> Unit,
    val onOpenJargonExport: () -> Unit,
    val onDismissJargonExport: () -> Unit,
    val onCancelJargonExport: () -> Unit,
    val onExportJargons: (mode: String, sessionId: String?, groupIndex: Int?, includeChatInfo: Boolean) -> Unit,
    val onUpdateJargonEditor: (String, String, Boolean, List<String>, Boolean) -> Unit,
    val onSaveJargonEditor: () -> Unit,
    val onDeleteEditingJargon: () -> Unit,
    val onOpenJargonJsonImport: () -> Unit,
    val onPickJargonImportFile: () -> Unit,
    val onUpdateJargonImportConfig: (Boolean, List<String>, JargonConflictMode) -> Unit,
    val onExecuteJargonJsonImport: () -> Unit,
    // 长文自动学习
    val onOpenTextLearning: (TextLearningTargetKind) -> Unit,
    val onTextLearningSourceChange: (String) -> Unit,
    val onTextLearningStartOrResume: () -> Unit,
    val onTextLearningPause: () -> Unit,
    val onTextLearningResetText: () -> Unit,
    val onTextLearningRetryChunk: (Int) -> Unit,
    val onTextLearningRetryAllFailed: () -> Unit,
    val onTextLearningToggleCandidate: (String) -> Unit,
    val onTextLearningToggleAllCandidates: (Boolean) -> Unit,
    val onTextLearningUpdateCandidate: (String, String, String, String) -> Unit,
    val onTextLearningUpdateTarget: (Boolean, String, List<String>) -> Unit,
    val onTextLearningImportSelected: () -> Unit,
    // 表情包
    val onOpenEmojiGallery: () -> Unit,
    val onEmojiColumnsChanged: (Int) -> Unit,
    val onEmojiViewLayoutChange: (EmojiViewLayout) -> Unit,
    val onEmojiAutoPlayAnimatedChange: (Boolean) -> Unit,
    val onEmojiSearchChange: (String) -> Unit,
    val onEmojiStatusChange: (EmojiStatusFilter) -> Unit,
    val onEmojiFormatChange: (String?) -> Unit,
    val onEmojiSortByChange: (EmojiSortBy) -> Unit,
    val onEmojiSortOrderChange: (EmojiSortOrder) -> Unit,
    val onEmojiPageSizeChange: (Int) -> Unit,
    val onResetEmojiFilters: () -> Unit,
    val onOpenEmojiGalleryAt: (Int) -> Unit,
    val onEmojiGalleryPageChanged: (Int) -> Unit,
    val onCloseEmojiGallery: () -> Unit,
    val onOpenEmojiDetail: (EmojiItem) -> Unit,
    val onCloseEmojiDetail: () -> Unit,
    val onQuickRegisterEmoji: (EmojiItem) -> Unit,
    val onQuickBanEmoji: (EmojiItem) -> Unit,
    val onToggleEmojiSelect: (Long) -> Unit,
    val onSelectAllEmojis: () -> Unit,
    val onClearEmojiSelection: () -> Unit,
    val onBatchRegisterEmojis: () -> Unit,
    val onBatchBanEmojis: () -> Unit,
    val onBatchDeleteEmojis: () -> Unit,
    val onGoToEmojiPage: (Int) -> Unit,
    val onEmojiLightboxChange: (Boolean) -> Unit,
    val onEmojiDetailDraftChange: (List<String>, EmojiItemStatus) -> Unit,
    val onSaveEmojiDetail: () -> Unit,
    val onDeleteDetailEmoji: () -> Unit,
    val onOpenEmojiUpload: () -> Unit,
    val onPickEmojiImages: () -> Unit,
    val onRemoveEmojiUploadFile: (String) -> Unit,
    val onEmojiUploadMetaChange: (String, List<String>) -> Unit,
    val onExecuteEmojiUpload: () -> Unit,
    val onOpenEmojiCache: () -> Unit,
    val onRefreshEmojiCache: () -> Unit,
    val onEmojiPreheatLimitChange: (String) -> Unit,
    val onCleanupEmojiCache: () -> Unit,
    val onPreheatEmojiCache: () -> Unit,
    val onClearEmojiCache: () -> Unit,
)

/** 学习应用顶层画面：一级三 Tab 工作台（表达方式 / 黑话 / 表情包）-> 二级浏览与工具页 -> 三级详情页。 */
@Composable
internal fun LearningScreen(
    state: LearningUiState,
    expExportDialog: LearningExportDialogState,
    jargonExportDialog: LearningExportDialogState,
    onBack: (() -> Unit)?,
    callbacks: LearningScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    var expSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var jargonUtilityExpanded by rememberSaveable { mutableStateOf(false) }
    var emojiUtilityExpanded by rememberSaveable { mutableStateOf(false) }
    var expFilterSheetOpen by remember { mutableStateOf(false) }
    var jargonScopeSheetOpen by remember { mutableStateOf(false) }
    var emojiFilterSheetOpen by remember { mutableStateOf(false) }

    MaiPageHost(
        targetState = state.subPage,
        label = "learningPageHost",
        direction = { from, to ->
            when {
                to.depth > from.depth -> PageChange.Enter
                to.depth < from.depth -> PageChange.Return
                else -> PageChange.Replace
            }
        },
    ) { page ->
        when (page) {
            LearningSubPage.Workbench,
            LearningSubPage.EmojiDetail,
            -> {
                val activeRefreshing =
                    when (state.section) {
                        LearningSection.Expression -> state.expression.loading
                        LearningSection.Jargon -> state.jargon.loading
                        LearningSection.Emoji -> state.emoji.loading
                    }
                val sectionOptions =
                    listOf(
                        MaiSegmentedOption(
                            id = LearningSection.Expression.storageKey,
                            label = stringResource(R.string.learning_tab_expression),
                        ),
                        MaiSegmentedOption(
                            id = LearningSection.Jargon.storageKey,
                            label = stringResource(R.string.learning_tab_jargon),
                        ),
                        MaiSegmentedOption(
                            id = LearningSection.Emoji.storageKey,
                            label = stringResource(R.string.learning_tab_emoji),
                        ),
                    )
                MaiScaffold(
                    modifier = modifier,
                    topBar = {
                        MaiTopBar(
                            title = stringResource(R.string.learning_area_title),
                            onBack = onBack,
                            actions = {
                                MaiRefreshIconButton(
                                    refreshing = activeRefreshing,
                                    onClick = callbacks.onRefreshCurrent,
                                    contentDescription = stringResource(R.string.learning_action_refresh),
                                )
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
                        FeedbackStripSlot(state = state, onDismiss = callbacks.onDismissFeedback)
                        MaiSegmentedBar(
                            options = sectionOptions,
                            selectedId = state.section.storageKey,
                            onSelect = { key -> callbacks.onSelectSection(LearningSection.fromStorageKey(key)) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        )
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            MaiPageHost(
                                targetState = state.section,
                                label = "learningSectionTabHost",
                                direction = { _, _ -> PageChange.Replace },
                            ) { activeSection ->
                                when (activeSection) {
                                    LearningSection.Expression -> {
                                        ExpressionWorkbenchPane(
                                            state = state.expression,
                                            onRefresh = callbacks.onRefreshCurrent,
                                            onOpenBrowseList = callbacks.onOpenExpressionBrowser,
                                            onOpenQuickReview = callbacks.onOpenExpressionQuickReview,
                                            onOpenReviewLogs = callbacks.onOpenExpressionReviewLogs,
                                            onOpenClusters = callbacks.onOpenExpressionClusters,
                                            onOpenTextLearning = { callbacks.onOpenTextLearning(TextLearningTargetKind.Expression) },
                                            onOpenJsonImport = callbacks.onOpenExpressionJsonImport,
                                            onOpenExportSheet = callbacks.onOpenExpressionExport,
                                            onOpenLegacyImport = callbacks.onOpenLegacyImport,
                                            bottomInset = innerPadding.calculateBottomPadding(),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    LearningSection.Jargon -> {
                                        JargonWorkbenchPane(
                                            state = state.jargon,
                                            onRefresh = callbacks.onRefreshCurrent,
                                            onOpenBrowseList = callbacks.onOpenJargonBrowser,
                                            onOpenTextLearning = { callbacks.onOpenTextLearning(TextLearningTargetKind.Jargon) },
                                            onOpenJsonImport = callbacks.onOpenJargonJsonImport,
                                            onOpenExportDialog = callbacks.onOpenJargonExport,
                                            bottomInset = innerPadding.calculateBottomPadding(),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }

                                    LearningSection.Emoji -> {
                                        EmojiWorkbenchPane(
                                            state = state.emoji,
                                            onRefresh = callbacks.onRefreshCurrent,
                                            onOpenGallery = callbacks.onOpenEmojiGallery,
                                            onOpenUpload = callbacks.onOpenEmojiUpload,
                                            onOpenCacheMaintenance = callbacks.onOpenEmojiCache,
                                            bottomInset = innerPadding.calculateBottomPadding(),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LearningSubPage.ExpressionBrowser -> {
                val hasActiveSearch = state.expression.searchQuery.isNotBlank()
                val hasActiveFilters = state.expression.hasActiveFilters
                MaiScaffold(
                    modifier = modifier,
                    topBar = {
                        MaiTopBar(
                            title = stringResource(R.string.learning_exp_workbench_browse_title),
                            onBack = callbacks.onCloseSubPage,
                            actions = {
                                MaiIconButton(
                                    icon = MaiIcons.Action.search,
                                    contentDescription = stringResource(R.string.learning_action_search),
                                    tint = if (hasActiveSearch || expSearchExpanded) MaiColor.accent else null,
                                    onClick = { expSearchExpanded = !expSearchExpanded },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.filter,
                                    contentDescription = stringResource(R.string.learning_exp_filter_sheet_title),
                                    tint = if (hasActiveFilters) MaiColor.accent else null,
                                    onClick = { expFilterSheetOpen = true },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.add,
                                    contentDescription = stringResource(R.string.learning_action_manual_add),
                                    onClick = callbacks.onOpenNewExpression,
                                )
                            },
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                    ) {
                        FeedbackStripSlot(state = state, onDismiss = callbacks.onDismissFeedback)
                        ExpressionListPane(
                            state = state.expression,
                            searchDrawerExpanded = expSearchExpanded,
                            onRefresh = callbacks.onRefreshCurrent,
                            onSearchChange = callbacks.onExpressionSearchChange,
                            onToggleStar = callbacks.onToggleExpressionStar,
                            onEditItem = callbacks.onOpenEditExpression,
                            onDeleteItem = callbacks.onDeleteExpression,
                            onToggleSelect = callbacks.onToggleExpressionSelect,
                            onSelectAllPage = callbacks.onSelectAllExpressions,
                            onClearSelection = callbacks.onClearExpressionSelection,
                            onBatchApprove = callbacks.onBatchApproveExpressions,
                            onBatchDelete = callbacks.onBatchDeleteExpressions,
                            onGoToPage = callbacks.onGoToExpressionPage,
                            onSelectPageSize = callbacks.onSelectExpressionPageSize,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            LearningSubPage.JargonBrowser -> {
                val hasActiveJargonSearch = state.jargon.searchQuery.isNotBlank()
                val hasActiveJargonFilter = state.jargon.hasActiveFilters
                MaiScaffold(
                    modifier = modifier,
                    topBar = {
                        MaiTopBar(
                            title = stringResource(R.string.learning_jargon_workbench_browse_title),
                            onBack = callbacks.onCloseSubPage,
                            actions = {
                                MaiIconButton(
                                    icon = MaiIcons.Action.search,
                                    contentDescription = stringResource(R.string.learning_action_search),
                                    tint = if (hasActiveJargonSearch || jargonUtilityExpanded) MaiColor.accent else null,
                                    onClick = { jargonUtilityExpanded = !jargonUtilityExpanded },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.filter,
                                    contentDescription = "黑话筛选与范围",
                                    tint = if (hasActiveJargonFilter) MaiColor.accent else null,
                                    onClick = { jargonScopeSheetOpen = true },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.add,
                                    contentDescription = stringResource(R.string.learning_action_manual_add),
                                    onClick = callbacks.onOpenNewJargon,
                                )
                            },
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                    ) {
                        FeedbackStripSlot(state = state, onDismiss = callbacks.onDismissFeedback)
                        JargonListPane(
                            state = state.jargon,
                            searchDrawerExpanded = jargonUtilityExpanded,
                            onRefresh = callbacks.onRefreshCurrent,
                            onSearchChange = callbacks.onJargonSearchChange,
                            onEditItem = callbacks.onOpenEditJargon,
                            onToggleSelect = callbacks.onToggleJargonSelect,
                            onSelectAllPage = callbacks.onSelectAllJargons,
                            onClearSelection = callbacks.onClearJargonSelection,
                            onBatchMarkJargon = callbacks.onBatchSetJargon,
                            onBatchDelete = callbacks.onBatchDeleteJargons,
                            onGoToPage = callbacks.onGoToJargonPage,
                            onSelectPageSize = callbacks.onSelectJargonPageSize,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            LearningSubPage.EmojiGallery -> {
                val hasActiveEmojiSearch = state.emoji.searchQuery.isNotBlank()
                val hasActiveEmojiFilter = state.emoji.hasActiveFilters
                MaiScaffold(
                    modifier = modifier,
                    topBar = {
                        MaiTopBar(
                            title = stringResource(R.string.learning_emoji_workbench_browse_title),
                            onBack = callbacks.onCloseSubPage,
                            actions = {
                                MaiIconButton(
                                    icon = MaiIcons.Action.search,
                                    contentDescription = stringResource(R.string.learning_action_search),
                                    tint = if (hasActiveEmojiSearch || emojiUtilityExpanded) MaiColor.accent else null,
                                    onClick = { emojiUtilityExpanded = !emojiUtilityExpanded },
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.filter,
                                    contentDescription = stringResource(R.string.learning_emoji_filter_title),
                                    tint = if (hasActiveEmojiFilter) MaiColor.accent else null,
                                    onClick = { emojiFilterSheetOpen = true },
                                )
                            },
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                    ) {
                        FeedbackStripSlot(state = state, onDismiss = callbacks.onDismissFeedback)
                        EmojiLibraryPane(
                            state = state.emoji,
                            searchDrawerExpanded = emojiUtilityExpanded,
                            onColumnsChanged = callbacks.onEmojiColumnsChanged,
                            onRefresh = callbacks.onRefreshCurrent,
                            onSearchChange = callbacks.onEmojiSearchChange,
                            onOpenGalleryAt = callbacks.onOpenEmojiGalleryAt,
                            onGalleryPageChanged = callbacks.onEmojiGalleryPageChanged,
                            onCloseGallery = callbacks.onCloseEmojiGallery,
                            onOpenDetail = callbacks.onOpenEmojiDetail,
                            onQuickRegister = callbacks.onQuickRegisterEmoji,
                            onQuickBan = callbacks.onQuickBanEmoji,
                            onToggleSelect = callbacks.onToggleEmojiSelect,
                            onSelectAllPage = callbacks.onSelectAllEmojis,
                            onClearSelection = callbacks.onClearEmojiSelection,
                            onBatchRegister = callbacks.onBatchRegisterEmojis,
                            onBatchBan = callbacks.onBatchBanEmojis,
                            onBatchDelete = callbacks.onBatchDeleteEmojis,
                            onGoToPage = callbacks.onGoToEmojiPage,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            LearningSubPage.ExpressionQuickReview -> {
                ExpressionQuickReviewScreen(
                    state = state.quickReview,
                    onBack = callbacks.onCloseSubPage,
                    onSwitchMode = callbacks.onSwitchQuickReviewMode,
                    onRefresh = { callbacks.onSwitchQuickReviewMode(state.quickReview.mode) },
                    onApprove = callbacks.onQuickReviewApprove,
                    onReject = callbacks.onQuickReviewReject,
                    onPrevious = callbacks.onQuickReviewPrevious,
                    onNext = callbacks.onQuickReviewNext,
                    onEditCurrent = callbacks.onOpenEditExpression,
                )
            }

            LearningSubPage.ExpressionReviewLogs -> {
                ExpressionReviewLogsScreen(
                    state = state.reviewLogs,
                    chatTargets = state.expression.orderedChatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onRefresh = callbacks.onRefreshReviewLogs,
                    onFilterChange = callbacks.onUpdateReviewLogsFilter,
                    onRescue = callbacks.onRescueReviewLog,
                )
            }

            LearningSubPage.ExpressionClusters -> {
                ExpressionClusterScreen(
                    state = state.clusters,
                    vectorSpaces = state.expression.vectorSpaces,
                    vectorSpacesLoading = state.expression.vectorSpacesLoading,
                    vectorSpacesError = state.expression.vectorSpacesError,
                    onBack = callbacks.onCloseSubPage,
                    onRefresh = callbacks.onRefreshClusters,
                    onDeleteVectorSpace = callbacks.onDeleteVectorSpace,
                    onSearchChange = callbacks.onClustersSearchChange,
                    onOpenClusterDetail = callbacks.onOpenClusterDetail,
                )
            }

            LearningSubPage.ExpressionClusterDetail -> {
                ExpressionClusterDetailScreen(
                    state = state.clusters,
                    onBack = callbacks.onCloseSubPage,
                    onRefresh = callbacks.onRefreshClusterDetail,
                    onSearchChange = callbacks.onClusterDetailSearchChange,
                    onOpenMemberDetail = callbacks.onOpenEditExpressionById,
                    onToggleMemberStar = callbacks.onToggleClusterMemberStar,
                )
            }

            LearningSubPage.ExpressionEditor -> {
                ExpressionEditorScreen(
                    state = state.expressionEditor,
                    chatTargets = state.expression.chatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onUpdateDraft = callbacks.onUpdateExpressionEditor,
                    onSave = callbacks.onSaveExpressionEditor,
                    onDelete = if (state.expressionEditor.isEditMode) callbacks.onDeleteEditingExpression else null,
                )
            }

            LearningSubPage.ExpressionJsonImport -> {
                ExpressionJsonImportScreen(
                    state = state.expressionImport,
                    chatTargets = state.expression.orderedChatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onPickJsonFile = callbacks.onPickExpressionImportFile,
                    onUpdateTarget = callbacks.onUpdateExpressionImportTarget,
                    onExecuteImport = callbacks.onExecuteExpressionJsonImport,
                )
            }

            LearningSubPage.LegacyExpressionImport -> {
                LegacyExpressionImportScreen(
                    state = state.legacyImport,
                    chatTargets = state.expression.chatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onPathChange = callbacks.onUpdateLegacyPath,
                    onPreviewByPath = callbacks.onPreviewLegacyByPath,
                    onPickDbFile = callbacks.onPickLegacyDbFile,
                    onToggleMapping = callbacks.onToggleLegacyMapping,
                    onExecuteImport = callbacks.onExecuteLegacyImport,
                )
            }

            LearningSubPage.JargonEditor -> {
                JargonEditorScreen(
                    state = state.jargonEditor,
                    chatTargets = state.jargon.orderedChatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onUpdateDraft = callbacks.onUpdateJargonEditor,
                    onSave = callbacks.onSaveJargonEditor,
                    onDelete = if (state.jargonEditor.isEditMode) callbacks.onDeleteEditingJargon else null,
                )
            }

            LearningSubPage.JargonJsonImport -> {
                JargonImportScreen(
                    state = state.jargonImport,
                    chatTargets = state.jargon.orderedChatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onPickJsonFile = callbacks.onPickJargonImportFile,
                    onUpdateConfig = callbacks.onUpdateJargonImportConfig,
                    onExecuteImport = callbacks.onExecuteJargonJsonImport,
                )
            }

            LearningSubPage.TextLearning -> {
                TextLearningScreen(
                    state = state.textLearning,
                    expressionChats = state.expression.orderedChatTargets,
                    jargonChats = state.jargon.orderedChatTargets,
                    onBack = callbacks.onCloseSubPage,
                    onSourceChange = callbacks.onTextLearningSourceChange,
                    onStartOrResume = callbacks.onTextLearningStartOrResume,
                    onRequestPause = callbacks.onTextLearningPause,
                    onResetText = callbacks.onTextLearningResetText,
                    onRetryFailedChunk = callbacks.onTextLearningRetryChunk,
                    onRetryAllFailed = callbacks.onTextLearningRetryAllFailed,
                    onToggleCandidate = callbacks.onTextLearningToggleCandidate,
                    onToggleAllCandidates = callbacks.onTextLearningToggleAllCandidates,
                    onUpdateCandidate = callbacks.onTextLearningUpdateCandidate,
                    onUpdateImportTarget = callbacks.onTextLearningUpdateTarget,
                    onImportSelected = callbacks.onTextLearningImportSelected,
                )
            }

            LearningSubPage.EmojiUpload -> {
                EmojiUploadScreen(
                    state = state.emojiUpload,
                    onBack = callbacks.onCloseSubPage,
                    onPickImages = callbacks.onPickEmojiImages,
                    onRemoveFile = callbacks.onRemoveEmojiUploadFile,
                    onUpdateMeta = callbacks.onEmojiUploadMetaChange,
                    onExecuteUpload = callbacks.onExecuteEmojiUpload,
                )
            }

            LearningSubPage.EmojiCacheMaintenance -> {
                EmojiCacheMaintenanceScreen(
                    state = state.emojiCache,
                    onBack = callbacks.onCloseSubPage,
                    onRefresh = callbacks.onRefreshEmojiCache,
                    onPreheatLimitChange = callbacks.onEmojiPreheatLimitChange,
                    onCleanup = callbacks.onCleanupEmojiCache,
                    onPreheat = callbacks.onPreheatEmojiCache,
                    onClearAll = callbacks.onClearEmojiCache,
                )
            }
        }
    }

    // 全部自适应浮层
    ExpressionFilterSheet(
        visible = expFilterSheetOpen,
        state = state.expression,
        onDismiss = { expFilterSheetOpen = false },
        onSelectScope = callbacks.onSelectExpressionScope,
        onReviewFilterChange = callbacks.onExpressionReviewFilterChange,
        onSortChange = callbacks.onExpressionSortChange,
        onIncludeLegacyChange = callbacks.onExpressionIncludeLegacyChange,
        onResetAllFilters = callbacks.onResetExpressionFilters,
        onClearSelectedChat = callbacks.onClearChatExpressions,
    )
    ExpressionEditorSheet(
        visible = state.expressionEditor.sheetOpen,
        state = state.expressionEditor,
        chatTargets = state.expression.orderedChatTargets,
        onDismiss = callbacks.onCloseExpressionEditor,
        onUpdateDraft = callbacks.onUpdateExpressionEditor,
        onSave = callbacks.onSaveExpressionEditor,
        onDelete = if (state.expressionEditor.isEditMode) callbacks.onDeleteEditingExpression else null,
    )
    ExpressionExportDialog(
        dialogState = expExportDialog,
        state = state.expression,
        onDismiss = callbacks.onDismissExpressionExport,
        onCancelExport = callbacks.onCancelExpressionExport,
        onExport = callbacks.onExportExpressions,
    )
    JargonFilterSheet(
        visible = jargonScopeSheetOpen,
        state = state.jargon,
        onDismiss = { jargonScopeSheetOpen = false },
        onSelectScope = callbacks.onSelectJargonScope,
        onSelectStatus = callbacks.onJargonStatusChange,
        onSelectComplete = callbacks.onJargonCompleteChange,
        onSelectSort = callbacks.onJargonSortChange,
        onResetAllFilters = callbacks.onResetJargonFilters,
    )
    JargonEditorSheet(
        visible = state.jargonEditor.sheetOpen,
        state = state.jargonEditor,
        chatTargets = state.jargon.orderedChatTargets,
        onDismiss = callbacks.onCloseJargonEditor,
        onUpdateDraft = callbacks.onUpdateJargonEditor,
        onSave = callbacks.onSaveJargonEditor,
        onDelete = if (state.jargonEditor.isEditMode) callbacks.onDeleteEditingJargon else null,
    )
    JargonExportDialog(
        dialogState = jargonExportDialog,
        state = state.jargon,
        onDismiss = callbacks.onDismissJargonExport,
        onCancelExport = callbacks.onCancelJargonExport,
        onExport = callbacks.onExportJargons,
    )
    EmojiFilterSheet(
        visible = emojiFilterSheetOpen,
        state = state.emoji,
        onDismiss = { emojiFilterSheetOpen = false },
        onSelectStatus = callbacks.onEmojiStatusChange,
        onSelectFormat = callbacks.onEmojiFormatChange,
        onSelectSortBy = callbacks.onEmojiSortByChange,
        onSelectSortOrder = callbacks.onEmojiSortOrderChange,
        onSelectViewLayout = callbacks.onEmojiViewLayoutChange,
        onToggleAutoPlayAnimated = callbacks.onEmojiAutoPlayAnimatedChange,
        onSelectPageSize = callbacks.onEmojiPageSizeChange,
        onResetFilters = callbacks.onResetEmojiFilters,
    )
    EmojiDetailSheet(
        visible = state.emojiDetail.sheetOpen,
        state = state.emojiDetail,
        onDismiss = callbacks.onCloseEmojiDetail,
        onOpenLightbox = callbacks.onEmojiLightboxChange,
        onUpdateDraft = callbacks.onEmojiDetailDraftChange,
        onSave = callbacks.onSaveEmojiDetail,
        onDelete = callbacks.onDeleteDetailEmoji,
        onGallerySavedFeedback = callbacks.onShowFeedback,
    )
}

@Composable
private fun FeedbackStripSlot(
    state: LearningUiState,
    onDismiss: () -> Unit,
) {
    val fb = state.feedback ?: return
    MaiInlineFeedbackStrip(
        text = fb.message,
        status = if (fb.isError) MaiStatus.Danger else MaiStatus.Success,
        actionLabel = "知道了",
        onAction = onDismiss,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
    )
}
