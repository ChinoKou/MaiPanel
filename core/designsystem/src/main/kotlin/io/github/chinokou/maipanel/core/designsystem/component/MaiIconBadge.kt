package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/** 图标徽章尺寸档位。 */
public enum class MaiIconBadgeSize(
    internal val containerSize: Dp,
    internal val iconSize: Dp,
) {
    Small(
        containerSize = MaiComponentMetrics.iconBadgeSmallContainerSize,
        iconSize = MaiComponentMetrics.iconBadgeSmallIconSize,
    ),
    Medium(
        containerSize = MaiComponentMetrics.iconBadgeMediumContainerSize,
        iconSize = MaiComponentMetrics.iconBadgeMediumIconSize,
    ),
    Large(
        containerSize = MaiComponentMetrics.iconBadgeLargeContainerSize,
        iconSize = MaiComponentMetrics.iconBadgeLargeIconSize,
    ),
}

/** 图标徽章配色语义。 */
public sealed interface MaiIconBadgeTone {
    /** 品牌主强调色（绿青色调）。 */
    public data object Accent : MaiIconBadgeTone

    /** 操作强调色（琥珀橙色调）。 */
    public data object PrimaryAction : MaiIconBadgeTone

    /** 中性键帽底座色调。 */
    public data object Neutral : MaiIconBadgeTone

    /** 按运行状态着色。 */
    public data class Status(
        public val status: MaiStatus,
    ) : MaiIconBadgeTone

    /** 按功能领域识别色着色。 */
    public data class Domain(
        public val domain: MaiDomain,
    ) : MaiIconBadgeTone

    /** 自定义前景色着色（自动计算低饱和底色与描边）。 */
    public data class Custom(
        public val accentColor: Color,
    ) : MaiIconBadgeTone
}

/**
 * 带底板容器的图标徽章，用于卡片标题锚点、页签索引、列表主视觉识别。
 *
 * 与单独摆放的裸图标不同，徽章统一提供尺寸、圆角、低对比度底色和主题线宽描边。
 */
@Composable
public fun MaiIconBadge(
    icon: MaiIconRef,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tone: MaiIconBadgeTone = MaiIconBadgeTone.Neutral,
    size: MaiIconBadgeSize = MaiIconBadgeSize.Medium,
) {
    val colors = resolveBadgeColors(tone)
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    Box(
        modifier =
            modifier
                .size(size.containerSize)
                .clip(MaiShape.field)
                .background(colors.background)
                .border(width = lineWidth, color = colors.border, shape = MaiShape.field),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = contentDescription,
            tint = colors.foreground,
            modifier = Modifier.size(size.iconSize),
        )
    }
}

private data class BadgeColors(
    val background: Color,
    val border: Color,
    val foreground: Color,
)

@Composable
private fun resolveBadgeColors(tone: MaiIconBadgeTone): BadgeColors {
    val tokens = LocalMaiThemeTokens.current
    val lineColor = tokens.color.border
    return when (tone) {
        MaiIconBadgeTone.Accent -> {
            val fg = MaiColor.accentText
            BadgeColors(
                background = MaiColor.accent.copy(alpha = 0.14f),
                border = MaiColor.accent.copy(alpha = 0.35f),
                foreground = fg,
            )
        }

        MaiIconBadgeTone.PrimaryAction -> {
            val fg = MaiColor.primaryAction
            BadgeColors(
                background = fg.copy(alpha = 0.14f),
                border = fg.copy(alpha = 0.35f),
                foreground = fg,
            )
        }

        MaiIconBadgeTone.Neutral -> {
            BadgeColors(
                background = MaiColor.keycap,
                border = lineColor,
                foreground = MaiColor.contentSecondary,
            )
        }

        is MaiIconBadgeTone.Status -> {
            resolveStatusBadgeColors(tone.status, lineColor)
        }

        is MaiIconBadgeTone.Domain -> {
            val domainColor = MaiColor.domain(tone.domain)
            BadgeColors(
                background = domainColor.copy(alpha = 0.15f),
                border = domainColor.copy(alpha = 0.38f),
                foreground = domainColor,
            )
        }

        is MaiIconBadgeTone.Custom -> {
            val foreground: Color =
                when (tone.accentColor) {
                    MaiColor.accent -> MaiColor.accentText
                    MaiColor.danger -> MaiColor.dangerText
                    MaiColor.success -> MaiColor.successText
                    MaiColor.warning -> MaiColor.warningText
                    MaiColor.info -> MaiColor.infoText
                    else -> tone.accentColor
                }
            BadgeColors(
                background = tone.accentColor.copy(alpha = 0.14f),
                border = tone.accentColor.copy(alpha = 0.36f),
                foreground = foreground,
            )
        }
    }
}

@Composable
private fun resolveStatusBadgeColors(
    status: MaiStatus,
    lineColor: Color,
): BadgeColors {
    if (status == MaiStatus.Neutral) {
        return BadgeColors(
            background = MaiColor.keycap,
            border = lineColor,
            foreground = MaiColor.contentSecondary,
        )
    }
    val baseColor = status.statusAccentColor()
    val alpha = if (status == MaiStatus.Warning) 0.16f else 0.15f
    return BadgeColors(
        background = baseColor.copy(alpha = alpha),
        border = baseColor.copy(alpha = 0.38f),
        foreground = status.statusForegroundTextColor(),
    )
}

@MaiPreviews
@Composable
private fun MaiIconBadgePreview() {
    MaiPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiIconBadge(
                icon = MaiIcons.Domain.connection,
                tone = MaiIconBadgeTone.Domain(MaiDomain.Connection),
                size = MaiIconBadgeSize.Small,
            )
            MaiIconBadge(
                icon = MaiIcons.Domain.chat,
                tone = MaiIconBadgeTone.Domain(MaiDomain.Chat),
                size = MaiIconBadgeSize.Medium,
            )
            MaiIconBadge(
                icon = MaiIcons.Domain.memory,
                tone = MaiIconBadgeTone.Domain(MaiDomain.Memory),
                size = MaiIconBadgeSize.Large,
            )
            MaiIconBadge(
                icon = MaiIcons.Status.warning,
                tone = MaiIconBadgeTone.Status(MaiStatus.Warning),
                size = MaiIconBadgeSize.Medium,
            )
            MaiIconBadge(
                icon = MaiIcons.Domain.plugins,
                tone = MaiIconBadgeTone.Accent,
                size = MaiIconBadgeSize.Medium,
            )
        }
    }
}
