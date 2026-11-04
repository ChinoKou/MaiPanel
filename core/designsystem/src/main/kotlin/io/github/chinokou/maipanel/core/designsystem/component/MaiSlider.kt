package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 滑块：标签、当前值文字与可拖动轨道（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 当前值以 `stateDescription` 表达，读屏软件不必拖动轨道也能读出数值；[steps] 是轨道两端之间的
 * 停顿数，由调用方按步长换算，0 表示连续取值。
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
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = valueText },
            enabled = enabled,
            valueRange = range,
            steps = steps.coerceAtLeast(0),
        )
    }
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
