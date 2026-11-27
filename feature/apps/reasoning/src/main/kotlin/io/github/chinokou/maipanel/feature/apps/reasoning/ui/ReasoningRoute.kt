package io.github.chinokou.maipanel.feature.apps.reasoning.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.apps.LocalAppLaunchArgs
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.secure.rememberSensitiveClipboard
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import kotlinx.coroutines.launch

/** 推理过程应用路由入口（docs/ARCHITECTURE.md §11.1）。 */
@Composable
internal fun ReasoningRoute(
    onBack: (() -> Unit)?,
    onNavigate: (Destination) -> Unit,
    viewModel: ReasoningViewModel = hiltViewModel(),
) {
    val state: ReasoningUiState by viewModel.state.collectAsStateWithLifecycle()
    val launchArgs: Map<String, String> = LocalAppLaunchArgs.current
    val textExporter = LocalTextDocumentExporter.current
    val linkOpener = LocalLinkOpener.current
    val clipboard = rememberSensitiveClipboard()
    val scope = rememberCoroutineScope()

    var pendingLeaveProceed: (() -> Unit)? by remember { mutableStateOf(null) }

    LaunchedEffect(launchArgs) {
        if (launchArgs.isNotEmpty()) {
            viewModel.applyLaunchArgs(
                stage = launchArgs[AppLaunchKeys.STAGE],
                sessionId = launchArgs[AppLaunchKeys.SESSION_ID],
                stem = launchArgs[AppLaunchKeys.STEM],
                returnToApp = launchArgs[AppLaunchKeys.RETURN_TO_APP],
                returnSessionId = launchArgs[AppLaunchKeys.RETURN_SESSION_ID],
                returnTabId = launchArgs[AppLaunchKeys.RETURN_TAB_ID],
            )
        }
    }

    val replayNeedsGuard: Boolean =
        state.records.subPage == ReasoningSubPage.ReplayWorkbench &&
            (state.replay.dirty || state.replay.running)
    val inReplaySubPage: Boolean =
        state.records.subPage == ReasoningSubPage.ReplayWorkbench &&
            state.replay.activeTab != ReplayWorkbenchTab.Overview

    NavigationLeaveEffect(enabled = replayNeedsGuard) { proceed ->
        pendingLeaveProceed = proceed
    }

    BackHandler(enabled = inReplaySubPage) {
        viewModel.switchReplayTab(ReplayWorkbenchTab.Overview)
    }

    BackHandler(
        enabled = !inReplaySubPage && replayNeedsGuard,
    ) {
        pendingLeaveProceed = { viewModel.discardReplayDraftAndLeave() }
    }

    BackHandler(
        enabled = !inReplaySubPage && !replayNeedsGuard && state.records.subPage != ReasoningSubPage.StageCatalog,
    ) {
        viewModel.navigateBackInRecords()
    }

    val callbacks: ReasoningScreenCallbacks =
        remember(viewModel, onNavigate, textExporter, linkOpener, clipboard, scope) {
            ReasoningScreenCallbacks(
                onRefresh = viewModel::refreshCurrentPage,
                onRefreshStages = viewModel::loadReasoningStages,
                onClearStage = viewModel::clearReasoningStage,
                onOpenStageFiles = { stage -> viewModel.openStageFiles(stage) },
                onUpdateRecordFilters = viewModel::updateRecordFilters,
                onUpdatePageSize = viewModel::updatePageSize,
                onGoToRecordsPage = viewModel::goToRecordsPage,
                onSelectRecord = { rec, openDetail -> viewModel.selectRecord(rec, openDetail) },
                onSwitchDetailTab = viewModel::switchDetailTab,
                onJumpToPromptRecord = { target -> viewModel.jumpToPromptRecord(target) },
                onReturnToCaller = { viewModel.buildReturnDestination()?.let(onNavigate) },
                onNavigateBackInRecords = { viewModel.navigateBackInRecords() },
                onUpdateEraseNicknameOnExport = viewModel::updateEraseNicknameOnExport,
                onExportRecordJson = {
                    val pair = viewModel.buildExportJsonContent() ?: return@ReasoningScreenCallbacks
                    scope.launch {
                        val res =
                            textExporter.exportText(
                                suggestedFileName = pair.first,
                                mimeType = "application/json",
                                content = sequenceOf(pair.second),
                            )
                        when (res) {
                            TextExportResult.Exported -> {
                                viewModel.showFeedback("推理记录 JSON 已导出")
                            }

                            TextExportResult.Failed -> {
                                viewModel.showFeedback("导出失败", isError = true)
                            }

                            TextExportResult.Cancelled -> {}
                        }
                    }
                },
                onCopyRecordJson = {
                    val jsonText: String = viewModel.buildCopyJsonText() ?: return@ReasoningScreenCallbacks
                    val anonymized: Boolean = viewModel.state.value.config.eraseNicknameOnExport
                    scope.launch {
                        clipboard.copy(label = "reasoning_json", text = jsonText)
                        viewModel.showFeedback(if (anonymized) "已复制脱敏 JSON" else "已复制 JSON")
                    }
                },
                onCopyText = { label, text ->
                    scope.launch {
                        clipboard.copy(label = label, text = text)
                        viewModel.showFeedback("已复制 $label")
                    }
                },
                onOpenExternalLink = { url -> linkOpener.open(url) },
                onOpenReplayWorkbench = viewModel::openReplayWorkbench,
                onSwitchReplayTab = viewModel::switchReplayTab,
                onUpdateReplayModel = viewModel::updateReplayModel,
                onUpdateReplayTemperature = viewModel::updateReplayTemperature,
                onUpdateReplayMaxTokens = viewModel::updateReplayMaxTokens,
                onUpdateReplayRepeatCount = viewModel::updateReplayRepeatCount,
                onResetReplayParams = viewModel::resetReplayParams,
                onResetReplayItems = viewModel::resetReplayItems,
                onToggleReplayItemEnabled = viewModel::toggleReplayItemEnabled,
                onSaveEditedReplayItem = viewModel::saveEditedReplayItem,
                onInsertReplayItemAt = viewModel::insertReplayItemAt,
                onDuplicateReplayItem = viewModel::duplicateReplayItem,
                onMoveReplayItem = viewModel::moveReplayItem,
                onReorderReplayItems = viewModel::reorderReplayItems,
                onRemoveReplayItem = viewModel::removeReplayItem,
                onUpdateReplayToolMode = viewModel::updateReplayToolMode,
                onToggleReplayToolEnabled = viewModel::toggleReplayToolEnabled,
                onSaveEditedReplayTool = viewModel::saveEditedReplayTool,
                onAddBlankReplayTool = viewModel::addBlankReplayTool,
                onRemoveReplayTool = viewModel::removeReplayTool,
                onAppendOutcomeOutputsToReplay = viewModel::appendOutcomeOutputsToReplay,
                onRunReplayBatch = viewModel::runReplayBatch,
                onCancelReplayBatch = viewModel::cancelReplayBatch,
                onRequestLeaveReplay = {
                    val replay = viewModel.state.value.replay
                    if (replay.dirty || replay.running) {
                        pendingLeaveProceed = { viewModel.discardReplayDraftAndLeave() }
                    } else {
                        viewModel.navigateBackInRecords()
                    }
                },
                onOpenLightbox = viewModel::openLightbox,
                onCloseLightbox = viewModel::closeLightbox,
                onDismissFeedback = viewModel::dismissFeedback,
                reasoningImageSource = viewModel::reasoningImageSource,
            )
        }

    ReasoningScreen(
        state = state,
        callbacks = callbacks,
        onBack = onBack,
    )

    pendingLeaveProceed?.let { proceed ->
        MaiDialog(
            title = stringResource(R.string.reasoning_replay_leave_title),
            text = stringResource(R.string.reasoning_replay_leave_message),
            confirmLabel = stringResource(R.string.reasoning_replay_leave_confirm),
            onConfirm = {
                pendingLeaveProceed = null
                viewModel.discardReplayDraftAndLeave()
                proceed()
            },
            onDismiss = { pendingLeaveProceed = null },
        )
    }
}
