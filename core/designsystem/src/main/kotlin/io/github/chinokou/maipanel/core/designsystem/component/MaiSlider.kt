package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.abs

/**
 * 滑块：容器、标题、等宽数值胶囊、微调步进器与主题适配轨道（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 平面主题渲染光滑圆角胶囊轨道与带环正圆滑块；千禧纹理主题渲染带结构线槽位的方角推子。
 * 当前值以 `stateDescription` 表达，读屏软件不必拖动轨道也能读出数值；[steps] 是轨道两端之间的
 * 停顿数，0 表示连续取值。
 *
 * @param value 当前值。
 * @param onValueChange 值变化回调。
 * @param range 取值区间。
 * @param steps 两端之间的停顿数。
 * @param label 标签。
 * @param valueText 当前值的显示文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param minLabel 轨道左端可选范围文字。
 * @param maxLabel 轨道右端可选范围文字。
 * @param framed 为 true 时绘制独立下沉边框容器；为 false 时省略独立外框以便多个滑块共用同一容器。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun MaiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minLabel: String? = null,
    maxLabel: String? = null,
    framed: Boolean = true,
) {
    val safeSteps: Int = steps.coerceAtLeast(0)
    val clampedValue: Float = value.coerceIn(range.start, range.endInclusive)
    val sliderState: SliderState =
        remember(range, safeSteps) {
            SliderState(
                value = clampedValue,
                steps = safeSteps,
                trackRange = range,
            )
        }
    LaunchedEffect(clampedValue, sliderState) {
        if (abs(sliderState.value - clampedValue) > STEP_EPSILON) {
            sliderState.value = clampedValue
        }
    }

    val tokens = LocalMaiThemeTokens.current
    val isFlatTheme: Boolean = tokens.texture == null
    val containerBorderWidth: Dp = if (isFlatTheme) 1.dp else tokens.depth.lineWidth
    val containerBorderColor: Color =
        if (isFlatTheme) {
            MaiColor.border.copy(alpha = SLIDER_CONTAINER_BORDER_ALPHA)
        } else {
            MaiColor.border
        }
    val stepDelta: Float? =
        if (safeSteps > 0 && range.endInclusive > range.start) {
            (range.endInclusive - range.start) / (safeSteps + 1)
        } else {
            null
        }

    val containerModifier: Modifier =
        if (framed) {
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken.copy(alpha = SLIDER_CONTAINER_BG_ALPHA))
                .border(width = containerBorderWidth, color = containerBorderColor, shape = MaiShape.field)
                .padding(horizontal = MaiSpacing.field, vertical = SLIDER_CONTAINER_VERTICAL_PADDING)
        } else {
            modifier
                .fillMaxWidth()
                .padding(vertical = SLIDER_FRAMELESS_VERTICAL_PADDING)
        }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(SLIDER_CONTENT_GAP),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = label,
                role = MaiTextRole.Label,
                tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(STEPPER_GAP),
            ) {
                if (stepDelta != null) {
                    SliderStepButton(
                        isIncrement = false,
                        enabled = enabled && clampedValue > range.start + STEP_EPSILON,
                        contentDescription = stringResource(R.string.mai_slider_decrease, label),
                        onClick = {
                            val next: Float = (clampedValue - stepDelta).coerceIn(range.start, range.endInclusive)
                            sliderState.value = next
                            onValueChange(next)
                        },
                    )
                }
                SliderValueBadge(text = valueText, enabled = enabled, isFlatTheme = isFlatTheme)
                if (stepDelta != null) {
                    SliderStepButton(
                        isIncrement = true,
                        enabled = enabled && clampedValue < range.endInclusive - STEP_EPSILON,
                        contentDescription = stringResource(R.string.mai_slider_increase, label),
                        onClick = {
                            val next: Float = (clampedValue + stepDelta).coerceIn(range.start, range.endInclusive)
                            sliderState.value = next
                            onValueChange(next)
                        },
                    )
                }
            }
        }

        Slider(
            state = sliderState,
            onValueChange = onValueChange,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(SLIDER_TRACK_TOUCH_HEIGHT)
                    .semantics { stateDescription = valueText },
            enabled = enabled,
            colors = SliderDefaults.colors(),
            thumb = { SliderThumb(enabled = enabled, isFlatTheme = isFlatTheme) },
            track = { state ->
                SliderTrack(
                    state = state,
                    enabled = enabled,
                    steps = safeSteps,
                    isFlatTheme = isFlatTheme,
                )
            },
        )

        if (!minLabel.isNullOrBlank() || !maxLabel.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.inline / 2),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(
                    text = minLabel.orEmpty(),
                    role = MaiTextRole.Caption,
                    tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                )
                MaiText(
                    text = maxLabel.orEmpty(),
                    role = MaiTextRole.Caption,
                    tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                )
            }
        }
    }
}

/** 标题栏右侧等宽数值显示徽标。 */
@Composable
private fun SliderValueBadge(
    text: String,
    enabled: Boolean,
    isFlatTheme: Boolean,
) {
    val badgeShape: Shape = if (isFlatTheme) MaiShape.pill else MaiShape.field
    val bgColor: Color =
        if (enabled) {
            MaiColor.accent.copy(alpha = BADGE_BG_ALPHA)
        } else {
            MaiColor.divider.copy(alpha = BADGE_BG_ALPHA)
        }
    val borderColor: Color =
        if (enabled) {
            MaiColor.accent.copy(alpha = BADGE_BORDER_ALPHA)
        } else {
            MaiColor.border.copy(alpha = SLIDER_CONTAINER_BORDER_ALPHA)
        }
    Box(
        modifier =
            Modifier
                .widthIn(min = BADGE_MIN_WIDTH, max = BADGE_MAX_WIDTH)
                .background(color = bgColor, shape = badgeShape)
                .border(width = 1.dp, color = borderColor, shape = badgeShape)
                .padding(horizontal = BADGE_HORIZONTAL_PADDING, vertical = BADGE_VERTICAL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        MaiColoredText(
            text = text,
            role = MaiTextRole.Number,
            color = if (enabled) MaiColor.accentText else MaiColor.contentDisabled,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 步进微调按钮：自绘加减矢量线条，保持视觉紧凑且清晰可点击。 */
@Composable
private fun SliderStepButton(
    isIncrement: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val tokens = LocalMaiThemeTokens.current
    val shape: Shape = if (tokens.texture == null) CircleShape else MaiShape.field
    val strokeColor: Color = if (enabled) MaiColor.content else MaiColor.contentDisabled
    val bgColor: Color = MaiColor.surface.copy(alpha = if (enabled) 1f else DISABLED_SURFACE_ALPHA)
    val borderColor: Color = MaiColor.border.copy(alpha = if (enabled) STEPPER_BORDER_ALPHA else STEPPER_DISABLED_BORDER_ALPHA)
    Box(
        modifier =
            Modifier
                .size(STEPPER_BUTTON_SIZE)
                .clip(shape)
                .background(bgColor)
                .border(width = 1.dp, color = borderColor, shape = shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(STEPPER_GLYPH_SIZE)) {
            val strokePx: Float = STEPPER_STROKE_WIDTH.toPx()
            val midY: Float = size.height / 2f
            drawLine(
                color = strokeColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            if (isIncrement) {
                val midX: Float = size.width / 2f
                drawLine(
                    color = strokeColor,
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** 主题适配滑块头：平面主题使用带外环正圆投影球，千禧主题使用方角机械推子。 */
@Composable
private fun SliderThumb(
    enabled: Boolean,
    isFlatTheme: Boolean,
) {
    val tokens = LocalMaiThemeTokens.current
    if (isFlatTheme) {
        val ringColor: Color = if (enabled) MaiColor.accent else MaiColor.contentDisabled
        val coreColor: Color = if (enabled) MaiColor.surface else MaiColor.surfaceSunken
        Box(
            modifier =
                Modifier
                    .size(MaiComponentMetrics.sliderThumbSize)
                    .shadow(elevation = if (enabled) FLAT_THUMB_SHADOW else 0.dp, shape = CircleShape, clip = false)
                    .background(color = coreColor, shape = CircleShape)
                    .border(width = FLAT_THUMB_RING_WIDTH, color = ringColor, shape = CircleShape),
        )
        return
    }
    Box(
        modifier =
            Modifier
                .width(MILLENNIUM_THUMB_WIDTH)
                .height(MILLENNIUM_THUMB_HEIGHT)
                .background(
                    color = if (enabled) MaiColor.keycap else MaiColor.keycapSide,
                    shape = MaiShape.field,
                ).border(
                    width = tokens.depth.lineWidth,
                    color = if (enabled) MaiColor.border else MaiColor.contentDisabled,
                    shape = MaiShape.field,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(MILLENNIUM_GRIP_GAP)) {
            val gripColor: Color = if (enabled) MaiColor.contentSecondary else MaiColor.contentDisabled
            Spacer(modifier = Modifier.width(1.dp).height(MILLENNIUM_GRIP_HEIGHT).background(gripColor))
            Spacer(modifier = Modifier.width(1.dp).height(MILLENNIUM_GRIP_HEIGHT).background(gripColor))
        }
    }
}

/** 滑块轨道：平面主题采用全圆角连续胶囊与淡色刻度圆点，千禧主题采用直边凹槽与刻度标尺。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderTrack(
    state: SliderState,
    enabled: Boolean,
    steps: Int,
    isFlatTheme: Boolean,
) {
    val activeColor: Color = if (enabled) MaiColor.accent else MaiColor.contentDisabled
    val trackHeight: Dp = if (isFlatTheme) MaiComponentMetrics.sliderTrackThickness else MILLENNIUM_TRACK_HEIGHT
    if (isFlatTheme) {
        val inactiveColor: Color = MaiColor.divider.copy(alpha = if (enabled) FLAT_TRACK_ALPHA else DISABLED_SURFACE_ALPHA)
        val activeTickColor: Color = MaiColor.onAccent.copy(alpha = ACTIVE_TICK_ALPHA)
        val inactiveTickColor: Color = MaiColor.contentSecondary.copy(alpha = INACTIVE_TICK_ALPHA)
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .drawBehind {
                        val height: Float = size.height
                        val corner = CornerRadius(height / 2f, height / 2f)
                        val fraction: Float = state.coercedValueAsFraction.coerceIn(0f, 1f)
                        val activeWidth: Float = size.width * fraction
                        drawRoundRect(
                            color = inactiveColor,
                            size = Size(size.width, height),
                            cornerRadius = corner,
                        )
                        if (activeWidth > 0f) {
                            drawRoundRect(
                                color = activeColor,
                                size = Size(activeWidth, height),
                                cornerRadius = corner,
                            )
                        }
                        if (steps in 1..MAX_DOT_TICKS) {
                            val totalIntervals: Int = steps + 1
                            val dotRadius: Float = TICK_DOT_RADIUS.toPx()
                            val edgeInset: Float = height / 2f
                            val span: Float = (size.width - edgeInset * 2f).coerceAtLeast(0f)
                            for (index in 1 until totalIntervals) {
                                val tickFraction: Float = index.toFloat() / totalIntervals.toFloat()
                                val cx: Float = edgeInset + span * tickFraction
                                val tickColor: Color = if (cx <= activeWidth) activeTickColor else inactiveTickColor
                                drawCircle(
                                    color = tickColor,
                                    radius = dotRadius,
                                    center = Offset(cx, height / 2f),
                                )
                            }
                        }
                    },
        )
        return
    }

    val screenColor: Color = if (enabled) MaiColor.screen else MaiColor.divider
    val borderColor: Color = if (enabled) MaiColor.border else MaiColor.contentDisabled
    val tickLineColor: Color = MaiColor.contentSecondary.copy(alpha = MILLENNIUM_TICK_ALPHA)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .border(width = 1.dp, color = borderColor, shape = MaiShape.field)
                .drawBehind {
                    val height: Float = size.height
                    val fraction: Float = state.coercedValueAsFraction.coerceIn(0f, 1f)
                    val activeWidth: Float = size.width * fraction
                    drawRect(color = screenColor, size = Size(size.width, height))
                    if (activeWidth > 0f) {
                        drawRect(color = activeColor, size = Size(activeWidth, height))
                    }
                    if (steps in 1..MAX_DOT_TICKS) {
                        val totalIntervals: Int = steps + 1
                        val tickWidth: Float = 1.dp.toPx()
                        for (index in 1 until totalIntervals) {
                            val x: Float = size.width * (index.toFloat() / totalIntervals.toFloat())
                            drawRect(
                                color = tickLineColor,
                                topLeft = Offset(x, height * 0.25f),
                                size = Size(tickWidth, height * 0.5f),
                            )
                        }
                    }
                },
    )
}

private const val SLIDER_CONTAINER_BG_ALPHA: Float = 0.35f
private const val SLIDER_CONTAINER_BORDER_ALPHA: Float = 0.45f
private const val BADGE_BG_ALPHA: Float = 0.14f
private const val BADGE_BORDER_ALPHA: Float = 0.30f
private const val DISABLED_SURFACE_ALPHA: Float = 0.45f
private const val STEPPER_BORDER_ALPHA: Float = 0.45f
private const val STEPPER_DISABLED_BORDER_ALPHA: Float = 0.20f
private const val FLAT_TRACK_ALPHA: Float = 0.72f
private const val ACTIVE_TICK_ALPHA: Float = 0.65f
private const val INACTIVE_TICK_ALPHA: Float = 0.40f
private const val MILLENNIUM_TICK_ALPHA: Float = 0.35f
private const val MAX_DOT_TICKS: Int = 24
private const val STEP_EPSILON: Float = 0.0001f

private val SLIDER_CONTAINER_VERTICAL_PADDING: Dp = 8.dp
private val SLIDER_FRAMELESS_VERTICAL_PADDING: Dp = 4.dp
private val SLIDER_CONTENT_GAP: Dp = 2.dp
private val SLIDER_TRACK_TOUCH_HEIGHT: Dp = 30.dp
private val STEPPER_GAP: Dp = 6.dp
private val STEPPER_BUTTON_SIZE: Dp = 26.dp
private val STEPPER_GLYPH_SIZE: Dp = 10.dp
private val STEPPER_STROKE_WIDTH: Dp = 1.6.dp
private val BADGE_MIN_WIDTH: Dp = 44.dp
private val BADGE_MAX_WIDTH: Dp = 112.dp
private val BADGE_HORIZONTAL_PADDING: Dp = 8.dp
private val BADGE_VERTICAL_PADDING: Dp = 2.dp
private val MILLENNIUM_TRACK_HEIGHT: Dp = 8.dp
private val FLAT_THUMB_RING_WIDTH: Dp = 2.5.dp
private val FLAT_THUMB_SHADOW: Dp = 2.dp
private val MILLENNIUM_THUMB_WIDTH: Dp = 16.dp
private val MILLENNIUM_THUMB_HEIGHT: Dp = 22.dp
private val MILLENNIUM_GRIP_GAP: Dp = 2.dp
private val MILLENNIUM_GRIP_HEIGHT: Dp = 10.dp
private val TICK_DOT_RADIUS: Dp = 1.25.dp

@MaiPreviews
@Composable
private fun MaiSliderPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.section)) {
            MaiSlider(
                value = 0.7f,
                onValueChange = {},
                range = 0f..2f,
                steps = 19,
                label = "温度",
                valueText = "0.7",
                minLabel = "0.0",
                maxLabel = "2.0",
            )
            MaiSlider(
                value = 2f,
                onValueChange = {},
                range = 0f..4f,
                steps = 3,
                label = "重试次数",
                valueText = "2",
            )
            MaiSlider(
                value = 40f,
                onValueChange = {},
                range = 0f..100f,
                steps = 0,
                label = "不可用滑块",
                valueText = "40",
                enabled = false,
            )
        }
    }
}
