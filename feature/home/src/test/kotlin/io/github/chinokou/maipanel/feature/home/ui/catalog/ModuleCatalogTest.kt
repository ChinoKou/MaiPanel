package io.github.chinokou.maipanel.feature.home.ui.catalog

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalogSection
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.testCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * "全部模块"页的四段配置（docs/ARCHITECTURE.md §11.2）。
 *
 * 页面高度取足够大的值，列表的所有分段都在组合中，测试按标题与顺序定位。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h4000dp-mdpi")
class ModuleCatalogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val callbacks: RecordingCatalogCallbacks = RecordingCatalogCallbacks()

    /** 标题各不相同的模块，界面测试按标题定位。 */
    private val modules: List<ModuleDescriptor> =
        listOf(
            HomeTestModules.module(id = "monitor", group = AreaGroup.Run, title = android.R.string.copy),
            HomeTestModules.module(id = "system", group = AreaGroup.Run, title = android.R.string.paste),
            HomeTestModules.module(id = "config", group = AreaGroup.Configure, title = android.R.string.cut),
            HomeTestModules.module(id = "plugins", group = AreaGroup.Configure, title = android.R.string.selectAll),
        )

    /** 卡片标题与模块标题不同，界面测试按标题定位。 */
    private val cards =
        listOf(
            testCard(id = "status", order = 1, title = android.R.string.yes),
            testCard(id = "news", order = 2, title = android.R.string.no),
        )

    @Test
    fun fourSectionsAreShown() {
        render(ModuleCatalogUiState(drawerModules = modules, cards = cards))

        composeRule.onNodeWithText(text(R.string.home_catalog_section_drawer)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_section_cards)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_section_bottom_bar)).assertIsDisplayed()
        composeRule.onAllNodesWithText(text(R.string.home_catalog_section_all)).onFirst().assertIsDisplayed()
    }

    @Test
    fun moduleSwitchChangesVisibilityImmediately() {
        render(ModuleCatalogUiState(drawerModules = modules, cards = cards))

        composeRule.onAllNodesWithText(context.getString(android.R.string.paste)).onLast().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("system" to false), callbacks.moduleVisibility)
    }

    @Test
    fun cardOrderAndVisibilityInvokeCallbacks() {
        render(ModuleCatalogUiState(drawerModules = modules, cards = cards))

        composeRule
            .onAllNodes(hasContentDescription(text(R.string.home_action_move_down)) and isEnabled())
            .onLast()
            .performClick()
        composeRule.onNodeWithText(context.getString(android.R.string.yes)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("status"), callbacks.movedCardsDown)
        assertEquals(listOf("status" to false), callbacks.cardVisibility)
    }

    @Test
    fun drawerOrderDraftHasSaveAndCancel() {
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                cards = cards,
                draftOrder = modules.reversed(),
            ),
        )

        composeRule.onNodeWithText(text(R.string.home_catalog_save_order)).performClick()
        composeRule.onNodeWithText(text(R.string.home_catalog_cancel_order)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.savedOrderCount)
        assertEquals(1, callbacks.cancelledOrderCount)
    }

    @Test
    fun drawerMoveActionsOfferUpAndDown() {
        render(ModuleCatalogUiState(drawerModules = modules, cards = cards))

        composeRule.onAllNodesWithContentDescription(text(R.string.home_action_move_down)).onFirst().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("monitor"), callbacks.movedDrawerDown)
    }

    @Test
    fun modulesBeyondCapacityAreMarkedAsNotShown() {
        val manyModules: List<ModuleDescriptor> =
            (1..8).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        render(ModuleCatalogUiState(drawerModules = manyModules))

        assertEquals(
            1,
            composeRule.onAllNodesWithText(text(R.string.home_catalog_overflow)).fetchSemanticsNodes().size,
            "4 列时多出 1 个模块标为未显示",
        )
    }

    @Test
    fun bottomBarSectionShowsTheFixedHomeAndMountedModules() {
        val navModules: List<ModuleDescriptor> =
            listOf(
                HomeTestModules.module(id = "monitor", group = AreaGroup.Run, title = android.R.string.copy),
            )
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                cards = cards,
                navModules = navModules,
            ),
        )

        val homeTitle: String =
            context.getString(io.github.chinokou.maipanel.core.navigation.R.string.home_module_title)
        composeRule.onNodeWithText(homeTitle).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_nav_fixed)).assertIsDisplayed()
        composeRule.onAllNodesWithText(context.getString(android.R.string.copy)).onFirst().assertIsDisplayed()
    }

    @Test
    fun bottomBarSectionMountsAndUnmounts() {
        val navModules: List<ModuleDescriptor> =
            listOf(HomeTestModules.module(id = "monitor", group = AreaGroup.Run, title = android.R.string.copy))
        val mountable: List<ModuleDescriptor> =
            listOf(HomeTestModules.module(id = "system", group = AreaGroup.Run, title = android.R.string.paste))
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                cards = cards,
                navModules = navModules,
                mountableModules = mountable,
            ),
        )

        composeRule.onNodeWithText(text(R.string.home_catalog_nav_remove)).performClick()
        composeRule.onNodeWithText(text(R.string.home_catalog_nav_add)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("monitor"), callbacks.unmountedNavModules)
        assertEquals(listOf("system"), callbacks.mountedNavModules)
    }

    @Test
    fun bottomBarDraftHasSaveAndCancel() {
        val navModules: List<ModuleDescriptor> =
            listOf(
                HomeTestModules.module(id = "monitor", group = AreaGroup.Run, title = android.R.string.copy),
                HomeTestModules.module(id = "system", group = AreaGroup.Run, title = android.R.string.paste),
            )
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                cards = cards,
                navModules = navModules,
                draftNavOrder = navModules.reversed(),
            ),
        )

        composeRule.onNodeWithText(text(R.string.home_catalog_save_order)).performClick()
        composeRule.onNodeWithText(text(R.string.home_catalog_cancel_order)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.savedNavOrderCount)
        assertEquals(1, callbacks.cancelledNavOrderCount)
    }

    @Test
    fun bottomBarRejectionMessageIsShownAndDismissed() {
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                cards = cards,
                navMessage = R.string.home_catalog_nav_limit,
            ),
        )

        composeRule.onNodeWithText(text(R.string.home_catalog_nav_limit)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_nav_dismiss)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.dismissedNavMessageCount)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun opensAtTheRequestedSection() {
        val manyModules: List<ModuleDescriptor> =
            (1..20).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val listState = LazyListState()
        render(
            ModuleCatalogUiState(drawerModules = manyModules, cards = cards),
            initialSection = ModuleCatalogSection.Cards,
            listState = listState,
        )

        assertEquals(
            ModuleCatalogSection.Cards.ordinal,
            listState.firstVisibleItemIndex,
            "打开时列表定位到卡片分段",
        )
        composeRule.onNodeWithText(text(R.string.home_catalog_section_cards)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun opensAtTheAllModulesSectionInALongList() {
        val manyModules: List<ModuleDescriptor> =
            (1..20).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val listState = LazyListState()
        render(
            ModuleCatalogUiState(drawerModules = manyModules, cards = cards),
            initialSection = ModuleCatalogSection.AllModules,
            listState = listState,
        )

        assertEquals(
            ModuleCatalogSection.AllModules.ordinal,
            listState.firstVisibleItemIndex,
            "长列表下第四段能停在列表顶部",
        )
        composeRule.onAllNodesWithText(text(R.string.home_catalog_section_all)).onLast().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun positionsAfterTheContentArrives() {
        val manyModules: List<ModuleDescriptor> =
            (1..20).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val listState = LazyListState()
        var state: ModuleCatalogUiState by mutableStateOf(ModuleCatalogUiState())
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ModuleCatalogScreen(
                    state = state,
                    columns = 4,
                    callbacks = callbacks.callbacks(),
                    initialSection = ModuleCatalogSection.AllModules,
                    listState = listState,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { state = ModuleCatalogUiState(drawerModules = manyModules, cards = cards) }
        composeRule.waitForIdle()

        assertEquals(
            ModuleCatalogSection.AllModules.ordinal,
            listState.firstVisibleItemIndex,
            "内容在首帧之后到达时也定位到请求的分段",
        )
        composeRule.onAllNodesWithText(text(R.string.home_catalog_section_all)).onLast().assertIsDisplayed()
    }

    private fun text(resourceId: Int): String = context.getString(resourceId)

    private fun render(
        state: ModuleCatalogUiState,
        initialSection: ModuleCatalogSection = ModuleCatalogSection.Drawer,
        listState: LazyListState? = null,
    ) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ModuleCatalogScreen(
                    state = state,
                    columns = 4,
                    callbacks = callbacks.callbacks(),
                    initialSection = initialSection,
                    listState = listState ?: rememberLazyListState(),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
