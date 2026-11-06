package io.github.chinokou.maipanel.feature.chat.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 聊天页面的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回回调；作为顶层打开时为空，页面不显示返回按钮。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun ChatRoute(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state: ChatUiState by viewModel.state.collectAsStateWithLifecycle()
    ChatScreen(state = state, onBack = onBack, modifier = modifier)
}
