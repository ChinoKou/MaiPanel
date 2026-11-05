package io.github.chinokou.maipanel.core.designsystem.font

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isUnspecified
import io.github.chinokou.maipanel.core.designsystem.R
import kotlin.math.roundToInt

/**
 * 随包分发的两款字体（docs/ARCHITECTURE.md §11.4）。
 *
 * [pixelLatin] 是像素拉丁字体，[mono] 是等宽字体。两款都只提供常规字重，样式一律使用
 * [FontWeight.Normal]，不使用合成字重；中文不指定字体族，由系统字体回退。
 */
public object MaiFonts {
    /** 像素拉丁字体：Departure Mono。 */
    public val pixelLatin: FontFamily by lazy {
        FontFamily(Font(resId = R.font.departure_mono, weight = FontWeight.Normal))
    }

    /** 等宽字体：JetBrains Mono Medium。 */
    public val mono: FontFamily by lazy {
        FontFamily(Font(resId = R.font.jetbrains_mono_medium, weight = FontWeight.Normal))
    }
}

/**
 * 像素字体的文字样式。
 *
 * 字号以 `LocalDensity.fontScale` 为准，按最终像素取整；行高随字号等比换算。中文缺字由系统字体
 * 回退，中文像素字体留待后续主题计划。
 *
 * @param base 基础样式，字号与行高从它取得。
 */
@Composable
public fun MaiFonts.pixelTextStyle(base: TextStyle): TextStyle {
    val density = LocalDensity.current
    val requestedSize = base.fontSize
    if (requestedSize.isUnspecified) {
        return base.copy(fontFamily = pixelLatin)
    }
    val roundedSizePx: Int = with(density) { requestedSize.toPx() }.roundToInt().coerceAtLeast(1)
    val roundedLineHeightPx: Int =
        with(density) {
            val lineHeight = if (base.lineHeight.isUnspecified) requestedSize else base.lineHeight
            lineHeight.toPx()
        }.roundToInt().coerceAtLeast(1)
    return base.copy(
        fontFamily = pixelLatin,
        fontSize = with(density) { roundedSizePx.toSp() },
        lineHeight = with(density) { roundedLineHeightPx.toSp() },
    )
}
