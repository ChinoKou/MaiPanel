package io.github.chinokou.maipanel.core.ui.log

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 解析 `#RGB`、`#RRGGBB` 或 `#AARRGGBB` 格式的十六进制色值；无法解析时返回 null。
 */
public fun parseHexColorOrNull(raw: String?): Color? {
    val trimmed: String = raw?.trim()?.removePrefix("#").orEmpty()
    if (trimmed.isEmpty()) {
        return null
    }
    val argb: Long =
        when (trimmed.length) {
            3 -> {
                val r = trimmed[0].digitToIntOrNull(16) ?: return null
                val g = trimmed[1].digitToIntOrNull(16) ?: return null
                val b = trimmed[2].digitToIntOrNull(16) ?: return null
                0xFF000000L or ((r * 17L) shl 16) or ((g * 17L) shl 8) or (b * 17L)
            }

            6 -> {
                val rgb = trimmed.toLongOrNull(16) ?: return null
                0xFF000000L or rgb
            }

            8 -> {
                trimmed.toLongOrNull(16) ?: return null
            }

            else -> {
                return null
            }
        }
    return Color(argb)
}

/** 计算两种颜色之间的 WCAG 相对亮度对比度（取值 1.0 至 21.0）。 */
public fun contrastRatio(
    foreground: Color,
    background: Color,
): Float {
    val firstLum: Float = foreground.luminance()
    val secondLum: Float = background.luminance()
    val lighter: Float = max(firstLum, secondLum)
    val darker: Float = min(firstLum, secondLum)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/**
 * 在保留色相的前提下按 HSL 亮度轴微调 [foreground]，使其在 [background] 上的对比度不低于 [minimumRatio]。
 *
 * 当已经达标时直接返回原色；背景为深色时优先提亮，背景为浅色时优先压暗，若同侧极端仍不足则转向相反方向搜索。
 */
public fun ensureContrastOnSurface(
    foreground: Color,
    background: Color,
    minimumRatio: Float = DEFAULT_MIN_CONTRAST_RATIO,
): Color {
    val opaqueForeground: Color = foreground.copy(alpha = 1f)
    if (contrastRatio(opaqueForeground, background) >= minimumRatio) {
        return opaqueForeground
    }
    val hsl: FloatArray = rgbToHsl(opaqueForeground)
    val hue: Float = hsl[0]
    val saturation: Float = hsl[1]
    val startLightness: Float = hsl[2]
    val backgroundLuminance: Float = background.luminance()
    val lightenFirst: Boolean = backgroundLuminance < DARK_SURFACE_THRESHOLD

    val preferred: Color? =
        searchContrastCandidate(
            hue = hue,
            saturation = saturation,
            startLightness = startLightness,
            moveTowardLight = lightenFirst,
            background = background,
            minimumRatio = minimumRatio,
        )
    if (preferred != null) {
        return preferred
    }
    val opposite: Color? =
        searchContrastCandidate(
            hue = hue,
            saturation = saturation,
            startLightness = startLightness,
            moveTowardLight = !lightenFirst,
            background = background,
            minimumRatio = minimumRatio,
        )
    if (opposite != null) {
        return opposite
    }
    return if (backgroundLuminance < DARK_SURFACE_THRESHOLD) Color.White else Color.Black
}

private fun searchContrastCandidate(
    hue: Float,
    saturation: Float,
    startLightness: Float,
    moveTowardLight: Boolean,
    background: Color,
    minimumRatio: Float,
): Color? {
    val targetEdge: Float = if (moveTowardLight) 1f else 0f
    var low: Float = min(startLightness, targetEdge)
    var high: Float = max(startLightness, targetEdge)
    val edgeColor: Color = hslToColor(hue = hue, saturation = saturation, lightness = targetEdge)
    if (contrastRatio(edgeColor, background) < minimumRatio) {
        return null
    }
    var best: Color = edgeColor
    repeat(BINARY_SEARCH_STEPS) {
        val mid: Float = (low + high) / 2f
        val candidate: Color = hslToColor(hue = hue, saturation = saturation, lightness = mid)
        val ok: Boolean = contrastRatio(candidate, background) >= minimumRatio
        if (ok) {
            best = candidate
            if (moveTowardLight) {
                high = mid
            } else {
                low = mid
            }
        } else {
            if (moveTowardLight) {
                low = mid
            } else {
                high = mid
            }
        }
    }
    return best
}

private fun rgbToHsl(color: Color): FloatArray {
    val r: Float = color.red
    val g: Float = color.green
    val b: Float = color.blue
    val maxChannel: Float = max(r, max(g, b))
    val minChannel: Float = min(r, min(g, b))
    val delta: Float = maxChannel - minChannel
    val lightness: Float = (maxChannel + minChannel) / 2f
    if (delta == 0f) {
        return floatArrayOf(0f, 0f, lightness)
    }
    val saturation: Float =
        if (lightness > 0.5f) {
            delta / (2f - maxChannel - minChannel)
        } else {
            delta / (maxChannel + minChannel)
        }
    val hueSegment: Float =
        when (maxChannel) {
            r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
    return floatArrayOf((hueSegment / 6f) * 360f, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))
}

private fun hslToColor(
    hue: Float,
    saturation: Float,
    lightness: Float,
): Color {
    val c: Float = (1f - abs(2f * lightness - 1f)) * saturation
    val x: Float = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m: Float = lightness - c / 2f
    val (r1, g1, b1) =
        when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private const val DEFAULT_MIN_CONTRAST_RATIO: Float = 4.5f
private const val DARK_SURFACE_THRESHOLD: Float = 0.25f
private const val BINARY_SEARCH_STEPS: Int = 14
