package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 场景策略的接管顺序（docs/ARCHITECTURE.md §10.3 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class SceneStrategyTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomSheetTakesOverAndKeepsUnderlyingEntry() {
        composeRule.setContent {
            val provider =
                entryProvider<NavKey> {
                    entry<Home> { Text(text = "首页内容") }
                    entry<OverlaySheet>(metadata = MaiOverlays.bottomSheet().values) { Text(text = "面板内容") }
                }
            NavDisplay(
                backStack = rememberNavBackStack(Home, OverlaySheet),
                sceneStrategies = rememberMaiSceneStrategies(),
                onBack = {},
                entryProvider = provider,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("面板内容").assertIsDisplayed()
        composeRule.onNodeWithText("首页内容").assertIsDisplayed()
    }

    @Test
    fun dialogTakesOverAndKeepsUnderlyingEntry() {
        composeRule.setContent {
            val provider =
                entryProvider<NavKey> {
                    entry<Home> { Text(text = "首页内容") }
                    entry<OverlayDialog>(metadata = MaiOverlays.dialog().values) { Text(text = "对话框内容") }
                }
            NavDisplay(
                backStack = rememberNavBackStack(Home, OverlayDialog),
                sceneStrategies = rememberMaiSceneStrategies(),
                onBack = {},
                entryProvider = provider,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("对话框内容").assertIsDisplayed()
        composeRule.onNodeWithText("首页内容").assertIsDisplayed()
    }

    @Test
    fun bottomSheetAppearanceIsPassedToTheSheet() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalBottomSheetAppearance provides
                    BottomSheetAppearance(
                        shape = RectangleShape,
                        containerColor = Color(0xFFEBE4D2),
                        scrimColor = Color(0x474A443A),
                        dragHandle = { Text(text = "自定义拖拽条") },
                    ),
            ) {
                val provider =
                    entryProvider<NavKey> {
                        entry<Home> { Text(text = "首页内容") }
                        entry<OverlaySheet>(metadata = MaiOverlays.bottomSheet().values) { Text(text = "面板内容") }
                    }
                NavDisplay(
                    backStack = rememberNavBackStack(Home, OverlaySheet),
                    sceneStrategies = rememberMaiSceneStrategies(),
                    onBack = {},
                    entryProvider = provider,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("面板内容").assertIsDisplayed()
        composeRule.onNodeWithText("自定义拖拽条").assertExists()
    }

    @Test
    fun normalEntryIsHandledBySinglePane() {
        composeRule.setContent {
            val provider =
                entryProvider<NavKey> {
                    entry<Home> { Text(text = "首页内容") }
                    entry<Detail> { key -> Text(text = "详情 ${key.id}") }
                }
            NavDisplay(
                backStack = rememberNavBackStack(Home, Detail("1")),
                sceneStrategies = rememberMaiSceneStrategies(),
                onBack = {},
                entryProvider = provider,
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("详情 1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("面板内容").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("对话框内容").fetchSemanticsNodes().size)
    }
}
