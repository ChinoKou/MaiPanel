package io.github.chinokou.maipanel.feature.journal.ui.journal

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * 日志页面的状态来源（docs/ARCHITECTURE.md §11.1）。
 *
 * 骨架阶段没有数据来源，也不发起请求；状态在日志端点接入后由订阅与筛选结果填充。
 */
@HiltViewModel
internal class JournalViewModel
    @Inject
    constructor() : ViewModel() {
        private val mutableState: MutableStateFlow<JournalUiState> = MutableStateFlow(JournalUiState())

        /** 页面状态。 */
        val state: StateFlow<JournalUiState> = mutableState.asStateFlow()
    }
