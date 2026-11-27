package io.github.chinokou.maipanel.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.designsystem.font.MaiFonts
import io.github.chinokou.maipanel.core.designsystem.font.pixelTextStyle
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication
import io.github.chinokou.maipanel.core.designsystem.token.MaiColorTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiDepthTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiFeedbackTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotionTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacingTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypeTokens

/** 高对比度的下限；与品牌方案使用同一个阈值，系统对比度超过它时加强相关角色。 */
private const val MILLENNIUM_HIGH_CONTRAST_THRESHOLD: Float = 0.5f

/** 键帽的常态底座厚度。 */
private val KeycapDepth = 5.dp

/** 屏幕外沿的厚度。 */
private val ScreenInset = 4.dp

/**
 * 千禧主题的取值（docs/ARCHITECTURE.md §11.4）。
 *
 * 深浅两套都从同一份米黄机壳、薄荷选中与珊瑚主操作的色板出发；高对比度只加强文字、结构线与
 * 焦点轮廓，材质色保持不变。排版使用像素拉丁字体，动效取 60 / 180 / 280 毫秒三段。
 *
 * @param darkTheme 是否使用深色取值。
 * @param contrast 系统对比度取值；大于 0.5 时加强对比度相关角色。
 */
@Composable
public fun millenniumTokens(
    darkTheme: Boolean,
    contrast: Float,
): MaiThemeTokens = millenniumStaticTokens(darkTheme = darkTheme, contrast = contrast).copy(type = millenniumTypeTokens())

/**
 * 千禧主题除像素字体取整外的全部取值；不依赖组合，供排版以外的事实与对比度检查读取。
 *
 * @param darkTheme 是否使用深色取值。
 * @param contrast 系统对比度取值。
 */
internal fun millenniumStaticTokens(
    darkTheme: Boolean,
    contrast: Float,
): MaiThemeTokens {
    val highContrast: Boolean = contrast > MILLENNIUM_HIGH_CONTRAST_THRESHOLD
    return MaiThemeTokens(
        color = millenniumColors(darkTheme = darkTheme, highContrast = highContrast),
        spacing =
            MaiSpacingTokens(
                page = 16.dp,
                section = 24.dp,
                card = 16.dp,
                field = 8.dp,
                listItem = 12.dp,
                inline = 8.dp,
            ),
        depth =
            MaiDepthTokens(
                lineWidth = 2.dp,
                cornerSmall = 0.dp,
                cornerMedium = 0.dp,
                cornerLarge = 0.dp,
                cornerExtraLarge = 0.dp,
                pillPercent = 0,
                keycapDepth = KeycapDepth,
                keycapPressedDepth = 1.dp,
                pressOffset = 2.dp,
                floatDepth = 6.dp,
                screenInset = ScreenInset,
                screenPaddingStart = 6.dp,
                screenPaddingTop = 2.dp,
                screenPaddingEnd = 6.dp,
                screenPaddingBottom = 0.dp,
                elevationCard = 0.dp,
                elevationSheet = 0.dp,
                elevationDialog = 0.dp,
                elevationPressed = 0.dp,
            ),
        texture =
            MaiTextureTokens(
                speckPeriod = 5.dp,
                speckDiameter = 1.dp,
                speckColor = Color(0x175A544A),
                speckColorSecondary = Color(0x09FFFFFF),
                gridPeriod = 3.dp,
                gridWidth = 1.dp,
                gridColor = Color(0x08000000),
                gridColorSecondary = Color(0x08FFFFFF),
            ),
        type = millenniumStaticTypeTokens(),
        motion =
            MaiMotionTokens(
                shortMillis = 60,
                mediumMillis = 180,
                longMillis = 280,
                shortEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f),
                mediumEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                longEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
            ),
        feedback =
            MaiFeedbackTokens(
                indication = MaiIndication.SquareFocus,
                rippleEnabled = false,
            ),
    )
}

/** 千禧的深浅两套颜色取值；高对比度加强文字、结构线与焦点轮廓。 */
internal fun millenniumColors(
    darkTheme: Boolean,
    highContrast: Boolean,
): MaiColorTokens =
    if (darkTheme) {
        millenniumDarkColors(highContrast = highContrast)
    } else {
        millenniumLightColors(highContrast = highContrast)
    }

private fun millenniumLightColors(highContrast: Boolean): MaiColorTokens =
    MaiColorTokens(
        background = Color(0xFFDDD4BF),
        surface = Color(0xFFEBE4D2),
        surfaceSunken = Color(0xFFFBF9F0),
        content = if (highContrast) Color(0xFF2B251C) else Color(0xFF4A443A),
        contentSecondary = if (highContrast) Color(0xFF3E382C) else Color(0xFF5F5849),
        contentDisabled = Color(0xFF8A8272),
        border = if (highContrast) Color(0xFF2B2620) else Color(0xFF5A544A),
        divider = Color(0xFFD3CEC0),
        accent = Color(0xFF8FD6A0),
        onAccent = Color(0xFF2F3A2B),
        accentText = Color(0xFF175A37),
        selectionIndicator = Color(0xFF5FA873),
        primaryAction = Color(0xFFF08A5D),
        onPrimaryAction = Color(0xFF3A2A22),
        danger = Color(0xFFC2452F),
        onDanger = Color(0xFFFFFFFF),
        dangerText = if (highContrast) Color(0xFF6B1F14) else Color(0xFF8F3020),
        focusRing = if (highContrast) Color(0xFF0E3F26) else Color(0xFF175A37),
        success = Color(0xFF3FAE72),
        successText = if (highContrast) Color(0xFF124D24) else Color(0xFF1B5C2F),
        warning = Color(0xFFD9A441),
        warningText = if (highContrast) Color(0xFF573700) else Color(0xFF7A5200),
        info = Color(0xFF5B7FA6),
        infoText = if (highContrast) Color(0xFF1C4070) else Color(0xFF2F5A86),
        keycap = Color(0xFFF3EEE1),
        keycapSide = Color(0xFFC2B8A1),
        keycapHighlight = Color(0xFFFFFAF0),
        keycapHover = Color(0xFFFBF7EC),
        accentSide = Color(0xFF5FA873),
        primaryActionSide = Color(0xFFC2643C),
        dangerSide = Color(0xFF8F3020),
        screen = Color(0xFFFBF9F0),
        screenText = Color(0xFF3A3833),
        screenTextSecondary = Color(0xFF66625A),
        scope = Color(0xFF403C37),
        scopeText = Color(0xFFDED7C4),
        scopeGrid = Color(0xFF5A554D),
        drop = Color(0xFF9C927B),
        floatShadow = Color(0xFF4A443A).copy(alpha = 0.28f),
        bevelBright = Color(0xFFF6F1E3),
        bevelDark = Color(0xFFBDB39C),
        domains =
            listOf(
                Color(0xFFD9623A),
                Color(0xFF3FAE72),
                Color(0xFFD9A441),
                Color(0xFF5B7FA6),
                Color(0xFF2E8F8F),
                Color(0xFF8B67A8),
            ),
    )

private fun millenniumDarkColors(highContrast: Boolean): MaiColorTokens =
    MaiColorTokens(
        background = Color(0xFF2F2C28),
        surface = Color(0xFF3A3631),
        surfaceSunken = Color(0xFF1E221E),
        content = if (highContrast) Color(0xFFFFFFFF) else Color(0xFFEBE4D2),
        contentSecondary = if (highContrast) Color(0xFFD8D1BF) else Color(0xFFB5AD9A),
        contentDisabled = Color(0xFF7A7466),
        border = if (highContrast) Color(0xFF050403) else Color(0xFF171513),
        divider = Color(0xFF3C423B),
        accent = Color(0xFF8FD6A0),
        onAccent = Color(0xFF1F2A20),
        accentText = Color(0xFF8FD6A0),
        selectionIndicator = Color(0xFF5FA873),
        primaryAction = Color(0xFFF08A5D),
        onPrimaryAction = Color(0xFF2A1C14),
        danger = Color(0xFFC2452F),
        onDanger = Color(0xFFFFFFFF),
        dangerText = if (highContrast) Color(0xFFFFB3A6) else Color(0xFFF08A7A),
        focusRing = if (highContrast) Color(0xFFC9F7D4) else Color(0xFF9FE8B0),
        success = Color(0xFF8FD6A0),
        successText = if (highContrast) Color(0xFFBFF5C8) else Color(0xFF9FE8B0),
        warning = Color(0xFFE8C36A),
        warningText = if (highContrast) Color(0xFFFFE3AE) else Color(0xFFF0D38A),
        info = Color(0xFF8FB4D9),
        infoText = if (highContrast) Color(0xFFD5EAFF) else Color(0xFFB7D4F0),
        keycap = Color(0xFF4D4841),
        keycapSide = Color(0xFF2E2B27),
        keycapHighlight = Color(0xFF5D574F),
        keycapHover = Color(0xFF58524A),
        accentSide = Color(0xFF5FA873),
        primaryActionSide = Color(0xFFC2643C),
        dangerSide = Color(0xFF8F3020),
        screen = Color(0xFF1E221E),
        screenText = Color(0xFFE8E2CF),
        screenTextSecondary = Color(0xFFA8A290),
        scope = Color(0xFF1E221E),
        scopeText = Color(0xFFDED7C4),
        scopeGrid = Color(0xFF3A4139),
        drop = Color(0xFF1D1B18),
        floatShadow = Color(0xFF000000).copy(alpha = 0.45f),
        bevelBright = Color(0xFF4A453F),
        bevelDark = Color(0xFF2A2723),
        domains =
            listOf(
                Color(0xFFF08A5D),
                Color(0xFF8FD6A0),
                Color(0xFFE8C36A),
                Color(0xFF8FB4D9),
                Color(0xFF6AC7C7),
                Color(0xFFB99AD8),
            ),
    )

/** 像素字体取整后的排版令牌；只在主题装配里使用。 */
@Composable
internal fun millenniumTypeTokens(): MaiTypeTokens {
    val base: MaiTypeTokens = millenniumStaticTypeTokens()
    return base.copy(
        display = MaiFonts.pixelTextStyle(base.display),
        title = MaiFonts.pixelTextStyle(base.title),
    )
}

/**
 * 不含像素字体取整的基础排版令牌：字号、行高、字重、字距与字体族集中在这里。
 *
 * 像素字体在主题装配时按最终像素取整（[MaiFonts.pixelTextStyle]），取值本身与密度无关。
 */
internal fun millenniumStaticTypeTokens(): MaiTypeTokens {
    val lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)
    val displayBase =
        TextStyle(
            fontFamily = MaiFonts.pixelLatin,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Normal,
            lineHeightStyle = lineHeightStyle,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    val titleBase =
        TextStyle(
            fontFamily = MaiFonts.pixelLatin,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Normal,
            lineHeightStyle = lineHeightStyle,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    val systemSans = FontFamily.Default
    return MaiTypeTokens(
        latin = MaiFonts.pixelLatin,
        mono = MaiFonts.mono,
        display = displayBase,
        title = titleBase,
        subtitle =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Normal,
                lineHeightStyle = lineHeightStyle,
            ),
        body =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                lineHeightStyle = lineHeightStyle,
            ),
        input =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Normal,
                lineHeightStyle = lineHeightStyle,
            ),
        caption =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.25.sp,
                lineHeightStyle = lineHeightStyle,
            ),
        label =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeightStyle = lineHeightStyle,
            ),
        number =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                fontFeatureSettings = "tnum",
                lineHeightStyle = lineHeightStyle,
            ),
        numeric =
            TextStyle(
                fontFamily = systemSans,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                fontFeatureSettings = "tnum",
                lineHeightStyle = lineHeightStyle,
            ),
        code =
            TextStyle(
                fontFamily = MaiFonts.mono,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                lineHeightStyle = lineHeightStyle,
            ),
    )
}

/**
 * 由千禧颜色令牌派生 Material 的配色（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 计划的显式映射全部覆盖；其余角色也给出取值，Material3 内部组件因此不会落到基线的紫色与
 * 默认容器色。
 */
internal fun millenniumColorScheme(color: MaiColorTokens): ColorScheme {
    val scheme =
        if (color.background.luminance() > 0.5f) {
            lightColorScheme()
        } else {
            darkColorScheme()
        }
    return scheme.copy(
        primary = color.accent,
        onPrimary = color.onAccent,
        primaryContainer = color.accent,
        onPrimaryContainer = color.onAccent,
        inversePrimary = color.accentSide,
        secondary = color.keycap,
        onSecondary = color.content,
        secondaryContainer = color.keycap,
        onSecondaryContainer = color.content,
        tertiary = color.primaryAction,
        onTertiary = color.onPrimaryAction,
        tertiaryContainer = color.primaryAction,
        onTertiaryContainer = color.onPrimaryAction,
        background = color.background,
        onBackground = color.content,
        surface = color.surface,
        onSurface = color.content,
        surfaceVariant = color.screen,
        onSurfaceVariant = color.screenTextSecondary,
        surfaceTint = Color.Transparent,
        inverseSurface = color.content,
        inverseOnSurface = color.background,
        error = color.danger,
        onError = color.onDanger,
        errorContainer = color.danger,
        onErrorContainer = color.onDanger,
        outline = color.border,
        outlineVariant = color.divider,
        scrim = color.floatShadow,
        surfaceBright = color.keycapHighlight,
        surfaceDim = color.screen,
        surfaceContainer = color.surface,
        surfaceContainerHigh = color.keycap,
        surfaceContainerHighest = color.keycapHover,
        surfaceContainerLow = color.surface,
        surfaceContainerLowest = color.screen,
        primaryFixed = color.accent,
        primaryFixedDim = color.accentSide,
        onPrimaryFixed = color.onAccent,
        onPrimaryFixedVariant = color.onAccent,
        secondaryFixed = color.keycap,
        secondaryFixedDim = color.keycapSide,
        onSecondaryFixed = color.content,
        onSecondaryFixedVariant = color.content,
        tertiaryFixed = color.primaryAction,
        tertiaryFixedDim = color.primaryActionSide,
        onTertiaryFixed = color.onPrimaryAction,
        onTertiaryFixedVariant = color.onPrimaryAction,
    )
}

/** 相对亮度的近似值，只用于判断浅色与深色，不参与对比度断言。 */
private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
