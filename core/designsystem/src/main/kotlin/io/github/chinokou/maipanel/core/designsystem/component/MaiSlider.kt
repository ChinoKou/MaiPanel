package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 滑块：标签、当前值文字与可拖动轨道（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 轨道与滑块使用 Material3 的插槽：轨道是分段填充的方角条，滑块是方形键帽。当前值以
 * `stateDescription` 表达，读屏软件不必拖动轨道也能读出数值；[steps] 是轨道两端之间的停顿数，
 * 由调用方按步长换算，0 表示连续取值。
 *
 * @param value 当前值。
 * @param onValueChange 值变化回调。
 * @param range 取值区间。
 * @param steps 两端之间的停顿数。
 * @param label 标签。
 * @param valueText 当前值的显示文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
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
) {
    val sliderState: SliderState =
        remember(range, steps) {
            SliderState(
                value = value.coerceIn(range.start, range.endInclusive),
                steps = steps.coerceAtLeast(0),
                valueRange = range,
            )
        }
    SideEffect { sliderState.onValueChange = onValueChange }
    LaunchedEffect(value) {
        val coerced: Float = value.coerceIn(range.start, range.endInclusive)
        if (sliderState.value != coerced) {
            sliderState.value = coerced
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.inline),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(text = label, role = MaiTextRole.Caption)
            MaiText(text = valueText, role = MaiTextRole.Number)
        }
        Slider(
            state = sliderState,
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = valueText },
            enabled = enabled,
            colors = SliderDefaults.colors(),
            thumb = { SliderThumb(enabled = enabled) },
            track = { state -> SliderTrack(state = state, enabled = enabled) },
        )
    }
}

/** 方形滑块。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderThumb(enabled: Boolean) {
    Box(
        modifier =
            Modifier
                .size(MaiComponentMetrics.sliderThumbSize)
                .background(
                    color = if (enabled) MaiColor.keycap else MaiColor.keycapSide,
                    shape = MaiShape.field,
                ).border(
                    width = LocalMaiThemeTokens.current.depth.lineWidth,
                    color = if (enabled) MaiColor.border else MaiColor.contentDisabled,
                    shape = MaiShape.field,
                ),
    )
}

/** 分段填充的轨道：底色为屏幕色，已选部分为强调色，按固定宽度切出间隔。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderTrack(
    state: SliderState,
    enabled: Boolean,
) {
    val trackColor: Color = if (enabled) MaiColor.screen else MaiColor.divider
    val activeColor: Color = if (enabled) MaiColor.accent else MaiColor.contentDisabled
    val gapColor: Color = MaiColor.background
    val thickness = MaiComponentMetrics.sliderTrackThickness
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(thickness)
                .drawBehind {
                    val height: Float = size.height
                    drawRect(color = trackColor, size = Size(size.width, height))
                    val fraction: Float = state.coercedValueAsFraction.coerceIn(0f, 1f)
                    drawRect(color = activeColor, size = Size(size.width * fraction, height))
                    val segment: Float =
                        MaiComponentMetrics.progressSegmentWidth.toPx() +
                            MaiComponentMetrics.progressSegmentGap.toPx()
                    if (segment > 0f) {
                        var x: Float = MaiComponentMetrics.progressSegmentWidth.toPx()
                        while (x < size.width) {
                            drawRect(
                                color = gapColor,
                                topLeft = Offset(x, 0f),
                                size = Size(MaiComponentMetrics.progressSegmentGap.toPx(), height),
                            )
                            x += segment
                        }
                    }
                },
    )
}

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
                valueText = "0.70",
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
