package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.TokenInputError
import java.time.Duration

/** 登录页历史连接中的一个已保存实例。 */
internal data class SavedInstanceUi(
    val id: String,
    val displayName: String,
    val address: String,
    val autoLogin: Boolean = false,
)

/** 连接页在会话状态之外展示的说明。 */
internal sealed interface ConnectionNoticeUi {
    /** 网络失败或 HTTP 失败；[failure] 为 null 表示无法归类。 */
    data class Unreachable(
        val failure: NetworkFailureUi?,
    ) : ConnectionNoticeUi

    /** 目标不是 MaiBot WebUI。 */
    data object NotMaiBot : ConnectionNoticeUi

    /** 服务端版本低于支持下限。 */
    data class Incompatible(
        val serverVersion: String,
        val minSupported: String,
        val maxSupported: String,
    ) : ConnectionNoticeUi

    /** 目标属于本地网络且未授权。 */
    data object LocalNetworkPermissionRequired : ConnectionNoticeUi
}

/**
 * 登录页的状态（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条、§10.1）。
 *
 * 页面同时承担首次连接的实例创建与已有实例的登录：三个字段填写连接信息，历史连接从底部面板选择并替换
 * 名称与地址；已保存的令牌回填到令牌框，回填时不提供显示原文的切换，首次输入仍可切换显示。另有自动登录与
 * 记住令牌两个开关。UiState 不含 `Secret` 与网络类型；证书、网络失败与版本都以界面模型给出。连接失败与
 * 需要确认的状态都在这页展示，只有 `Ready` 交给应用外壳进入主界面，`SetupRequired` 交给首次配置向导。
 */
internal data class LoginUiState(
    val savedInstances: List<SavedInstanceUi> = emptyList(),
    /** 当前连接的实例 id；没有当前实例时为 null。 */
    val currentProfileId: String? = null,
    /** 当前选中的已保存实例；null 表示新建实例。 */
    val selectedProfileId: String? = null,
    val displayName: String = "",
    val address: String = "",
    val addressError: EndpointFieldError? = null,
    val displayNameError: DisplayNameError? = null,
    val tokenError: TokenInputError? = null,
    /** 选中的实例已保存访问令牌。 */
    val hasSavedToken: Boolean = false,
    /** 令牌框里的内容是从本地档案回填的；只有这种状态隐藏显示切换。 */
    val tokenPrefilled: Boolean = false,
    /** 启动时自动连接这个实例。 */
    val autoLogin: Boolean = false,
    /** 把访问令牌保存到本机。 */
    val rememberToken: Boolean = true,
    /** 会话需要登录。 */
    val needsLogin: Boolean = false,
    val retryAfter: Duration? = null,
    /** 每次连接尝试递增，限流倒计时以它重新开始。 */
    val attempt: Long = 0L,
    /** 会话给出的登录说明。 */
    val sessionMessage: String? = null,
    val submitState: SubmitState = SubmitState.Idle,
    /** 正在连接；按钮显示进度。 */
    val connecting: Boolean = false,
    /** 首次配置未完成，应用外壳显示配置向导。 */
    val setupRequired: Boolean = false,
    /** 连接失败的说明；正常时为空。 */
    val notice: ConnectionNoticeUi? = null,
    /** 地址使用 HTTP 明文连接；地址框显示警告，提交时直接视为已确认。 */
    val cleartext: Boolean = false,
    /** 需要确认的服务端证书。 */
    val certificate: CertificateUi? = null,
    val certificateLoading: Boolean = false,
    val certificateFailed: Boolean = false,
    /** 本机档案写入失败。 */
    val localWriteFailed: Boolean = false,
)

/** 登录页的交互回调。 */
internal data class LoginCallbacks(
    val onOpenHistory: () -> Unit,
    val onDisplayNameChange: (String) -> Unit,
    val onAddressChange: (String) -> Unit,
    val onAutoLoginChange: (Boolean) -> Unit,
    val onRememberTokenChange: (Boolean) -> Unit,
    val onConnect: () -> Unit,
    val onShowCertificate: () -> Unit,
    val onConfirmCertificate: () -> Unit,
    val onDismissCertificate: () -> Unit,
    val onRequestLocalNetworkPermission: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onDismissFeedback: () -> Unit,
)
