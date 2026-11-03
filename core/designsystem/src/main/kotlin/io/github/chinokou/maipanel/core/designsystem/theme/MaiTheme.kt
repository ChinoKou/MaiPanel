package io.github.chinokou.maipanel.core.designsystem.theme

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import io.github.chinokou.maipanel.core.designsystem.token.maiMaterialShapes
import io.github.chinokou.maipanel.core.designsystem.token.maiMaterialTypography

/**
 * 应用主题（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * @param darkTheme 是否使用深色方案，默认跟随系统。
 * @param dynamicColor 是否使用系统壁纸颜色；Android 12 及以上生效，设置页提供开关。
 * @param content 主题内容。
 */
@Composable
public fun MaiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val contrast: Float = rememberSystemContrast()
    MaiTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        contrast = contrast,
        content = content,
    )
}

/** 带显式对比度的主题，供测试与预览指定系统对比度取值。 */
@Composable
internal fun MaiTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    contrast: Float,
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme =
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicMaiColorScheme(darkTheme)
        } else {
            maiBrandColorScheme(darkTheme = darkTheme, contrast = contrast)
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = maiMaterialTypography,
        shapes = maiMaterialShapes,
    ) {
        CompositionLocalProvider(
            LocalMaiExtendedColors provides maiExtendedColors(darkTheme = darkTheme, contrast = contrast),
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
