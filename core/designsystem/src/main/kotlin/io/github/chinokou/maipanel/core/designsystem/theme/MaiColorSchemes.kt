package io.github.chinokou.maipanel.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.chinokou.maipanel.core.designsystem.token.MaiExtendedColors

/**
 * 品牌种子色。
 *
 * 六套品牌方案由这个种子色按 Material 3 的 tonal spot 规范推导：浅色与深色各一份标准方案，
 * 中对比度与高对比度各两份，共六套。修改种子色要按同一流程重新推导全部六套方案与扩展颜色。
 */
public val MaiBrandSeed: Color = Color(0xFF3F5F90)

/** 中等对比度的下限；低于它的取值都属于默认对比度，负值也一样。 */
private const val MEDIUM_CONTRAST_THRESHOLD: Float = 1f / 3f

/** 高对比度的下限。 */
private const val HIGH_CONTRAST_THRESHOLD: Float = 2f / 3f

/** 按浅色与深色、系统对比度取品牌方案。 */
internal fun maiBrandColorScheme(
    darkTheme: Boolean,
    contrast: Float,
): ColorScheme =
    when {
        contrast >= HIGH_CONTRAST_THRESHOLD -> {
            if (darkTheme) MaiHighContrastDarkScheme else MaiHighContrastLightScheme
        }

        contrast >= MEDIUM_CONTRAST_THRESHOLD -> {
            if (darkTheme) MaiMediumContrastDarkScheme else MaiMediumContrastLightScheme
        }

        darkTheme -> {
            MaiDarkScheme
        }

        else -> {
            MaiLightScheme
        }
    }

/** 按浅色与深色、系统对比度取扩展颜色。 */
internal fun maiExtendedColors(
    darkTheme: Boolean,
    contrast: Float,
): MaiExtendedColors =
    when {
        contrast >= HIGH_CONTRAST_THRESHOLD -> {
            if (darkTheme) MaiHighDarkExtendedColors else MaiHighLightExtendedColors
        }

        contrast >= MEDIUM_CONTRAST_THRESHOLD -> {
            if (darkTheme) MaiMediumDarkExtendedColors else MaiMediumLightExtendedColors
        }

        darkTheme -> {
            MaiDarkExtendedColors
        }

        else -> {
            MaiLightExtendedColors
        }
    }

/** 主题提供的扩展颜色；未提供主题时使用标准浅色方案。 */
internal val LocalMaiExtendedColors: ProvidableCompositionLocal<MaiExtendedColors> =
    staticCompositionLocalOf { MaiLightExtendedColors }

internal val MaiLightScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF3F5F90),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD6E3FF),
        onPrimaryContainer = Color(0xFF254777),
        inversePrimary = Color(0xFFA8C8FF),
        secondary = Color(0xFF555F71),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD9E3F8),
        onSecondaryContainer = Color(0xFF3E4758),
        tertiary = Color(0xFF6F5675),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFF8D8FE),
        onTertiaryContainer = Color(0xFF563E5D),
        background = Color(0xFFF9F9FF),
        onBackground = Color(0xFF191C20),
        surface = Color(0xFFF9F9FF),
        onSurface = Color(0xFF191C20),
        surfaceVariant = Color(0xFFE0E2EC),
        onSurfaceVariant = Color(0xFF43474E),
        surfaceTint = Color(0xFF3F5F90),
        inverseSurface = Color(0xFF2E3035),
        inverseOnSurface = Color(0xFFF0F0F7),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF74777F),
        outlineVariant = Color(0xFFC4C6CF),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF9F9FF),
        surfaceDim = Color(0xFFD9D9E0),
        surfaceContainer = Color(0xFFEDEDF4),
        surfaceContainerHigh = Color(0xFFE7E8EE),
        surfaceContainerHighest = Color(0xFFE1E2E9),
        surfaceContainerLow = Color(0xFFF3F3FA),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFFD6E3FF),
        primaryFixedDim = Color(0xFFA8C8FF),
        onPrimaryFixed = Color(0xFF001B3C),
        onPrimaryFixedVariant = Color(0xFF254777),
        secondaryFixed = Color(0xFFD9E3F8),
        secondaryFixedDim = Color(0xFFBDC7DC),
        onSecondaryFixed = Color(0xFF121C2B),
        onSecondaryFixedVariant = Color(0xFF3E4758),
        tertiaryFixed = Color(0xFFF8D8FE),
        tertiaryFixedDim = Color(0xFFDBBCE1),
        onTertiaryFixed = Color(0xFF28132F),
        onTertiaryFixedVariant = Color(0xFF563E5D),
    )

internal val MaiDarkScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFA8C8FF),
        onPrimary = Color(0xFF06305F),
        primaryContainer = Color(0xFF254777),
        onPrimaryContainer = Color(0xFFD6E3FF),
        inversePrimary = Color(0xFF3F5F90),
        secondary = Color(0xFFBDC7DC),
        onSecondary = Color(0xFF273141),
        secondaryContainer = Color(0xFF3E4758),
        onSecondaryContainer = Color(0xFFD9E3F8),
        tertiary = Color(0xFFDBBCE1),
        onTertiary = Color(0xFF3E2845),
        tertiaryContainer = Color(0xFF563E5D),
        onTertiaryContainer = Color(0xFFF8D8FE),
        background = Color(0xFF111318),
        onBackground = Color(0xFFE1E2E9),
        surface = Color(0xFF111318),
        onSurface = Color(0xFFE1E2E9),
        surfaceVariant = Color(0xFF43474E),
        onSurfaceVariant = Color(0xFFC4C6CF),
        surfaceTint = Color(0xFFA8C8FF),
        inverseSurface = Color(0xFFE1E2E9),
        inverseOnSurface = Color(0xFF2E3035),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8E9099),
        outlineVariant = Color(0xFF43474E),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF37393E),
        surfaceDim = Color(0xFF111318),
        surfaceContainer = Color(0xFF1D2024),
        surfaceContainerHigh = Color(0xFF282A2F),
        surfaceContainerHighest = Color(0xFF33353A),
        surfaceContainerLow = Color(0xFF191C20),
        surfaceContainerLowest = Color(0xFF0C0E13),
        primaryFixed = Color(0xFFD6E3FF),
        primaryFixedDim = Color(0xFFA8C8FF),
        onPrimaryFixed = Color(0xFF001B3C),
        onPrimaryFixedVariant = Color(0xFF254777),
        secondaryFixed = Color(0xFFD9E3F8),
        secondaryFixedDim = Color(0xFFBDC7DC),
        onSecondaryFixed = Color(0xFF121C2B),
        onSecondaryFixedVariant = Color(0xFF3E4758),
        tertiaryFixed = Color(0xFFF8D8FE),
        tertiaryFixedDim = Color(0xFFDBBCE1),
        onTertiaryFixed = Color(0xFF28132F),
        onTertiaryFixedVariant = Color(0xFF563E5D),
    )

internal val MaiMediumContrastLightScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF103665),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF4E6EA0),
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFFA8C8FF),
        secondary = Color(0xFF2D3647),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF646D80),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF442E4B),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF7E6485),
        onTertiaryContainer = Color(0xFFFFFFFF),
        background = Color(0xFFF9F9FF),
        onBackground = Color(0xFF191C20),
        surface = Color(0xFFF9F9FF),
        onSurface = Color(0xFF0F1116),
        surfaceVariant = Color(0xFFE0E2EC),
        onSurfaceVariant = Color(0xFF33363E),
        surfaceTint = Color(0xFF3F5F90),
        inverseSurface = Color(0xFF2E3035),
        inverseOnSurface = Color(0xFFF0F0F7),
        error = Color(0xFF740006),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFCF2C27),
        onErrorContainer = Color(0xFFFFFFFF),
        outline = Color(0xFF4F525A),
        outlineVariant = Color(0xFF6A6D75),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF9F9FF),
        surfaceDim = Color(0xFFC5C6CD),
        surfaceContainer = Color(0xFFE7E8EE),
        surfaceContainerHigh = Color(0xFFDCDCE3),
        surfaceContainerHighest = Color(0xFFD0D1D8),
        surfaceContainerLow = Color(0xFFF3F3FA),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFF4E6EA0),
        primaryFixedDim = Color(0xFF355586),
        onPrimaryFixed = Color(0xFFFFFFFF),
        onPrimaryFixedVariant = Color(0xFFFFFFFF),
        secondaryFixed = Color(0xFF646D80),
        secondaryFixedDim = Color(0xFF4C5567),
        onSecondaryFixed = Color(0xFFFFFFFF),
        onSecondaryFixedVariant = Color(0xFFFFFFFF),
        tertiaryFixed = Color(0xFF7E6485),
        tertiaryFixedDim = Color(0xFF654C6B),
        onTertiaryFixed = Color(0xFFFFFFFF),
        onTertiaryFixedVariant = Color(0xFFFFFFFF),
    )

internal val MaiMediumContrastDarkScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFCCDDFF),
        onPrimary = Color(0xFF00254E),
        primaryContainer = Color(0xFF7292C6),
        onPrimaryContainer = Color(0xFF000000),
        inversePrimary = Color(0xFF264878),
        secondary = Color(0xFFD3DCF2),
        onSecondary = Color(0xFF1C2636),
        secondaryContainer = Color(0xFF8791A5),
        onSecondaryContainer = Color(0xFF000000),
        tertiary = Color(0xFFF2D2F8),
        onTertiary = Color(0xFF331D3A),
        tertiaryContainer = Color(0xFFA387AA),
        onTertiaryContainer = Color(0xFF000000),
        background = Color(0xFF111318),
        onBackground = Color(0xFFE1E2E9),
        surface = Color(0xFF111318),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF43474E),
        onSurfaceVariant = Color(0xFFDADCE5),
        surfaceTint = Color(0xFFA8C8FF),
        inverseSurface = Color(0xFFE1E2E9),
        inverseOnSurface = Color(0xFF282A2F),
        error = Color(0xFFFFD2CC),
        onError = Color(0xFF540003),
        errorContainer = Color(0xFFFF5449),
        onErrorContainer = Color(0xFF000000),
        outline = Color(0xFFAFB2BB),
        outlineVariant = Color(0xFF8D9099),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF42444A),
        surfaceDim = Color(0xFF111318),
        surfaceContainer = Color(0xFF26282D),
        surfaceContainerHigh = Color(0xFF303338),
        surfaceContainerHighest = Color(0xFF3C3E43),
        surfaceContainerLow = Color(0xFF1B1E22),
        surfaceContainerLowest = Color(0xFF06070C),
        primaryFixed = Color(0xFFD6E3FF),
        primaryFixedDim = Color(0xFFA8C8FF),
        onPrimaryFixed = Color(0xFF00112A),
        onPrimaryFixedVariant = Color(0xFF103665),
        secondaryFixed = Color(0xFFD9E3F8),
        secondaryFixedDim = Color(0xFFBDC7DC),
        onSecondaryFixed = Color(0xFF071120),
        onSecondaryFixedVariant = Color(0xFF2D3647),
        tertiaryFixed = Color(0xFFF8D8FE),
        tertiaryFixedDim = Color(0xFFDBBCE1),
        onTertiaryFixed = Color(0xFF1C0924),
        onTertiaryFixedVariant = Color(0xFF442E4B),
    )

internal val MaiHighContrastLightScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF002C5A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF284A79),
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFFA8C8FF),
        secondary = Color(0xFF232C3D),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF40495B),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF3A2440),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF58415F),
        onTertiaryContainer = Color(0xFFFFFFFF),
        background = Color(0xFFF9F9FF),
        onBackground = Color(0xFF191C20),
        surface = Color(0xFFF9F9FF),
        onSurface = Color(0xFF000000),
        surfaceVariant = Color(0xFFE0E2EC),
        onSurfaceVariant = Color(0xFF000000),
        surfaceTint = Color(0xFF3F5F90),
        inverseSurface = Color(0xFF2E3035),
        inverseOnSurface = Color(0xFFFFFFFF),
        error = Color(0xFF600004),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFF98000A),
        onErrorContainer = Color(0xFFFFFFFF),
        outline = Color(0xFF292C33),
        outlineVariant = Color(0xFF464951),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFF9F9FF),
        surfaceDim = Color(0xFFB7B8BF),
        surfaceContainer = Color(0xFFE1E2E9),
        surfaceContainerHigh = Color(0xFFD3D4DB),
        surfaceContainerHighest = Color(0xFFC5C6CD),
        surfaceContainerLow = Color(0xFFF0F0F7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFF284A79),
        primaryFixedDim = Color(0xFF0A3261),
        onPrimaryFixed = Color(0xFFFFFFFF),
        onPrimaryFixedVariant = Color(0xFFFFFFFF),
        secondaryFixed = Color(0xFF40495B),
        secondaryFixedDim = Color(0xFF293343),
        onSecondaryFixed = Color(0xFFFFFFFF),
        onSecondaryFixedVariant = Color(0xFFFFFFFF),
        tertiaryFixed = Color(0xFF58415F),
        tertiaryFixedDim = Color(0xFF412A47),
        onTertiaryFixed = Color(0xFFFFFFFF),
        onTertiaryFixedVariant = Color(0xFFFFFFFF),
    )

internal val MaiHighContrastDarkScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFEBF0FF),
        onPrimary = Color(0xFF000000),
        primaryContainer = Color(0xFFA4C4FB),
        onPrimaryContainer = Color(0xFF000B1F),
        inversePrimary = Color(0xFF264878),
        secondary = Color(0xFFEBF0FF),
        onSecondary = Color(0xFF000000),
        secondaryContainer = Color(0xFFB9C3D8),
        onSecondaryContainer = Color(0xFF030B1A),
        tertiary = Color(0xFFFEEAFF),
        onTertiary = Color(0xFF000000),
        tertiaryContainer = Color(0xFFD7B9DD),
        onTertiaryContainer = Color(0xFF16041E),
        background = Color(0xFF111318),
        onBackground = Color(0xFFE1E2E9),
        surface = Color(0xFF111318),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF43474E),
        onSurfaceVariant = Color(0xFFFFFFFF),
        surfaceTint = Color(0xFFA8C8FF),
        inverseSurface = Color(0xFFE1E2E9),
        inverseOnSurface = Color(0xFF000000),
        error = Color(0xFFFFECE9),
        onError = Color(0xFF000000),
        errorContainer = Color(0xFFFFAEA4),
        onErrorContainer = Color(0xFF220001),
        outline = Color(0xFFEEF0F9),
        outlineVariant = Color(0xFFC0C2CC),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF4E5055),
        surfaceDim = Color(0xFF111318),
        surfaceContainer = Color(0xFF2E3035),
        surfaceContainerHigh = Color(0xFF393B41),
        surfaceContainerHighest = Color(0xFF45474C),
        surfaceContainerLow = Color(0xFF1D2024),
        surfaceContainerLowest = Color(0xFF000000),
        primaryFixed = Color(0xFFD6E3FF),
        primaryFixedDim = Color(0xFFA8C8FF),
        onPrimaryFixed = Color(0xFF000000),
        onPrimaryFixedVariant = Color(0xFF00112A),
        secondaryFixed = Color(0xFFD9E3F8),
        secondaryFixedDim = Color(0xFFBDC7DC),
        onSecondaryFixed = Color(0xFF000000),
        onSecondaryFixedVariant = Color(0xFF071120),
        tertiaryFixed = Color(0xFFF8D8FE),
        tertiaryFixedDim = Color(0xFFDBBCE1),
        onTertiaryFixed = Color(0xFF000000),
        onTertiaryFixedVariant = Color(0xFF1C0924),
    )

internal val MaiLightExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF216C38),
        warning = Color(0xFFA16500),
        danger = Color(0xFFA64340),
        info = Color(0xFF006C86),
        domains =
            listOf(
                Color(0xFF0172B2),
                Color(0xFFE7A002),
                Color(0xFF029F74),
                Color(0xFFCC79A7),
                Color(0xFF57B4E9),
                Color(0xFFF0E442),
            ),
    )

internal val MaiDarkExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF8CD798),
        warning = Color(0xFFFFC786),
        danger = Color(0xFFFFB3AE),
        info = Color(0xFF74D9FC),
        domains =
            listOf(
                Color(0xFF368CCD),
                Color(0xFFF7AD1C),
                Color(0xFF3ABA8D),
                Color(0xFFEA93C2),
                Color(0xFF83CFFF),
                Color(0xFFF3E744),
            ),
    )

internal val MaiMediumLightExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF0C5D2B),
        warning = Color(0xFF8C5800),
        danger = Color(0xFF943533),
        info = Color(0xFF005D73),
        domains =
            listOf(
                Color(0xFF00639B),
                Color(0xFFD29100),
                Color(0xFF008D67),
                Color(0xFFBA6A97),
                Color(0xFF43A4D8),
                Color(0xFFDED330),
            ),
    )

internal val MaiMediumDarkExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF97E3A3),
        warning = Color(0xFFFFD6A8),
        danger = Color(0xFFFFC3BF),
        info = Color(0xFF96E2FF),
        domains =
            listOf(
                Color(0xFF4396D9),
                Color(0xFFFFBA41),
                Color(0xFF47C597),
                Color(0xFFF69DCD),
                Color(0xFFA0D9FF),
                Color(0xFFF9EC4A),
            ),
    )

internal val MaiHighLightExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF004D21),
        warning = Color(0xFF794B00),
        danger = Color(0xFF812726),
        info = Color(0xFF004D61),
        domains =
            listOf(
                Color(0xFF005485),
                Color(0xFFBE8300),
                Color(0xFF007C5A),
                Color(0xFFA95B87),
                Color(0xFF2D94C8),
                Color(0xFFCDC21C),
            ),
    )

internal val MaiHighDarkExtendedColors: MaiExtendedColors =
    MaiExtendedColors(
        success = Color(0xFF9CE9A8),
        warning = Color(0xFFFFDDB8),
        danger = Color(0xFFFFCBC7),
        info = Color(0xFFA7E6FF),
        domains =
            listOf(
                Color(0xFF4A9CDE),
                Color(0xFFFFC15C),
                Color(0xFF4ECB9C),
                Color(0xFFFCA3D3),
                Color(0xFFADDDFF),
                Color(0xFFF9EC4A),
            ),
    )
