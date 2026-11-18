package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.roundToInt

/**
 * 将比例值钳位到 `[0f, 1f]`，非有限值一律归零。
 */
public fun clampMeterFraction(value: Float): Float =
    if (value.isFinite()) {
        value.coerceIn(0f, 1f)
    } else {
        0f
    }

/**
 * 按分段总数计算当前应点亮的格子数量，非正比例为 0，其余至少点亮 1 格直至满格。
 */
public fun calculateFilledSegments(
    fraction: Float,
    segmentCount: Int,
): Int {
    if (segmentCount <= 0) return 0
    val clamped = clampMeterFraction(fraction)
    if (clamped <= 0f) return 0
    return (clamped * segmentCount).roundToInt().coerceIn(1, segmentCount)
}

/**
 * 水平定量指示条，支持标签与数值读数。
 *
 * 在拟物机械主题下自动呈现分格 LED 指示柱；在标准主题下呈现平滑比例轨道，并始终允许调用方显式指定。
 */
@Composable
public fun MaiMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: String? = null,
    status: MaiStatus = MaiStatus.Success,
    accentColor: Color? = null,
    segmentCount: Int = DEFAULT_SEGMENT_COUNT,
    segmented: Boolean? = null,
) {
    val tokens = LocalMaiThemeTokens.current
    val useSegmented = segmented ?: (tokens.texture != null)
    val clamped = clampMeterFraction(fraction)
    val activeColor = accentColor ?: status.meterColor()
    val trackColor = MaiColor.keycapSide.copy(alpha = 0.35f)
    val accessibilitySummary =
        buildString {
            if (!label.isNullOrBlank()) {
                append(label)
                append(' ')
            }
            if (!valueText.isNullOrBlank()) {
                append(valueText)
            } else {
                append("${(clamped * 100f).roundToInt()}%")
            }
        }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        if (label != null || valueText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (label != null) {
                    MaiText(text = label, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                } else {
                    Spacer(modifier = Modifier)
                }
                if (valueText != null) {
                    MaiColoredText(text = valueText, role = MaiTextRole.Number, color = activeColor)
                }
            }
        }
        if (useSegmented) {
            val safeSegments = segmentCount.coerceAtLeast(1)
            val filledCount = calculateFilledSegments(clamped, safeSegments)
            val gapPxThreshold = MaiComponentMetrics.meterSegmentGap
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(MaiComponentMetrics.meterSegmentHeight)
                        .clearAndSetSemantics { contentDescription = accessibilitySummary },
            ) {
                val gapPx = gapPxThreshold.toPx()
                val totalGapWidth = gapPx * (safeSegments - 1)
                val segmentWidth = ((size.width - totalGapWidth) / safeSegments).coerceAtLeast(1f)
                val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                for (index in 0 until safeSegments) {
                    val left = index * (segmentWidth + gapPx)
                    drawRoundRect(
                        color = if (index < filledCount) activeColor else trackColor,
                        topLeft = Offset(x = left, y = 0f),
                        size = Size(width = segmentWidth, height = size.height),
                        cornerRadius = corner,
                    )
                }
            }
        } else {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(MaiComponentMetrics.meterBarHeight)
                        .clearAndSetSemantics { contentDescription = accessibilitySummary },
            ) {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = corner,
                )
                if (clamped > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset.Zero,
                        size = Size(width = size.width * clamped, height = size.height),
                        cornerRadius = corner,
                    )
                }
            }
        }
    }
}

@Composable
private fun MaiStatus.meterColor(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.success
        MaiStatus.Warning -> MaiColor.warning
        MaiStatus.Danger -> MaiColor.danger
        MaiStatus.Info -> MaiColor.info
        MaiStatus.Neutral -> MaiColor.accent
    }

private const val DEFAULT_SEGMENT_COUNT = 12

@MaiPreviews
@Composable
private fun MaiMeterPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiMeter(
                fraction = 0.75f,
                label = "配置完成度",
                valueText = "9 / 12",
                status = MaiStatus.Success,
            )
            MaiMeter(
                fraction = 0.45f,
                label = "内存占用",
                valueText = "45%",
                status = MaiStatus.Warning,
            )
            MaiMeter(
                fraction = 0.25f,
                label = "连续轨道模式",
                valueText = "25%",
                status = MaiStatus.Info,
                segmented = false,
            )
        }
    }
}
