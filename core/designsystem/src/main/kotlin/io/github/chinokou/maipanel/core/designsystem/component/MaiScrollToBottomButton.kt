package io.github.chinokou.maipanel.core.designsystem.component

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import kotlin.math.min

/**
 * 量程驱动的矩形回到底部悬浮图标按钮（docs/ARCHITECTURE.md §11.4、§11.5）。
 *
 * 按钮外观由归一化滚动量程 [progress]（`0f..1f`）直接驱动：
 * - 距底未超过起始阈值（`progress == 0f`）时完全隐藏且不拦截触摸；
 * - 量程推进过程中同步展开四周边框进度描边、透明度渐显、缩放上浮，并在 Android 12+ 叠加轻度高斯模糊收敛；
 * - 到达满程（`progress >= 1f`）后矩形四边闭合锁定，仅以居中图标表达快速回到底部动作。
 *
 * @param progress 归一化量程进度，`0f` 隐藏，`1f` 完全呈现且四边边框闭合。
 * @param onClick 点击回到底部回调。
 * @param contentDescription 无障碍朗读说明。
 * @param modifier 修饰符。
 * @param icon 按钮中心图标，默认使用 [MaiIcons.Navigation.scrollToBottom]。
 * @param iconRotationDegrees 中心图标旋转角度，用于复用同款量程按钮作为返回顶部图标。
 */
@Composable
public fun MaiScrollToBottomButton(
    progress: Float,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Navigation.scrollToBottom,
    iconRotationDegrees: Float = 0f,
) {
    val clampedProgress: Float = progress.coerceIn(0f, 1f)
    if (clampedProgress <= MIN_VISIBLE_PROGRESS) {
        return
    }

    val reveal: Float = FastOutSlowInEasing.transform(clampedProgress)
    val tokens = LocalMaiThemeTokens.current
    val shape: Shape = MaiShape.field
    val cornerRadiusDp: Dp = tokens.depth.cornerSmall
    val surfaceColor: Color = MaiColor.surface
    val trackBorderColor: Color = MaiColor.border.copy(alpha = BASE_TRACK_ALPHA * reveal)
    val accentBorderColor: Color = MaiColor.accent
    val iconColor: Color = MaiColor.accentText
    val baseStrokeDp: Dp = tokens.depth.lineWidth.coerceAtLeast(1.dp)
    val progressStrokeDp: Dp = PROGRESS_STROKE_WIDTH_DP.dp
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val borderPath: Path = remember { Path() }
    val segmentPath: Path = remember { Path() }
    val pathMeasure: PathMeasure = remember { PathMeasure() }

    val blurRadius: Dp = ((1f - reveal) * MAX_BLUR_RADIUS_DP).dp
    val blurModifier: Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_BLUR_RADIUS_DP.dp) {
            Modifier.blur(blurRadius)
        } else {
            Modifier
        }

    val clickableNow: Boolean = clampedProgress >= CLICKABLE_PROGRESS_THRESHOLD
    val visualSize: Dp = BUTTON_SIZE_DP.dp
    val touchSize: Dp = MaiSize.touchTarget

    // 视觉尺寸维持 44dp，居中向外扩展不可见触摸热区至 48dp 无障碍底线，不改变按钮的停靠坐标。
    Layout(
        modifier = modifier,
        content = {
            Box(
                modifier =
                    Modifier
                        .size(touchSize)
                        .clickable(
                            enabled = clickableNow,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        ).semantics { this.contentDescription = contentDescription },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(visualSize)
                            .graphicsLayer {
                                val scale: Float = MIN_SCALE + (1f - MIN_SCALE) * reveal
                                alpha = reveal
                                scaleX = scale
                                scaleY = scale
                                translationY = (1f - reveal) * RISE_OFFSET_DP.dp.toPx()
                                shadowElevation = (ELEVATION_DP * reveal).dp.toPx()
                                this.shape = shape
                                clip = false
                            }.then(blurModifier)
                            .clip(shape)
                            .background(surfaceColor)
                            .then(
                                if (clickableNow) {
                                    Modifier.indication(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current,
                                    )
                                } else {
                                    Modifier
                                },
                            ).drawWithContent {
                                drawContent()
                                val strokePx: Float = progressStrokeDp.toPx()
                                val baseStrokePx: Float = baseStrokeDp.toPx()
                                val inset: Float = strokePx / 2f
                                val cornerPx: Float = cornerRadiusDp.toPx()
                                buildTopCenterClockwiseRectPath(
                                    path = borderPath,
                                    width = size.width,
                                    height = size.height,
                                    inset = inset,
                                    cornerRadiusPx = cornerPx,
                                )
                                drawPath(
                                    path = borderPath,
                                    color = trackBorderColor,
                                    style = Stroke(width = baseStrokePx, join = StrokeJoin.Round),
                                )
                                if (clampedProgress >= FULL_RING_THRESHOLD) {
                                    drawPath(
                                        path = borderPath,
                                        color = accentBorderColor,
                                        style =
                                            Stroke(
                                                width = strokePx,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                    )
                                } else {
                                    pathMeasure.setPath(borderPath, forceClosed = false)
                                    val totalLength: Float = pathMeasure.length
                                    if (totalLength > 0f) {
                                        segmentPath.reset()
                                        pathMeasure.getSegment(
                                            startDistance = 0f,
                                            stopDistance = totalLength * clampedProgress,
                                            destination = segmentPath,
                                            startWithMoveTo = true,
                                        )
                                        drawPath(
                                            path = segmentPath,
                                            color = accentBorderColor,
                                            style =
                                                Stroke(
                                                    width = strokePx,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round,
                                                ),
                                        )
                                    }
                                }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    MaiIcon(
                        ref = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier =
                            Modifier
                                .size(ICON_SIZE_DP.dp)
                                .then(
                                    if (iconRotationDegrees != 0f) {
                                        Modifier.graphicsLayer { rotationZ = iconRotationDegrees }
                                    } else {
                                        Modifier
                                    },
                                ),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val slotPx: Int = visualSize.roundToPx()
        val touchPx: Int = touchSize.roundToPx()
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

/**
 * 量程驱动的矩形回到顶部悬浮图标按钮，外观与进度闭合动效同 [MaiScrollToBottomButton] 对称。
 */
@Composable
public fun MaiScrollToTopButton(
    progress: Float,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Navigation.scrollToBottom,
) {
    MaiScrollToBottomButton(
        progress = progress,
        onClick = onClick,
        contentDescription = contentDescription,
        modifier = modifier,
        icon = icon,
        iconRotationDegrees = TOP_ICON_ROTATION_DEGREES,
    )
}

/**
 * 构造从顶部中点出发顺时针闭合的圆角矩形路径，兼容原版与千禧主题的圆角配置。
 */
private fun buildTopCenterClockwiseRectPath(
    path: Path,
    width: Float,
    height: Float,
    inset: Float,
    cornerRadiusPx: Float,
) {
    path.reset()
    val left: Float = inset
    val top: Float = inset
    val right: Float = (width - inset).coerceAtLeast(left)
    val bottom: Float = (height - inset).coerceAtLeast(top)
    val effectiveWidth: Float = right - left
    val effectiveHeight: Float = bottom - top
    if (effectiveWidth <= 0f || effectiveHeight <= 0f) {
        return
    }
    val maxRadius: Float = min(effectiveWidth, effectiveHeight) / 2f
    val radius: Float = (cornerRadiusPx - inset).coerceIn(0f, maxRadius)
    val topCenterX: Float = left + effectiveWidth / 2f

    path.moveTo(topCenterX, top)
    path.lineTo(right - radius, top)
    if (radius > 0f) {
        path.arcTo(
            rect = Rect(left = right - radius * 2f, top = top, right = right, bottom = top + radius * 2f),
            startAngleDegrees = -90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
    }
    path.lineTo(right, bottom - radius)
    if (radius > 0f) {
        path.arcTo(
            rect = Rect(left = right - radius * 2f, top = bottom - radius * 2f, right = right, bottom = bottom),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
    }
    path.lineTo(left + radius, bottom)
    if (radius > 0f) {
        path.arcTo(
            rect = Rect(left = left, top = bottom - radius * 2f, right = left + radius * 2f, bottom = bottom),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
    }
    path.lineTo(left, top + radius)
    if (radius > 0f) {
        path.arcTo(
            rect = Rect(left = left, top = top, right = left + radius * 2f, bottom = top + radius * 2f),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false,
        )
    }
    path.lineTo(topCenterX, top)
    path.close()
}

private const val MIN_VISIBLE_PROGRESS: Float = 0.005f
private const val CLICKABLE_PROGRESS_THRESHOLD: Float = 0.15f
private const val FULL_RING_THRESHOLD: Float = 0.995f
private const val BASE_TRACK_ALPHA: Float = 0.35f
private const val PROGRESS_STROKE_WIDTH_DP: Float = 2f
private const val MAX_BLUR_RADIUS_DP: Float = 4f
private const val MIN_BLUR_RADIUS_DP: Float = 0.05f
private const val MIN_SCALE: Float = 0.86f
private const val RISE_OFFSET_DP: Float = 14f
private const val ELEVATION_DP: Float = 6f
private const val BUTTON_SIZE_DP: Int = 44
private const val ICON_SIZE_DP: Int = 20
private const val TOP_ICON_ROTATION_DEGREES: Float = 180f

@MaiPreviews
@Composable
private fun MaiScrollToBottomButtonPreview() {
    MaiPreviewSurface {
        Row(
            modifier = Modifier.padding(MaiSpacing.page),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiScrollToBottomButton(
                progress = 0.45f,
                onClick = {},
                contentDescription = "回到底部",
            )
            MaiScrollToBottomButton(
                progress = 1f,
                onClick = {},
                contentDescription = "回到底部",
            )
        }
    }
}
