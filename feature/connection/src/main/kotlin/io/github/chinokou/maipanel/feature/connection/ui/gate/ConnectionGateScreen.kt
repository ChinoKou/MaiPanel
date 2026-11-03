package io.github.chinokou.maipanel.feature.connection.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.model.CoreSupportUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.connection.ui.status.IncompatibleStatusScreen
import io.github.chinokou.maipanel.feature.connection.ui.status.LocalNetworkPermissionStatusScreen
import io.github.chinokou.maipanel.feature.connection.ui.status.NotMaiBotStatusScreen
import io.github.chinokou.maipanel.feature.connection.ui.status.ReadyStatusScreen
import io.github.chinokou.maipanel.feature.connection.ui.status.UnreachableStatusScreen

/**
 * 连接状态页（docs/ARCHITECTURE.md §10.1）。
 *
 * 按会话状态显示说明页、登录页或首次配置的占位说明；登录与向导页由调用方以槽传入，页面本身保持无状态，
 * 便于测试与预览直接传入 `UiState`。
 *
 * @param state 页面状态。
 * @param onRetry 重新握手回调。
 * @param onRequestLocalNetworkPermission 请求本地网络授权。
 * @param onOpenProfileEditor 打开实例编辑页；参数为 null 表示新建。
 * @param onOpenProfileList 打开实例列表。
 * @param onOpenProfileSwitcher 打开实例切换面板。
 * @param loginContent 登录页内容。
 * @param setupRequiredContent 首次配置的占位说明。
 * @param modifier 修饰符。
 */
@Composable
internal fun ConnectionGateScreen(
    state: ConnectionGateUiState,
    onRetry: () -> Unit,
    onRequestLocalNetworkPermission: () -> Unit,
    onOpenProfileEditor: (String?) -> Unit,
    onOpenProfileList: () -> Unit,
    onOpenProfileSwitcher: () -> Unit,
    loginContent: @Composable () -> Unit,
    setupRequiredContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val page: GateState = state.state) {
        GateState.NoProfile -> {
            if (state.hasProfiles) {
                NoCurrentProfilePage(
                    onOpenProfileList = onOpenProfileList,
                    onAddProfile = { onOpenProfileEditor(null) },
                    modifier = modifier,
                )
            } else {
                NoProfilePage(onAddProfile = { onOpenProfileEditor(null) }, modifier = modifier)
            }
        }

        GateState.Connecting -> {
            MaiLoadingState(
                modifier = modifier,
                description = stringResource(R.string.connection_gate_connecting),
            )
        }

        GateState.LocalNetworkPermissionRequired -> {
            LocalNetworkPermissionStatusScreen(
                onRequestPermission = onRequestLocalNetworkPermission,
                onSwitchProfile = onOpenProfileSwitcher,
            )
        }

        is GateState.Unreachable -> {
            UnreachableStatusScreen(
                failure = page.failure,
                onRetry = onRetry,
                onViewCertificate =
                    if (page.failure == NetworkFailureUi.UntrustedCertificate) {
                        { onOpenProfileEditor(state.currentProfileId) }
                    } else {
                        null
                    },
                onSwitchProfile = onOpenProfileSwitcher,
            )
        }

        GateState.NotMaiBot -> {
            NotMaiBotStatusScreen(
                onEditProfile = { onOpenProfileEditor(state.currentProfileId) },
                onSwitchProfile = onOpenProfileSwitcher,
            )
        }

        is GateState.Incompatible -> {
            IncompatibleStatusScreen(
                serverVersion = page.serverVersion,
                minSupported = page.minSupported,
                maxSupported = page.maxSupported,
                onSwitchProfile = onOpenProfileSwitcher,
            )
        }

        GateState.NeedsLogin -> {
            loginContent()
        }

        GateState.SetupRequired -> {
            setupRequiredContent()
        }

        is GateState.Ready -> {
            ReadyStatusScreen(
                verified = page.compatibility != CoreSupportUi.Unverified,
                onSwitchProfile = onOpenProfileSwitcher,
            )
        }
    }
}

@Composable
private fun NoProfilePage(
    onAddProfile: () -> Unit,
    modifier: Modifier,
) {
    MaiDetailTemplate(
        title = stringResource(R.string.connection_gate_title),
        modifier = modifier,
        summary = {
            MaiEmptyState(
                title = stringResource(R.string.connection_gate_no_profile_title),
                description = stringResource(R.string.connection_gate_no_profile_body),
                actionLabel = stringResource(R.string.connection_action_add_profile),
                onAction = onAddProfile,
            )
        },
        sections = {},
    )
}

@Composable
private fun NoCurrentProfilePage(
    onOpenProfileList: () -> Unit,
    onAddProfile: () -> Unit,
    modifier: Modifier,
) {
    MaiDetailTemplate(
        title = stringResource(R.string.connection_gate_title),
        modifier = modifier,
        summary = {
            MaiEmptyState(
                title = stringResource(R.string.connection_gate_no_current_title),
                description = stringResource(R.string.connection_gate_no_current_body),
                actionLabel = stringResource(R.string.connection_action_open_profile_list),
                onAction = onOpenProfileList,
            )
        },
        primaryAction = {
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiButton(
                    text = stringResource(R.string.connection_action_add_profile),
                    onClick = onAddProfile,
                    style = MaiButtonStyle.Secondary,
                )
            }
        },
        sections = {},
    )
}

@MaiPreviews
@Composable
private fun ConnectionGateNoProfilePreview() {
    MaiPreviewSurface {
        ConnectionGateScreen(
            state = ConnectionGateUiState(state = GateState.NoProfile, hasProfiles = false),
            onRetry = {},
            onRequestLocalNetworkPermission = {},
            onOpenProfileEditor = {},
            onOpenProfileList = {},
            onOpenProfileSwitcher = {},
            loginContent = {},
            setupRequiredContent = {},
        )
    }
}

@MaiPreviews
@Composable
private fun ConnectionGateNoCurrentProfilePreview() {
    MaiPreviewSurface {
        ConnectionGateScreen(
            state = ConnectionGateUiState(state = GateState.NoProfile, hasProfiles = true),
            onRetry = {},
            onRequestLocalNetworkPermission = {},
            onOpenProfileEditor = {},
            onOpenProfileList = {},
            onOpenProfileSwitcher = {},
            loginContent = {},
            setupRequiredContent = {},
        )
    }
}

@MaiPreviews
@Composable
private fun ConnectionGateConnectingPreview() {
    MaiPreviewSurface {
        ConnectionGateScreen(
            state = ConnectionGateUiState(state = GateState.Connecting, hasProfiles = true, currentProfileId = "profile-1"),
            onRetry = {},
            onRequestLocalNetworkPermission = {},
            onOpenProfileEditor = {},
            onOpenProfileList = {},
            onOpenProfileSwitcher = {},
            loginContent = {},
            setupRequiredContent = {},
        )
    }
}
