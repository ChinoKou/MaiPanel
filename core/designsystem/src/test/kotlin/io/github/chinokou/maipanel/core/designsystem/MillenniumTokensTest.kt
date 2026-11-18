package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.font.MaiFonts
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** 千禧主题的取值（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class MillenniumTokensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightColorsMatchTheRecordedValues() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)

        with(tokens.color) {
            assertEquals(Color(0xFFDDD4BF), background)
            assertEquals(Color(0xFFEBE4D2), surface)
            assertEquals(Color(0xFFFBF9F0), surfaceSunken)
            assertEquals(Color(0xFF4A443A), content)
            assertEquals(Color(0xFF5F5849), contentSecondary)
            assertEquals(Color(0xFF8A8272), contentDisabled)
            assertEquals(Color(0xFF5A544A), border)
            assertEquals(Color(0xFFD3CEC0), divider)
            assertEquals(Color(0xFF8FD6A0), accent)
            assertEquals(Color(0xFF2F3A2B), onAccent)
            assertEquals(Color(0xFF175A37), accentText)
            assertEquals(Color(0xFF5FA873), selectionIndicator)
            assertEquals(Color(0xFFF08A5D), primaryAction)
            assertEquals(Color(0xFF3A2A22), onPrimaryAction)
            assertEquals(Color(0xFFC2452F), danger)
            assertEquals(Color(0xFFFFFFFF), onDanger)
            assertEquals(Color(0xFF8F3020), dangerText)
            assertEquals(Color(0xFF175A37), focusRing)
            assertEquals(Color(0xFF3FAE72), success)
            assertEquals(Color(0xFF1B5C2F), successText)
            assertEquals(Color(0xFFD9A441), warning)
            assertEquals(Color(0xFF7A5200), warningText)
            assertEquals(Color(0xFF5B7FA6), info)
            assertEquals(Color(0xFF2F5A86), infoText)
            assertEquals(Color(0xFFF3EEE1), keycap)
            assertEquals(Color(0xFFC2B8A1), keycapSide)
            assertEquals(Color(0xFFFFFAF0), keycapHighlight)
            assertEquals(Color(0xFFFBF7EC), keycapHover)
            assertEquals(Color(0xFF5FA873), accentSide)
            assertEquals(Color(0xFFC2643C), primaryActionSide)
            assertEquals(Color(0xFF8F3020), dangerSide)
            assertEquals(Color(0xFFFBF9F0), screen)
            assertEquals(Color(0xFF3A3833), screenText)
            assertEquals(Color(0xFF66625A), screenTextSecondary)
            assertEquals(Color(0xFF403C37), scope)
            assertEquals(Color(0xFFDED7C4), scopeText)
            assertEquals(Color(0xFF5A554D), scopeGrid)
            assertEquals(Color(0xFF9C927B), drop)
            assertEquals(Color(0xFF4A443A).copy(alpha = 0.28f), floatShadow)
            assertEquals(Color(0xFFF6F1E3), bevelBright)
            assertEquals(Color(0xFFBDB39C), bevelDark)
            assertEquals(
                listOf(
                    Color(0xFFD9623A),
                    Color(0xFF3FAE72),
                    Color(0xFFD9A441),
                    Color(0xFF5B7FA6),
                    Color(0xFFB5AB94),
                    Color(0xFF8A8170),
                ),
                domains,
            )
        }
    }

    @Test
    fun darkColorsMatchTheRecordedValues() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = true, contrast = 0f)

        with(tokens.color) {
            assertEquals(Color(0xFF2F2C28), background)
            assertEquals(Color(0xFF3A3631), surface)
            assertEquals(Color(0xFF1E221E), surfaceSunken)
            assertEquals(Color(0xFFEBE4D2), content)
            assertEquals(Color(0xFFB5AD9A), contentSecondary)
            assertEquals(Color(0xFF7A7466), contentDisabled)
            assertEquals(Color(0xFF171513), border)
            assertEquals(Color(0xFF3C423B), divider)
            assertEquals(Color(0xFF8FD6A0), accent)
            assertEquals(Color(0xFF1F2A20), onAccent)
            assertEquals(Color(0xFF8FD6A0), accentText)
            assertEquals(Color(0xFF5FA873), selectionIndicator)
            assertEquals(Color(0xFFF08A5D), primaryAction)
            assertEquals(Color(0xFF2A1C14), onPrimaryAction)
            assertEquals(Color(0xFFC2452F), danger)
            assertEquals(Color(0xFFF08A7A), dangerText)
            assertEquals(Color(0xFF9FE8B0), focusRing)
            assertEquals(Color(0xFF8FD6A0), success)
            assertEquals(Color(0xFF9FE8B0), successText)
            assertEquals(Color(0xFFE8C36A), warning)
            assertEquals(Color(0xFFF0D38A), warningText)
            assertEquals(Color(0xFF8FB4D9), info)
            assertEquals(Color(0xFFB7D4F0), infoText)
            assertEquals(Color(0xFF4D4841), keycap)
            assertEquals(Color(0xFF2E2B27), keycapSide)
            assertEquals(Color(0xFF5D574F), keycapHighlight)
            assertEquals(Color(0xFF58524A), keycapHover)
            assertEquals(Color(0xFF5FA873), accentSide)
            assertEquals(Color(0xFFC2643C), primaryActionSide)
            assertEquals(Color(0xFF8F3020), dangerSide)
            assertEquals(Color(0xFF1E221E), screen)
            assertEquals(Color(0xFFE8E2CF), screenText)
            assertEquals(Color(0xFFA8A290), screenTextSecondary)
            assertEquals(Color(0xFF1E221E), scope)
            assertEquals(Color(0xFFDED7C4), scopeText)
            assertEquals(Color(0xFF3A4139), scopeGrid)
            assertEquals(Color(0xFF1D1B18), drop)
            assertEquals(Color(0xFF000000).copy(alpha = 0.45f), floatShadow)
            assertEquals(Color(0xFF4A453F), bevelBright)
            assertEquals(Color(0xFF2A2723), bevelDark)
            assertEquals(
                listOf(
                    Color(0xFFF08A5D),
                    Color(0xFF8FD6A0),
                    Color(0xFFE8C36A),
                    Color(0xFF8FB4D9),
                    Color(0xFFD3CEC0),
                    Color(0xFFB5AD9A),
                ),
                domains,
            )
        }
    }

    @Test
    fun highContrastStrengthensContrastRolesAndKeepsMaterialColors() {
        val normal: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        val strong: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0.8f)

        assertTrue(
            "高对比度的正文对机壳对比度应当更高",
            contrastRatio(strong.color.content, strong.color.background) >
                contrastRatio(normal.color.content, normal.color.background),
        )
        assertNotEquals(normal.color.border, strong.color.border)
        assertNotEquals(normal.color.dangerText, strong.color.dangerText)
        assertNotEquals(normal.color.successText, strong.color.successText)
        assertNotEquals(normal.color.warningText, strong.color.warningText)
        assertNotEquals(normal.color.infoText, strong.color.infoText)
        assertNotEquals(normal.color.focusRing, strong.color.focusRing)
        assertEquals("材质色不随对比度变化", normal.color.keycap, strong.color.keycap)
        assertEquals(normal.color.keycapSide, strong.color.keycapSide)
        assertEquals(normal.color.screen, strong.color.screen)
        assertEquals(normal.color.bevelBright, strong.color.bevelBright)
        assertEquals(normal.color.domains, strong.color.domains)
        assertEquals(normal.texture, strong.texture)
    }

    @Test
    fun spacingAndDepthMatchTheTable() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)

        assertEquals(16.dp, tokens.spacing.page)
        assertEquals(24.dp, tokens.spacing.section)
        assertEquals(16.dp, tokens.spacing.card)
        assertEquals(8.dp, tokens.spacing.field)
        assertEquals(12.dp, tokens.spacing.listItem)
        assertEquals(8.dp, tokens.spacing.inline)

        assertEquals(2.dp, tokens.depth.lineWidth)
        assertEquals(0.dp, tokens.depth.cornerSmall)
        assertEquals(0.dp, tokens.depth.cornerMedium)
        assertEquals(0.dp, tokens.depth.cornerLarge)
        assertEquals(0.dp, tokens.depth.cornerExtraLarge)
        assertEquals(0, tokens.depth.pillPercent)
        assertEquals(5.dp, tokens.depth.keycapDepth)
        assertEquals(1.dp, tokens.depth.keycapPressedDepth)
        assertEquals(2.dp, tokens.depth.pressOffset)
        assertEquals(6.dp, tokens.depth.floatDepth)
        assertEquals(4.dp, tokens.depth.screenInset)
        assertEquals(6.dp, tokens.depth.screenPaddingStart)
        assertEquals(2.dp, tokens.depth.screenPaddingTop)
        assertEquals(6.dp, tokens.depth.screenPaddingEnd)
        assertEquals(0.dp, tokens.depth.screenPaddingBottom)
        assertEquals(0.dp, tokens.depth.elevationCard)
        assertEquals(0.dp, tokens.depth.elevationSheet)
        assertEquals(0.dp, tokens.depth.elevationDialog)
        assertEquals(0.dp, tokens.depth.elevationPressed)
    }

    @Test
    fun textureHasTwoToneLayers() {
        val texture =
            checkNotNull(millenniumStaticTokens(darkTheme = false, contrast = 0f).texture) {
                "千禧必须提供纹理"
            }

        assertEquals(5.dp, texture.speckPeriod)
        assertEquals(1.dp, texture.speckDiameter)
        assertEquals(Color(0x175A544A), texture.speckColor)
        assertEquals(Color(0x09FFFFFF), texture.speckColorSecondary)
        assertEquals(3.dp, texture.gridPeriod)
        assertEquals(1.dp, texture.gridWidth)
        assertEquals(Color(0x08000000), texture.gridColor)
        assertEquals(Color(0x08FFFFFF), texture.gridColorSecondary)
    }

    @Test
    fun motionAndFeedbackMatchTheTable() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)

        assertEquals(60, tokens.motion.shortMillis)
        assertEquals(180, tokens.motion.mediumMillis)
        assertEquals(280, tokens.motion.longMillis)
        assertEquals(0f, tokens.motion.shortEasing.transform(0f), 0.0001f)
        assertEquals(1f, tokens.motion.shortEasing.transform(1f), 0.0001f)
        assertEquals(1f, tokens.motion.mediumEasing.transform(1f), 0.0001f)
        assertEquals(1f, tokens.motion.longEasing.transform(1f), 0.0001f)
        assertEquals(MaiIndication.SquareFocus, tokens.feedback.indication)
        assertTrue(!tokens.feedback.rippleEnabled)
    }

    @Test
    fun typographyUsesPixelLatinForDisplayAndTitle() {
        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        val type = tokens.type

        assertEquals(MaiFonts.pixelLatin, type.latin)
        assertEquals(MaiFonts.mono, type.mono)
        assertEquals(MaiFonts.pixelLatin, type.display.fontFamily)
        assertEquals(MaiFonts.pixelLatin, type.title.fontFamily)
        assertEquals(FontWeight.Normal, type.display.fontWeight)
        assertEquals(FontWeight.Normal, type.title.fontWeight)
        assertEquals(34.sp, type.display.fontSize)
        assertEquals(40.sp, type.display.lineHeight)
        assertEquals(24.sp, type.title.fontSize)
        assertEquals(30.sp, type.title.lineHeight)
        assertEquals(16.sp, type.subtitle.fontSize)
        assertEquals(22.sp, type.subtitle.lineHeight)
        assertEquals(14.sp, type.body.fontSize)
        assertEquals(11.sp, type.caption.fontSize)
        assertEquals(FontWeight.SemiBold, type.caption.fontWeight)
        assertEquals(0.25.sp, type.caption.letterSpacing)
        assertEquals(13.sp, type.label.fontSize)
        assertEquals(FontWeight.SemiBold, type.label.fontWeight)
        assertEquals(14.sp, type.number.fontSize)
        assertEquals("tnum", type.number.fontFeatureSettings)
        assertEquals(26.sp, type.numeric.fontSize)
        assertEquals("tnum", type.numeric.fontFeatureSettings)
        assertEquals(12.sp, type.code.fontSize)
        assertEquals(MaiFonts.mono, type.code.fontFamily)
    }

    /** 主题装配供出的 token 与直接调用取值函数一致。 */
    @Test
    fun themeProvidesTheMillenniumTokens() {
        var tokens: MaiThemeTokens? = null
        var materialBackground: Color? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
                materialBackground = androidx.compose.material3.MaterialTheme.colorScheme.background
            }
        }

        val captured: MaiThemeTokens = checkNotNull(tokens)
        assertEquals(Color(0xFFDDD4BF), captured.color.background)
        assertEquals(Color(0xFFDDD4BF), materialBackground)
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
