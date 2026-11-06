package io.github.chinokou.maipanel.feature.journal.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 日志页面的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回回调；作为顶层打开时为空，页面不显示返回按钮。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun JournalRoute(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val state: JournalUiState by viewModel.state.collectAsStateWithLifecycle()
    JournalScreen(state = state, onBack = onBack, modifier = modifier)
}
