package io.github.chinokou.maipanel.diagnostics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.diagnostics.BenchmarkPage
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.shell.ShellNavItem
import io.github.chinokou.maipanel.shell.ShellNavigationLayout
import io.github.chinokou.maipanel.shell.moduleNews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 固定目的地使用与 MainShell 相同的呈现宿主，三种窗口测量规则均在真实组合中检查。 */
@RunWith(AndroidJUnit4::class)
class BenchmarkNavigationLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun compactFixedDestinationsUseProductionBottomBarGeometry() {
        render()
        val bounds = contentBounds()
        assertEquals(0f, bounds.left, 1f)
        assertEquals(360f, bounds.width, 1f)
        assertTrue(bounds.bottom < 900f)
        composeRule.onAllNodesWithText("首页").assertCountEquals(1)
        composeRule.onNodeWithText("全部应用").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w700dp-h900dp-mdpi")
    fun mediumFixedDestinationsUseProductionRailGeometry() {
        render()
        val bounds = contentBounds()
        assertTrue(bounds.left > 0f && bounds.left < 200f)
        assertEquals(700f, bounds.right, 1f)
        assertEquals(900f, bounds.height, 1f)
        composeRule.onNodeWithText("首页").assertIsDisplayed()
        composeRule.onNodeWithText("全部应用").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun expandedFixedDestinationsUseProductionDrawerAndGroupedEntries() {
        render()
        val bounds = contentBounds()
        assertTrue(bounds.left >= 200f)
        assertEquals(1280f, bounds.right, 1f)
        assertEquals(900f, bounds.height, 1f)
        composeRule.onNodeWithText("全部应用").assertIsDisplayed()
    }

    private fun render() {
        val home: Destination = BenchmarkPage("home")
        val module = moduleNews.copy(entry = BenchmarkPage("chat"))
        composeRule.setContent {
            val navigation = rememberTopLevelNavigation("fixed-layout", home, listOf(home, module.entry))
            MaiTheme(dynamicColor = false) {
                ShellNavigationLayout(
                    navItems =
                        listOf(
                            ShellNavItem(HomeModule.id, HomeModule.shortTitle, HomeModule.title, HomeModule.icon, home),
                            ShellNavItem(module.id, module.shortTitle, module.title, module.icon, module.entry),
                        ),
                    modules = listOf(module),
                    mountedIds = setOf(module.id),
                    navigator = navigation,
                    onOpenCatalog = {},
                    modifier = Modifier.fillMaxSize(),
                ) { modifier -> Box(modifier.testTag("fixed-content")) }
            }
        }
        composeRule.waitForIdle()
    }

    private fun contentBounds(): Rect = composeRule.onNodeWithTag("fixed-content").fetchSemanticsNode().boundsInRoot
}
