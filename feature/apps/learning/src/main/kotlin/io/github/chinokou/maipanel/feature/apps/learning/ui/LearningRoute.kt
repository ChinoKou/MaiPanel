package io.github.chinokou.maipanel.feature.apps.learning.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.TextExportResult
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.navigation.AppBackgroundEffect
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.ShellBottomBarEffect
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.media.LocalMediaPicker
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.data.LearningConstants
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiUploadDraftFile
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonConflictMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningRiskActions
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportDialogState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

/** 学习应用顶层路由入口（绑定 ViewModel、离场守卫、风险确认、系统文件导出与媒体选取）。 */
@Composable
internal fun LearningRoute(
    onBack: (() -> Unit)?,
    viewModel: LearningViewModel = hiltViewModel(),
) {
    val state: LearningUiState by viewModel.state.collectAsStateWithLifecycle()
    val textExporter = LocalTextDocumentExporter.current
    val mediaPicker = LocalMediaPicker.current
    val riskConfirmation = rememberRiskConfirmation()
    val scope = rememberCoroutineScope()

    var expExportDialog by remember { mutableStateOf(LearningExportDialogState()) }
    var jargonExportDialog by remember { mutableStateOf(LearningExportDialogState()) }
    var expExportJob by remember { mutableStateOf<Job?>(null) }
    var jargonExportJob by remember { mutableStateOf<Job?>(null) }
    var pendingLeaveProceed: (() -> Unit)? by remember { mutableStateOf(null) }

    val hasInternalBack =
        !state.isAtTopLevel ||
            state.expressionEditor.sheetOpen ||
            state.jargonEditor.sheetOpen ||
            state.emojiDetail.sheetOpen
    ShellBottomBarEffect(hidden = state.isInSubWorkbench)

    NavigationLeaveEffect(enabled = state.needsLeaveGuard) { proceed ->
        pendingLeaveProceed = proceed
    }

    val emojiPollingShouldRun =
        state.subPage == LearningSubPage.EmojiGallery &&
            state.emoji.galleryViewerIndex == null &&
            !state.emoji.selectionMode &&
            !state.emojiDetail.sheetOpen
    LaunchedEffect(emojiPollingShouldRun) {
        viewModel.setEmojiPollingActive(emojiPollingShouldRun)
    }
    AppBackgroundEffect(enabled = emojiPollingShouldRun) {
        viewModel.setEmojiPollingActive(false)
    }
    DisposableEffect(Unit) {
        onDispose {
            viewModel.setEmojiPollingActive(false)
            expExportJob?.cancel()
            jargonExportJob?.cancel()
        }
    }

    BackHandler(enabled = hasInternalBack && !state.needsLeaveGuard) {
        viewModel.closeSubPage()
    }
    BackHandler(enabled = hasInternalBack && state.needsLeaveGuard) {
        pendingLeaveProceed = { viewModel.closeSubPage() }
    }

    val callbacks =
        remember(viewModel, textExporter, mediaPicker, riskConfirmation, scope) {
            LearningScreenCallbacks(
                onSelectSection = viewModel::selectSection,
                onCloseSubPage = {
                    if (viewModel.state.value.needsLeaveGuard) {
                        pendingLeaveProceed = { viewModel.closeSubPage() }
                    } else {
                        viewModel.closeSubPage()
                    }
                },
                onShowFeedback = viewModel::showFeedback,
                onDismissFeedback = viewModel::dismissFeedback,
                onRefreshCurrent = viewModel::refreshCurrentSection,
                // 表达
                onOpenExpressionBrowser = viewModel::openExpressionBrowser,
                onSelectExpressionScope = viewModel::selectExpressionScope,
                onResetExpressionFilters = viewModel::resetExpressionFilters,
                onExpressionSearchChange = viewModel::updateExpressionSearch,
                onExpressionSortChange = viewModel::updateExpressionSort,
                onExpressionReviewFilterChange = viewModel::updateExpressionReviewFilter,
                onExpressionIncludeLegacyChange = viewModel::updateExpressionIncludeLegacy,
                onToggleExpressionStar = viewModel::toggleExpressionStar,
                onOpenNewExpression = viewModel::openNewExpressionEditor,
                onOpenEditExpression = { item -> viewModel.openEditExpressionEditor(item) },
                onOpenEditExpressionById = { id -> viewModel.openEditExpressionById(id) },
                onCloseExpressionEditor = {
                    val editor = viewModel.state.value.expressionEditor
                    if (editor.dirty || editor.saving) {
                        pendingLeaveProceed = { viewModel.closeExpressionEditor() }
                    } else {
                        viewModel.closeExpressionEditor()
                    }
                },
                onDeleteExpression = { item ->
                    riskConfirmation.request(LearningRiskActions.deleteExpression(item.situation)) {
                        viewModel.deleteExpression(item.id)
                    }
                },
                onToggleExpressionSelect = viewModel::toggleExpressionSelection,
                onSelectAllExpressions = viewModel::selectAllExpressionsOnPage,
                onClearExpressionSelection = viewModel::clearExpressionSelection,
                onBatchApproveExpressions = { viewModel.batchReviewSelectedExpressions(approved = true) },
                onBatchDeleteExpressions = {
                    val count = viewModel.state.value.expression.selectedIds.size
                    riskConfirmation.request(LearningRiskActions.batchDeleteExpressions(count)) {
                        viewModel.batchDeleteSelectedExpressions()
                    }
                },
                onClearChatExpressions = {
                    val chatName =
                        viewModel.state.value.expression.selectedChat
                            ?.chatName
                            ?: viewModel.state.value.expression.selectedChatId
                                .orEmpty()
                    riskConfirmation.request(LearningRiskActions.clearChatExpressions(chatName)) {
                        viewModel.clearSelectedChatExpressions()
                    }
                },
                onGoToExpressionPage = { page -> viewModel.loadExpressionList(page) },
                onSelectExpressionPageSize = viewModel::updateExpressionPageSize,
                onOpenExpressionExport = {
                    if (!expExportDialog.busy) {
                        expExportDialog = LearningExportDialogState(visible = true, phase = LearningExportPhase.Configuring)
                    }
                },
                onDismissExpressionExport = {
                    if (!expExportDialog.busy) {
                        expExportDialog = LearningExportDialogState(visible = false)
                    }
                },
                onCancelExpressionExport = {
                    expExportJob?.cancel()
                    expExportJob = null
                    expExportDialog = LearningExportDialogState(visible = false)
                },
                onExportExpressions = { mode, chatId, groupIndex ->
                    if (!expExportDialog.busy) {
                        expExportDialog = LearningExportDialogState(visible = true, phase = LearningExportPhase.Fetching)
                        expExportJob =
                            scope.launch {
                                try {
                                    when (val docRes = viewModel.prepareExpressionExport(mode, chatId, groupIndex)) {
                                        is ApiResult.Success -> {
                                            val doc = docRes.value
                                            expExportDialog =
                                                LearningExportDialogState(visible = true, phase = LearningExportPhase.Saving)
                                            when (
                                                textExporter.exportText(
                                                    suggestedFileName = doc.suggestedFileName,
                                                    mimeType = "application/json",
                                                    content = sequenceOf(doc.jsonContent),
                                                )
                                            ) {
                                                TextExportResult.Exported -> {
                                                    expExportDialog = LearningExportDialogState(visible = false)
                                                    viewModel.showFeedback("已导出 ${doc.count} 条表达方式")
                                                }

                                                TextExportResult.Failed -> {
                                                    expExportDialog =
                                                        LearningExportDialogState(
                                                            visible = true,
                                                            phase = LearningExportPhase.Error,
                                                            errorMessage = "本地 JSON 文件保存失败，请重试",
                                                        )
                                                }

                                                TextExportResult.Cancelled -> {
                                                    expExportDialog = LearningExportDialogState(visible = false)
                                                }
                                            }
                                        }

                                        is ApiResult.Failure -> {
                                            expExportDialog =
                                                LearningExportDialogState(
                                                    visible = true,
                                                    phase = LearningExportPhase.Error,
                                                    errorMessage = "服务端打包导出失败，请检查连接后重试",
                                                )
                                        }
                                    }
                                } catch (_: CancellationException) {
                                    // 用户主动取消导出
                                } finally {
                                    expExportJob = null
                                }
                            }
                    }
                },
                onOpenExpressionQuickReview = { viewModel.openExpressionQuickReview() },
                onSwitchQuickReviewMode = viewModel::switchQuickReviewMode,
                onQuickReviewApprove = { viewModel.submitQuickReviewDecision(approved = true) },
                onQuickReviewReject = { viewModel.submitQuickReviewDecision(approved = false) },
                onQuickReviewPrevious = viewModel::previousQuickReviewCard,
                onQuickReviewNext = viewModel::nextQuickReviewCard,
                onOpenExpressionReviewLogs = viewModel::openExpressionReviewLogs,
                onRefreshReviewLogs = viewModel::loadExpressionReviewLogs,
                onUpdateReviewLogsFilter = viewModel::updateReviewLogsFilter,
                onRescueReviewLog = viewModel::approveReviewLog,
                onOpenExpressionClusters = viewModel::openExpressionClusters,
                onRefreshClusters = viewModel::refreshExpressionClustersAndVectors,
                onClustersSearchChange = viewModel::updateClustersSearch,
                onOpenClusterDetail = viewModel::openClusterDetail,
                onRefreshClusterDetail = viewModel::refreshSelectedClusterMembers,
                onClusterDetailSearchChange = viewModel::updateClusterDetailSearch,
                onToggleClusterMemberStar = viewModel::toggleClusterMemberStar,
                onDeleteVectorSpace = { space ->
                    val label = space.model.ifBlank { space.spaceId }
                    riskConfirmation.request(LearningRiskActions.deleteVectorSpace(label)) {
                        viewModel.deleteVectorSpace(space.spaceId)
                    }
                },
                onUpdateExpressionEditor = viewModel::updateExpressionEditorDraft,
                onSaveExpressionEditor = viewModel::saveExpressionEditor,
                onDeleteEditingExpression = {
                    val editor = viewModel.state.value.expressionEditor
                    val id = editor.expressionId ?: return@LearningScreenCallbacks
                    riskConfirmation.request(LearningRiskActions.deleteExpression(editor.situation)) {
                        viewModel.deleteExpression(id)
                    }
                },
                onOpenExpressionJsonImport = viewModel::openExpressionJsonImport,
                onPickExpressionImportFile = {
                    scope.launch {
                        val picked = mediaPicker.pickFiles(maxItems = 1).firstOrNull() ?: return@launch
                        viewModel.loadExpressionImportFile(
                            fileName = picked.fileName,
                            rawJson = picked.bytes.decodeToString(),
                        )
                    }
                },
                onUpdateExpressionImportTarget = viewModel::updateExpressionImportTarget,
                onExecuteExpressionJsonImport = viewModel::executeExpressionJsonImport,
                onOpenLegacyImport = viewModel::openLegacyExpressionImport,
                onUpdateLegacyPath = viewModel::updateLegacyDbPathInput,
                onPreviewLegacyByPath = viewModel::previewLegacyByPath,
                onPickLegacyDbFile = {
                    scope.launch {
                        val picked = mediaPicker.pickFileToTempFile() ?: return@launch
                        viewModel.previewLegacyByFile(file = picked.file, displayName = picked.fileName)
                    }
                },
                onToggleLegacyMapping = viewModel::toggleLegacyGroupMapping,
                onExecuteLegacyImport = viewModel::executeLegacyImport,
                // 黑话
                onOpenJargonBrowser = viewModel::openJargonBrowser,
                onSelectJargonScope = viewModel::selectJargonScope,
                onResetJargonFilters = viewModel::resetJargonFilters,
                onJargonSearchChange = viewModel::updateJargonSearch,
                onJargonSortChange = viewModel::updateJargonSort,
                onJargonStatusChange = viewModel::updateJargonStatusFilter,
                onJargonCompleteChange = viewModel::updateJargonCompleteFilter,
                onOpenNewJargon = viewModel::openNewJargonEditor,
                onOpenEditJargon = viewModel::openEditJargonEditor,
                onCloseJargonEditor = {
                    val editor = viewModel.state.value.jargonEditor
                    if (editor.dirty || editor.saving) {
                        pendingLeaveProceed = { viewModel.closeJargonEditor() }
                    } else {
                        viewModel.closeJargonEditor()
                    }
                },
                onToggleJargonSelect = viewModel::toggleJargonSelection,
                onSelectAllJargons = viewModel::selectAllJargonsOnPage,
                onClearJargonSelection = viewModel::clearJargonSelection,
                onBatchSetJargon = viewModel::batchSetSelectedJargons,
                onBatchDeleteJargons = {
                    val count = viewModel.state.value.jargon.selectedIds.size
                    riskConfirmation.request(LearningRiskActions.batchDeleteJargons(count)) {
                        viewModel.batchDeleteSelectedJargons()
                    }
                },
                onGoToJargonPage = { page -> viewModel.loadJargonList(page) },
                onSelectJargonPageSize = viewModel::updateJargonPageSize,
                onOpenJargonExport = {
                    if (!jargonExportDialog.busy) {
                        jargonExportDialog = LearningExportDialogState(visible = true, phase = LearningExportPhase.Configuring)
                    }
                },
                onDismissJargonExport = {
                    if (!jargonExportDialog.busy) {
                        jargonExportDialog = LearningExportDialogState(visible = false)
                    }
                },
                onCancelJargonExport = {
                    jargonExportJob?.cancel()
                    jargonExportJob = null
                    jargonExportDialog = LearningExportDialogState(visible = false)
                },
                onExportJargons = { mode, sessionId, groupIndex, includeChatInfo ->
                    if (!jargonExportDialog.busy) {
                        jargonExportDialog = LearningExportDialogState(visible = true, phase = LearningExportPhase.Fetching)
                        jargonExportJob =
                            scope.launch {
                                try {
                                    when (
                                        val docRes =
                                            viewModel.prepareJargonExport(mode, sessionId, groupIndex, includeChatInfo)
                                    ) {
                                        is ApiResult.Success -> {
                                            val doc = docRes.value
                                            jargonExportDialog =
                                                LearningExportDialogState(visible = true, phase = LearningExportPhase.Saving)
                                            when (
                                                textExporter.exportText(
                                                    suggestedFileName = doc.suggestedFileName,
                                                    mimeType = "application/json",
                                                    content = sequenceOf(doc.jsonContent),
                                                )
                                            ) {
                                                TextExportResult.Exported -> {
                                                    jargonExportDialog = LearningExportDialogState(visible = false)
                                                    viewModel.showFeedback("已导出 ${doc.count} 条黑话")
                                                }

                                                TextExportResult.Failed -> {
                                                    jargonExportDialog =
                                                        LearningExportDialogState(
                                                            visible = true,
                                                            phase = LearningExportPhase.Error,
                                                            errorMessage = "本地 JSON 文件保存失败，请重试",
                                                        )
                                                }

                                                TextExportResult.Cancelled -> {
                                                    jargonExportDialog = LearningExportDialogState(visible = false)
                                                }
                                            }
                                        }

                                        is ApiResult.Failure -> {
                                            jargonExportDialog =
                                                LearningExportDialogState(
                                                    visible = true,
                                                    phase = LearningExportPhase.Error,
                                                    errorMessage = "服务端打包导出失败，请检查连接后重试",
                                                )
                                        }
                                    }
                                } catch (_: CancellationException) {
                                    // 用户主动取消导出
                                } finally {
                                    jargonExportJob = null
                                }
                            }
                    }
                },
                onUpdateJargonEditor = viewModel::updateJargonEditorDraft,
                onSaveJargonEditor = viewModel::saveJargonEditor,
                onDeleteEditingJargon = {
                    val editor = viewModel.state.value.jargonEditor
                    val id = editor.jargonId ?: return@LearningScreenCallbacks
                    riskConfirmation.request(LearningRiskActions.deleteJargon(editor.content)) {
                        viewModel.deleteJargon(id)
                    }
                },
                onOpenJargonJsonImport = viewModel::openJargonJsonImport,
                onPickJargonImportFile = {
                    scope.launch {
                        val picked = mediaPicker.pickFiles(maxItems = 1).firstOrNull() ?: return@launch
                        viewModel.loadJargonImportFile(
                            fileName = picked.fileName,
                            rawJson = picked.bytes.decodeToString(),
                        )
                    }
                },
                onUpdateJargonImportConfig = viewModel::updateJargonImportConfig,
                onExecuteJargonJsonImport = {
                    val imp = viewModel.state.value.jargonImport
                    if (imp.conflictMode == JargonConflictMode.Overwrite) {
                        riskConfirmation.request(LearningRiskActions.overwriteImportJargons(imp.items.size)) {
                            viewModel.executeJargonJsonImport()
                        }
                    } else {
                        viewModel.executeJargonJsonImport()
                    }
                },
                // 长文学习
                onOpenTextLearning = viewModel::openTextLearning,
                onTextLearningSourceChange = viewModel::updateTextLearningSource,
                onTextLearningStartOrResume = viewModel::startOrResumeTextLearning,
                onTextLearningPause = viewModel::requestPauseTextLearning,
                onTextLearningResetText = viewModel::resetTextLearningForNewText,
                onTextLearningRetryChunk = viewModel::retryFailedTextChunk,
                onTextLearningRetryAllFailed = viewModel::retryAllFailedTextChunks,
                onTextLearningToggleCandidate = viewModel::toggleTextLearningCandidate,
                onTextLearningToggleAllCandidates = viewModel::toggleAllTextLearningCandidates,
                onTextLearningUpdateCandidate = viewModel::updateTextLearningCandidate,
                onTextLearningUpdateTarget = viewModel::updateTextLearningImportTarget,
                onTextLearningImportSelected = viewModel::importSelectedTextLearningCandidates,
                // 表情包
                onOpenEmojiGallery = viewModel::openEmojiGallery,
                onEmojiColumnsChanged = viewModel::updateEmojiGridColumns,
                onEmojiViewLayoutChange = viewModel::updateEmojiViewLayout,
                onEmojiAutoPlayAnimatedChange = viewModel::updateEmojiAutoPlayAnimated,
                onEmojiSearchChange = viewModel::updateEmojiSearch,
                onEmojiStatusChange = viewModel::selectEmojiStatus,
                onEmojiFormatChange = viewModel::updateEmojiFormatFilter,
                onEmojiSortByChange = viewModel::updateEmojiSortBy,
                onEmojiSortOrderChange = viewModel::updateEmojiSortOrder,
                onEmojiPageSizeChange = viewModel::updateEmojiPageSize,
                onResetEmojiFilters = viewModel::resetEmojiFilters,
                onOpenEmojiGalleryAt = viewModel::openEmojiGalleryViewer,
                onEmojiGalleryPageChanged = viewModel::setEmojiGalleryViewerIndex,
                onCloseEmojiGallery = viewModel::closeEmojiGalleryViewer,
                onOpenEmojiDetail = viewModel::openEmojiDetail,
                onCloseEmojiDetail = {
                    val detail = viewModel.state.value.emojiDetail
                    if (detail.dirty || detail.saving) {
                        pendingLeaveProceed = { viewModel.closeEmojiDetail() }
                    } else {
                        viewModel.closeEmojiDetail()
                    }
                },
                onQuickRegisterEmoji = { emoji -> viewModel.registerEmojiById(emoji.id) },
                onQuickBanEmoji = { emoji -> viewModel.banEmojiById(emoji.id) },
                onToggleEmojiSelect = viewModel::toggleEmojiSelection,
                onSelectAllEmojis = viewModel::selectAllEmojisOnPage,
                onClearEmojiSelection = viewModel::clearEmojiSelection,
                onBatchRegisterEmojis = viewModel::batchRegisterSelectedEmojis,
                onBatchBanEmojis = viewModel::batchBanSelectedEmojis,
                onBatchDeleteEmojis = {
                    val count = viewModel.state.value.emoji.selectedIds.size
                    riskConfirmation.request(LearningRiskActions.batchDeleteEmojis(count)) {
                        viewModel.batchDeleteSelectedEmojis()
                    }
                },
                onGoToEmojiPage = { page -> viewModel.loadEmojiList(page, silent = false) },
                onEmojiLightboxChange = viewModel::setEmojiLightboxOpen,
                onEmojiDetailDraftChange = viewModel::updateEmojiDetailDraft,
                onSaveEmojiDetail = viewModel::saveEmojiDetail,
                onDeleteDetailEmoji = {
                    val desc =
                        viewModel.state.value.emojiDetail.item
                            ?.description
                            .orEmpty()
                    riskConfirmation.request(LearningRiskActions.deleteEmoji(desc)) {
                        viewModel.deleteDetailEmoji()
                    }
                },
                onOpenEmojiUpload = viewModel::openEmojiUpload,
                onPickEmojiImages = {
                    scope.launch {
                        val remaining =
                            (LearningConstants.MAX_EMOJI_UPLOAD_COUNT - viewModel.state.value.emojiUpload.files.size)
                                .coerceAtLeast(1)
                        val picked = mediaPicker.pickImages(maxItems = remaining)
                        if (picked.isNotEmpty()) {
                            viewModel.addEmojiUploadFiles(
                                picked.map { item ->
                                    EmojiUploadDraftFile(
                                        localId = UUID.randomUUID().toString(),
                                        fileName = item.fileName,
                                        mimeType = item.mimeType,
                                        bytes = item.bytes,
                                    )
                                },
                            )
                        }
                    }
                },
                onRemoveEmojiUploadFile = viewModel::removeEmojiUploadFile,
                onEmojiUploadMetaChange = viewModel::updateEmojiUploadMeta,
                onExecuteEmojiUpload = viewModel::executeEmojiUpload,
                onOpenEmojiCache = viewModel::openEmojiCacheMaintenance,
                onRefreshEmojiCache = viewModel::loadEmojiCacheStats,
                onEmojiPreheatLimitChange = viewModel::updatePreheatLimitInput,
                onCleanupEmojiCache = viewModel::cleanupThumbnailCache,
                onPreheatEmojiCache = viewModel::preheatThumbnailCache,
                onClearEmojiCache = {
                    val count = viewModel.state.value.emojiCache.stats.totalCount
                    riskConfirmation.request(LearningRiskActions.clearThumbnailCache(count)) {
                        viewModel.clearThumbnailCache()
                    }
                },
            )
        }

    LearningScreen(
        state = state,
        expExportDialog = expExportDialog,
        jargonExportDialog = jargonExportDialog,
        onBack = onBack,
        callbacks = callbacks,
    )

    riskConfirmation.Host()

    val proceed = pendingLeaveProceed
    if (proceed != null) {
        MaiDialog(
            title = stringResource(R.string.learning_leave_guard_title),
            text = stringResource(R.string.learning_leave_guard_message),
            confirmLabel = stringResource(R.string.learning_leave_guard_confirm),
            dismissLabel = stringResource(R.string.learning_leave_guard_stay),
            onConfirm = {
                pendingLeaveProceed = null
                proceed()
            },
            onDismiss = { pendingLeaveProceed = null },
        )
    }
}
