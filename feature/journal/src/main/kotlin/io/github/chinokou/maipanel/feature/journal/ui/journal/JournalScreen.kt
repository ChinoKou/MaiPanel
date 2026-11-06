package io.github.chinokou.maipanel.feature.journal.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.ui.template.MaiMonitorTemplate
import io.github.chinokou.maipanel.feature.journal.R

/**
 * 日志页面（docs/ARCHITECTURE.md §11.2 的 Monitor 模板）。
 *
 * 顶部是标题与返回，内容区显示空状态：骨架阶段没有日志条目、筛选与跟随，日志端点接入后再接入。
 *
 * @param state 页面状态。
 * @param onBack 返回回调；作为顶层打开时为空，页面不显示返回按钮。
 * @param modifier 修饰符。
 */
@Composable
internal fun JournalScreen(
    state: JournalUiState,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MaiMonitorTemplate(
        title = stringResource(R.string.journal_area_title),
        modifier = modifier,
        onBack = onBack,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MaiEmptyState(
                title = stringResource(R.string.journal_empty_title),
                description = stringResource(state.emptyMessage),
                icon = MaiIcons.Domain.journal,
            )
        }
    }
}
