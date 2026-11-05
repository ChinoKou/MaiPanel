package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 字体截图基线：两款字体与中英混排的字体回退（docs/ARCHITECTURE.md §13）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FontScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h520dp-mdpi")
    fun fontSample() {
        composeRule.setContent { FontSpecimen() }
        composeRule.onRoot().captureRoboImage("font-sample.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h520dp-mdpi")
    fun fontSampleEnglish() {
        composeRule.setContent { FontSpecimen() }
        composeRule.onRoot().captureRoboImage("font-sample-en.png")
    }
}
