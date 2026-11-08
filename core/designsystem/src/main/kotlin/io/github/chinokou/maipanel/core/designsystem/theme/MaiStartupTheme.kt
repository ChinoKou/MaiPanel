package io.github.chinokou.maipanel.core.designsystem.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import io.github.chinokou.maipanel.core.designsystem.icon.LocalMaiIconSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIconVariant
import io.github.chinokou.maipanel.core.designsystem.icon.rememberMaiIconSet
import io.github.chinokou.maipanel.core.designsystem.material.rememberMaiIndication
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.maiMaterialShapes

/**
 * 中性启动外观（docs/ARCHITECTURE.md §11.4）。
 *
 * 应用设置的读取完成之前用它承载启动与读取失败页：只读取系统明暗，不使用尚未读出的主题风格、动态
 * 色彩与对比度设置。它提供与正式主题相同的结构（token、触控反馈、图标集与 Material 方案），因此启动
 * 页使用的 `Mai*` 组件不必区分当前是否已经读到设置；读到设置后由 [MaiTheme] 换成对应风格。
 *
 * @param darkTheme 是否使用深色中性配色，默认跟随系统。
 * @param content 启动内容。
 */
@Composable
public fun MaiStartupTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme = neutralColorScheme(darkTheme = darkTheme)
    val tokens: MaiThemeTokens =
        originalTokens(
            colorScheme = colorScheme,
            typography = materialSourceTypography,
            extended = maiExtendedColors(darkTheme = darkTheme, contrast = 0f),
            contrast = 0f,
        )
    val indication = rememberMaiIndication(tokens.feedback.indication)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = maiMaterialTypography(tokens.type),
        shapes = maiMaterialShapes(tokens.depth),
    ) {
        CompositionLocalProvider(
            LocalMaiThemeTokens provides tokens,
            LocalMaiIconSet provides rememberMaiIconSet(MaiIconVariant.Round),
            LocalIndication provides indication,
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}

/** 中性配色：只有灰阶，明暗决定底色与文字，没有品牌色。 */
private fun neutralColorScheme(darkTheme: Boolean): ColorScheme {
    val background: Color = if (darkTheme) NeutralDarkBackground else NeutralLightBackground
    val content: Color = if (darkTheme) NeutralDarkContent else NeutralLightContent
    val surface: Color = if (darkTheme) NeutralDarkSurface else NeutralLightSurface
    val border: Color = if (darkTheme) NeutralDarkBorder else NeutralLightBorder
    val base: ColorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = content,
        onPrimary = background,
        background = background,
        onBackground = content,
        surface = surface,
        onSurface = content,
        surfaceContainer = surface,
        surfaceVariant = surface,
        onSurfaceVariant = content,
        outline = border,
        outlineVariant = border,
    )
}

/** 浅色中性底色与文字：对比度高于 4.5:1。 */
private val NeutralLightBackground: Color = Color(0xFFF2F2F2)
private val NeutralLightSurface: Color = Color(0xFFFAFAFA)
private val NeutralLightContent: Color = Color(0xFF1B1B1B)
private val NeutralLightBorder: Color = Color(0xFF8A8A8A)

/** 深色中性底色与文字：对比度高于 4.5:1。 */
private val NeutralDarkBackground: Color = Color(0xFF121212)
private val NeutralDarkSurface: Color = Color(0xFF1E1E1E)
private val NeutralDarkContent: Color = Color(0xFFEAEAEA)
private val NeutralDarkBorder: Color = Color(0xFF8A8A8A)
