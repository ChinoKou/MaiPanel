package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.font.MaiFonts
import io.github.chinokou.maipanel.core.designsystem.font.pixelTextStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt

/** 千禧主题的排版（docs/ARCHITECTURE.md §11.4、§11.9）。 */
@RunWith(AndroidJUnit4::class)
class MaiTypographyTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nineRolesReadTheTypeTokens() {
        var type: MaiTypeTokens? = null
        var display: androidx.compose.ui.text.TextStyle? = null
        var title: androidx.compose.ui.text.TextStyle? = null
        var subtitle: androidx.compose.ui.text.TextStyle? = null
        var body: androidx.compose.ui.text.TextStyle? = null
        var caption: androidx.compose.ui.text.TextStyle? = null
        var label: androidx.compose.ui.text.TextStyle? = null
        var number: androidx.compose.ui.text.TextStyle? = null
        var numeric: androidx.compose.ui.text.TextStyle? = null
        var code: androidx.compose.ui.text.TextStyle? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                type = millenniumTokens(darkTheme = false, contrast = 0f).type
                display = MaiTypography.display
                title = MaiTypography.title
                subtitle = MaiTypography.subtitle
                body = MaiTypography.body
                caption = MaiTypography.caption
                label = MaiTypography.label
                number = MaiTypography.number
                numeric = MaiTypography.numeric
                code = MaiTypography.code
            }
        }

        val tokens: MaiTypeTokens = checkNotNull(type)
        assertEquals(tokens.display, display)
        assertEquals(tokens.title, title)
        assertEquals(tokens.subtitle, subtitle)
        assertEquals(tokens.body, body)
        assertEquals(tokens.caption, caption)
        assertEquals(tokens.label, label)
        assertEquals(tokens.number, number)
        assertEquals(tokens.numeric, numeric)
        assertEquals(tokens.code, code)
    }

    @Test
    fun pixelStylesUseTheRegularWeightOnly() {
        val type: MaiTypeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f).type

        assertEquals(MaiFonts.pixelLatin, type.display.fontFamily)
        assertEquals(MaiFonts.pixelLatin, type.title.fontFamily)
        assertEquals(FontWeight.Normal, type.display.fontWeight)
        assertEquals(FontWeight.Normal, type.title.fontWeight)
        assertEquals("行高随字号", 40.sp, type.display.lineHeight)
        assertEquals("行高随字号", 30.sp, type.title.lineHeight)
        assertEquals(FontFamily.Default, type.body.fontFamily)
        assertEquals(FontWeight.SemiBold, type.label.fontWeight)
        assertEquals(FontWeight.SemiBold, type.caption.fontWeight)
    }

    /** 字号放大到 2.0 时像素字体的最终像素仍按整像素取整。 */
    @Test
    fun pixelSizesStayOnWholePixelsAtFontScaleTwo() {
        var roundedPx: Float = 0f
        var rawPx: Float = 0f
        var basePx: Float = 0f
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val type: MaiThemeTokens = millenniumTokens(darkTheme = false, contrast = 0f)
                    val style = MaiFonts.pixelTextStyle(type.type.title)
                    basePx =
                        with(density) {
                            type.type.title.fontSize
                                .toPx()
                        }
                    roundedPx = with(density) { style.fontSize.toPx() }
                    rawPx = with(density) { 24.sp.toPx() }
                }
            }
        }

        assertTrue("字号放大后像素字体仍有取值", roundedPx > 0f)
        assertEquals("按整像素取整", roundedPx.roundToInt().toFloat(), roundedPx, 0.0001f)
        assertEquals("最终像素按基础像素取整", basePx.roundToInt().toFloat(), roundedPx, 0.0001f)
        assertTrue("最终像素与 2.0 倍字号相差不超过一个像素", abs(roundedPx - rawPx) <= 1f)
    }

    @Test
    fun mixedChineseAndLatinTextRenders() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                Column {
                    MaiText(text = "像素拉丁 MaiPanel 0123456789", role = MaiTextRole.Display)
                    MaiText(text = "中文回退使用系统字体", role = MaiTextRole.Body)
                    MaiText(text = "等宽路径 /api/files", role = MaiTextRole.Code)
                }
            }
        }

        composeRule.onNodeWithText("像素拉丁 MaiPanel 0123456789").assertExists()
        composeRule.onNodeWithText("中文回退使用系统字体").assertExists()
        composeRule.onNodeWithText("等宽路径 /api/files").assertExists()
    }

    @Test
    fun captionUsesCompactTrackingForMillennium() {
        val type: MaiTypeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f).type

        assertEquals(11.sp, type.caption.fontSize)
        assertEquals(0.25.sp, type.caption.letterSpacing)
        assertEquals(12.sp, type.code.fontSize)
        assertEquals("tnum", type.number.fontFeatureSettings)
        assertEquals("tnum", type.numeric.fontFeatureSettings)
    }
}
