package io.github.chinokou.maipanel.feature.home.ui.home

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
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
import io.github.chinokou.maipanel.feature.home.testCard
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 首页的界面行为（docs/ARCHITECTURE.md §11.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class HomeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val callbacks: RecordingHomeCallbacks = RecordingHomeCallbacks()

    @Test
    fun moduleCellOpensModuleAndMoreOpensCatalog() {
        render(HomeUiState(moduleOrder = HomeTestModules.four, cards = listOf(testCard(id = "status", order = 1))))

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("config")).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf<Destination>(TestModuleDestination("config")), callbacks.openedModules)

        composeRule.onNodeWithTag(HomeTestTags.MORE_CELL).performClick()
        composeRule.waitForIdle()
        assertEquals(1, callbacks.openCatalogCount)
    }

    @Test
    fun topBarEntriesInvokeCallbacks() {
        render(HomeUiState(moduleOrder = HomeTestModules.four))

        composeRule.onNodeWithTag(HomeTestTags.SETTINGS).performClick()
        composeRule.onNodeWithTag(HomeTestTags.SEARCH).performClick()
        composeRule.onNodeWithTag(HomeTestTags.NOTIFICATIONS).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.openSettingsCount)
        assertEquals(1, callbacks.openSearchCount)
        assertEquals(1, callbacks.openNotificationsCount)
    }

    @Test
    fun instanceRowOpensProfileSwitcher() {
        render(HomeUiState(instanceName = "实例一", connection = HomeConnection.Connected))

        composeRule.onNodeWithTag(HomeTestTags.INSTANCE_ROW).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.openProfileSwitcherCount)
        composeRule.onNodeWithText("实例一").assertIsDisplayed()
    }

    @Test
    fun longPressStartsEditingAndToolbarInvokesCompleteAndCancel() {
        val state = mutableStateOf(HomeUiState(moduleOrder = HomeTestModules.four))
        composeRule.setContent {
            Host { HomeScreen(state = state.value, callbacks = callbacks.callbacks()) }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("system")).performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(1, callbacks.startEditCount)

        composeRule.runOnIdle {
            state.value =
                state.value.copy(
                    edit = HomeEditState(moduleOrder = HomeTestModules.four, hiddenModules = emptyList()),
                )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(HomeTestTags.EDIT_CANCEL).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTestTags.EDIT_CANCEL).performClick()
        composeRule.onNodeWithTag(HomeTestTags.EDIT_COMPLETE).performClick()
        composeRule.waitForIdle()

        assertEquals(1, callbacks.cancelEditCount)
        assertEquals(1, callbacks.completeEditCount)
    }

    @Test
    fun editModeHidesModulesAndHiddenPanelRestoresThem() {
        val hidden: ModuleDescriptor = HomeTestModules.plugins
        val visible: List<ModuleDescriptor> = HomeTestModules.four - hidden
        render(
            HomeUiState(
                moduleOrder = visible,
                hiddenModules = listOf(hidden),
                edit = HomeEditState(moduleOrder = visible, hiddenModules = listOf(hidden)),
            ),
        )

        composeRule.onNodeWithTag(HomeTestTags.moduleCell("system")).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("system"), callbacks.toggledHiddenModules)

        composeRule.onNodeWithTag(HomeTestTags.HIDDEN_PANEL).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(hidden.title)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("system", "plugins"), callbacks.toggledHiddenModules)
    }

    @Test
    fun editModeOffersMoveActionsForScreenReaders() {
        render(HomeUiState(moduleOrder = HomeTestModules.four, edit = editState(HomeTestModules.four)))

        val actions: List<String> =
            composeRule
                .onNodeWithTag(HomeTestTags.moduleCell("monitor"))
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .map { action -> action.label }

        assertTrue(actions.contains(context.getString(R.string.home_action_move_up)))
        assertTrue(actions.contains(context.getString(R.string.home_action_move_down)))
        assertTrue(actions.contains(context.getString(R.string.home_action_hide_module)))
    }

    @Test
    fun fontScaleTwoUsesFourColumnsAndCutsModulesAtSeven() {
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
    fun editModeBackPressCancelsEditing() {
        render(HomeUiState(moduleOrder = HomeTestModules.four, edit = editState(HomeTestModules.four)))

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        assertEquals(1, callbacks.cancelEditCount)
    }

    @Test
    fun draggingModuleMovesItWithinModuleOrder() {
        val modules: List<ModuleDescriptor> = HomeTestModules.four
        val state =
            mutableStateOf(
                HomeUiState(
                    moduleOrder = modules,
                    edit = HomeEditState(moduleOrder = modules, hiddenModules = emptyList()),
                ),
            )
        callbacks.onMoved = { from, to ->
            val draft: HomeEditState = checkNotNull(state.value.edit)
            state.value = state.value.copy(edit = draft.copy(moduleOrder = moveItem(draft.moduleOrder, from, to)))
        }
        composeRule.setContent {
            Host { HomeScreen(state = state.value, callbacks = callbacks.callbacks()) }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(HomeTestTags.moduleDragHandle("system"), useUnmergedTree = true).performTouchInput {
            down(center)
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(100f, 0f),
            )
            advanceEventTime(20)
            moveBy(
                androidx.compose.ui.geometry
                    .Offset(40f, 0f),
            )
            advanceEventTime(20)
            up()
        }
        composeRule.waitForIdle()

        val move: Pair<Int, Int> = checkNotNull(callbacks.movedModules.firstOrNull()) { "拖动应触发排序回调" }
        assertEquals(0, move.first, "拖动第一个模块时回调的起始下标是 0")
        assertTrue(move.second > 0, "目标下标向后移动")
        assertEquals(
            moveItem(modules, from = move.first, to = move.second).map { module -> module.id },
            state.value.edit
                ?.moduleOrder
                ?.map { module -> module.id },
            "拖动后模块顺序按模块列表下标更新",
        )
    }

    private fun editState(modules: List<ModuleDescriptor>): HomeEditState =
        HomeEditState(moduleOrder = modules, hiddenModules = emptyList())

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
