package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * 扁平胶囊筛选芯片：与带物理厚度的 [MaiFilterKeycap] 分层配合，适用于筛选抽屉、角色切换与流式多标签过滤。
 *
 * 选中态采用强调色纯底与高对比 [MaiTextTone.OnAccent] 文字；传入 [onClear] 时在右侧附加清除图标。
 *
 * @param label 显示文字。
 * @param selected 是否处于选中态。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param icon 可选前置图标。
 * @param onClear 可选清除图标动作；非空时在文字右侧绘制关闭图标。
 * @param clearContentDescription 清除图标的无障碍描述。
 * @param enabled 是否可点击。
 */
@Composable
public fun MaiFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: MaiIconRef? = null,
    onClear: (() -> Unit)? = null,
    clearContentDescription: String? = null,
    enabled: Boolean = true,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = if (tokens.texture == null) 1.dp else tokens.depth.lineWidth
    val backgroundColor: Color =
        when {
            !enabled -> MaiColor.surfaceSunken.copy(alpha = 0.5f)
            selected -> MaiColor.accent
            else -> MaiColor.surfaceSunken
        }
    val borderColor: Color =
        when {
            !enabled -> MaiColor.border.copy(alpha = 0.25f)
            selected -> MaiColor.accent
            else -> MaiColor.border.copy(alpha = 0.55f)
        }
    val textTone: MaiTextTone =
        when {
            !enabled -> MaiTextTone.Disabled
            selected -> MaiTextTone.OnAccent
            else -> MaiTextTone.Secondary
        }
    val iconTint: Color =
        when {
            !enabled -> MaiColor.contentDisabled
            selected -> MaiColor.onAccent
            else -> MaiColor.contentSecondary
        }
    Row(
        modifier =
            modifier
                .clip(MaiShape.pill)
                .background(backgroundColor)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.pill)
                .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .padding(
                        start = FILTER_CHIP_HORIZONTAL_PADDING,
                        top = FILTER_CHIP_VERTICAL_PADDING,
                        end = if (onClear == null) FILTER_CHIP_HORIZONTAL_PADDING else FILTER_CHIP_GAP,
                        bottom = FILTER_CHIP_VERTICAL_PADDING,
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FILTER_CHIP_GAP),
        ) {
            if (icon != null) {
                MaiIcon(
                    ref = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(MaiComponentMetrics.tagIconSize),
                )
            }
            MaiText(
                text = label,
                role = MaiTextRole.Caption,
                tone = textTone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClear != null) {
            Box(
                modifier =
                    Modifier
                        .clickable(enabled = enabled, role = Role.Button, onClick = onClear)
                        .padding(
                            start = 2.dp,
                            top = FILTER_CHIP_VERTICAL_PADDING,
                            end = FILTER_CHIP_CLEAR_END_PADDING,
                            bottom = FILTER_CHIP_VERTICAL_PADDING,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                MaiIcon(
                    ref = MaiIcons.Navigation.close,
                    contentDescription = clearContentDescription ?: label,
                    tint = iconTint,
                    modifier = Modifier.size(FILTER_CHIP_CLEAR_ICON_SIZE),
                )
            }
        }
    }
}

/**
 * 轻量圆点状态指示器，用于列表行与卡片角落的在线、运行态与未保存提示。
 *
 * @param color 圆点颜色。
 * @param modifier 修饰符。
 * @param contentDescription 可选无障碍说明。
 * @param pulsing 为 true 时附带柔和呼吸透明度脉冲（遵循系统减少动画设置）。
 * @param size 圆点直径，默认取 [MaiComponentMetrics.statusDotSize]。
 */
@Composable
public fun MaiStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    pulsing: Boolean = false,
    size: Dp = MaiComponentMetrics.statusDotSize,
) {
    val pulseAlpha: Float = rememberMaiPulseAlpha(active = pulsing)
    val dotModifier =
        if (contentDescription != null) {
            modifier
                .size(size)
                .semantics {
                    this.contentDescription = contentDescription
                }
        } else {
            modifier.size(size)
        }
    Canvas(modifier = dotModifier) {
        drawCircle(color = color.copy(alpha = color.alpha * pulseAlpha))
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
    pulsing: Boolean = false,
    size: Dp = MaiComponentMetrics.statusDotSize,
) {
    MaiStatusDot(
        color = status.statusAccentColor(),
        modifier = modifier,
        contentDescription = contentDescription,
        pulsing = pulsing,
        size = size,
    )
}

private val FILTER_CHIP_HORIZONTAL_PADDING: Dp = 10.dp
private val FILTER_CHIP_VERTICAL_PADDING: Dp = 5.dp
private val FILTER_CHIP_GAP: Dp = 5.dp
private val FILTER_CHIP_CLEAR_END_PADDING: Dp = 8.dp
private val FILTER_CHIP_CLEAR_ICON_SIZE: Dp = 12.dp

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
