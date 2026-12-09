package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.TokenInputError
import java.time.Duration

/** 新建连接对话框的接入模式标签页。 */
internal enum class LoginMode {
    /** 地址直连。 */
    Direct,

    /** 隧道桥接（MaiPanel 远程隧道桥）。 */
    Bridge,
}

/** 隧道桥接两阶段配对的界面进度阶段。 */
internal enum class BridgePairingStepUi {
    GeneratingKey,
    StartingTunnel,
    Handshaking,
    VerifyingLogin,
    Completed,
}

/** 登录失败时可归因到具体输入框的错误指向；无法确定时只保留整卡红色边框。 */
internal enum class InstanceErrorField {
    /** 仅整张实例卡片外框标红，不对具体输入框单独标红。 */
    CardOnly,

    /** 实例地址相关错误（无法连接、域名解析、非 MaiBot、版本不兼容等）。 */
    Address,

    /** 访问令牌相关错误（未授权、429 限流、令牌校验未通过、令牌缺失）。 */
    Token,
}

/** 登录一级页展示的单个已保存实例摘要。 */
internal data class SavedInstanceUi(
    val id: String,
    val displayName: String,
    val address: String,
    val autoLogin: Boolean = false,
    val isBridge: Boolean = false,
    val isCurrent: Boolean = false,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isExpanded: Boolean = false,
    val hasSavedToken: Boolean = true,
    val cleartext: Boolean = false,
    val deviceId: String? = null,
    val peersSummary: String? = null,
)

/** 连接页在会话状态之外展示的说明。 */
internal sealed interface ConnectionNoticeUi {
    /** 网络失败或 HTTP 失败；[failure] 为 null 表示无法归类。 */
    data class Unreachable(
        val failure: NetworkFailureUi?,
    ) : ConnectionNoticeUi

    /** 目标不是 MaiBot WebUI。 */
    data object NotMaiBot : ConnectionNoticeUi

    /** 服务端版本低于支持下限或命中排除版本。 */
    data class Incompatible(
        val serverVersion: String,
        val minSupported: String,
        val maxSupported: String,
        val excluded: Boolean = false,
    ) : ConnectionNoticeUi

    /** 目标属于本地网络且未授权。 */
    data object LocalNetworkPermissionRequired : ConnectionNoticeUi
}

/**
 * 登录一级页的状态（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条、§10.1）。
 *
 * 页面由「自动登录实例」单槽区与「实例列表」区构成：实例列表右上角提供弹窗形态的「新建连接」入口与
 * 统一批量删除管理入口，卡片支持左滑删除、整卡长按拖拽重排顺序与跨区拖拽设置自动登录、原地展开编辑
 * 与精准字段错误动效。
 *
 * UiState 不含 `Secret` 与网络类型；证书、网络失败、远程隧道桥摘要与版本均以界面模型给出。
 */
internal data class LoginUiState(
    /** 当前全部已保存实例（含自动登录实例）。 */
    val savedInstances: List<SavedInstanceUi> = emptyList(),
    /** 处于上方自动登录槽位中的唯一实例；未设置时为 null。 */
    val autoLoginInstance: SavedInstanceUi? = null,
    /** 处于下方实例列表中的其余已保存实例，按持久化顺序排列。 */
    val otherInstances: List<SavedInstanceUi> = emptyList(),
    /** 当前会话指向的实例 id。 */
    val currentProfileId: String? = null,
    /** 正在登录连接的实例 id；非空时对应卡片外边缘播放环绕动画。 */
    val connectingProfileId: String? = null,
    /** 最近发生失败提示的实例 id。 */
    val errorProfileId: String? = null,
    /** 最近一次失败是否可明确归因到实例地址框或访问令牌框。 */
    val errorField: InstanceErrorField = InstanceErrorField.CardOnly,
    /** 首次配置未完成，应用外壳显示配置向导。 */
    val setupRequired: Boolean = false,
    /** 是否处于实例列表批量选择删除模式。 */
    val selectionMode: Boolean = false,
    /** 批量模式下已选中的实例 id 集合。 */
    val selectedProfileIds: Set<String> = emptySet(),
    /** 待确认删除的实例 id 集合（支持单删与批量删除）。 */
    val pendingDeleteProfileIds: Set<String> = emptySet(),
    /** 单删时展示的实例名称。 */
    val pendingDeleteProfileName: String = "",
    /** 「新建连接」对话框状态。 */
    val createDialogOpen: Boolean = false,
    val createMode: LoginMode = LoginMode.Direct,
    val createDisplayName: String = "",
    val createAddress: String = "",
    val createDisplayNameError: DisplayNameError? = null,
    val createAddressError: EndpointFieldError? = null,
    val createTokenError: TokenInputError? = null,
    val createCleartext: Boolean = false,
    val createSaving: Boolean = false,
    /** 隧道桥接新建两阶段配对状态。 */
    val pairingCodeInput: String = "",
    val pairingCodeError: Boolean = false,
    val pendingPairPeersSummary: String? = null,
    val pendingPairFingerprintShort: String? = null,
    val pairingStep: BridgePairingStepUi? = null,
    val pairingErrorMessage: String? = null,
    val scannerOpen: Boolean = false,
    val awaitingBridgeLogin: Boolean = false,
    val pendingBridgeServerName: String = "",
    val createBridgeDisplayName: String = "",
    val createBridgeDisplayNameError: DisplayNameError? = null,
    val pendingBridgeDeviceId: String = "",
    val pendingBridgePeersSummary: String? = null,
    val pendingBridgeFingerprintShort: String? = null,
    val bridgeLoginTokenError: String? = null,
    val bridgeLoginRetryAfter: Duration? = null,
    val bridgeLoginAttempt: Long = 0L,
    /** 已保存实例原地展开编辑状态。 */
    val expandedProfileId: String? = null,
    val editIsBridge: Boolean = false,
    val editDisplayName: String = "",
    val editAddress: String = "",
    val editHasSavedToken: Boolean = false,
    val editDisplayNameError: DisplayNameError? = null,
    val editAddressError: EndpointFieldError? = null,
    val editTokenError: TokenInputError? = null,
    val editCleartext: Boolean = false,
    val editSaving: Boolean = false,
    val editBridgeDeviceId: String? = null,
    val editBridgePeers: List<String> = emptyList(),
    /** 会话认证与连接反馈状态。 */
    val retryAfter: Duration? = null,
    val attempt: Long = 0L,
    val sessionMessage: String? = null,
    val submitState: SubmitState = SubmitState.Idle,
    val notice: ConnectionNoticeUi? = null,
    val certificate: CertificateUi? = null,
    val certificateLoading: Boolean = false,
    val certificateFailed: Boolean = false,
    val localWriteFailed: Boolean = false,
)

/** 登录一级页的全部交互回调。 */
internal data class LoginCallbacks(
    val onOpenCreateDialog: () -> Unit = {},
    val onDismissCreateDialog: () -> Unit = {},
    val onCreateModeChange: (LoginMode) -> Unit = {},
    val onCreateDisplayNameChange: (String) -> Unit = {},
    val onCreateAddressChange: (String) -> Unit = {},
    val onCreateAddressFocusLost: () -> Unit = {},
    val onCreateBridgeDisplayNameChange: (String) -> Unit = {},
    val onSaveNewDirect: (loginAfterSave: Boolean) -> Unit = {},
    val onCompleteBridgePairing: (loginAfterSave: Boolean) -> Unit = {},
    val onToggleExpandProfile: (profileId: String) -> Unit = {},
    val onCollapseExpandedProfile: () -> Unit = {},
    val onEditDisplayNameChange: (String) -> Unit = {},
    val onEditAddressChange: (String) -> Unit = {},
    val onEditAddressFocusLost: () -> Unit = {},
    val onEditTokenChanged: () -> Unit = {},
    val onSaveExpandedProfile: (loginAfterSave: Boolean) -> Unit = {},
    val onLoginProfile: (profileId: String) -> Unit = {},
    val onCancelLogin: () -> Unit = {},
    val onSetAutoLoginProfile: (profileId: String?) -> Unit = {},
    val onReorderOtherInstances: (orderedIds: List<String>) -> Unit = {},
    val onMoveOutOfAutoLogin: (profileId: String, orderedOtherIds: List<String>) -> Unit = { _, _ -> },
    val onToggleSelectionMode: () -> Unit = {},
    val onToggleSelectProfile: (profileId: String) -> Unit = {},
    val onRequestBatchDelete: () -> Unit = {},
    val onRequestDeleteProfile: (profileId: String) -> Unit = {},
    val onConfirmDeleteProfiles: () -> Unit = {},
    val onDismissDeleteProfiles: () -> Unit = {},
    val onShowCertificate: () -> Unit = {},
    val onConfirmCertificate: () -> Unit = {},
    val onDismissCertificate: () -> Unit = {},
    val onRequestLocalNetworkPermission: () -> Unit = {},
    val onDismissNotice: () -> Unit = {},
    val onDismissFeedback: () -> Unit = {},
    val onOpenScanner: () -> Unit = {},
    val onDismissScanner: () -> Unit = {},
    val onQrScanned: (String) -> Unit = {},
    val onPairingCodeInputChange: (String) -> Unit = {},
    val onParsePairingCode: () -> Unit = {},
    val onPastePairingCode: (String) -> Unit = {},
    val onConfirmPairing: () -> Unit = {},
    val onClearPendingPairing: () -> Unit = {},
    val onCancelBridgePairing: () -> Unit = {},
)
