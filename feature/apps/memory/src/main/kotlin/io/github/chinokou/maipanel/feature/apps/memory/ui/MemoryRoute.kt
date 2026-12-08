package io.github.chinokou.maipanel.feature.apps.memory.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.TextExportResult
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.navigation.AppBackgroundEffect
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.ShellBottomBarEffect
import io.github.chinokou.maipanel.core.navigation.apps.ConsumeAppLaunchArgsEffect
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.media.BinaryExportResult
import io.github.chinokou.maipanel.core.ui.media.LocalMediaPicker
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.feature.apps.memory.R
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportUploadFile
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRiskActions
import kotlinx.coroutines.launch
import java.io.File

/** 长期记忆应用顶层路由入口（绑定启动参数消费、底栏隐藏、离场守卫、风险确认、文件流式传输与轮询生命周期）。 */
@Composable
internal fun MemoryRoute(
    onBack: (() -> Unit)?,
    viewModel: MemoryShellViewModel = hiltViewModel(),
) {
    val state: MemoryUiState by viewModel.state.collectAsStateWithLifecycle()
    val textExporter = LocalTextDocumentExporter.current
    val mediaPicker = LocalMediaPicker.current
    val riskConfirmation = rememberRiskConfirmation()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var pendingLeaveProceed: (() -> Unit)? by remember { mutableStateOf(null) }

    ConsumeAppLaunchArgsEffect(appId = MemoryConstants.APP_ID) { args ->
        viewModel.consumeLaunchArgs(args)
    }

    val inSubPage = state.subPage != MemorySubPage.None
    ShellBottomBarEffect(hidden = inSubPage)

    NavigationLeaveEffect(enabled = state.needsLeaveGuard) { proceed ->
        pendingLeaveProceed = proceed
    }

    LaunchedEffect(Unit) {
        viewModel.setPollingActive(true)
    }
    AppBackgroundEffect(enabled = true) {
        viewModel.setPollingActive(false)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.setPollingActive(false) }
    }

    BackHandler(enabled = inSubPage && !state.needsLeaveGuard) {
        viewModel.closeSubPage()
    }
    BackHandler(enabled = inSubPage && state.needsLeaveGuard) {
        pendingLeaveProceed = { viewModel.closeSubPage() }
    }

    val callbacks =
        remember(viewModel, textExporter, mediaPicker, riskConfirmation, scope, context) {
            MemoryScreenCallbacks(
                onOpenRecordsSearch = viewModel::openRecordsSearch,
                onOpenProfilesBrowser = { viewModel.openProfilesBrowser() },
                onSelectProfilesMode = viewModel::setProfilesMode,
                onOpenTimelineBrowser = viewModel::openTimelineBrowser,
                onOpenImagesBrowser = viewModel::openImagesBrowser,
                onOpenGraphFullScreen = viewModel::openGraphFullScreen,
                onOpenImportCenter = viewModel::openImportQueue,
                onOpenImportWizard = viewModel::openImportWizard,
                onOpenBundlesManager = viewModel::openBundlesManager,
                onOpenGovernanceSubPage = viewModel::openGovernanceSubPage,
                onOpenRuntime = viewModel::openRuntimeOverview,
                onCloseSubPage = {
                    if (viewModel.state.value.needsLeaveGuard) {
                        pendingLeaveProceed = { viewModel.closeSubPage() }
                    } else {
                        viewModel.closeSubPage()
                    }
                },
                onRefresh = viewModel::refreshCurrent,
                onDismissFeedback = viewModel::dismissFeedback,
                onNavigate = viewModel::navigateTo,
                onRequestDeletePreview = viewModel::openDeletePreview,
                onDeletePreviewReasonChange = viewModel::updateDeletePreviewReason,
                onDismissDeletePreview = viewModel::dismissDeletePreviewSheet,
                onRequestExecuteDeletePreview = { summary, totalItems ->
                    riskConfirmation.request(MemoryRiskActions.executeMemoryDelete(summary, totalItems)) {
                        viewModel.confirmExecuteDeletePreview()
                    }
                },
                onRestoreDeleteReceipt = viewModel::restoreFromDeleteReceipt,
                // 检索与人物
                onOpenNewFact = viewModel::openNewFactEditor,
                onSetAggregateMode = viewModel::setAggregateMode,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onAggregateFilterChange = viewModel::updateAggregateFilter,
                onToggleRecordType = viewModel::toggleRecordTypeFilter,
                onIncludeInactiveChange = viewModel::setIncludeInactive,
                onSearchRecords = viewModel::searchRecords,
                onUpdateFactLedgerScope = viewModel::updateFactLedgerScope,
                onLoadFactLedger = viewModel::loadFactLedger,
                onUpdateProfileSearch = viewModel::updateProfileSearch,
                onSearchProfiles = viewModel::loadProfiles,
                onEditFact = viewModel::openEditFactEditor,
                onRetractFact = { claimId, factKey ->
                    riskConfirmation.request(MemoryRiskActions.retractFact(factKey)) {
                        viewModel.retractFact(claimId, "面板手动撤回")
                    }
                },
                onRestoreFact = { claimId -> viewModel.restoreFact(claimId, "面板手动恢复") },
                onUpdateFactDraft = viewModel::updateFactDraft,
                onSaveFactDraft = viewModel::saveFactDraft,
                onSelectProfileDetailTab = viewModel::selectProfileDetailTab,
                onForceRefreshProfile = { pid -> viewModel.loadProfileDetail(pid, forceRefresh = true) },
                onProfileOverrideDraftChange = viewModel::updateProfileOverrideDraft,
                onSaveProfileOverride = viewModel::saveProfileOverride,
                onDeleteProfileOverride = viewModel::deleteProfileOverride,
                onProfileAliasesDraftChange = viewModel::updateProfileAliasesDraft,
                onSaveProfileAliases = viewModel::saveProfileAliases,
                onDeleteProfileAliases = viewModel::deleteProfileAliases,
                onCorrectProfileEvidence = { personId, evidenceType, hash, summary ->
                    riskConfirmation.request(MemoryRiskActions.correctProfileEvidence(summary)) {
                        viewModel.correctProfileEvidence(personId, evidenceType, hash)
                    }
                },
                onPersonSearchChange = { q -> viewModel.updatePersonDirectoryFilter(search = q) },
                onPersonKnownFilterChange = { known ->
                    if (known == null) {
                        viewModel.updatePersonDirectoryFilter(clearKnownFilter = true)
                    } else {
                        viewModel.updatePersonDirectoryFilter(knownFilter = known)
                    }
                },
                onPersonPlatformFilterChange = { platform -> viewModel.updatePersonDirectoryFilter(platform = platform) },
                onPersonPageChange = viewModel::loadPersonDirectory,
                onToggleSelectPerson = viewModel::toggleSelectPerson,
                onClearSelectedPersons = viewModel::clearSelectedPersons,
                onBatchDeletePersons = {
                    val count = viewModel.state.value.search.selectedPersonIds.size
                    riskConfirmation.request(MemoryRiskActions.batchDeleteBasicPersons(count)) {
                        viewModel.batchDeleteSelectedPersons()
                    }
                },
                onOpenEditBasicPerson = viewModel::openEditBasicPerson,
                onDismissEditBasicPerson = viewModel::dismissEditBasicPerson,
                onSaveBasicPerson = viewModel::saveBasicPerson,
                onDeleteBasicPerson = { person ->
                    val name = person.personName.ifBlank { person.userId }
                    riskConfirmation.request(MemoryRiskActions.deleteBasicPerson(name)) {
                        viewModel.deleteBasicPerson(person.personId)
                    }
                },
                // 时间线、图片与图谱
                onSelectTimelineChat = viewModel::selectTimelineChat,
                onSelectTimelineRange = viewModel::selectTimelineQuickRange,
                onSelectTimelineCategory = viewModel::selectTimelineCategory,
                onSelectTimelinePageSize = viewModel::selectTimelinePageSize,
                onOpenTimelineEvent = viewModel::openTimelineEventDetail,
                onSelectImageChat = viewModel::selectImageChatFilter,
                onOpenImageDetail = viewModel::openImageDetail,
                onOpenImageMaintenance = viewModel::openImageMaintenance,
                onLoadImagesOffset = { offset -> viewModel.loadImagesWorkspace(offset = offset) },
                onSetImageLightbox = viewModel::setImageLightboxOpen,
                onDeleteImageOccurrence = { assetId, occId, chatName ->
                    riskConfirmation.request(MemoryRiskActions.deleteImageOccurrence(chatName)) {
                        viewModel.deleteImageOccurrence(assetId, occId)
                    }
                },
                onAddImageObservation = viewModel::addOrReviseImageObservation,
                onInvalidateImageLink = { assetId, linkId ->
                    riskConfirmation.request(MemoryRiskActions.invalidateImageLink()) {
                        viewModel.invalidateImageLink(assetId, linkId)
                    }
                },
                onUpdateImageThreshold = viewModel::updateImageSearchThreshold,
                onSearchSimilarImages = viewModel::searchSimilarImages,
                onImageReindexRound = viewModel::runImageReindexRound,
                onFilterImageQueues = viewModel::filterImageMaintenanceQueues,
                onRetryImageJobs = viewModel::retryFailedImageJobs,
                onRetryImageWritebackJobs = viewModel::retryFailedImageWritebackJobs,
                onRunImageBackfill = viewModel::runImageBackfill,
                onGraphSearchQueryChange = viewModel::updateGraphSearchQuery,
                onGraphSearch = viewModel::searchGraph,
                onSetGraphViewMode = viewModel::setGraphViewMode,
                onSetGraphConnectedOnly = viewModel::setGraphConnectedOnly,
                onToggleGraphListMode = viewModel::toggleGraphListMode,
                onSelectGraphLimit = viewModel::loadGraph,
                onSelectGraphPreviewNode = viewModel::selectGraphPreviewNode,
                onOpenNodeEvidenceGraph = viewModel::openNodeEvidenceGraph,
                onActivateEvidenceGraph = viewModel::activateEvidenceGraph,
                onInspectGraphNode = viewModel::inspectGraphNode,
                onInspectGraphEdge = viewModel::inspectGraphEdge,
                onInspectGraphParagraph = viewModel::inspectGraphParagraph,
                onDismissGraphDetail = viewModel::dismissGraphDetail,
                onCreateGraphNode = viewModel::createGraphNode,
                onRenameGraphNode = { oldName, newName, reason ->
                    riskConfirmation.request(MemoryRiskActions.renameGraphNode(oldName, newName)) {
                        viewModel.renameGraphNode(oldName, newName, reason)
                    }
                },
                onDeleteGraphNodeDirect = { name, reason ->
                    riskConfirmation.request(MemoryRiskActions.deleteGraphNode(name)) {
                        viewModel.deleteGraphNodeDirect(name, reason)
                    }
                },
                onCreateGraphEdge = viewModel::createGraphEdge,
                onUpdateGraphEdgeWeight = viewModel::updateGraphEdgeWeight,
                onDeleteGraphEdgeDirect = { hash, subject, objectName, reason ->
                    riskConfirmation.request(MemoryRiskActions.deleteGraphEdge("$subject -> $objectName")) {
                        viewModel.deleteGraphEdgeDirect(hash, subject, objectName, reason)
                    }
                },
                // 导入与记忆包
                onSelectImportTaskStatusFilter = viewModel::setImportTaskStatusFilter,
                onSelectImportTaskSourceFilter = viewModel::setImportTaskSourceFilter,
                onOpenImportGuide = viewModel::openImportGuide,
                onDismissImportGuide = viewModel::dismissImportGuide,
                onOpenImportTaskDetail = viewModel::openImportTaskDetail,
                onLoadImportFileChunks = viewModel::loadImportFileChunks,
                onCancelImportTask = viewModel::cancelImportTask,
                onRetryImportTask = viewModel::retryImportTask,
                onUpdateTransfer = viewModel::updateImportWizard,
                onPickImportUploadFiles = {
                    scope.launch {
                        val picked = mediaPicker.pickFiles(maxItems = 20)
                        if (picked.isNotEmpty()) {
                            viewModel.addImportUploadFiles(
                                picked.map { item ->
                                    MemoryImportUploadFile(
                                        fileName = item.fileName,
                                        mimeType = item.mimeType,
                                        bytes = item.bytes,
                                    )
                                },
                            )
                        }
                    }
                },
                onRemoveImportUploadFile = viewModel::removeImportUploadFile,
                onCheckWizardPath = viewModel::checkWizardPath,
                onSubmitImportWizard = viewModel::submitImportWizard,
                onOpenBundleExport = viewModel::openBundleExport,
                onOpenBundleImport = viewModel::openBundleImport,
                onUninstallBundle = { bundle ->
                    riskConfirmation.request(MemoryRiskActions.uninstallBundle(bundle.name)) {
                        viewModel.uninstallBundle(bundle.installationId)
                    }
                },
                onRunBundleExport = viewModel::runBundleExport,
                onDownloadBundleAndSave = { fileName ->
                    scope.launch {
                        val tempFile = File(context.cacheDir, "memory-bundle-${System.currentTimeMillis()}.amembundle")
                        try {
                            when (val dl = viewModel.downloadBundleToTempFile(fileName, tempFile)) {
                                is ApiResult.Success -> {
                                    val saved =
                                        mediaPicker.saveFileToDocument(
                                            suggestedFileName = fileName,
                                            mimeType = "application/octet-stream",
                                            sourceFile = dl.value,
                                        )
                                    if (saved == BinaryExportResult.Exported) {
                                        viewModel.showFeedback("已将记忆包 $fileName 保存到本机")
                                    } else if (saved == BinaryExportResult.Failed) {
                                        viewModel.showFeedback("保存记忆包失败", isError = true)
                                    }
                                }

                                is ApiResult.Failure -> {
                                    viewModel.showFeedback("记忆包下载失败", isError = true)
                                }
                            }
                        } finally {
                            tempFile.delete()
                        }
                    }
                },
                onPickBundleFile = {
                    scope.launch {
                        val picked = mediaPicker.pickFileToTempFile() ?: return@launch
                        viewModel.previewPickedBundleFile(picked.file, picked.fileName)
                    }
                },
                onExecuteBundleInstall = {
                    val tr = viewModel.state.value.transfer
                    if (tr.importBundleMode == "restore") {
                        riskConfirmation.request(MemoryRiskActions.restoreInstallBundle(tr.importBundleFileName)) {
                            viewModel.executeBundleInstall()
                        }
                    } else {
                        viewModel.executeBundleInstall()
                    }
                },
                // 治理与维护
                onUpdateGovernance = viewModel::updateGovernance,
                onPreviewCorrection = viewModel::previewCorrectionPlan,
                onSelectCorrectionPlan = viewModel::loadCorrectionPlanDetail,
                onDismissCorrectionDetail = viewModel::dismissCorrectionDetailSheet,
                onExecuteCorrectionPlan = { planId ->
                    riskConfirmation.request(MemoryRiskActions.executeCorrectionPlan(planId)) {
                        viewModel.executeCorrectionPlan(planId)
                    }
                },
                onRollbackCorrectionPlan = { planId, reason ->
                    riskConfirmation.request(MemoryRiskActions.rollbackCorrectionPlan(planId)) {
                        viewModel.rollbackCorrectionPlan(planId, reason)
                    }
                },
                onQueryLifecycleStatus = { viewModel.loadLifecycleAndRecycleBin() },
                onRunMaintenanceAction = viewModel::runMaintenanceAction,
                onToggleRecycleV5 = viewModel::toggleRecycleSource,
                onSearchEpisodes = viewModel::loadEpisodesWorkspace,
                onProcessPendingEpisodes = viewModel::processPendingEpisodes,
                onRebuildEpisodesSource = { source -> viewModel.rebuildEpisodes(source = source, all = false) },
                onRebuildAllEpisodes = {
                    riskConfirmation.request(MemoryRiskActions.rebuildAllEpisodes()) {
                        viewModel.rebuildEpisodes(source = "", all = true)
                    }
                },
                onCheckEpisodeBackfill = viewModel::checkEpisodeBackfill,
                onDiscardEpisodeBackfill = { candidates ->
                    riskConfirmation.request(MemoryRiskActions.discardEpisodeBackfill(candidates)) {
                        viewModel.discardEpisodeBackfill()
                    }
                },
                onOpenEpisodeDetail = viewModel::loadEpisodeDetail,
                onDismissEpisodeDetail = { viewModel.updateGovernance { it.copy(selectedEpisodeDetail = null) } },
                onSearchFeedbacks = viewModel::loadFeedbacks,
                onOpenFeedbackDetail = viewModel::loadFeedbackDetail,
                onDismissFeedbackDetail = { viewModel.updateGovernance { it.copy(selectedFeedbackDetail = null) } },
                onRollbackFeedback = { taskId, reason ->
                    riskConfirmation.request(MemoryRiskActions.rollbackFeedbackCorrection(taskId)) {
                        viewModel.rollbackFeedbackCorrection(taskId, reason)
                    }
                },
                onToggleTuningRawToml = viewModel::toggleTuningRawToml,
                onExportTuningToml = {
                    scope.launch {
                        when (val res = viewModel.exportTuningTomlText()) {
                            is ApiResult.Success -> {
                                when (
                                    textExporter.exportText(
                                        suggestedFileName = "memory-retrieval-tuning.toml",
                                        mimeType = "text/plain",
                                        content = sequenceOf(res.value),
                                    )
                                ) {
                                    TextExportResult.Exported -> {
                                        viewModel.showFeedback("已导出调优参数 TOML")
                                    }

                                    TextExportResult.Failed -> {
                                        viewModel.showFeedback("文件保存失败", isError = true)
                                    }

                                    TextExportResult.Cancelled -> {}
                                }
                            }

                            is ApiResult.Failure -> {
                                viewModel.showFeedback("导出调优参数失败", isError = true)
                            }
                        }
                    }
                },
                onApplyTuningProfileJson = { rawJson, reason ->
                    riskConfirmation.request(MemoryRiskActions.applyTuningProfile()) {
                        viewModel.applyTuningProfileJson(rawJson, reason)
                    }
                },
                onRollbackTuningProfile = {
                    riskConfirmation.request(MemoryRiskActions.rollbackTuningProfile()) {
                        viewModel.rollbackTuningProfile()
                    }
                },
                onCreateTuningTask = viewModel::createTuningTask,
                onSelectTuningTask = viewModel::loadTuningTaskDetail,
                onCancelTuningTask = viewModel::cancelTuningTask,
                onLoadTuningReport = viewModel::loadTuningReport,
                onApplyBestTuning = { taskId, persist, validate ->
                    riskConfirmation.request(MemoryRiskActions.applyTuningProfile()) {
                        viewModel.applyBestTuning(taskId, persist, validate)
                    }
                },
                onDismissTuningReport = { viewModel.updateGovernance { it.copy(selectedTuningReport = null) } },
                onToggleSelectSource = viewModel::toggleSelectSource,
                onSelectAllSources = viewModel::selectAllVisibleSources,
                onClearSelectedSources = viewModel::clearSelectedSources,
                onOpenDeleteOpDetail = viewModel::loadDeleteOperationDetail,
                onDismissDeleteOpDetail = { viewModel.updateGovernance { it.copy(selectedDeleteOpDetail = null) } },
                onRestoreDeleteOp = viewModel::restoreDeleteOperation,
                onPurgeDeleted = {
                    riskConfirmation.request(MemoryRiskActions.purgeDeletedMemories()) {
                        viewModel.purgeDeletedMemories()
                    }
                },
                // 运行诊断
                onRunSelfCheck = { viewModel.runSelfCheck(refresh = true) },
                onToggleAutoSave = viewModel::toggleAutoSave,
                onSaveRuntimeState = viewModel::saveRuntimeState,
                onDeleteVectorSpace = { space ->
                    riskConfirmation.request(MemoryRiskActions.deleteVectorSpace(space.model.ifBlank { space.spaceId })) {
                        viewModel.deleteVectorSpace(space.spaceId)
                    }
                },
                onPreviewRebuildVectors = viewModel::previewRebuildVectors,
                onExecuteRebuildVectors = { total ->
                    riskConfirmation.request(MemoryRiskActions.rebuildVectors(total)) {
                        viewModel.executeRebuildVectors()
                    }
                },
            )
        }

    MemoryScreen(
        state = state,
        onBack = onBack,
        callbacks = callbacks,
    )

    riskConfirmation.Host()

    val proceed = pendingLeaveProceed
    if (proceed != null) {
        MaiDialog(
            title = stringResource(R.string.memory_leave_guard_title),
            text = stringResource(R.string.memory_leave_guard_message),
            confirmLabel = stringResource(R.string.memory_leave_guard_confirm),
            dismissLabel = stringResource(R.string.memory_leave_guard_stay),
            onConfirm = {
                pendingLeaveProceed = null
                proceed()
            },
            onDismiss = { pendingLeaveProceed = null },
        )
    }
}
