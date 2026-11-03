package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 登录页的 ViewModel（docs/ARCHITECTURE.md §6.3 第 2 条）。
 *
 * 提交经 `SessionController.login`，成功后由会话状态驱动的页面切换接手；业务失败显示服务端消息，
 * 其他失败交给状态容器。每次提交递增 [attempt][LoginUiState.attempt]，相同等待时长的限流也会重新开始倒计时。
 */
@HiltViewModel
internal class LoginViewModel
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) : ViewModel() {
        private val attempt: MutableStateFlow<Long> = MutableStateFlow(0L)
        private val submit: MutableStateFlow<SubmitState> = MutableStateFlow(SubmitState.Idle)
        private val content: MutableStateFlow<ContentState<Unit>> = MutableStateFlow(ContentState.Content(Unit))

        /** 页面状态。 */
        val state: StateFlow<LoginUiState> =
            combine(
                sessionController.state,
                attempt,
                submit,
                content,
            ) { session, attemptCount, submitState, contentState ->
                val needsLogin: SessionState.NeedsLogin = session as? SessionState.NeedsLogin ?: SessionState.NeedsLogin()
                LoginUiState(
                    retryAfter = needsLogin.retryAfter,
                    message = needsLogin.message,
                    attempt = attemptCount,
                    submitState = submitState,
                    contentState = contentState,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = LoginUiState(),
            )

        /** 提交用户输入的令牌。 */
        fun submit(secret: Secret) {
            attempt.update { count -> count + 1 }
            viewModelScope.launch {
                submit.value = SubmitState.Submitting
                content.value = ContentState.Content(Unit)
                when (val result: ApiResult<Unit> = sessionController.login(secret)) {
                    is ApiResult.Success -> {
                        submit.value = SubmitState.Idle
                    }

                    is ApiResult.Failure -> {
                        val error: ApiError = result.error
                        if (error is ApiError.Business) {
                            submit.value = SubmitState.Failed(error)
                        } else {
                            submit.value = SubmitState.Idle
                            content.value = ContentState.Failed(error)
                        }
                    }
                }
            }
        }

        /** 状态容器的重试：重新握手。 */
        fun retry() {
            viewModelScope.launch { sessionController.retry() }
        }

        /** 关闭提交结果提示。 */
        fun dismissFeedback() {
            submit.value = SubmitState.Idle
        }
    }
