package io.github.chinokou.maipanel.feature.chat.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.ui.template.MaiWorkspaceTemplate
import io.github.chinokou.maipanel.feature.chat.R

/**
 * 聊天页面（docs/ARCHITECTURE.md §11.2 的 Workspace 模板）。
 *
 * 列表、编辑器与详情三个窗格都显示同一空状态：骨架阶段没有消息、输入框与任何看似可用的消息内容，
 * 实时通道接入后再接入消息流、发送与各消息流管理。
 *
 * @param state 页面状态。
 * @param onBack 返回回调；作为顶层打开时为空，页面不显示返回按钮。
 * @param modifier 修饰符。
 */
@Composable
internal fun ChatScreen(
    state: ChatUiState,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val emptyTitle: String = stringResource(R.string.chat_empty_title)
    val emptyMessage: String = stringResource(state.emptyMessage)
    MaiWorkspaceTemplate(
        title = stringResource(R.string.chat_area_title),
        modifier = modifier,
        onBack = onBack,
        list = { ChatEmptyPane(title = emptyTitle, message = emptyMessage) },
        editor = { ChatEmptyPane(title = emptyTitle, message = emptyMessage) },
        detail = { ChatEmptyPane(title = emptyTitle, message = emptyMessage) },
    )
}

/** 聊天的一个窗格：居中显示空状态。 */
@Composable
private fun ChatEmptyPane(
    title: String,
    message: String,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        MaiEmptyState(title = title, description = message, icon = MaiIcons.Domain.chat)
    }
}
