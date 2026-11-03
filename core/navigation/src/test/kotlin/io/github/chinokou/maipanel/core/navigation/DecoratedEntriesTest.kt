package io.github.chinokou.maipanel.core.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/** 条目装饰器与 ViewModel 作用域（docs/ARCHITECTURE.md §10.3 第 4、5 条）。 */
@RunWith(AndroidJUnit4::class)
class DecoratedEntriesTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val observedViewModels: MutableList<ProbeViewModel> = mutableListOf()

    @Composable
    private fun ProbeContent(
        viewModelScopeKey: () -> String,
        recomposeKey: () -> Int,
    ) {
        val owner: ViewModelStoreOwner = remember { viewModelStoreOwnerOf(ViewModelStore()) }
        val navigation: SimpleNavigation = rememberSimpleNavigation(profileKey = "profile-1", start = Home)
        val provider =
            entryProvider<NavKey> {
                entry<Home> {
                    recomposeKey()
                    val viewModel: ProbeViewModel = viewModel()
                    SideEffect { observedViewModels += viewModel }
                    var clicks: Int by rememberSaveable { mutableIntStateOf(0) }
                    Column {
                        Text(text = "clicks-$clicks")
                        Button(onClick = { clicks++ }) { Text(text = "加一") }
                    }
                }
            }
        NavDisplay(
            entries =
                navigation.decoratedEntries(
                    entryProvider = provider,
                    viewModelStoreOwner = owner,
                    viewModelScopeKey = viewModelScopeKey(),
                ),
            onBack = { navigation.goBack() },
        )
    }

    @Test
    fun changingScopeKeyReplacesViewModelAndKeepsSaveableState() {
        var scopeKey: String by mutableStateOf("session-1")
        composeRule.setContent { ProbeContent(viewModelScopeKey = { scopeKey }, recomposeKey = { 0 }) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("clicks-0").assertExists()
        composeRule.onNodeWithText("加一").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("clicks-1").assertExists()
        assertEquals(1, observedViewModels.distinct().size)

        composeRule.runOnIdle { scopeKey = "session-2" }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("clicks-1").assertExists()
        assertEquals(2, observedViewModels.distinct().size)
    }

    @Test
    fun sameScopeKeyKeepsSameViewModelAcrossRecomposition() {
        var unrelated: Int by mutableIntStateOf(0)
        composeRule.setContent { ProbeContent(viewModelScopeKey = { "session-1" }, recomposeKey = { unrelated }) }
        composeRule.waitForIdle()
        assertEquals(1, observedViewModels.distinct().size)

        composeRule.runOnIdle { unrelated = 1 }
        composeRule.waitForIdle()

        assertEquals(1, observedViewModels.distinct().size)
    }
}
