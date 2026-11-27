package io.github.chinokou.maipanel.core.ui.platform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 后台暂停期间可能漏收实时数据的紧凑提示卡片（docs/ARCHITECTURE.md §11.5）。
 *
 * 供实时日志、麦麦聊天与推理过程等依赖持续 WebSocket 采集的应用统一复用，
 * 保持一致的警示色带、紧凑间距与三键帽布局。
 */
@Composable
public fun BackgroundGapCard(
    title: String,
    message: String,
    primaryActionText: String,
    onPrimaryAction: () -> Unit,
    onEnableKeepAlive: () -> Unit,
    onDismissForSession: () -> Unit,
    onDismissForever: () -> Unit,
    modifier: Modifier = Modifier,
    keepAliveActionText: String = stringResource(R.string.mai_bg_gap_action_keepalive),
    dismissForeverText: String = stringResource(R.string.mai_bg_gap_action_never),
    closeContentDescription: String = stringResource(R.string.mai_bg_gap_action_dismiss),
) {
    MaiCard(
        accentColor = MaiColor.warning,
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiIcon(
                    ref = MaiIcons.Status.warning,
                    contentDescription = null,
                    tint = MaiColor.warning,
                    modifier = Modifier.size(16.dp),
                )
                MaiText(
                    text = title,
                    role = MaiTextRole.Label,
                    modifier = Modifier.weight(1f),
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = closeContentDescription,
                    onClick = onDismissForSession,
                    tint = MaiColor.contentSecondary,
                )
            }
            MaiText(
                text = message,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiButton(
                    text = primaryActionText,
                    onClick = onPrimaryAction,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = keepAliveActionText,
                    onClick = onEnableKeepAlive,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                Spacer(modifier = Modifier.weight(1f))
                MaiButton(
                    text = dismissForeverText,
                    onClick = onDismissForever,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}
