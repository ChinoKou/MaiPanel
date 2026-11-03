package io.github.chinokou.maipanel.feature.connection.ui.login

import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import java.time.Duration

/**
 * 登录页的状态（docs/ARCHITECTURE.md §9.2 第 1 条、§11.1 第 4 条）。
 *
 * 不含 `Secret`：[attempt] 是每次提交递增的计数，倒计时以它为重新开始的依据；[contentState] 承载其他
 * 失败（网络、HTTP、契约不符），业务失败经 [submitState] 显示服务端消息。
 */
internal data class LoginUiState(
    val retryAfter: Duration? = null,
    val message: String? = null,
    val attempt: Long = 0L,
    val submitState: SubmitState = SubmitState.Idle,
    val contentState: ContentState<Unit> = ContentState.Content(Unit),
)
