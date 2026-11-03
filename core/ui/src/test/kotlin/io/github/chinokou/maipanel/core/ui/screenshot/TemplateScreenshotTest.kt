package io.github.chinokou.maipanel.core.ui.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 页面模板与状态容器的截图基线（docs/ARCHITECTURE.md §13 的界面测试行）。
 *
 * 截图前断言模板看到的窗口宽度类别与 `@Config` 的窗口尺寸一致，截图因此覆盖 compact、medium 与
 * expanded 三档列数。
 */
@RunWith(AndroidJUnit4::class)
class TemplateScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun render(
        expectedWidth: MaiWidthClass,
        content: @Composable () -> Unit,
    ) {
        var capturedWidth: MaiWidthClass? = null
        composeRule.setContent {
            capturedWidth = currentMaiWindowClass().width
            content()
        }
        composeRule.waitForIdle()
        assertEquals(expectedWidth, capturedWidth)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun overviewCompact() {
        render(MaiWidthClass.Compact) { OverviewSpecimen() }
        composeRule.onRoot().captureRoboImage("overview-compact.png")
    }

    @Test
    @Config(qualifiers = "w700dp-h900dp-mdpi")
    fun overviewMedium() {
        render(MaiWidthClass.Medium) { OverviewSpecimen() }
        composeRule.onRoot().captureRoboImage("overview-medium.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h900dp-mdpi")
    fun overviewExpanded() {
        render(MaiWidthClass.Expanded) { OverviewSpecimen() }
        composeRule.onRoot().captureRoboImage("overview-expanded.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun collectionCompact() {
        render(MaiWidthClass.Compact) { CollectionSpecimen() }
        composeRule.onRoot().captureRoboImage("collection-compact.png")
    }

    @Test
    @Config(qualifiers = "w700dp-h900dp-mdpi")
    fun collectionMedium() {
        render(MaiWidthClass.Medium) { CollectionSpecimen() }
        composeRule.onRoot().captureRoboImage("collection-medium.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h900dp-mdpi")
    fun collectionExpanded() {
        render(MaiWidthClass.Expanded) { CollectionSpecimen() }
        composeRule.onRoot().captureRoboImage("collection-expanded.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    fun detailCompact() {
        render(MaiWidthClass.Compact) { DetailSpecimen() }
        composeRule.onRoot().captureRoboImage("detail-compact.png")
    }

    @Test
    @Config(qualifiers = "w700dp-h900dp-mdpi")
    fun detailMedium() {
        render(MaiWidthClass.Medium) { DetailSpecimen() }
        composeRule.onRoot().captureRoboImage("detail-medium.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h900dp-mdpi")
    fun detailExpanded() {
        render(MaiWidthClass.Expanded) { DetailSpecimen() }
        composeRule.onRoot().captureRoboImage("detail-expanded.png")
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun stateError() {
        render(MaiWidthClass.Expanded) { StateErrorSpecimen() }
        composeRule.onRoot().captureRoboImage("state-error.png")
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun statePartial() {
        render(MaiWidthClass.Expanded) { StatePartialSpecimen() }
        composeRule.onRoot().captureRoboImage("state-partial.png")
    }
}
