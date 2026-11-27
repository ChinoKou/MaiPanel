package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 轻量标签的配色语义，用于计数、属性标注、状态说明与分类徽记。
 */
public sealed interface MaiTagTone {
    /** 中性键帽底色。 */
    public data object Neutral : MaiTagTone

    /** 置灰弱化底色，用于未启用能力等低对比展示。 */
    public data object Muted : MaiTagTone

    /** 品牌主强调色。 */
    public data object Accent : MaiTagTone

    /** 操作强调色。 */
    public data object PrimaryAction : MaiTagTone

    /** 按运行状态着色。 */
    public data class Status(
        public val status: MaiStatus,
    ) : MaiTagTone

    /** 按功能领域识别色着色。 */
    public data class Domain(
        public val domain: MaiDomain,
    ) : MaiTagTone
}

/**
 * 轻量信息标签：方圆角边界、低饱和底色与可选前置图标。
 *
 * 区别于大块强填充的状态胶囊，[MaiTag] 适合在卡片摘要行与列表中密集排列多个属性标签。
 */
@Composable
public fun MaiTag(
    text: String,
    modifier: Modifier = Modifier,
    tone: MaiTagTone = MaiTagTone.Neutral,
    icon: MaiIconRef? = null,
    leadingDotColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val palette = resolveTagPalette(tone)
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            modifier
                .heightIn(min = MaiComponentMetrics.tagMinHeight)
                .clip(MaiShape.pill)
                .background(palette.background)
                .border(width = lineWidth, color = palette.border, shape = MaiShape.pill)
                .padding(horizontal = MaiSpacing.inline, vertical = MaiComponentMetrics.tagVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        if (leading != null) {
            leading()
        } else if (leadingDotColor != null) {
            MaiStatusDot(color = leadingDotColor)
        } else if (icon != null) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = palette.foreground,
                modifier = Modifier.size(MaiComponentMetrics.tagIconSize),
            )
        }
        MaiColoredText(
            text = text,
            role = MaiTextRole.Caption,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 键值对规格标签：左侧显示柔和属性名，右侧以等宽或高亮字形显示数值。
 */
@Composable
public fun MaiKeyValueTag(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    tone: MaiTagTone = MaiTagTone.Neutral,
    monospacedValue: Boolean = true,
) {
    val palette = resolveTagPalette(tone)
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            modifier
                .heightIn(min = MaiComponentMetrics.tagMinHeight)
                .clip(MaiShape.pill)
                .background(palette.background)
                .border(width = lineWidth, color = palette.border, shape = MaiShape.pill)
                .padding(horizontal = MaiSpacing.inline, vertical = MaiComponentMetrics.tagVerticalPadding)
                .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
        Box(
            modifier =
                Modifier
                    .size(width = lineWidth, height = MaiComponentMetrics.tagIconSize)
                    .background(palette.border),
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
        MaiColoredText(
            text = value,
            role = if (monospacedValue) MaiTextRole.Number else MaiTextRole.Caption,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 轻量圆点状态指示器，用于列表行与卡片角落的在线、运行态提示。
 */
@Composable
public fun MaiStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val dotModifier =
        if (contentDescription != null) {
            modifier
                .size(MaiComponentMetrics.statusDotSize)
                .semantics { stateDescription = contentDescription }
        } else {
            modifier.size(MaiComponentMetrics.statusDotSize)
        }
    Canvas(modifier = dotModifier) {
        drawCircle(color = color)
    }
}

/**
 * 按 [MaiStatus] 着色的轻量圆点状态指示器。
 */
@Composable
public fun MaiStatusDot(
    status: MaiStatus,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    MaiStatusDot(
        color = status.statusAccentColor(),
        modifier = modifier,
        contentDescription = contentDescription,
    )
}

private data class TagPalette(
    val background: Color,
    val border: Color,
    val foreground: Color,
)

@Composable
private fun resolveTagPalette(tone: MaiTagTone): TagPalette {
    val lineColor = LocalMaiThemeTokens.current.color.border
    return when (tone) {
        MaiTagTone.Neutral -> {
            TagPalette(
                background = MaiColor.keycap,
                border = lineColor,
                foreground = MaiColor.contentSecondary,
            )
        }

        MaiTagTone.Muted -> {
            TagPalette(
                background = MaiColor.surfaceSunken,
                border = MaiColor.divider,
                foreground = MaiColor.contentDisabled,
            )
        }

        MaiTagTone.Accent -> {
            TagPalette(
                background = MaiColor.accent.copy(alpha = 0.14f),
                border = MaiColor.accent.copy(alpha = 0.35f),
                foreground = MaiColor.accentText,
            )
        }

        MaiTagTone.PrimaryAction -> {
            TagPalette(
                background = MaiColor.primaryAction.copy(alpha = 0.14f),
                border = MaiColor.primaryAction.copy(alpha = 0.35f),
                foreground = MaiColor.primaryAction,
            )
        }

        is MaiTagTone.Status -> {
            val baseColor = tone.status.statusAccentColor()
            if (tone.status == MaiStatus.Neutral) {
                TagPalette(
                    background = MaiColor.keycap,
                    border = lineColor,
                    foreground = MaiColor.contentSecondary,
                )
            } else {
                TagPalette(
                    background = baseColor.copy(alpha = 0.14f),
                    border = baseColor.copy(alpha = 0.36f),
                    foreground = tone.status.statusForegroundTextColor(),
                )
            }
        }

        is MaiTagTone.Domain -> {
            val domainColor = MaiColor.domain(tone.domain)
            TagPalette(
                background = domainColor.copy(alpha = 0.14f),
                border = domainColor.copy(alpha = 0.36f),
                foreground = domainColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@MaiPreviews
@Composable
private fun MaiTagPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiTag(text = "中性标签")
                MaiTag(text = "已连接", tone = MaiTagTone.Status(MaiStatus.Success), leadingDotColor = MaiColor.success)
                MaiTag(text = "待校验", tone = MaiTagTone.Status(MaiStatus.Warning), icon = MaiIcons.Status.warning)
                MaiTag(text = "异常", tone = MaiTagTone.Status(MaiStatus.Danger), icon = MaiIcons.Status.error)
                MaiTag(text = "记忆域", tone = MaiTagTone.Domain(MaiDomain.Memory), icon = MaiIcons.Domain.memory)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiKeyValueTag(label = "延迟", value = "24ms", tone = MaiTagTone.Accent)
                MaiKeyValueTag(label = "分区", value = "8 项")
            }
        }
    }
}
