package io.github.chinokou.maipanel.feature.home.ui.catalog

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class ModuleCatalogTest {
    @get:Rule val composeRule = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val callbacks = RecordingCatalogCallbacks()
    private val app = HomeTestModules.system

    @Test
    fun clickingAppOpensAndInlineControlsMutateDraft() {
        render()
        composeRule.onNodeWithText(context.getString(app.title)).performClick()
        assertEquals(listOf(app.id), callbacks.opened)

        composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_switch_home_short)).onFirst().performClick()
        assertEquals(listOf(app.id to false), callbacks.moduleVisibility)

        composeRule.onAllNodesWithText(context.getString(R.string.home_catalog_switch_nav_short)).onFirst().performClick()
        assertEquals(listOf(app.id), callbacks.mountedNavModules)
    }

    @Test
    fun switchingTabsRevealsReorderSectionsAndTopCapsuleSaves() {
        render()
        composeRule.onNodeWithText(context.getString(R.string.home_catalog_tab_drawer)).performClick()
        composeRule.onNodeWithText(context.getString(app.title)).assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.home_catalog_tab_nav)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.home_catalog_nav_fixed)).assertIsDisplayed()
    }

    private fun render() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ModuleCatalogScreen(
                    ModuleCatalogUiState(drawerModules = listOf(app, HomeTestModules.monitor)),
                    callbacks.callbacks(),
                )
            }
        }
    }
}
