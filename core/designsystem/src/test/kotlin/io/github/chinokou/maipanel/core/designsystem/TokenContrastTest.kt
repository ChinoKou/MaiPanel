package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColorTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 两套主题的对比度（docs/ARCHITECTURE.md §11.4 第 2 条、§11.9 第 4 条）。
 *
 * 正文、次要文字、危险文字、强调文字与三种状态文字对三种承载面达到 4.5:1；焦点轮廓属于非文本
 * 元素，达到 3:1。千禧的高对比度方案只在默认方案之上加强相关角色。
 */
@RunWith(AndroidJUnit4::class)
class TokenContrastTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightSchemeMeetsContrastTargets() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        assertTextContrast(tokens.color, "浅色")
    }

    @Test
    fun darkSchemeMeetsContrastTargets() {
        lateinit var tokens: MaiThemeTokens
        composeRule.setContent {
            MaiTheme(darkTheme = true, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        assertTextContrast(tokens.color, "深色")
    }

    @Test
    fun millenniumLightSchemeMeetsContrastTargets() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)

        assertTextContrast(tokens.color, "千禧浅色")
    }

    @Test
    fun millenniumDarkSchemeMeetsContrastTargets() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = true, contrast = 0f)

        assertTextContrast(tokens.color, "千禧深色")
    }

    @Test
    fun millenniumHighContrastIsStrongerThanTheDefaultScheme() {
        val normal: MaiColorTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f).color
        val strong: MaiColorTokens = millenniumStaticTokens(darkTheme = false, contrast = 0.8f).color

        assertTextContrast(strong, "千禧高对比度")
        val textRoles: List<Pair<String, Pair<Color, Color>>> =
            listOf(
                "正文" to (normal.content to strong.content),
                "次要文字" to (normal.contentSecondary to strong.contentSecondary),
                "危险文字" to (normal.dangerText to strong.dangerText),
                "成功文字" to (normal.successText to strong.successText),
                "警告文字" to (normal.warningText to strong.warningText),
                "信息文字" to (normal.infoText to strong.infoText),
            )
        textRoles.forEach { (roleName, colors) ->
            val (normalColor, strongColor) = colors
            val normalRatio: Double = contrastRatio(normalColor, normal.background)
            val strongRatio: Double = contrastRatio(strongColor, strong.background)
            assertTrue(
                "高对比度的${roleName}对机壳应当更强：%.2f 对 %.2f".format(strongRatio, normalRatio),
                strongRatio > normalRatio,
            )
        }
        val normalRing: Double = contrastRatio(normal.focusRing, normal.background)
        val strongRing: Double = contrastRatio(strong.focusRing, strong.background)
        assertTrue(
            "高对比度的焦点轮廓应当更强：%.2f 对 %.2f".format(strongRing, normalRing),
            strongRing > normalRing,
        )
    }

    private fun assertTextContrast(
        color: MaiColorTokens,
        schemeName: String,
    ) {
        val surfaces: List<Pair<String, Color>> =
            listOf(
                "背景" to color.background,
                "卡片" to color.surface,
                "屏幕" to color.screen,
            )
        val textRoles: List<Pair<String, Color>> =
            listOf(
                "正文" to color.content,
                "次要文字" to color.contentSecondary,
                "危险文字" to color.dangerText,
                "强调文字" to color.accentText,
                "成功文字" to color.successText,
                "警告文字" to color.warningText,
                "信息文字" to color.infoText,
            )
        textRoles.forEach { (roleName, roleColor) ->
            surfaces.forEach { (surfaceName, surfaceColor) ->
                val ratio: Double = contrastRatio(roleColor, surfaceColor)
                assertTrue(
                    "$schemeName 方案的${roleName}对${surfaceName}的对比度是 %.2f，低于 4.5".format(ratio),
                    ratio >= 4.5,
                )
            }
        }
        surfaces.forEach { (surfaceName, surfaceColor) ->
            val ratio: Double = contrastRatio(color.focusRing, surfaceColor)
            assertTrue(
                "$schemeName 方案的焦点轮廓对${surfaceName}的对比度是 %.2f，低于 3.0".format(ratio),
                ratio >= 3.0,
            )
        }
    }

    /** 按 WCAG 的相对亮度公式计算两色的对比度。 */
    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Double {
        val firstLuminance: Double = relativeLuminance(first)
        val secondLuminance: Double = relativeLuminance(second)
        val lighter: Double = max(firstLuminance, secondLuminance)
        val darker: Double = min(firstLuminance, secondLuminance)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) + 0.7152 * linearize(color.green) + 0.0722 * linearize(color.blue)

    private fun linearize(channel: Float): Double {
        val value: Double = channel.toDouble()
        return if (value <= 0.04045) {
            value / 12.92
        } else {
            ((value + 0.055) / 1.055).pow(2.4)
        }
    }
}
