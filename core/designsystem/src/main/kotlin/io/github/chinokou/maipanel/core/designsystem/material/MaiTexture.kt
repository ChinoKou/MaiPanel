package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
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
 * 每种纹理有暗色与亮色两层，亮层相对暗层偏移半个周期，两层画在同一张瓦片里。绘制方以窗口原点
 * 为相位基准平铺，相邻承载面的点阵因此连续。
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
        val secondaryColorArgb: Int,
    )

    private val cache: MutableMap<TileKey, ImageBitmap> = mutableMapOf()

    private val brushes: MutableMap<ImageBitmap, Brush> = mutableMapOf()

    /** 已缓存的瓦片数量，供测试确认按密度与颜色复用。 */
    internal val cacheEntryCount: Int
        get() = cache.size

    /** 点阵画刷：同一张瓦片只构造一次平铺画刷（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
    internal fun speckBrush(
        density: Density,
        texture: MaiTextureTokens,
    ): Brush = brush(speckTile(density = density, texture = texture))

    /** 网格画刷：同一张瓦片只构造一次平铺画刷。 */
    internal fun gridBrush(
        density: Density,
        texture: MaiTextureTokens,
    ): Brush = brush(gridTile(density = density, texture = texture))

    private fun brush(tile: ImageBitmap): Brush = brushes.getOrPut(tile) { TileBrush(tile) }

    /** 按瓦片构造的可重复平铺画刷，着色器在构造时创建一次。 */
    private class TileBrush(
        tile: ImageBitmap,
    ) : ShaderBrush() {
        private val shader: Shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)

        override fun createShader(size: Size): Shader = shader
    }

    /** 点阵瓦片：暗色点阵在格心，亮色点阵在格角，两者相差半个周期。 */
    internal fun speckTile(
        density: Density,
        texture: MaiTextureTokens,
    ): ImageBitmap {
        val periodPx: Int = with(density) { texture.speckPeriod.roundToPx() }.coerceAtLeast(1)
        val diameterPx: Int = with(density) { texture.speckDiameter.roundToPx() }.coerceAtLeast(1)
        val tilePx: Int = periodPx * 2
        return tile(
            key =
                TileKey(
                    kind = Kind.Speck,
                    periodPx = periodPx,
                    sizePx = diameterPx,
                    colorArgb = texture.speckColor.toArgbInt(),
                    secondaryColorArgb = texture.speckColorSecondary.toArgbInt(),
                ),
            tilePx = tilePx,
        ) {
            val radius: Float = diameterPx / 2f
            val half: Float = periodPx / 2f
            for (row in 0 until 2) {
                for (column in 0 until 2) {
                    drawCircle(
                        color = texture.speckColor,
                        radius = radius,
                        center = Offset(half + column * periodPx, half + row * periodPx),
                    )
                }
            }
            // 亮层在格角：瓦片四边与四角的圆点按边界复制，平铺后接缝两侧各补半个圆点。
            val corners: List<Int> = listOf(0, periodPx, tilePx)
            for (y in corners) {
                for (x in corners) {
                    drawCircle(
                        color = texture.speckColorSecondary,
                        radius = radius,
                        center = Offset(x.toFloat(), y.toFloat()),
                    )
                }
            }
        }
    }

    /** 网格瓦片：暗色线在格边，亮色线偏移半个周期。 */
    internal fun gridTile(
        density: Density,
        texture: MaiTextureTokens,
    ): ImageBitmap {
        val periodPx: Int = with(density) { texture.gridPeriod.roundToPx() }.coerceAtLeast(1)
        val widthPx: Int = with(density) { texture.gridWidth.roundToPx() }.coerceAtLeast(1)
        val tilePx: Int = periodPx * 2
        return tile(
            key =
                TileKey(
                    kind = Kind.Grid,
                    periodPx = periodPx,
                    sizePx = widthPx,
                    colorArgb = texture.gridColor.toArgbInt(),
                    secondaryColorArgb = texture.gridColorSecondary.toArgbInt(),
                ),
            tilePx = tilePx,
        ) {
            listOf(0, periodPx).forEach { position ->
                drawLine(
                    color = texture.gridColor,
                    start = Offset(position.toFloat(), 0f),
                    end = Offset(position.toFloat(), tilePx.toFloat()),
                    strokeWidth = widthPx.toFloat(),
                )
                drawLine(
                    color = texture.gridColor,
                    start = Offset(0f, position.toFloat()),
                    end = Offset(tilePx.toFloat(), position.toFloat()),
                    strokeWidth = widthPx.toFloat(),
                )
            }
            listOf(periodPx / 2f, periodPx * 3 / 2f).forEach { position ->
                drawLine(
                    color = texture.gridColorSecondary,
                    start = Offset(position, 0f),
                    end = Offset(position, tilePx.toFloat()),
                    strokeWidth = widthPx.toFloat(),
                )
                drawLine(
                    color = texture.gridColorSecondary,
                    start = Offset(0f, position),
                    end = Offset(tilePx.toFloat(), position),
                    strokeWidth = widthPx.toFloat(),
                )
            }
        }
    }

    private fun tile(
        key: TileKey,
        tilePx: Int,
        draw: DrawScope.() -> Unit,
    ): ImageBitmap =
        cache.getOrPut(key) {
            val bitmap: ImageBitmap = ImageBitmap(tilePx, tilePx)
            CanvasDrawScope().draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = Canvas(bitmap),
                size = Size(tilePx.toFloat(), tilePx.toFloat()),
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
