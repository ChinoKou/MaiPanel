package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens
import kotlin.math.roundToInt

/**
 * 承载面的纹理瓦片（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 瓦片按像素周期生成一次，按密度与颜色缓存在进程内；同一块屏幕上的全部承载面共用同一批瓦片。
 * 绘制方以窗口原点为相位基准平铺，相邻承载面的点阵因此连续。
 */
internal object MaiTexture {
    /** 纹理种类。 */
    internal enum class Kind {
        /** 点阵颗粒。 */
        Speck,

        /** 屏幕网格。 */
        Grid,
    }

    private data class TileKey(
        val kind: Kind,
        val periodPx: Int,
        val sizePx: Int,
        val colorArgb: Int,
    )

    private val cache: MutableMap<TileKey, ImageBitmap> = mutableMapOf()

    /** 已缓存的瓦片数量，供测试确认按密度与颜色复用。 */
    internal val cacheEntryCount: Int
        get() = cache.size

    /** 点阵瓦片：一个周期内画一个圆点。 */
    internal fun speckTile(
        density: Density,
        texture: MaiTextureTokens,
    ): ImageBitmap {
        val periodPx: Int = with(density) { texture.speckPeriod.roundToPx() }.coerceAtLeast(1)
        val diameterPx: Int = with(density) { texture.speckDiameter.roundToPx() }.coerceAtLeast(1)
        return tile(
            key = TileKey(Kind.Speck, periodPx, diameterPx, texture.speckColor.toArgbInt()),
            periodPx = periodPx,
        ) {
            drawCircle(
                color = texture.speckColor,
                radius = diameterPx / 2f,
                center = Offset(periodPx / 2f, periodPx / 2f),
            )
        }
    }

    /** 网格瓦片：一个周期内画左边与上边两条线。 */
    internal fun gridTile(
        density: Density,
        texture: MaiTextureTokens,
    ): ImageBitmap {
        val periodPx: Int = with(density) { texture.gridPeriod.roundToPx() }.coerceAtLeast(1)
        val widthPx: Int = with(density) { texture.gridWidth.roundToPx() }.coerceAtLeast(1)
        return tile(
            key = TileKey(Kind.Grid, periodPx, widthPx, texture.gridColor.toArgbInt()),
            periodPx = periodPx,
        ) {
            drawLine(
                color = texture.gridColor,
                start = Offset(0f, 0f),
                end = Offset(0f, periodPx.toFloat()),
                strokeWidth = widthPx.toFloat(),
            )
            drawLine(
                color = texture.gridColor,
                start = Offset(0f, 0f),
                end = Offset(periodPx.toFloat(), 0f),
                strokeWidth = widthPx.toFloat(),
            )
        }
    }

    private fun tile(
        key: TileKey,
        periodPx: Int,
        draw: DrawScope.() -> Unit,
    ): ImageBitmap =
        cache.getOrPut(key) {
            val bitmap: ImageBitmap = ImageBitmap(periodPx, periodPx)
            CanvasDrawScope().draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = Canvas(bitmap),
                size = Size(periodPx.toFloat(), periodPx.toFloat()),
                block = draw,
            )
            bitmap
        }
}

/** 颜色的整数表示，用作瓦片缓存的键。 */
private fun Color.toArgbInt(): Int =
    (alpha * 255).roundToInt().shl(24) or
        (red * 255).roundToInt().shl(16) or
        (green * 255).roundToInt().shl(8) or
        (blue * 255).roundToInt()
