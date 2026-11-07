package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat

/**
 * 性能基准的 Route：取得 ViewModel、按生命周期收集状态，把回调交给无状态页面
 * （docs/ARCHITECTURE.md §11.1 第 1 条）。
 *
 * @param onBack 离开性能基准。
 * @param viewModel 页面 ViewModel。
 */
@Composable
internal fun BenchmarkRoute(
    onBack: () -> Unit,
    viewModel: BenchmarkViewModel = hiltViewModel(),
) {
    val state: BenchmarkUiState by viewModel.state.collectAsStateWithLifecycle()
    BenchmarkScreen(
        state = state,
        callbacks =
            BenchmarkCallbacks(
                onBack = onBack,
                onStart = viewModel::start,
                onStop = viewModel::stop,
                onSelectScope = viewModel::selectScope,
                onSelectRounds = viewModel::selectRounds,
                onSelectTheme = viewModel::selectTheme,
                onSelectDarkTheme = viewModel::selectDarkTheme,
                onSetScenarioEnabled = viewModel::setScenarioEnabled,
                onOpenHistory = viewModel::openHistory,
                onCloseHistory = viewModel::closeHistory,
                onRefreshHistory = viewModel::refreshHistory,
                onOpenReport = viewModel::openReport,
                onCloseReport = viewModel::closeReport,
                onOpenComparisonPicker = viewModel::openComparisonPicker,
                onCloseComparisonPicker = viewModel::closeComparisonPicker,
                onCompare = viewModel::compare,
                onCopyReadable = { viewModel.copy(BenchmarkReportFormat.Readable) },
                onCopyJson = { viewModel.copy(BenchmarkReportFormat.Json) },
                onShare = viewModel::share,
            ),
    )
}
