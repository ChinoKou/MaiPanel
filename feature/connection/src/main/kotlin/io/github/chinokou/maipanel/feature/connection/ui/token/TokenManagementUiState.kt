package io.github.chinokou.maipanel.feature.connection.ui.token

import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.TokenRejection

/**
 * 访问令牌管理页的状态（docs/ARCHITECTURE.md §9.2、§11.7）。
 *
 * [lastOperation] 让页面显示刚完成的操作的成功提示；新令牌本身不在 UiState 中，[newTokenError] 只是
 * 本地预校验的原因。
 */
internal data class TokenManagementUiState(
    val displayName: String? = null,
    val newTokenError: TokenRejection? = null,
    val submitState: SubmitState = SubmitState.Idle,
    val lastOperation: TokenOperationUi? = null,
    val resetToken: Boolean = false,
)

/** 令牌管理页可以执行的操作。 */
internal enum class TokenOperationUi {
    /** 修改访问令牌。 */
    ChangeToken,

    /** 重新生成访问令牌。 */
    Regenerate,

    /** 重置首次配置。 */
    ResetSetup,
}
