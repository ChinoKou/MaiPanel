package io.github.chinokou.maipanel.core.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/** 单条 back stack 的导航（docs/ARCHITECTURE.md §10.3 第 3、5 条）。 */
@RunWith(AndroidJUnit4::class)
class SimpleNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var navigator: SimpleNavigation? = null

    private val observedViewModels: MutableList<ProbeViewModel> = mutableListOf()

    @Composable
    private fun SimpleNavigationContent(profileKey: () -> String) {
        val owner: ViewModelStoreOwner = remember { viewModelStoreOwnerOf(ViewModelStore()) }
        val navigation: SimpleNavigation = rememberSimpleNavigation(profileKey = profileKey(), start = Home)
        navigator = navigation
        val provider =
            entryProvider<NavKey> {
                entry<Home> { Text(text = "Home") }
                entry<Detail> { key ->
                    val viewModel: ProbeViewModel = viewModel()
                    SideEffect { observedViewModels += viewModel }
                    Text(text = "Detail-${key.id}")
                }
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

    /**
     * `navEntries` 只带保存状态装饰器，不带 ViewModel 装饰器：条目里的 `viewModel()` 退回 Activity
     * 的 owner，两个 key 得到的 ViewModel 不隔离。条目级 ViewModel 的隔离由 [SimpleNavigationContent]
     * 使用的 `decoratedEntries` 用例覆盖。
     */
    @Composable
    private fun NavEntriesContent(profileKey: () -> String) {
        val navigation: SimpleNavigation = rememberSimpleNavigation(profileKey = profileKey(), start = Home)
        navigator = navigation
        val provider =
            entryProvider<NavKey> {
                entry<Home> { Text(text = "Home") }
                entry<Detail> { key -> Text(text = "Detail-${key.id}") }
            }
        NavDisplay(
            entries = navigation.navEntries(entryProvider = provider),
            onBack = { navigation.goBack() },
        )
    }

    private fun navigation(): SimpleNavigation = checkNotNull(navigator)

    @Test
    fun navigateAndGoBack() {
        composeRule.setContent { SimpleNavigationContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
        assertTrue(navigation().canGoBack())

        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()

        composeRule.runOnIdle { assertFalse(navigation().goBack()) }
    }

    @Test
    fun selectAcceptsOnlyStart() {
        composeRule.setContent { SimpleNavigationContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().select(Home) }
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun profileKeyChangeResetsToStartKey() {
        var profileKey: String by mutableStateOf("profile-1")
        composeRule.setContent { SimpleNavigationContent(profileKey = { profileKey }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        composeRule.runOnIdle { profileKey = "profile-2" }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Home").assertIsDisplayed()
        assertFalse(navigation().canGoBack())
    }

    @Test
    fun stateRestorationKeepsBackStack() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { SimpleNavigationContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun navEntriesNavigateAndGoBack() {
        composeRule.setContent { NavEntriesContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
        assertTrue(navigation().canGoBack())

        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()

        composeRule.runOnIdle { assertFalse(navigation().goBack()) }
    }

    @Test
    fun navEntriesStateRestorationKeepsBackStack() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { NavEntriesContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Detail-1").assertIsDisplayed()
        composeRule.runOnIdle { assertTrue(navigation().goBack()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun decoratedEntriesGiveEachKeyOwnViewModel() {
        composeRule.setContent { SimpleNavigationContent(profileKey = { "profile-1" }) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { navigation().navigate(Detail("1")) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { navigation().navigate(Detail("2")) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Detail-2").assertIsDisplayed()
        assertEquals(2, observedViewModels.distinct().size)
    }
}
