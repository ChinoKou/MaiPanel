package io.github.chinokou.maipanel.feature.connection.ui.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi

/**
 * 连接状态说明页（docs/ARCHITECTURE.md §10.1）。
 *
 * 这些页面由 `ConnectionGate` 按会话状态显示，没有独立的 NavKey；每个页面说明一种状态，并提供可执行的操作。
 */
@Composable
internal fun LocalNetworkPermissionStatusScreen(
    onRequestPermission: () -> Unit,
    onSwitchProfile: () -> Unit,
) {
    StatusPage(
        title = stringResource(R.string.connection_gate_local_network_title),
        body = stringResource(R.string.connection_gate_local_network_body),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_gate_local_network_action),
            onClick = onRequestPermission,
        )
        MaiButton(
            text = stringResource(R.string.connection_action_switch_profile),
            onClick = onSwitchProfile,
            style = MaiButtonStyle.Secondary,
        )
    }
}

/** 连接失败的说明页；[failure] 决定说明文字，证书不受信任时提供"查看证书"。 */
@Composable
internal fun UnreachableStatusScreen(
    failure: NetworkFailureUi?,
    onRetry: () -> Unit,
    onViewCertificate: (() -> Unit)?,
    onSwitchProfile: () -> Unit,
) {
    StatusPage(
        title = stringResource(R.string.connection_gate_unreachable_title),
        body = stringResource(unreachableBody(failure)),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_action_retry),
            onClick = onRetry,
        )
        if (onViewCertificate != null) {
            MaiButton(
                text = stringResource(R.string.connection_action_view_certificate),
                onClick = onViewCertificate,
                style = MaiButtonStyle.Secondary,
            )
        }
        MaiButton(
            text = stringResource(R.string.connection_action_switch_profile),
            onClick = onSwitchProfile,
            style = MaiButtonStyle.Secondary,
        )
    }
}

/** 目标不是 MaiBot WebUI 的说明页。 */
@Composable
internal fun NotMaiBotStatusScreen(
    onEditProfile: () -> Unit,
    onSwitchProfile: () -> Unit,
) {
    StatusPage(
        title = stringResource(R.string.connection_gate_not_maibot_title),
        body = stringResource(R.string.connection_gate_not_maibot_body),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_action_edit_profile),
            onClick = onEditProfile,
        )
        MaiButton(
            text = stringResource(R.string.connection_action_switch_profile),
            onClick = onSwitchProfile,
            style = MaiButtonStyle.Secondary,
        )
    }
}

/** 服务端版本低于支持下限的说明页。 */
@Composable
internal fun IncompatibleStatusScreen(
    serverVersion: String,
    minSupported: String,
    maxSupported: String,
    onSwitchProfile: () -> Unit,
) {
    StatusPage(
        title = stringResource(R.string.connection_gate_incompatible_title),
        body = stringResource(R.string.connection_gate_incompatible_body, serverVersion, minSupported, maxSupported),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_action_switch_profile),
            onClick = onSwitchProfile,
        )
    }
}

/** 首次配置状态的占位说明；向导由 09 接入。 */
@Composable
internal fun SetupRequiredStatusScreen(onRetry: () -> Unit) {
    StatusPage(
        title = stringResource(R.string.connection_gate_setup_required_title),
        body = stringResource(R.string.connection_gate_setup_required_body),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_action_retry),
            onClick = onRetry,
        )
    }
}

/** 会话已就绪的占位页：应用外壳在 `Ready` 时显示主界面，这里保证状态映射完整。 */
@Composable
internal fun ReadyStatusScreen(
    verified: Boolean,
    onSwitchProfile: () -> Unit,
) {
    StatusPage(
        title = stringResource(R.string.connection_gate_ready_title),
        body =
            if (verified) {
                stringResource(R.string.connection_gate_ready_body)
            } else {
                stringResource(R.string.connection_gate_ready_unverified)
            },
    ) {
        MaiButton(
            text = stringResource(R.string.connection_action_switch_profile),
            onClick = onSwitchProfile,
            style = MaiButtonStyle.Secondary,
        )
    }
}

/** 说明页的统一结构：标题、说明与底部操作。 */
@Composable
private fun StatusPage(
    title: String,
    body: String,
    actions: @Composable RowScope.() -> Unit,
) {
    MaiDetailTemplate(
        title = title,
        summary = {
            MaiText(
                text = body,
                role = MaiTextRole.Body,
            )
        },
        primaryAction = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                content = actions,
            )
        },
        sections = {},
    )
}

private fun unreachableBody(failure: NetworkFailureUi?): Int =
    when (failure) {
        NetworkFailureUi.Timeout -> R.string.connection_gate_unreachable_timeout
        NetworkFailureUi.Dns -> R.string.connection_gate_unreachable_dns
        NetworkFailureUi.Unreachable -> R.string.connection_gate_unreachable_connection
        NetworkFailureUi.UntrustedCertificate -> R.string.connection_gate_unreachable_certificate
        NetworkFailureUi.TlsHandshake -> R.string.connection_gate_unreachable_tls
        null -> R.string.connection_gate_unreachable_unknown
    }

@MaiPreviews
@Composable
private fun LocalNetworkPermissionStatusScreenPreview() {
    MaiPreviewSurface {
        LocalNetworkPermissionStatusScreen(onRequestPermission = {}, onSwitchProfile = {})
    }
}

@MaiPreviews
@Composable
private fun UnreachableStatusScreenPreview() {
    MaiPreviewSurface {
        UnreachableStatusScreen(
            failure = NetworkFailureUi.UntrustedCertificate,
            onRetry = {},
            onViewCertificate = {},
            onSwitchProfile = {},
        )
    }
}

@MaiPreviews
@Composable
private fun NotMaiBotStatusScreenPreview() {
    MaiPreviewSurface {
        NotMaiBotStatusScreen(onEditProfile = {}, onSwitchProfile = {})
    }
}

@MaiPreviews
@Composable
private fun IncompatibleStatusScreenPreview() {
    MaiPreviewSurface {
        IncompatibleStatusScreen(
            serverVersion = "0.0.9",
            minSupported = "1.0.0",
            maxSupported = "1.2.0",
            onSwitchProfile = {},
        )
    }
}

@MaiPreviews
@Composable
private fun SetupRequiredStatusScreenPreview() {
    MaiPreviewSurface {
        SetupRequiredStatusScreen(onRetry = {})
    }
}

@MaiPreviews
@Composable
private fun ReadyStatusScreenPreview() {
    MaiPreviewSurface {
        ReadyStatusScreen(verified = true, onSwitchProfile = {})
    }
}
