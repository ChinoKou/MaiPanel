package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 历史连接面板的 Route（docs/ARCHITECTURE.md §10.1）。
 *
 * 选择实例后关闭面板；关闭动画由导航场景执行，登录页的 ViewModel 通过选择通道收到 id。
 *
 * @param onDismiss 关闭面板。
 * @param viewModel 面板的 ViewModel。
 */
@Composable
internal fun ConnectionHistoryRoute(
    onDismiss: () -> Unit,
    viewModel: ConnectionHistoryViewModel = hiltViewModel(),
) {
    val state: ConnectionHistoryUiState by viewModel.state.collectAsStateWithLifecycle()
    ConnectionHistorySheet(
        state = state,
        onSelect = { profileId ->
            viewModel.select(profileId)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
