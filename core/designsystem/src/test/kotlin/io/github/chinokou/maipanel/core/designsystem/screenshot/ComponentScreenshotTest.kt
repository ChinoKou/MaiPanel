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
}
