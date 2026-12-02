package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.material.maiInsetOutline
import io.github.chinokou.maipanel.core.designsystem.material.resolveKeycapFaceTopInset
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import kotlinx.coroutines.isActive
import kotlin.math.max

/** 按钮的四种样式。 */
public enum class MaiButtonStyle {
    /** 主要操作：主操作底色。 */
    Primary,

    /** 次要操作：键帽底色。 */
    Secondary,

    /** 文字按钮，用于低强调操作。 */
    Text,

    /** 危险操作：危险底色，用于不可撤销的确认。 */
    Danger,
}

/** 按钮尺寸规范。 */
public enum class MaiButtonSize(
    public val minHeight: Dp,
) {
    /** 小号按钮（32dp），适用于行内操作、卡片头部等紧凑场景。 */
    Small(32.dp),

    /** 默认常规按钮（36dp），视觉比例协调。 */
    Medium(36.dp),

    /** 大号按钮（46dp），适用于主要流程大动作。 */
    Large(46.dp),
}

/**
 * 按钮（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 主要、次要与危险样式自绘键帽：底座厚度取自 token，按下时底座收到按下厚度、内容下移；文字样式
 * 取排版令牌。触摸目标通过 minimumInteractiveComponentSize 保证；加载中禁用点击并显示进度指示。
 *
 * @param text 按钮文字。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param style 按钮样式。
 * @param size 按钮尺寸规格，默认 Medium。
 * @param enabled 是否可用。
 * @param loading 是否处于加载状态。
 */
@Composable
public fun MaiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: MaiButtonStyle = MaiButtonStyle.Primary,
    size: MaiButtonSize = MaiButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: MaiIconRef? = null,
) {
    val active: Boolean = enabled && !loading
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val touchContainerModifier: Modifier =
        modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
    if (style == MaiButtonStyle.Text) {
        val textColor: Color = if (active) MaiColor.accentText else MaiColor.contentDisabled
        val verticalPadding: Dp =
            when (size) {
                MaiButtonSize.Small -> 2.dp
                MaiButtonSize.Medium -> 4.dp
                MaiButtonSize.Large -> MaiSpacing.field
            }
        MinTouchContainer(modifier = touchContainerModifier) {
            Row(
                modifier =
                    Modifier
                        .heightIn(min = size.minHeight)
                        .clip(MaiShape.surface(MaiSurfaceKind.Keycap))
                        .then(
                            if (active) {
                                Modifier.indication(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                )
                            } else {
                                Modifier
                            },
                        ).padding(horizontal = MaiSpacing.inline, vertical = verticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                ButtonLabel(text = text, color = textColor, loading = loading, icon = icon)
            }
        }
        return
    }
    val tokens = LocalMaiThemeTokens.current
    val fill: Color = buttonFillColor(style = style)
    val side: Color = buttonSideColor(style = style)
    val onFill: Color = buttonOnFillColor(style = style)
    val keycapPadding: PaddingValues =
        when (size) {
            MaiButtonSize.Small -> PaddingValues(horizontal = MaiSpacing.inline, vertical = 2.dp)
            MaiButtonSize.Medium -> PaddingValues(horizontal = MaiSpacing.card, vertical = 4.dp)
            MaiButtonSize.Large -> PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline)
        }
    val secondaryOutline: Modifier =
        if (style == MaiButtonStyle.Secondary && tokens.texture == null) {
            Modifier.maiInsetOutline(
                width = tokens.depth.lineWidth,
                color =
                    MaiColor.border.copy(
                        alpha = if (active) SECONDARY_OUTLINE_ALPHA else DISABLED_OUTLINE_ALPHA,
                    ),
                shape = MaiShape.surface(MaiSurfaceKind.Keycap),
            )
        } else {
            Modifier
        }
    MinTouchContainer(modifier = touchContainerModifier) {
        MaiSurfaceStyled(
            kind = MaiSurfaceKind.Keycap,
            modifier = Modifier.heightIn(min = size.minHeight).then(secondaryOutline),
            onClick = null,
            enabled = active,
            interactionSource = interactionSource,
            interactive = active,
            showIndication = active,
            fillColor = if (active) fill else fill.copy(alpha = DISABLED_ALPHA),
            sideColor = if (active) side else side.copy(alpha = DISABLED_ALPHA),
            contentPadding = keycapPadding,
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                ButtonLabel(
                    text = text,
                    color = if (active) onFill else MaiColor.contentDisabled,
                    loading = loading,
                    icon = icon,
                )
            }
        }
    }
}

/**
 * 图标按钮。
 *
 * 与 [MaiButton] 共用同一套最小触摸容器与键帽/轻量外观：外部交互区满足 48dp 无障碍要求，
 * 可视按键保持 [size] 规定的正方形与成比例的图标边长。
 *
 * @param icon 图标。
 * @param contentDescription 内容描述，必填。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param size 按钮尺寸规格，默认 Medium。
 * @param enabled 是否可用。
 * @param style 图标按钮样式；[MaiButtonStyle.Text] 用于卡片或行内的无底框轻量操作。
 * @param tint 可选图标着色覆盖；为空时按 [style] 与 [enabled] 取默认色。
 * @param showBadgeDot 为 true 时在按钮右上角叠加小号激活圆点（常用于标识筛选器已激活）。
 */
@Composable
public fun MaiIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: MaiButtonSize = MaiButtonSize.Medium,
    enabled: Boolean = true,
    style: MaiButtonStyle = MaiButtonStyle.Secondary,
    tint: Color? = null,
    showBadgeDot: Boolean = false,
) {
    MaiIconButtonCore(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
        style = style,
        tint = tint,
        showBadgeDot = showBadgeDot,
        iconRotationDegrees = 0f,
    )
}

@Composable
private fun MaiIconButtonCore(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier,
    size: MaiButtonSize,
    enabled: Boolean,
    style: MaiButtonStyle,
    tint: Color?,
    showBadgeDot: Boolean,
    iconRotationDegrees: Float,
) {
    val iconSize: Dp =
        when (size) {
            MaiButtonSize.Small -> ICON_SIZE_SMALL
            MaiButtonSize.Medium -> ICON_SIZE_MEDIUM
            MaiButtonSize.Large -> ICON_SIZE_LARGE
        }
    val iconModifier: Modifier =
        if (iconRotationDegrees != 0f) {
            Modifier.size(iconSize).graphicsLayer { rotationZ = iconRotationDegrees }
        } else {
            Modifier.size(iconSize)
        }
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val touchContainerModifier: Modifier =
        modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
    if (style == MaiButtonStyle.Text) {
        val iconColor: Color =
            if (enabled) {
                tint ?: MaiColor.contentSecondary
            } else {
                MaiColor.contentDisabled
            }
        MinTouchContainer(modifier = touchContainerModifier) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier =
                        Modifier
                            .size(size.minHeight)
                            .clip(MaiShape.pill)
                            .then(
                                if (enabled) {
                                    Modifier.indication(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiIcon(
                        ref = icon,
                        contentDescription = contentDescription,
                        tint = iconColor,
                        modifier = iconModifier,
                    )
                }
                if (showBadgeDot) {
                    IconButtonBadgeDot(
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp),
                    )
                }
            }
        }
        return
    }
    val tokens = LocalMaiThemeTokens.current
    val fill: Color = buttonFillColor(style = style)
    val side: Color = buttonSideColor(style = style)
    val onFill: Color = buttonOnFillColor(style = style)
    val iconColor: Color = if (enabled) tint ?: onFill else MaiColor.contentDisabled
    val outlineModifier: Modifier =
        if (style == MaiButtonStyle.Secondary && tokens.texture == null) {
            Modifier.maiInsetOutline(
                width = tokens.depth.lineWidth,
                color =
                    MaiColor.border.copy(
                        alpha = if (enabled) SECONDARY_OUTLINE_ALPHA else DISABLED_OUTLINE_ALPHA,
                    ),
                shape = MaiShape.surface(MaiSurfaceKind.Keycap),
            )
        } else {
            Modifier
        }
    val iconTopInset: Dp =
        resolveKeycapFaceTopInset(hasTexture = tokens.texture != null, lineWidth = tokens.depth.lineWidth)
    MinTouchContainer(modifier = touchContainerModifier) {
        Box(contentAlignment = Alignment.Center) {
            MaiSurfaceStyled(
                kind = MaiSurfaceKind.Keycap,
                modifier = Modifier.size(size.minHeight).then(outlineModifier),
                onClick = null,
                enabled = enabled,
                interactionSource = interactionSource,
                interactive = enabled,
                showIndication = enabled,
                fillColor = if (enabled) fill else fill.copy(alpha = DISABLED_ALPHA),
                sideColor = if (enabled) side else side.copy(alpha = DISABLED_ALPHA),
                contentPadding = PaddingValues(top = iconTopInset),
                contentAlignment = Alignment.Center,
            ) {
                MaiIcon(
                    ref = icon,
                    contentDescription = contentDescription,
                    tint = iconColor,
                    modifier = iconModifier,
                )
            }
            if (showBadgeDot) {
                IconButtonBadgeDot(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-2).dp, y = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun IconButtonBadgeDot(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .size(ICON_BUTTON_BADGE_DOT_SIZE)
                .clip(MaiShape.pill)
                .background(MaiColor.primaryAction)
                .border(width = 1.dp, color = MaiColor.surface, shape = MaiShape.pill),
    )
}

/**
 * 带平滑整圈归零旋转动效的顶栏刷新图标按钮。
 *
 * [refreshing] 为 true 时线性持续旋转；结束后补齐当前剩余角度平滑归零，系统开启减少动画时保持静态。
 */
@Composable
public fun MaiRefreshIconButton(
    refreshing: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: MaiButtonSize = MaiButtonSize.Medium,
    enabled: Boolean = true,
    style: MaiButtonStyle = MaiButtonStyle.Secondary,
    tint: Color? = null,
) {
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(refreshing, reduceMotion) {
        if (reduceMotion) {
            rotation.snapTo(0f)
        } else if (refreshing) {
            while (isActive) {
                rotation.snapTo(0f)
                rotation.animateTo(
                    targetValue = REFRESH_FULL_TURN_DEGREES,
                    animationSpec = tween(durationMillis = REFRESH_SPIN_DURATION_MS, easing = LinearEasing),
                )
            }
        } else if (rotation.value > 0f && rotation.value < REFRESH_FULL_TURN_DEGREES) {
            rotation.animateTo(
                targetValue = REFRESH_FULL_TURN_DEGREES,
                animationSpec = tween(durationMillis = REFRESH_SETTLE_DURATION_MS, easing = FastOutSlowInEasing),
            )
            rotation.snapTo(0f)
        } else {
            rotation.snapTo(0f)
        }
    }
    MaiIconButtonCore(
        icon = MaiIcons.Action.refresh,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled && !refreshing,
        style = style,
        tint = tint,
        showBadgeDot = false,
        iconRotationDegrees = rotation.value,
    )
}

/**
 * 保持外部最小触摸约束而把可视组件居中放置的容器：透传调用方的固定宽度要求，解除最小高度对
 * 内部小尺寸按钮的拉伸，从而既保留 48dp 无障碍点击范围又不把视觉按键撑成大块。
 */
@Composable
private fun MinTouchContainer(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val childConstraints =
            constraints.copy(
                minWidth = if (constraints.hasFixedWidth) constraints.minWidth else 0,
                minHeight = if (constraints.hasFixedHeight) constraints.minHeight else 0,
            )
        val placeable = measurables.first().measure(childConstraints)
        val width: Int = max(placeable.width, constraints.minWidth)
        val height: Int = max(placeable.height, constraints.minHeight)
        layout(width, height) {
            placeable.placeRelative(
                x = (width - placeable.width) / 2,
                y = (height - placeable.height) / 2,
            )
        }
    }
}

@Composable
private fun buttonFillColor(style: MaiButtonStyle): Color =
    when (style) {
        MaiButtonStyle.Primary -> MaiColor.primaryAction
        MaiButtonStyle.Secondary -> MaiColor.keycap
        MaiButtonStyle.Danger -> MaiColor.danger
        MaiButtonStyle.Text -> LocalMaiThemeTokens.current.color.keycap
    }

@Composable
private fun buttonSideColor(style: MaiButtonStyle): Color =
    when (style) {
        MaiButtonStyle.Primary -> MaiColor.primaryActionSide
        MaiButtonStyle.Secondary -> MaiColor.keycapSide
        MaiButtonStyle.Danger -> MaiColor.dangerSide
        MaiButtonStyle.Text -> LocalMaiThemeTokens.current.color.keycapSide
    }

@Composable
private fun buttonOnFillColor(style: MaiButtonStyle): Color =
    when (style) {
        MaiButtonStyle.Primary -> MaiColor.onPrimaryAction
        MaiButtonStyle.Secondary -> MaiColor.content
        MaiButtonStyle.Danger -> MaiColor.onDanger
        MaiButtonStyle.Text -> MaiColor.content
    }

@Composable
private fun ButtonLabel(
    text: String,
    color: Color,
    loading: Boolean,
    icon: MaiIconRef? = null,
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(MaiComponentMetrics.buttonProgressSize),
            color = color,
            strokeWidth = MaiComponentMetrics.buttonProgressStroke,
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
    } else if (icon != null) {
        MaiIcon(
            ref = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
    }
    Text(
        text = text,
        style = MaiTypography.label.copy(color = color),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 不可用按钮的底色不透明度。 */
private const val DISABLED_ALPHA: Float = 0.38f

/** 次要操作按钮在平面主题下的外沿描边不透明度。 */
private const val SECONDARY_OUTLINE_ALPHA: Float = 0.50f

/** 不可用次要操作按钮的外沿描边不透明度。 */
private const val DISABLED_OUTLINE_ALPHA: Float = 0.20f

/** 小号图标按钮内置矢量边长。 */
private val ICON_SIZE_SMALL: Dp = 16.dp

/** 中号图标按钮内置矢量边长。 */
private val ICON_SIZE_MEDIUM: Dp = 18.dp

/** 大号图标按钮内置矢量边长。 */
private val ICON_SIZE_LARGE: Dp = 22.dp

/** 图标按钮激活指示圆点直径。 */
private val ICON_BUTTON_BADGE_DOT_SIZE: Dp = 7.dp

private const val REFRESH_FULL_TURN_DEGREES: Float = 360f
private const val REFRESH_SPIN_DURATION_MS: Int = 800
private const val REFRESH_SETTLE_DURATION_MS: Int = 250

/** 行内微操作按钮的可点击无障碍最小边长，取自 [MaiSize.touchTarget]。 */
private val INLINE_TOUCH_TARGET: Dp = MaiSize.touchTarget

/**
 * 行内轻巧微图标按钮：可视区域保持 [visualSize] 正方形或圆形（内嵌 [iconSize] 比例图标），
 * 点击节点通过居中拓展热区保留 48dp 触摸目标而不把所属标签或列表行拉高。
 *
 * @param icon 图标。
 * @param contentDescription 内容描述，必填。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param visualSize 视觉高亮容器边长。
 * @param iconSize 内部图标绘制边长。
 * @param tint 图标着色；为空时使用次要内容色。
 */
@Composable
public fun MaiInlineIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    visualSize: Dp = 22.dp,
    iconSize: Dp = 12.dp,
    tint: Color = MaiColor.contentSecondary,
) {
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val iconColor: Color = if (enabled) tint else MaiColor.contentDisabled
    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier =
                    Modifier
                        .size(INLINE_TOUCH_TARGET)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = onClick,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(visualSize)
                            .clip(MaiShape.pill)
                            .background(
                                MaiColor.surfaceSunken.copy(
                                    alpha =
                                        if (enabled) {
                                            INLINE_BADGE_ALPHA
                                        } else {
                                            DISABLED_ALPHA *
                                                INLINE_BADGE_ALPHA
                                        },
                                ),
                            ).then(
                                if (enabled) {
                                    Modifier.indication(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiIcon(
                        ref = icon,
                        contentDescription = contentDescription,
                        tint = iconColor,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val slotPx: Int = visualSize.roundToPx()
        val touchPx: Int = INLINE_TOUCH_TARGET.roundToPx()
        val childConstraints =
            constraints.copy(
                minWidth = touchPx,
                maxWidth = touchPx,
                minHeight = touchPx,
                maxHeight = touchPx,
            )
        val placeable = measurables.first().measure(childConstraints)
        layout(slotPx, slotPx) {
            placeable.placeRelative(
                x = (slotPx - placeable.width) / 2,
                y = (slotPx - placeable.height) / 2,
            )
        }
    }
}

/** 行内微操作按钮底层柔和高亮的不透明度。 */
private const val INLINE_BADGE_ALPHA: Float = 0.55f

@MaiPreviews
@Composable
private fun MaiButtonPreview() {
    MaiPreviewSurface {
        MaiButton(text = "保存", onClick = {})
        MaiButton(text = "取消", onClick = {}, style = MaiButtonStyle.Secondary)
        MaiButton(text = "删除", onClick = {}, style = MaiButtonStyle.Danger)
        MaiButton(text = "查看详情", onClick = {}, style = MaiButtonStyle.Text)
        MaiButton(text = "保存中", onClick = {}, loading = true)
        MaiButton(text = "不可用", onClick = {}, enabled = false)
    }
}

@MaiPreviews
@Composable
private fun MaiIconButtonPreview() {
    MaiPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiIconButton(icon = MaiIcons.Action.add, contentDescription = "添加", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.edit, contentDescription = "编辑", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.delete, contentDescription = "删除", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.refresh, contentDescription = "刷新", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.save, contentDescription = "保存", onClick = {}, enabled = false)
        }
    }
}
