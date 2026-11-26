package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 通知详情的 ViewModel（docs/ARCHITECTURE.md §11.2）。
 *
 * 公告与更新提示都从服务端读取一次；更新提示的确认经共享来源完成，成功即通知页面返回，卡片与角标随
 * 共享状态清除。
 */
@HiltViewModel
internal class NotificationDetailViewModel
    @Inject
    constructor(
        private val repository: HomeRepository,
        private val noticeRepository: UpdateNoticeRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<NotificationDetailUiState> =
            MutableStateFlow(NotificationDetailUiState())

        /** 页面状态。 */
        val state: StateFlow<NotificationDetailUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                noticeRepository.state.collect { shared ->
                    mutableState.update { state -> state.copy(updateNotice = shared) }
                }
            }
            refreshNews()
            noticeRepository.refresh()
        }

        /** 设置要显示的通知标识。 */
        fun setNoticeId(noticeId: String) {
            mutableState.update { state -> state.copy(noticeId = noticeId) }
        }

        /** 重新读取公告与更新提示。 */
        fun refresh() {
            refreshNews()
            noticeRepository.refresh()
        }

        /** 确认更新提示。 */
        fun acknowledge() {
            viewModelScope.launch {
                when (noticeRepository.acknowledge()) {
                    is ApiResult.Success -> {
                        mutableState.update { state -> state.copy(acknowledgeSucceeded = true) }
                    }

                    is ApiResult.Failure -> {
                        // 失败保留提示，提交状态由共享来源携带到页面。
                    }
                }
            }
        }

        /** 页面处理完确认成功的结果后清除它。 */
        fun onAcknowledgeHandled() {
            mutableState.update { state -> state.copy(acknowledgeSucceeded = false) }
        }

        /** 关闭确认结果提示。 */
        fun dismissAcknowledge() {
            noticeRepository.dismissAcknowledge()
        }

        private fun refreshNews() {
            viewModelScope.launch {
                when (val result = repository.news(force = false)) {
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
