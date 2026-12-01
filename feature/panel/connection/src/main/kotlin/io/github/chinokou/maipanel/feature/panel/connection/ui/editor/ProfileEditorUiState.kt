package io.github.chinokou.maipanel.feature.panel.connection.ui.editor

import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError

/**
 * 实例编辑页的状态（docs/ARCHITECTURE.md §6.1、§6.3、§6.7）。
 *
 * 不引用 `ServerEndpoint`、`TrustPolicy` 与凭证类型：地址是输入文本，证书与版本在测试结论中已是界面
 * 模型，访问令牌的明文只存在于安全输入状态，不进入这里。
 *
 * 服务器维护区的可用条件：正在编辑当前实例、连接信息已保存、会话 `Ready` 时提供三项操作；其余情况用
 * [MaintenanceBlockedReason] 说明原因。
 */
internal data class ProfileEditorUiState(
    val loading: Boolean = false,
    val isBridge: Boolean = false,
    val bridgeDeviceId: String = "",
    val bridgePublicKeyShort: String = "",
    val bridgeCertFingerprintShort: String = "",
    val bridgePeers: List<String> = emptyList(),
    val address: String = "",
    val displayName: String = "",
    val addressError: EndpointFieldError? = null,
    val displayNameError: DisplayNameError? = null,
    /** 该实例已有本地保存的访问令牌；令牌原文不回填。 */
    val hasSavedToken: Boolean = false,
    /** 正在编辑当前实例。 */
    val editingCurrentProfile: Boolean = false,
    /** 会话状态造成的维护区不可用原因；`Ready` 时为 null。 */
    val sessionBlockedReason: MaintenanceBlockedReason? = null,
    val testState: SubmitState = SubmitState.Idle,
    val testResult: ConnectionTestUi? = null,
    val submitState: SubmitState = SubmitState.Idle,
    /** 档案写入失败，页面上的输入保持不变。 */
    val localWriteFailed: Boolean = false,
    val pendingCleartext: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val dirty: Boolean = false,
    val finished: Boolean = false,
    /** 维护宿主的状态；没有安装宿主时为 null。 */
    val maintenance: ConnectionMaintenanceState? = null,
)

/** 维护区不可用的原因。 */
internal enum class MaintenanceBlockedReason {
    /** 正在连接。 */
    Connecting,

    /** 需要先完成认证。 */
    NeedsLogin,

    /** 需要继续完成配置向导。 */
    SetupRequired,

    /** 连接失败、服务身份不符或版本不受支持。 */
    Unreachable,

    /** 存在未保存的连接修改。 */
    UnsavedChanges,
}
