package io.github.chinokou.maipanel.feature.home.ui.home

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.TestModuleDestination
import io.github.chinokou.maipanel.feature.home.domain.InstancePulse
import io.github.chinokou.maipanel.feature.home.domain.InstancePulseStatus
import io.github.chinokou.maipanel.feature.home.testCard
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 首页的界面行为（docs/ARCHITECTURE.md §10.2、§11.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class HomeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val callbacks: RecordingHomeCallbacks = RecordingHomeCallbacks()

    @Test
    fun drawerCardShowsAppsAndMoreOpensCatalog() {
        render(HomeUiState(moduleOrder = HomeTestModules.four, cards = listOf(testCard(id = "status", order = 1))))

        composeRule
            .onNodeWithTag(HomeTestTags.moduleCell("config"))
            .assert(hasAnyAncestor(hasTestTag(HomeTestTags.DRAWER_CARD)))
            .performClick()
        composeRule.waitForIdle()
        assertEquals(listOf<Destination>(TestModuleDestination("config")), callbacks.openedModules)

        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).performClick()
        composeRule.waitForIdle()
        assertEquals(1, callbacks.openCatalogCount)
    }

    @Test
    fun cardEntryOpensTheWidgetPanel() {
        render(HomeUiState(moduleOrder = HomeTestModules.four))

        composeRule.onNodeWithTag(HomeTestTags.CARD_ENTRY).assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.openCardsCount)
        composeRule.onNodeWithText(context.getString(R.string.home_card_entry_title)).assertIsDisplayed()
    }

    @Test
    fun topBarEntriesInvokeCallbacks() {
        render(HomeUiState(moduleOrder = HomeTestModules.four))

        composeRule.onNodeWithTag(HomeTestTags.MENU).performClick()
        composeRule.onNodeWithTag(HomeTestTags.SEARCH).performClick()
        composeRule.onNodeWithTag(HomeTestTags.NOTIFICATIONS).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.openMenuCount)
        assertEquals(1, callbacks.openSearchCount)
        assertEquals(1, callbacks.openNotificationsCount)
    }

    @Test
    fun instanceCardOpensProfileSwitcher() {
        render(HomeUiState(instanceName = "实例一", connection = HomeConnection.Connected))

        composeRule.onNodeWithTag(HomeTestTags.INSTANCE_ROW).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.openProfileSwitcherCount)
        composeRule.onNodeWithText("实例一").assertIsDisplayed()
    }

    @Test
    fun instanceCardShowsHeartbeatLatency() {
        composeRule.mainClock.autoAdvance = false
        render(
            HomeUiState(
                instanceName = "实例一",
                pulse = InstancePulse(status = InstancePulseStatus.Reachable, latencyMillis = 12),
            ),
        )
        composeRule.mainClock.advanceTimeBy(1_000L)

        composeRule.onNodeWithText("12 ms").assertIsDisplayed()
    }

    @Test
    fun instanceCardShowsTheHeartbeatDot() {
        composeRule.mainClock.autoAdvance = false
        render(
            HomeUiState(
                instanceName = "实例一",
                pulse = InstancePulse(status = InstancePulseStatus.Reachable, latencyMillis = 12),
            ),
        )
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(HomeTestTags.INSTANCE_PULSE_DOT, useUnmergedTree = true).assertExists()
    }

    @Test
    fun instanceCardShowsUnreachableLink() {
        render(
            HomeUiState(
                instanceName = "实例一",
                pulse = InstancePulse(status = InstancePulseStatus.Unreachable, consecutiveFailures = 2),
            ),
        )

        composeRule.onNodeWithText(context.getString(R.string.home_instance_pulse_unreachable)).assertIsDisplayed()
    }

    @Test
    fun noEditModeOrHiddenPanelIsOffered() {
        render(HomeUiState(moduleOrder = HomeTestModules.four))

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("system")).performTouchInput { longClick() }
        composeRule.waitForIdle()

        assertTrue(
            composeRule.onAllNodesWithText(context.getString(R.string.home_cards_action_done)).fetchSemanticsNodes().isEmpty(),
            "首页没有编辑态的完成按钮",
        )
        assertTrue(
            composeRule
                .onAllNodesWithText(context.getString(R.string.home_cards_section_visible))
                .fetchSemanticsNodes()
                .isEmpty(),
            "长按应用格不打开编辑小组件面板",
        )
        assertTrue(
            composeRule
                .onAllNodesWithText(context.getString(R.string.home_catalog_section_apps))
                .fetchSemanticsNodes()
                .isEmpty(),
            "长按应用格不打开全部应用页",
        )
    }

    @Test
    fun fontScaleTwoUsesFourColumnsAndCutsTheDrawerAtSeven() {
        val modules: List<ModuleDescriptor> =
            (1..8).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                Host { HomeScreen(state = HomeUiState(moduleOrder = modules), callbacks = callbacks.callbacks()) }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-7")).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-8")).assertDoesNotExist()
    }

    @Test
    fun thePageHasASingleScrollableContainer() {
        render(HomeUiState(moduleOrder = HomeTestModules.four, cards = listOf(testCard(id = "status", order = 1))))

        val scrollables: Int =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .fetchSemanticsNodes()
                .size

        assertEquals(1, scrollables, "首页只有外层网格可滚动，抽屉卡与小组件不嵌套惰性容器")
    }

    @Test
    fun drawerCardCapacityFollowsTheWindowWidth() {
        val modules: List<ModuleDescriptor> =
            (1..10).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        render(HomeUiState(moduleOrder = modules))

        // 360dp 窗口下抽屉卡与"全部应用"页同为 5 列，容量 9。
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-9")).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.moduleCell("module-10")).assertDoesNotExist()
    }

    private fun render(state: HomeUiState) {
        composeRule.setContent {
            Host { HomeScreen(state = state, callbacks = callbacks.callbacks()) }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        MaiTheme(darkTheme = false, dynamicColor = false) {
            content()
        }
    }
}
