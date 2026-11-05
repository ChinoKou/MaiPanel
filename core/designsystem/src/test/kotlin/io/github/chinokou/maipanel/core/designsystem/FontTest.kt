package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.font.FontFamily
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.font.MaiFonts
import io.github.chinokou.maipanel.core.designsystem.font.pixelTextStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * 两款随包字体的加载与中英混排（docs/ARCHITECTURE.md §11.4）。
 *
 * 中文字符由系统字体回退；混排不崩溃，截图基线 `font-sample.png` 覆盖回退效果。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FontTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fontFamiliesAreLoadedAndDistinct() {
        val pixel: FontFamily = MaiFonts.pixelLatin
        val mono: FontFamily = MaiFonts.mono

        assertNotEquals(FontFamily.Default, pixel)
        assertNotEquals(FontFamily.Monospace, mono)
        assertNotEquals(pixel, mono)
        assertNotEquals(MaiFonts.pixelLatin, MaiFonts.mono)
    }

    @Test
    fun mixedChineseAndLatinTextRenders() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    Text(
                        text = "MaiPanel 0123456789",
                        style = MaiTypography.body.copy(fontFamily = MaiFonts.pixelLatin),
                    )
                    Text(text = "像素拉丁与中文混排：麦麦面板", style = MaiTypography.body)
                    Text(text = "等宽内容 {\"status\":\"ok\"}", style = MaiTypography.code)
                }
            }
        }

        composeRule.onNodeWithText("像素拉丁与中文混排：麦麦面板").assertIsDisplayed()
        composeRule.onNodeWithText("等宽内容 {\"status\":\"ok\"}").assertIsDisplayed()
    }

    @Test
    fun pixelStyleKeepsWholePixelSizes() {
        var requestedPx: Float = 0f
        var roundedPx: Float = 0f
        var pixelFamily: FontFamily? = null
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                val density = LocalDensity.current
                val base = MaiTypography.body
                val pixelStyle = MaiFonts.pixelTextStyle(base)
                requestedPx = with(density) { base.fontSize.toPx() }
                roundedPx = with(density) { pixelStyle.fontSize.toPx() }
                pixelFamily = pixelStyle.fontFamily
            }
        }

        assertEquals(MaiFonts.pixelLatin, pixelFamily)
        assertTrue("字号必须大于零", roundedPx > 0f)
        assertTrue(
            "像素字体的最终字号按整像素取整：requested=$requestedPx rounded=$roundedPx",
            abs(roundedPx - requestedPx) < 0.5f + 1f,
        )
        assertEquals(roundedPx, roundedPx.toInt().toFloat(), 0.0001f)
    }
}
