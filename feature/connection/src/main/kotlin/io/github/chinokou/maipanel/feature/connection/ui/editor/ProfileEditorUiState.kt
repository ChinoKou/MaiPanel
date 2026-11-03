package io.github.chinokou.maipanel.feature.connection.ui.editor

import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.connection.ui.model.ConnectionTestUi

/** 显示名称的校验结果。 */
internal enum class DisplayNameError {
    /** 超过 40 个字符。 */
    TooLong,
}

/**
 * 实例编辑页的状态（docs/ARCHITECTURE.md §6.1、§6.7）。
 *
 * 不引用 `ServerEndpoint`、`TrustPolicy` 与凭证类型：地址是输入文本，证书与版本在测试结论中已是界面模型。
 */
internal data class ProfileEditorUiState(
    val isNew: Boolean = true,
    val loading: Boolean = false,
    val address: String = "",
    val displayName: String = "",
    val addressError: EndpointFieldError? = null,
    val displayNameError: DisplayNameError? = null,
    val testState: SubmitState = SubmitState.Idle,
    val testResult: ConnectionTestUi? = null,
    val submitState: SubmitState = SubmitState.Idle,
    val localWriteFailed: Boolean = false,
    val pendingCleartext: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val dirty: Boolean = false,
    val finished: Boolean = false,
)
