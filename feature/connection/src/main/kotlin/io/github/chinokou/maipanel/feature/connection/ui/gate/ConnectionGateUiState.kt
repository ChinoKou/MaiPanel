package io.github.chinokou.maipanel.feature.connection.ui.gate

import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.connection.ui.model.CoreSupportUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.connection.ui.model.toUi

/**
 * 连接状态页的状态（docs/ARCHITECTURE.md §10.1）。
 *
 * 只携带文本与枚举：版本比较结果在 ViewModel 中映射为字符串，不引用 `CoreVersion`、`CoreSupport`
 * 或 `SessionState`。
 */
internal data class ConnectionGateUiState(
    val state: GateState,
    val hasProfiles: Boolean,
    val currentProfileId: String? = null,
)

/** 连接状态页显示的页面。 */
internal sealed interface GateState {
    /** 没有当前实例。 */
    data object NoProfile : GateState

    /** 正在握手。 */
    data object Connecting : GateState

    /** 需要本地网络授权。 */
    data object LocalNetworkPermissionRequired : GateState

    /** 连接失败；[failure] 为网络类别，HTTP 失败与契约不符为 null。 */
    data class Unreachable(
        val failure: NetworkFailureUi?,
    ) : GateState

    /** 目标不是 MaiBot WebUI。 */
    data object NotMaiBot : GateState

    /** 主程序版本低于支持下限。 */
    data class Incompatible(
        val serverVersion: String,
        val minSupported: String,
        val maxSupported: String,
    ) : GateState

    /** 需要登录。 */
    data object NeedsLogin : GateState

    /** 首次配置未完成；向导在 09 接入，本计划显示占位说明。 */
    data object SetupRequired : GateState

    /** 会话可用。 */
    data class Ready(
        val compatibility: CoreSupportUi,
    ) : GateState
}

/** 把会话状态映射为页面状态。 */
internal fun SessionState.toGateUiState(
    hasProfiles: Boolean,
    currentProfileId: String?,
): ConnectionGateUiState {
    val gateState: GateState =
        when (this) {
            SessionState.NoProfile -> {
                GateState.NoProfile
            }

            SessionState.Connecting -> {
                GateState.Connecting
            }

            SessionState.LocalNetworkPermissionRequired -> {
                GateState.LocalNetworkPermissionRequired
            }

            is SessionState.Unreachable -> {
                GateState.Unreachable(failure = failure?.toUi())
            }

            SessionState.NotMaiBot -> {
                GateState.NotMaiBot
            }

            is SessionState.Incompatible -> {
                GateState.Incompatible(
                    serverVersion = serverVersion.toString(),
                    minSupported = minSupported.toString(),
                    maxSupported = maxSupported.toString(),
                )
            }

            is SessionState.NeedsLogin -> {
                GateState.NeedsLogin
            }

            SessionState.SetupRequired -> {
                GateState.SetupRequired
            }

            is SessionState.Ready -> {
                GateState.Ready(compatibility = compatibility.toUi())
            }
        }
    return ConnectionGateUiState(state = gateState, hasProfiles = hasProfiles, currentProfileId = currentProfileId)
}
