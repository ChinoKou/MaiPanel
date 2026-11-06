package io.github.chinokou.maipanel.core.designsystem.screenshot

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 组件陈列的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComponentScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "zh-rCN-w840dp-h2600dp-mdpi")
    fun componentShowcase() {
        composeRule.setContent { ComponentShowcase() }
        composeRule.onRoot().captureRoboImage("component-showcase.png")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w840dp-h2600dp-mdpi")
    fun millenniumComponentShowcase() {
        composeRule.setContent { ComponentShowcase(style = MaiThemeStyle.Millennium) }
        composeRule.onRoot().captureRoboImage("millennium-component-showcase.png")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun originalDarkDialog() {
        captureDialog(name = "original-dark-dialog", style = MaiThemeStyle.Original, darkTheme = true)
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumDarkDialog() {
        captureDialog(name = "millennium-dark-dialog", style = MaiThemeStyle.Millennium, darkTheme = true)
    }

    private fun captureDialog(
        name: String,
        style: MaiThemeStyle,
        darkTheme: Boolean,
    ) {
        composeRule.setContent {
            MaiTheme(style = style, darkTheme = darkTheme, dynamicColor = false) {
                MaiDialog(
                    title = "删除记录",
                    text = "删除后无法恢复，确定继续吗？",
                    confirmLabel = "删除",
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage("$name.png")
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h800dp-mdpi"
    }
}
