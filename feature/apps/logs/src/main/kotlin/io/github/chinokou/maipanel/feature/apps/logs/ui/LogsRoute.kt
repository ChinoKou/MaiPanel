package io.github.chinokou.maipanel.feature.apps.logs.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter

/**
 * 实时日志模块的 Route（docs/ARCHITECTURE.md §11.1）。
 */
@Composable
internal fun LogsRoute(
    onBack: (() -> Unit)?,
    viewModel: LogsViewModel = hiltViewModel(),
) {
    val state: LogsUiState by viewModel.state.collectAsStateWithLifecycle()
    val documentExporter = LocalTextDocumentExporter.current

    val callbacks: LogsScreenCallbacks =
        remember(viewModel, documentExporter) {
            LogsScreenCallbacks(
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSetMinLevel = viewModel::setMinLevel,
                onSetTimeRange = viewModel::setTimeRange,
                onToggleModuleVisible = viewModel::toggleModuleVisible,
                onResetAllFilters = viewModel::resetAllFilters,
                onUpdateFontSizeSp = viewModel::updateFontSizeSp,
                onUpdateLineSpacingDp = viewModel::updateLineSpacingDp,
                onUpdateWrapMode = viewModel::updateWrapMode,
                onSetAutoScroll = viewModel::setAutoScroll,
                onJumpToBottom = viewModel::jumpToBottom,
                onSetKeepReceivingOutsidePage = viewModel::setKeepReceivingOutsidePage,
                onSetBackgroundKeepAlive = viewModel::setBackgroundKeepAlive,
                onSetErrorNotificationEnabled = viewModel::setErrorNotificationEnabled,
                onClearScreenOnly = viewModel::clearScreenOnly,
                onRestoreScreenCleared = viewModel::restoreScreenCleared,
                onClearLocalHistoryPermanently = viewModel::clearLocalHistoryPermanently,
                onPullLatestReplay = viewModel::pullLatestReplay,
                onReconnectRealtime = viewModel::reconnectRealtime,
                onExportVisibleLogs = { viewModel.exportVisibleLogs(documentExporter) },
                onSelectLogItem = viewModel::selectRenderItem,
                onClearSelectedDetail = viewModel::clearSelectedDetail,
                onDismissFeedback = viewModel::dismissFeedback,
                onDismissGapForSession = viewModel::dismissBackgroundGapForSession,
                onDismissGapForever = viewModel::dismissBackgroundGapForever,
                onOpenReadinessSheet = {},
            )
        }

    LogsScreen(
        state = state,
        callbacks = callbacks,
        onBack = onBack,
    )
}
