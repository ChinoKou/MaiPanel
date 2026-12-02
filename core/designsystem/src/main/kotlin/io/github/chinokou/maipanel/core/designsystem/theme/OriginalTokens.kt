package io.github.chinokou.maipanel.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication
import io.github.chinokou.maipanel.core.designsystem.token.MaiColorTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiDepthTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiExtendedColors
import io.github.chinokou.maipanel.core.designsystem.token.MaiFeedbackTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotionTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacingTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypeTokens

/** 原版主题使用的 Material 标准文字样式；[originalTokens] 以它派生 [MaiTypeTokens]。 */
internal val materialSourceTypography: Typography = Typography()

/**
 * 由排版令牌构造 Material 的完整文字样式（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 十个 token 样式映射到 Material 的排版角色：标题从 `display`、`title`、`subtitle` 取，正文与说明
 * 从 `body`、`caption` 取，按钮与标签从 `label` 取，输入与数字样式供 Mai 组件使用。千禧主题的像素字体
 * 因此也作用于 Material3 组件。
 *
 * @param type 排版令牌。
 */
internal fun maiMaterialTypography(type: MaiTypeTokens): Typography =
    Typography(
        displayLarge = type.display,
        displayMedium = type.display,
        displaySmall = type.display,
        headlineLarge = type.display,
        headlineMedium = type.numeric,
        headlineSmall = type.title,
        titleLarge = type.title,
        titleMedium = type.subtitle,
        titleSmall = type.subtitle,
        bodyLarge = type.body,
        bodyMedium = type.body,
        bodySmall = type.caption,
        labelLarge = type.label,
        labelMedium = type.label,
        labelSmall = type.caption,
    )

/**
 * 原版主题的取值（docs/ARCHITECTURE.md §11.4）。
 *
 * 颜色按 §11.4 的映射取 Material 方案与扩展颜色；间距、圆角与阴影保持原版基线取值；材质厚度与
 * 纹理为零，承载面因此是平的。动效取 100 / 220 / 320 毫秒三段。
 *
 * @param colorScheme 已解析的 Material 配色，含动态色彩。
 * @param typography Material 标准文字样式，十个 token 样式以它为来源。
 * @param extended 状态四色与领域色。
 * @param contrast 系统对比度取值；原版取值与它无关，保留参数供两套风格的装配签名一致。
 */
@Composable
public fun originalTokens(
    colorScheme: ColorScheme,
    typography: Typography,
    extended: MaiExtendedColors,
    contrast: Float,
): MaiThemeTokens =
    MaiThemeTokens(
        color =
            MaiColorTokens(
                background = colorScheme.background,
                surface = colorScheme.surfaceContainer,
                surfaceSunken = colorScheme.surfaceVariant,
                content = colorScheme.onSurface,
                contentSecondary = colorScheme.onSurfaceVariant,
                contentDisabled = colorScheme.onSurface.copy(alpha = 0.38f),
                border = colorScheme.outline,
                divider = colorScheme.outlineVariant,
                accent = colorScheme.primary,
                onAccent = colorScheme.onPrimary,
                accentText = colorScheme.primary,
                selectionIndicator = colorScheme.primary,
                primaryAction = colorScheme.primary,
                onPrimaryAction = colorScheme.onPrimary,
                danger = extended.danger,
                onDanger = colorScheme.onError,
                dangerText = extended.danger,
                focusRing = colorScheme.primary,
                success = extended.success,
                successText = extended.success,
                warning = extended.warning,
                warningText = extended.warning,
                info = extended.info,
                infoText = extended.info,
                keycap = colorScheme.surface,
                keycapSide = colorScheme.surface,
                keycapHighlight = colorScheme.surface,
                keycapHover = colorScheme.surface,
                accentSide = colorScheme.primary,
                primaryActionSide = colorScheme.primary,
                dangerSide = extended.danger,
                screen = colorScheme.surfaceVariant,
                screenText = colorScheme.onSurface,
                screenTextSecondary = colorScheme.onSurfaceVariant,
                scope = colorScheme.surfaceVariant,
                scopeText = colorScheme.onSurface,
                scopeGrid = colorScheme.outlineVariant,
                drop = colorScheme.outlineVariant,
                floatShadow = colorScheme.scrim.copy(alpha = 0.32f),
                bevelBright = colorScheme.surface,
                bevelDark = colorScheme.outlineVariant,
                domains = extended.domains,
            ),
        spacing =
            MaiSpacingTokens(
                page = 16.dp,
                section = 24.dp,
                card = 12.dp,
                field = 8.dp,
                listItem = 12.dp,
                inline = 8.dp,
            ),
        depth =
            MaiDepthTokens(
                lineWidth = 1.dp,
                cornerSmall = 8.dp,
                cornerMedium = 12.dp,
                cornerLarge = 16.dp,
                cornerExtraLarge = 24.dp,
                pillPercent = 50,
                keycapDepth = 0.dp,
                keycapPressedDepth = 0.dp,
                pressOffset = 0.dp,
                floatDepth = 0.dp,
                screenInset = 0.dp,
                screenPaddingStart = 0.dp,
                screenPaddingTop = 0.dp,
                screenPaddingEnd = 0.dp,
                screenPaddingBottom = 0.dp,
                elevationCard = 1.dp,
                elevationSheet = 3.dp,
                elevationDialog = 6.dp,
                elevationPressed = 2.dp,
            ),
        texture = null,
        type =
            MaiTypeTokens(
                latin = null,
                mono = FontFamily.Monospace,
                display = typography.headlineLarge,
                title = typography.titleLarge,
                subtitle = typography.titleMedium,
                body = typography.bodyMedium,
                input = typography.bodyLarge,
                caption = typography.labelSmall,
                label = typography.labelLarge,
                number = typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                numeric = typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                code = typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            ),
        motion =
            MaiMotionTokens(
                shortMillis = 100,
                mediumMillis = 220,
                longMillis = 320,
                shortEasing = FastOutLinearInEasing,
                mediumEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                longEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
            ),
        feedback =
            MaiFeedbackTokens(
                indication = MaiIndication.Ripple,
                rippleEnabled = true,
            ),
    )
