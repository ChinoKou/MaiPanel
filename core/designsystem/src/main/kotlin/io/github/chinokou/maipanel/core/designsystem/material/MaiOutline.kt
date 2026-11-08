package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape

/**
 * 输入类承载面的状态描边（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 普通、聚焦与错误状态共用这一个入口：颜色非空时按字段形状画一圈线，线宽整体落在形状内部，因此不会
 * 被裁剪层削薄。各输入类组件只决定颜色，描边几何与线宽只有一份实现。
 *
 * @param color 描边颜色；为空时不画描边。
 */
@Composable
public fun Modifier.maiFieldOutline(color: Color?): Modifier {
    if (color == null) {
        return this
    }
    val width: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    return maiInsetOutline(width = width, color = color, shape = MaiShape.field)
}

/**
 * 沿 [shape] 在尺寸内部画一圈线；轮廓按尺寸缓存，尺寸不变时不重新构造。
 *
 * @param width 线宽。
 * @param color 描边颜色。
 * @param shape 轮廓形状。
 */
internal fun Modifier.maiInsetOutline(
    width: Dp,
    color: Color,
    shape: Shape,
): Modifier =
    drawWithCache {
        val stroke: Float = width.toPx()
        val outline: Outline =
            shape.createOutline(
                size = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
                layoutDirection = layoutDirection,
                density = this,
            )
        val inset: Float = stroke / 2f
        onDrawWithContent {
            drawContent()
            translate(left = inset, top = inset) {
                drawOutlineShape(outline = outline, color = color, stroke = stroke)
            }
        }
    }

/** 按轮廓的具体形态画描边：矩形、圆角矩形或任意路径。 */
private fun DrawScope.drawOutlineShape(
    outline: Outline,
    color: Color,
    stroke: Float,
) {
    when (outline) {
        is Outline.Rectangle -> {
            drawRect(
                color = color,
                topLeft = outline.rect.topLeft,
                size = outline.rect.size,
                style = Stroke(width = stroke),
            )
        }

        is Outline.Rounded -> {
            val roundRect = outline.roundRect
            drawRoundRect(
                color = color,
                topLeft = Offset(roundRect.left, roundRect.top),
                size = Size(roundRect.width, roundRect.height),
                cornerRadius = roundRect.topLeftCornerRadius,
                style = Stroke(width = stroke),
            )
        }

        is Outline.Generic -> {
            drawPath(path = outline.path, color = color, style = Stroke(width = stroke))
        }
    }
}
