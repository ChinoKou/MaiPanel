package io.github.chinokou.maipanel.feature.chat.ui.chat

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.feature.chat.R

/**
 * 聊天页面的状态（docs/ARCHITECTURE.md §11.1）。
 *
 * 骨架阶段只有空状态的说明文字：消息流、发送与各消息流管理在实时通道接入后加入，不定义可用性状态。
 *
 * @param emptyMessage 空状态说明的字符串资源。
 */
internal data class ChatUiState(
    @param:StringRes val emptyMessage: Int = R.string.chat_empty_message,
)
