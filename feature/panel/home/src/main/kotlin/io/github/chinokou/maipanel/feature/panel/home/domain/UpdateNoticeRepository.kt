package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 更新提示的共享状态。
 *
 * @param notice 更新提示；没有待展示的提示时是 [ContentState.Empty]。
 * @param acknowledge 确认操作的提交状态。
 */
internal data class UpdateNoticeState(
    val notice: ContentState<UpdateNotice> = ContentState.Loading,
    val acknowledge: SubmitState = SubmitState.Idle,
)

/**
 * 更新提示的共享来源（docs/ARCHITECTURE.md §11.2）。
 *
 * 更新提示卡片、顶部通知角标与通知页读同一个 [state]：确认成功后把提示置为 [ContentState.Empty]，
 * 三处一起更新。[refresh] 在已有请求进行中时直接返回，反复收集只发出一请求。
 */
@Singleton
internal class UpdateNoticeRepository
    @Inject
    constructor(
        private val repository: HomeRepository,
        dispatchers: AppDispatchers,
    ) {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

        private val mutableState: MutableStateFlow<UpdateNoticeState> = MutableStateFlow(UpdateNoticeState())

        /** 共享状态。 */
        val state: StateFlow<UpdateNoticeState> = mutableState.asStateFlow()

        private var refreshJob: Job? = null

        /** 读取更新提示；未登录时清空状态，已经有请求在进行时不重复发出。 */
        fun refresh() {
            if (!repository.hasActiveSession()) {
                mutableState.update { state -> state.copy(notice = ContentState.Empty) }
                return
            }
            if (refreshJob?.isActive == true) {
                return
            }
            refreshJob =
                scope.launch {
                    when (val result = repository.updateNotice()) {
                        is ApiResult.Success -> {
                            mutableState.update { state ->
                                state.copy(
                                    notice =
                                        result.value?.let { notice -> ContentState.Content(notice) }
                                            ?: ContentState.Empty,
                                )
                            }
                        }

                        is ApiResult.Failure -> {
                            mutableState.update { state -> state.copy(notice = failedNotice(state.notice, result.error)) }
                        }
                    }
                }
        }

        /** 确认更新提示；成功后共享状态清除提示与角标。 */
        suspend fun acknowledge(): ApiResult<Unit> {
            check(mutableState.value.acknowledge != SubmitState.Submitting) { "确认更新提示正在提交，界面不应重复发起" }
            mutableState.update { state -> state.copy(acknowledge = SubmitState.Submitting) }
            val result: ApiResult<Unit> = repository.acknowledgeUpdateNotice()
            when (result) {
                is ApiResult.Success -> {
                    mutableState.update { state ->
                        state.copy(notice = ContentState.Empty, acknowledge = SubmitState.Succeeded)
                    }
                }

                is ApiResult.Failure -> {
                    mutableState.update { state -> state.copy(acknowledge = SubmitState.Failed(result.error)) }
                }
            }
            return result
        }

        /** 关闭确认结果提示。 */
        fun dismissAcknowledge() {
            mutableState.update { state -> state.copy(acknowledge = SubmitState.Idle) }
        }

        private fun failedNotice(
            current: ContentState<UpdateNotice>,
            error: ApiError,
        ): ContentState<UpdateNotice> =
            if (current is ContentState.Content) {
                current.copy(partialErrors = listOf(error))
            } else {
                ContentState.Failed(error)
            }
    }
