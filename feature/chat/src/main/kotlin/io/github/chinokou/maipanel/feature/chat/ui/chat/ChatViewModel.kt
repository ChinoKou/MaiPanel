package io.github.chinokou.maipanel.feature.chat.ui.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * 聊天页面的状态来源（docs/ARCHITECTURE.md §11.1）。
 *
 * 骨架阶段没有数据来源，也不发起请求；状态在实时通道接入后由消息流与发送结果填充。
 */
@HiltViewModel
internal class ChatViewModel
    @Inject
    constructor() : ViewModel() {
        private val mutableState: MutableStateFlow<ChatUiState> = MutableStateFlow(ChatUiState())

        /** 页面状态。 */
        val state: StateFlow<ChatUiState> = mutableState.asStateFlow()
    }
