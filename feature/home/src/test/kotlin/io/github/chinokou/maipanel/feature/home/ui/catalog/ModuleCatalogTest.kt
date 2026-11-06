package io.github.chinokou.maipanel.feature.home.ui.catalog

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * "全部应用"页的三段配置（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 页面高度取足够大的值，列表的三段都在组合中，测试按标题与顺序定位。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h4000dp-mdpi")
class ModuleCatalogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val callbacks: RecordingCatalogCallbacks = RecordingCatalogCallbacks()

    /** 标题各不相同的模块，界面测试按标题定位。 */
    private val modules: List<ModuleDescriptor> = catalogModules(4)

    @Test
    fun threeSectionsAreShownWithoutWidgets() {
        render(ModuleCatalogUiState(drawerModules = modules))

        composeRule.onNodeWithText(text(R.string.home_catalog_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_section_apps)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_section_bottom_bar)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_section_all)).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText(text(R.string.home_cards_section_visible)).fetchSemanticsNodes().size,
            "全部应用页没有小组件段",
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText(text(R.string.home_cards_sheet_title)).fetchSemanticsNodes().size,
            "全部应用页不出现编辑小组件面板的标题",
        )
        composeRule.onNodeWithText(text(R.string.home_catalog_switch_hint)).assertIsDisplayed()
    }

    @Test
    fun moduleSwitchChangesVisibilityImmediately() {
        render(ModuleCatalogUiState(drawerModules = modules))

        composeRule.onAllNodesWithText(context.getString(R.string.test_catalog_app_title_2)).onLast().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("module-2" to false), callbacks.moduleVisibility)
    }

    @Test
    fun drawerOrderDraftHasSaveAndCancel() {
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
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
        render(ModuleCatalogUiState(drawerModules = modules))

        composeRule.onAllNodesWithContentDescription(text(R.string.home_action_move_down)).onFirst().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("module-1"), callbacks.movedDrawerDown)
    }

    @Test
    fun modulesBeyondCapacityAreMarkedAsNotShown() {
        val manyModules: List<ModuleDescriptor> = catalogModules(8)
        render(ModuleCatalogUiState(drawerModules = manyModules))

        assertEquals(
            1,
            composeRule.onAllNodesWithText(text(R.string.home_catalog_overflow)).fetchSemanticsNodes().size,
            "4 列时多出 1 个应用标为未显示",
        )
        composeRule
            .onNodeWithTag(HomeTestTags.catalogModuleRow("module-8"))
            .assert(hasAnyDescendant(hasText(text(R.string.home_catalog_overflow))))
    }

    @Test
    fun overflowMarkFollowsTheDraftOrder() {
        val manyModules: List<ModuleDescriptor> = catalogModules(8)
        render(
            ModuleCatalogUiState(
                drawerModules = manyModules,
                draftOrder = manyModules.reversed(),
            ),
        )

        composeRule
            .onNodeWithTag(HomeTestTags.catalogModuleRow("module-1"))
            .assert(hasAnyDescendant(hasText(text(R.string.home_catalog_overflow))))
    }

    @Test
    fun bottomBarSectionShowsTheFixedHomeAndMountedModules() {
        val navModules: List<ModuleDescriptor> = listOf(navModule(index = 9))
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                navModules = navModules,
            ),
        )

        val homeTitle: String =
            context.getString(io.github.chinokou.maipanel.core.navigation.R.string.home_module_title)
        composeRule.onNodeWithText(homeTitle).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_catalog_nav_fixed)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.test_catalog_app_title_9)).assertIsDisplayed()
    }

    @Test
    fun bottomBarSectionMountsAndUnmounts() {
        val navModules: List<ModuleDescriptor> = listOf(navModule(index = 9))
        val mountable: List<ModuleDescriptor> = listOf(navModule(index = 10))
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
                navModules = navModules,
                mountableModules = mountable,
            ),
        )

        composeRule.onNodeWithText(text(R.string.home_catalog_nav_remove)).performClick()
        composeRule.onNodeWithText(text(R.string.home_catalog_nav_add)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("nav-9"), callbacks.unmountedNavModules)
        assertEquals(listOf("nav-10"), callbacks.mountedNavModules)
    }

    @Test
    fun bottomBarDraftHasSaveAndCancel() {
        val navModules: List<ModuleDescriptor> = listOf(navModule(index = 9), navModule(index = 10))
        render(
            ModuleCatalogUiState(
                drawerModules = modules,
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
    fun opensAtTheTopWithoutSectionParameter() {
        val listState = LazyListState()
        render(ModuleCatalogUiState(drawerModules = catalogModules(20)), listState = listState)

        assertEquals(0, listState.firstVisibleItemIndex, "全部应用页从顶部开始")
        composeRule.onNodeWithText(text(R.string.home_catalog_section_apps)).assertIsDisplayed()
    }

    private fun catalogModules(count: Int): List<ModuleDescriptor> =
        (1..count).map { index ->
            HomeTestModules.module(
                id = "module-$index",
                group = AreaGroup.entries[index % AreaGroup.entries.size],
                title = catalogTitle(index),
                shortTitle = catalogTitle(index),
            )
        }

    private fun navModule(index: Int): ModuleDescriptor =
        HomeTestModules.module(
            id = "nav-$index",
            group = AreaGroup.Run,
            title = catalogTitle(index),
            shortTitle = catalogTitle(index),
        )

    private fun catalogTitle(index: Int): Int =
        when (index) {
            1 -> R.string.test_catalog_app_title_1
            2 -> R.string.test_catalog_app_title_2
            3 -> R.string.test_catalog_app_title_3
            4 -> R.string.test_catalog_app_title_4
            5 -> R.string.test_catalog_app_title_5
            6 -> R.string.test_catalog_app_title_6
            7 -> R.string.test_catalog_app_title_7
            8 -> R.string.test_catalog_app_title_8
            9 -> R.string.test_catalog_app_title_9
            10 -> R.string.test_catalog_app_title_10
            else -> R.string.test_catalog_app_title_16
        }

    private fun text(resourceId: Int): String = context.getString(resourceId)

    private fun render(
        state: ModuleCatalogUiState,
        listState: LazyListState? = null,
    ) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ModuleCatalogScreen(
                    state = state,
                    columns = 4,
                    callbacks = callbacks.callbacks(),
                    listState = listState ?: rememberLazyListState(),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
