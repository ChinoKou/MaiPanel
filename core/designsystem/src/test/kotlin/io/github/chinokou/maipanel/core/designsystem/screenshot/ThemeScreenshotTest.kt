package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 主题截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun themeLightCompact() {
        composeRule.setContent { ThemeSpecimen(darkTheme = false) }
        composeRule.onRoot().captureRoboImage("theme-light-compact.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w840dp-h900dp-mdpi")
    fun themeDarkExpanded() {
        composeRule.setContent { ThemeSpecimen(darkTheme = true) }
        composeRule.onRoot().captureRoboImage("theme-dark-expanded.png")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun themeFontScale2() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                ThemeSpecimen(darkTheme = false)
            }
        }
        composeRule.onRoot().captureRoboImage("theme-font-scale-2.png")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun millenniumThemeLightCompact() {
        composeRule.setContent { ThemeSpecimen(darkTheme = false, style = MaiThemeStyle.Millennium) }
        composeRule.onRoot().captureRoboImage("millennium-theme-light-compact.png")
    }

    @Test
    @Config(qualifiers = "en-rUS-w840dp-h900dp-mdpi")
    fun millenniumThemeDarkExpanded() {
        composeRule.setContent { ThemeSpecimen(darkTheme = true, style = MaiThemeStyle.Millennium) }
        composeRule.onRoot().captureRoboImage("millennium-theme-dark-expanded.png")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun millenniumThemeFontScale2() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                ThemeSpecimen(darkTheme = false, style = MaiThemeStyle.Millennium)
            }
        }
        composeRule.onRoot().captureRoboImage("millennium-theme-font-scale-2.png")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun millenniumThemeHighContrast() {
        composeRule.setContent {
            ThemeSpecimen(darkTheme = false, style = MaiThemeStyle.Millennium, contrast = 0.8f)
        }
        composeRule.onRoot().captureRoboImage("millennium-theme-high-contrast.png")
    }

    /** 动态色彩只在原版生效；千禧使用固定色板。 */
    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi", sdk = [34])
    fun originalThemeWithDynamicColor() {
        composeRule.setContent { ThemeSpecimen(darkTheme = false, dynamicColor = true) }
        composeRule.onRoot().captureRoboImage("original-theme-dynamic-light.png")
    }
}
