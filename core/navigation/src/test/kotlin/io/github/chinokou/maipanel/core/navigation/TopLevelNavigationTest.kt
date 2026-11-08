package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/** 多顶层导航（docs/ARCHITECTURE.md §10.3 第 3、5 条）。 */
@RunWith(AndroidJUnit4::class)
class TopLevelNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var navigator: TopLevelNavigation? = null

    private val topLevels: List<Destination> = listOf(Home, Catalog, SettingsTop)

    @Composable
    private fun TopLevelContent(
        profileKey: () -> String,
        levels: List<Destination> = topLevels,
    ) {
        val owner: ViewModelStoreOwner = remember { viewModelStoreOwnerOf(ViewModelStore()) }
        val navigation: TopLevelNavigation =
            rememberTopLevelNavigation(profileKey = profileKey(), start = Home, topLevels = levels)
        navigator = navigation
        val provider =
            entryProvider<NavKey> {
                entry<Home> { Text(text = "Home") }
                entry<Catalog> { Text(text = "Catalog") }
                entry<SettingsTop> { Text(text = "Settings") }
                entry<Detail> { key -> Text(text = "Detail-${key.id}") }
                entry<OverlaySheet> { Text(text = "Sheet") }
                entry<OverlayDialog> { Text(text = "Dialog") }
            }
        NavDisplay(
            entries =
                navigation.decoratedEntries(
                    entryProvider = provider,
                    viewModelStoreOwner = owner,
                    viewModelScopeKey = "session",
                ),
            onBack = { navigation.goBack() },
        )
    }

    private fun setContent(profileKey: () -> String = { "profile-1" }) {
        composeRule.setContent { TopLevelContent(profileKey = profileKey) }
        composeRule.waitForIdle()
    }

    private fun navigation(): TopLevelNavigation = checkNotNull(navigator)

    @Test
    fun eachTopLevelKeepsOwnBackStack() {
        setContent()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()

        composeRule.runOnIdle { navigation().select(Home) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun selectRootReturnsToTheTopLevelEntry() {
        setContent()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { navigation().selectRoot(Home) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Home").assertIsDisplayed()
        assertEquals(Home, navigation().currentEntry)
    }

    @Test
    fun selectRootOnAPagePressesItOntoTheCurrentTopLevel() {
        setContent()

        composeRule.runOnIdle { navigation().selectRoot(Detail("2")) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Detail-2").assertIsDisplayed()
        assertEquals(Detail("2"), navigation().currentEntry)
    }

    @Test
    fun repeatedSelectionKeepsCurrentTopLevel() {
        setContent()

        composeRule.runOnIdle {
            navigation().select(Catalog)
            navigation().select(Catalog)
        }
        composeRule.waitForIdle()

        assertEquals(Catalog, navigation().current)
        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        // 重复选择不重复加入 back stack：返回一次回到目录顶层本身。
        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()
    }

    @Test
    fun goBackSwitchesToStartTopLevel() {
        setContent()

        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()

        assertEquals(Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun lastGoBackReturnsFalse() {
        setContent()

        composeRule.runOnIdle { assertFalse(navigation().goBack()) }
        assertEquals(Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun navigateToTopLevelKeySwitches() {
        setContent()

        composeRule.runOnIdle { navigation().navigate(Catalog) }
        composeRule.waitForIdle()

        assertEquals(Catalog, navigation().current)
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()
    }

    @Test
    fun selectUnknownKeyThrows() {
        setContent()

        assertThrows(IllegalArgumentException::class.java) {
            navigation().select(Detail("unknown"))
        }
    }

    @Test
    fun profileKeyChangeResetsToStartTopLevel() {
        var profileKey: String by mutableStateOf("profile-1")
        setContent(profileKey = { profileKey })

        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()

        composeRule.runOnIdle { profileKey = "profile-2" }
        composeRule.waitForIdle()

        assertEquals(Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun popToStartClearsNestedEntries() {
        setContent()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("2")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-2").assertIsDisplayed()

        composeRule.runOnIdle { navigation().popToStart() }
        composeRule.waitForIdle()

        assertEquals(Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        assertFalse(navigation().canGoBack())
    }

    @Test
    fun removedTopLevelFallsBackToStartAndIsWrittenBack() {
        var levels: List<Destination> by mutableStateOf(listOf(Home, Catalog, SettingsTop))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        assertEquals(Catalog, navigation().current)

        composeRule.runOnIdle { levels = listOf(Home, SettingsTop) }
        composeRule.waitForIdle()

        assertEquals(Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun mountingATopLevelStartsAtItsEntry() {
        var levels: List<Destination> by mutableStateOf(listOf(Home))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { levels = listOf(Home, Catalog) }
        composeRule.waitForIdle()

        assertEquals("挂载新顶层不切换当前顶层", Home, navigation().current)
        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()

        composeRule.runOnIdle { navigation().select(Home) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
    }

    @Test
    fun unmountingCurrentTopLevelFallsBackToStart() {
        var levels: List<Destination> by mutableStateOf(listOf(Home, Catalog))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { levels = listOf(Home) }
        composeRule.waitForIdle()

        assertEquals("卸载当前顶层后回到起始顶层", Home, navigation().current)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Detail-1").assertDoesNotExist()
    }

    @Test
    fun unmountingOtherTopLevelDropsItsEntries() {
        var levels: List<Destination> by mutableStateOf(listOf(Home, Catalog, SettingsTop))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(SettingsTop) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { levels = listOf(Home, SettingsTop) }
        composeRule.waitForIdle()
        assertEquals("卸载其他顶层不影响当前顶层", SettingsTop, navigation().current)

        composeRule.runOnIdle { levels = listOf(Home, Catalog, SettingsTop) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Catalog").assertIsDisplayed()
        composeRule.onNodeWithText("Detail-1").assertDoesNotExist()
    }

    @Test
    fun unmountingATopLevelKeepsTheOtherBackStacks() {
        var levels: List<Destination> by mutableStateOf(listOf(Home, Catalog))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { levels = listOf(Home) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
        composeRule.runOnIdle { assertTrue(navigation().canGoBack()) }
    }

    @Test
    fun mountingClearsTheSameKeyFromOtherStacks() {
        var levels: List<Destination> by mutableStateOf(listOf(Home))
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = levels)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(SettingsTop) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        composeRule.runOnIdle { levels = listOf(Home, SettingsTop) }
        composeRule.waitForIdle()

        // 挂载时 SettingsTop 已从首页的返回记录中移除：首页顶层只剩根页面。
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.runOnIdle { assertFalse(navigation().canGoBack()) }
        composeRule.runOnIdle { navigation().select(SettingsTop) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun unmountedTopLevelOpensAsOrdinaryPage() {
        composeRule.setContent {
            TopLevelContent(profileKey = { "profile-1" }, levels = listOf(Home))
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(SettingsTop) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()

        assertThrows(IllegalArgumentException::class.java) {
            navigation().select(SettingsTop)
        }
        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun stateRestorationKeepsCurrentTopLevelAndBackStacks() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { TopLevelContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("2")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-2").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(Catalog, navigation().current)
        composeRule.onNodeWithText("Detail-2").assertIsDisplayed()

        composeRule.runOnIdle { navigation().select(Home) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun repeatedOverlayNavigationKeepsOneEntry() {
        setContent()

        composeRule.runOnIdle {
            navigation().navigate(OverlaySheet)
            navigation().navigate(OverlaySheet)
            navigation().navigate(OverlaySheet)
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(
                "重复触发浮层只保留一条返回记录",
                listOf<NavKey>(Home, OverlaySheet),
                navigation().backStacks.getValue(Home).toList(),
            )
            assertTrue("浮层下方的顶层页面仍是根页面", navigation().isTopLevelRoot(Home))
        }
    }

    @Test
    fun overlayDoesNotTurnChildPageIntoRoot() {
        setContent()

        composeRule.runOnIdle {
            navigation().navigate(Detail("1"))
            navigation().navigate(OverlaySheet)
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertFalse("普通二级页面之上打开浮层，首页不是根页面", navigation().isTopLevelRoot(Home))
        }
    }

    @Test
    fun closingOverlayIgnoresReopenUntilSceneRemoval() {
        setContent()

        composeRule.runOnIdle { navigation().navigate(OverlaySheet) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            navigation().navigate(OverlaySheet)
            assertEquals(
                "浮层收起动画期间忽略重新打开",
                listOf<NavKey>(Home),
                navigation().backStacks.getValue(Home).toList(),
            )
            navigation().onOverlaySceneRemoved(OverlaySheet)
            navigation().navigate(OverlaySheet)
            assertEquals(
                "收起完成后可以再次打开",
                listOf<NavKey>(Home, OverlaySheet),
                navigation().backStacks.getValue(Home).toList(),
            )
        }
    }

    @Test
    fun clearingAnUnrenderedTopLevelOverlayAllowsReopening() {
        setContent()

        composeRule.runOnIdle { navigation().select(Catalog) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(OverlaySheet) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().select(Home) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().selectRoot(Catalog) }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            navigation().navigate(OverlaySheet)
            assertEquals(
                "未渲染顶层里的浮层没有场景离开组合，清空后仍能立即重新打开",
                listOf<NavKey>(Catalog, OverlaySheet),
                navigation().backStacks.getValue(Catalog).toList(),
            )
        }
    }
}
