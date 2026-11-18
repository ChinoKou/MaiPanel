package io.github.chinokou.maipanel.feature.config.ui.model

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.modelmanager.R

/** 卡片或内嵌子卡片的边缘高亮状态，按测试进行、未保存改动与最近测试结果优先级展示。 */
internal enum class ModelCardHighlight {
    None,
    Testing,
    Modified,
    TestPassed,
    TestFailed,
}

/** 根据状态解析得到的边框颜色、线宽与浅底染色。 */
internal data class CardHighlightStyle(
    val borderColor: Color?,
    val borderWidth: Dp,
    val tintColor: Color,
)

@Composable
internal fun rememberModelPulseAlpha(active: Boolean): Float {
    if (!active) {
        return 1f
    }
    val transition = rememberInfiniteTransition(label = "modelCardPulse")
    val alpha: Float by
        transition.animateFloat(
            initialValue = PULSE_MIN_ALPHA,
            targetValue = PULSE_MAX_ALPHA,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = PULSE_DURATION_MS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "modelCardPulseAlpha",
        )
    return alpha
}

@Composable
internal fun rememberCardHighlightStyle(highlight: ModelCardHighlight): CardHighlightStyle {
    val pulsing: Boolean =
        highlight == ModelCardHighlight.Testing || highlight == ModelCardHighlight.Modified
    val pulseAlpha: Float = rememberModelPulseAlpha(active = pulsing)
    return when (highlight) {
        ModelCardHighlight.Testing -> {
            CardHighlightStyle(
                borderColor = MaiColor.info.copy(alpha = pulseAlpha),
                borderWidth = HIGHLIGHT_BORDER_WIDTH,
                tintColor = MaiColor.info.copy(alpha = ANIMATED_TINT_ALPHA * pulseAlpha),
            )
        }

        ModelCardHighlight.Modified -> {
            CardHighlightStyle(
                borderColor = MaiColor.warning.copy(alpha = pulseAlpha),
                borderWidth = HIGHLIGHT_BORDER_WIDTH,
                tintColor = MaiColor.warning.copy(alpha = ANIMATED_TINT_ALPHA * pulseAlpha),
            )
        }

        ModelCardHighlight.TestPassed -> {
            CardHighlightStyle(
                borderColor = MaiColor.success.copy(alpha = STATIC_BORDER_ALPHA),
                borderWidth = STATIC_BORDER_WIDTH,
                tintColor = MaiColor.success.copy(alpha = STATIC_TINT_ALPHA),
            )
        }

        ModelCardHighlight.TestFailed -> {
            CardHighlightStyle(
                borderColor = MaiColor.danger.copy(alpha = STATIC_BORDER_ALPHA),
                borderWidth = STATIC_BORDER_WIDTH,
                tintColor = MaiColor.danger.copy(alpha = STATIC_TINT_ALPHA),
            )
        }

        ModelCardHighlight.None -> {
            CardHighlightStyle(
                borderColor = null,
                borderWidth = 0.dp,
                tintColor = Color.Transparent,
            )
        }
    }
}

/** 为外层面板卡片应用边缘高亮描边；无高亮时不附加边框。 */
@Composable
internal fun Modifier.panelHighlightBorder(highlight: ModelCardHighlight): Modifier {
    val style: CardHighlightStyle = rememberCardHighlightStyle(highlight)
    val borderColor: Color = style.borderColor ?: return this
    return this.border(width = style.borderWidth, color = borderColor, shape = MaiShape.card)
}

/** 厂商卡片与联网服务卡片内部使用的子卡片容器，支持草稿修改与测试状态边缘反馈。 */
@Composable
internal fun RecessedSubCard(
    highlight: ModelCardHighlight,
    modifier: Modifier = Modifier,
    surfaceColor: Color = MaiColor.surfaceSunken,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
    content: @Composable ColumnScope.() -> Unit,
) {
    val style: CardHighlightStyle = rememberCardHighlightStyle(highlight)
    val borderColor: Color = style.borderColor ?: MaiColor.border.copy(alpha = DEFAULT_SUBCARD_BORDER_ALPHA)
    val borderWidth: Dp = if (style.borderColor != null) style.borderWidth else DEFAULT_SUBCARD_BORDER_WIDTH

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(surfaceColor)
                .background(style.tintColor)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.field)
                .padding(contentPadding),
        content = content,
    )
}

@Composable
private fun Modifier.compactActionChrome(
    enabled: Boolean,
    onClick: () -> Unit,
): Modifier {
    val alphaFactor: Float = if (enabled) 1f else COMPACT_ACTION_DISABLED_FACTOR
    return this
        .clip(MaiShape.field)
        .background(MaiColor.surface.copy(alpha = COMPACT_ACTION_FILL_ALPHA * alphaFactor))
        .border(
            width = COMPACT_ACTION_BORDER_WIDTH,
            color = MaiColor.border.copy(alpha = COMPACT_ACTION_BORDER_ALPHA * alphaFactor),
            shape = MaiShape.field,
        ).clickable(
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
}

/** 列表折叠区内部顶部的等宽矮新增按钮，用于模型列表、联网服务与价格时段等内嵌新增入口。 */
@Composable
internal fun LibraryListAddButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(LIST_ADD_BUTTON_HEIGHT)
                .compactActionChrome(enabled = enabled, onClick = onClick)
                .padding(horizontal = MaiSpacing.field),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2, Alignment.CenterHorizontally),
    ) {
        MaiIcon(
            ref = MaiIcons.Action.add,
            contentDescription = null,
            tint = if (enabled) MaiColor.accentText else MaiColor.contentDisabled,
            modifier = Modifier.size(COMPACT_ICON_SIZE),
        )
        MaiText(
            text = text,
            role = MaiTextRole.Label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 紧贴条目右侧的方圆角快捷图标操作按钮，保持行内紧凑间距与明确可点击轮廓。 */
@Composable
internal fun CompactActionIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color = MaiColor.contentSecondary,
) {
    Box(
        modifier =
            modifier
                .size(COMPACT_ACTION_SIZE)
                .semantics { this.contentDescription = contentDescription }
                .compactActionChrome(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            val spinTransition = rememberInfiniteTransition(label = "compactActionSpin")
            val spinDegrees: Float by
                spinTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = FULL_TURN_DEGREES,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = SPIN_DURATION_MS, easing = LinearEasing),
                        ),
                    label = "compactActionSpinDegrees",
                )
            MaiIcon(
                ref = MaiIcons.Status.loading,
                contentDescription = null,
                tint = MaiColor.info,
                modifier =
                    Modifier
                        .size(COMPACT_ICON_SIZE)
                        .graphicsLayer { rotationZ = spinDegrees },
            )
        } else {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = if (enabled) tint else MaiColor.contentDisabled,
                modifier = Modifier.size(COMPACT_ICON_SIZE),
            )
        }
    }
}

/** 卡片下方展示的分配状态胶囊：前缀状态动画配自定义或默认“已分配 / 未分配”短文案。 */
@Composable
internal fun ModelAllocationTag(
    assigned: Boolean,
    modifier: Modifier = Modifier,
    assignedText: String = stringResource(R.string.config_model_model_assigned),
    unassignedText: String = stringResource(R.string.config_model_model_unassigned),
    assignedAccessibilityText: String = stringResource(R.string.config_model_used_badge),
    unassignedAccessibilityText: String = stringResource(R.string.config_model_unused_badge),
) {
    val label: String = if (assigned) assignedText else unassignedText
    val accessibilityText: String = if (assigned) assignedAccessibilityText else unassignedAccessibilityText
    MaiTag(
        text = label,
        tone = MaiTagTone.Status(if (assigned) MaiStatus.Success else MaiStatus.Neutral),
        modifier = modifier.semantics { contentDescription = accessibilityText },
        leading = {
            StatusIndicatorLed(
                active = assigned,
                activeColor = MaiColor.success,
            )
        },
    )
}

/** 模型卡片下方展示的视觉能力胶囊：启用时显示绿色呼吸圆点，未启用时使用灰底灰字配斜杠闭眼图标。 */
@Composable
internal fun ModelVisionTag(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val label: String = stringResource(R.string.config_model_vision_tag)
    val accessibilityText: String =
        stringResource(
            if (enabled) R.string.config_model_visual_enabled else R.string.config_model_visual_disabled,
        )
    if (enabled) {
        MaiTag(
            text = label,
            tone = MaiTagTone.Status(MaiStatus.Success),
            modifier = modifier.semantics { contentDescription = accessibilityText },
            leading = {
                StatusIndicatorLed(
                    active = true,
                    activeColor = MaiColor.success,
                )
            },
        )
    } else {
        MaiTag(
            text = label,
            tone = MaiTagTone.Muted,
            icon = MaiIcons.Action.hide,
            modifier = modifier.semantics { contentDescription = accessibilityText },
        )
    }
}

/** 模型卡片下方展示的价格胶囊：有效单价按左输入右输出紧凑显示，未配置时显示灰色占位胶囊。 */
@Composable
internal fun ModelPriceTag(
    priceIn: Double?,
    priceOut: Double?,
    modifier: Modifier = Modifier,
) {
    val hasConfiguredPrice: Boolean =
        priceIn != null && priceOut != null && (priceIn > 0.0 || priceOut > 0.0)
    if (hasConfiguredPrice) {
        MaiTag(
            text =
                stringResource(
                    R.string.config_model_price_tag,
                    formatCompactPriceValue(checkNotNull(priceIn)),
                    formatCompactPriceValue(checkNotNull(priceOut)),
                ),
            tone = MaiTagTone.Neutral,
            modifier = modifier,
        )
    } else {
        MaiTag(
            text = stringResource(R.string.config_model_price_unconfigured),
            tone = MaiTagTone.Muted,
            modifier = modifier,
        )
    }
}

internal fun formatCompactPriceValue(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        value.toString()
    }

@Composable
private fun StatusIndicatorLed(
    active: Boolean,
    activeColor: Color,
) {
    val transition = rememberInfiniteTransition(label = "tagStatusLed")
    val pulseFraction: Float by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = LED_BREATH_DURATION_MS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "tagStatusLedFraction",
        )
    Box(
        modifier = Modifier.size(LED_FRAME_SIZE),
        contentAlignment = Alignment.Center,
    ) {
        if (active) {
            val haloScale: Float = LED_HALO_MIN_SCALE + (LED_HALO_MAX_SCALE - LED_HALO_MIN_SCALE) * pulseFraction
            val haloAlpha: Float = LED_HALO_MIN_ALPHA + (LED_HALO_MAX_ALPHA - LED_HALO_MIN_ALPHA) * pulseFraction
            Box(
                modifier =
                    Modifier
                        .size(LED_FRAME_SIZE)
                        .graphicsLayer {
                            scaleX = haloScale
                            scaleY = haloScale
                        }.clip(MaiShape.pill)
                        .background(activeColor.copy(alpha = haloAlpha)),
            )
            Box(
                modifier =
                    Modifier
                        .size(LED_CORE_SIZE)
                        .clip(MaiShape.pill)
                        .background(activeColor),
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .size(LED_CORE_SIZE)
                        .clip(MaiShape.pill)
                        .border(
                            width = UNUSED_RING_WIDTH,
                            color = MaiColor.contentSecondary.copy(alpha = UNUSED_RING_ALPHA),
                            shape = MaiShape.pill,
                        ),
            )
        }
    }
}

private const val PULSE_MIN_ALPHA: Float = 0.35f
private const val PULSE_MAX_ALPHA: Float = 1.0f
private const val PULSE_DURATION_MS: Int = 950
private const val ANIMATED_TINT_ALPHA: Float = 0.06f
private const val STATIC_BORDER_ALPHA: Float = 0.85f
private const val STATIC_TINT_ALPHA: Float = 0.03f
private const val DEFAULT_SUBCARD_BORDER_ALPHA: Float = 0.55f
private const val COMPACT_ACTION_FILL_ALPHA: Float = 0.78f
private const val COMPACT_ACTION_BORDER_ALPHA: Float = 0.45f
private const val COMPACT_ACTION_DISABLED_FACTOR: Float = 0.45f
private const val UNUSED_RING_ALPHA: Float = 0.45f

private val HIGHLIGHT_BORDER_WIDTH: Dp = 1.5.dp
private val STATIC_BORDER_WIDTH: Dp = 1.25.dp
private val DEFAULT_SUBCARD_BORDER_WIDTH: Dp = 0.75.dp
private val COMPACT_ACTION_BORDER_WIDTH: Dp = 0.75.dp
private val COMPACT_ACTION_SIZE: Dp = 30.dp
private val LIST_ADD_BUTTON_HEIGHT: Dp = 34.dp
private val COMPACT_ICON_SIZE: Dp = 15.dp
private val UNUSED_RING_WIDTH: Dp = 1.5.dp

private const val FULL_TURN_DEGREES: Float = 360f
private const val SPIN_DURATION_MS: Int = 900
private const val LED_BREATH_DURATION_MS: Int = 1400
private const val LED_HALO_MIN_SCALE: Float = 0.82f
private const val LED_HALO_MAX_SCALE: Float = 1.15f
private const val LED_HALO_MIN_ALPHA: Float = 0.16f
private const val LED_HALO_MAX_ALPHA: Float = 0.42f
private val LED_FRAME_SIZE: Dp = 12.dp
private val LED_CORE_SIZE: Dp = 6.5.dp
