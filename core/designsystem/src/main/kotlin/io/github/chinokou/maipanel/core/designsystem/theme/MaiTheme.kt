package io.github.chinokou.maipanel.core.designsystem.theme

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import io.github.chinokou.maipanel.core.designsystem.icon.LocalMaiIconSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIconVariant
import io.github.chinokou.maipanel.core.designsystem.icon.rememberMaiIconSet
import io.github.chinokou.maipanel.core.designsystem.material.rememberMaiIndication
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.maiMaterialShapes

/**
 * 应用主题（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 先按风格构造一份 [MaiThemeTokens]，再向下提供 token、触控反馈与完整的 Material 方案。组件只读
 * token，两套风格因此共用同一批组件。原版按开关解析动态色彩；千禧使用固定色板并忽略动态色彩。
 * 默认风格是千禧，与 [io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences] 的默认值一致。
 *
 * @param style 主题风格。
 * @param darkTheme 是否使用深色方案，默认跟随系统。
 * @param dynamicColor 是否使用系统壁纸颜色；只在原版风格生效。
 * @param content 主题内容。
 */
@Composable
public fun MaiTheme(
    style: MaiThemeStyle = MaiThemeStyle.Millennium,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaiTheme(
        style = style,
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        contrast = rememberSystemContrast(),
        content = content,
    )
}

/** 带显式对比度的主题，供测试与预览指定系统对比度取值。 */
@Composable
internal fun MaiTheme(
    style: MaiThemeStyle = MaiThemeStyle.Original,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    contrast: Float,
    content: @Composable () -> Unit,
) {
    val originalColorScheme: ColorScheme? =
        if (style == MaiThemeStyle.Original) {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicMaiColorScheme(darkTheme)
            } else {
                maiBrandColorScheme(darkTheme = darkTheme, contrast = contrast)
            }
        } else {
            null
        }
    val tokens: MaiThemeTokens =
        when (style) {
            MaiThemeStyle.Original -> {
                val colorScheme: ColorScheme = checkNotNull(originalColorScheme) { "原版主题必须有配色" }
                originalTokens(
                    colorScheme = colorScheme,
                    typography = materialSourceTypography,
                    extended = maiExtendedColors(darkTheme = darkTheme, contrast = contrast),
                    contrast = contrast,
                )
            }

            MaiThemeStyle.Millennium -> {
                millenniumTokens(darkTheme = darkTheme, contrast = contrast)
            }
        }
    val colorScheme: ColorScheme =
        originalColorScheme ?: millenniumColorScheme(tokens.color)
    val iconVariant: MaiIconVariant =
        when (style) {
            MaiThemeStyle.Original -> MaiIconVariant.Round
            MaiThemeStyle.Millennium -> MaiIconVariant.Square
        }
    val indication = rememberMaiIndication(tokens.feedback.indication)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = maiMaterialTypography(tokens.type),
        shapes = maiMaterialShapes(tokens.depth),
    ) {
        CompositionLocalProvider(
            LocalMaiThemeTokens provides tokens,
            LocalMaiIconSet provides rememberMaiIconSet(iconVariant),
            LocalIndication provides indication,
            LocalRippleConfiguration provides if (tokens.feedback.rippleEnabled) RippleConfiguration() else null,
            content = content,
        )
    }
}

/** 系统壁纸颜色方案；Android 14 及以上的系统颜色资源已包含对比度调整。 */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun dynamicMaiColorScheme(darkTheme: Boolean): ColorScheme {
    val context = LocalContext.current
    return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}
