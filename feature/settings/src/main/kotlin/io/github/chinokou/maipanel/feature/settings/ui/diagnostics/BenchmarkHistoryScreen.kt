package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R

/** 全部历史报告；打开一行读取该次运行。 */
@Composable
internal fun BenchmarkHistoryScreen(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
    onBack: () -> Unit,
) {
    val history: List<BenchmarkReportSummary> = state.runner.history
    MaiCollectionTemplate(
        title = stringResource(R.string.benchmark_history_title),
        onBack = onBack,
        items = {
            benchmarkRefreshItem(state = state, callbacks = callbacks)
            if (history.isEmpty()) {
                item(key = "benchmark-history-empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.benchmark_history_empty),
                        description = stringResource(R.string.benchmark_history_empty_hint),
                        icon = MaiIcons.Domain.statistics,
                    )
                }
            } else {
                history.forEach { summary ->
                    item(key = "benchmark-history-${summary.id}") {
                        BenchmarkHistoryRow(summary = summary, onClick = { callbacks.onOpenReport(summary.id) })
                    }
                }
            }
        },
    )
}

/** 选择比较对象：只列出当前报告之外的运行。 */
@Composable
internal fun BenchmarkComparisonScreen(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
    onBack: () -> Unit,
) {
    val candidates: List<BenchmarkReportSummary> = state.comparisonCandidates
    MaiCollectionTemplate(
        title = stringResource(R.string.benchmark_compare_title),
        onBack = onBack,
        items = {
            benchmarkRefreshItem(state = state, callbacks = callbacks)
            if (candidates.isEmpty()) {
                item(key = "benchmark-compare-empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.benchmark_compare_empty),
                        description = stringResource(R.string.benchmark_compare_empty_hint),
                        icon = MaiIcons.Domain.statistics,
                    )
                }
            } else {
                item(key = "benchmark-compare-hint") {
                    BenchmarkParagraph(
                        text = stringResource(R.string.benchmark_compare_hint),
                        modifier = Modifier.padding(vertical = MaiSpacing.inline / 2),
                    )
                }
                candidates.forEach { summary ->
                    item(key = "benchmark-compare-${summary.id}") {
                        BenchmarkHistoryRow(summary = summary, onClick = { callbacks.onCompare(summary.id) })
                    }
                }
            }
        },
    )
}

/** 刷新历史列表的一行；读取中不可点击。 */
private fun LazyListScope.benchmarkRefreshItem(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    item(key = "benchmark-refresh") {
        MaiListRow(
            title = stringResource(R.string.benchmark_refresh),
            leading = { MaiIcon(ref = MaiIcons.Action.refresh, contentDescription = null) },
            onClick = if (state.busy) null else callbacks.onRefreshHistory,
            modifier = Modifier.testTag(BenchmarkTestTags.REFRESH),
        )
    }
}
