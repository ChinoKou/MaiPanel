package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 紧凑型高密度数值磁贴，用于概览页多列汇总数字或关键统计指标。
 *
 * 采用下沉屏幕表面承载指标名、大号等宽读数、可选徽章与辅助说明文字。
 */
@Composable
public fun MaiMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    icon: MaiIconRef? = null,
    accentColor: Color? = null,
    status: MaiStatus? = null,
    onClick: (() -> Unit)? = null,
) {
    val resolvedAccent = accentColor ?: status?.statusForegroundTextColor() ?: MaiColor.accentText
    val tileModifier =
        if (onClick == null) {
            modifier
        } else {
            modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick, role = Role.Button)
                .semantics(mergeDescendants = true) {}
        }

    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        modifier = tileModifier,
        contentPadding = PaddingValues(MaiSpacing.inline),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaiColor.screenText) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon != null) {
                            MaiIconBadge(
                                icon = icon,
                                size = MaiIconBadgeSize.Small,
                                tone =
                                    when {
                                        accentColor != null -> MaiIconBadgeTone.Custom(accentColor)
                                        status != null -> MaiIconBadgeTone.Status(status)
                                        else -> MaiIconBadgeTone.Neutral
                                    },
                            )
                            Spacer(modifier = Modifier.width(MaiSpacing.inline))
                        }
                        MaiText(
                            text = label,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.ScreenSecondary,
                        )
                    }
                    if (status != null) {
                        MaiStatusDot(status = status)
                    }
                }
                Spacer(modifier = Modifier.height(MaiSpacing.inline / 4))
                MaiColoredText(
                    text = value,
                    role = MaiTextRole.Number,
                    color = if (status == null && accentColor == null) MaiColor.screenText else resolvedAccent,
                )
                if (!caption.isNullOrBlank()) {
                    MaiText(
                        text = caption,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.ScreenSecondary,
                    )
                }
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiMetricTilePreview() {
    MaiPreviewSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiMetricTile(
                label = "活跃会话",
                value = "18",
                caption = "较昨日 +3",
                icon = MaiIcons.Domain.chat,
                accentColor = MaiColor.domain(MaiDomain.Chat),
                status = MaiStatus.Success,
                modifier = Modifier.weight(1f),
            )
            MaiMetricTile(
                label = "待确认变更",
                value = "4",
                caption = "涉及 2 个页签",
                icon = MaiIcons.Status.warning,
                status = MaiStatus.Warning,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
