package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 通知页的 ViewModel（docs/ARCHITECTURE.md §11.2）。
 *
 * 打开页面只读取公告与更新提示，不写入任何状态；更新提示经共享来源读取，与首页卡片和角标一致。
 */
@HiltViewModel
internal class NotificationsViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
        private val noticeRepository: UpdateNoticeRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<NotificationsUiState> =
            MutableStateFlow(NotificationsUiState())

        /** 页面状态。 */
        val state: StateFlow<NotificationsUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                noticeRepository.state.collect { shared ->
                    mutableState.update { state -> state.copy(updateNotice = shared) }
                }
            }
            refreshNews(force = false)
            noticeRepository.refresh()
        }

        /** 重新读取公告与更新提示。 */
        fun refresh() {
            noticeRepository.refresh()
            refreshNews(force = true)
        }

        private fun refreshNews(force: Boolean) {
            viewModelScope.launch {
                when (val result = repository.news(force = force)) {
                    is ApiResult.Success -> {
                        mutableState.update { state ->
                            state.copy(
                                news =
                                    if (result.value.isEmpty()) {
                                        ContentState.Empty
                                    } else {
                                        ContentState.Content(result.value)
                                    },
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { state -> state.copy(news = failedNews(state.news, result.error)) }
                    }
                }
            }
        }
    }
