package io.github.chinokou.maipanel.feature.home.ui.cards

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.HomeCardSpan
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.testCard
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 编辑小组件面板的界面行为（docs/ARCHITECTURE.md §10.2、§11.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class HomeCardsSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class Recorded {
        var doneClicks: Int = 0
        val added: MutableList<String> = mutableListOf()
        val removed: MutableList<String> = mutableListOf()
        val movedUp: MutableList<String> = mutableListOf()
        val movedDown: MutableList<String> = mutableListOf()
    }

    private val recorded = Recorded()

    private val visibleCards: List<HomeCard> =
        listOf(
            testCard(id = "status", order = 1, title = R.string.test_widget_title_status),
            testCard(id = "news", order = 2, title = R.string.test_widget_title_news, span = HomeCardSpan.Full),
        )

    private val hiddenCards: List<HomeCard> =
        listOf(testCard(id = "extra", order = 3, title = R.string.test_widget_title_status))

    @Test
    fun twoSectionsAreShownWithoutApps() {
        render(HomeCardsUiState(visibleCards = visibleCards, hiddenCards = hiddenCards))

        composeRule.onNodeWithTag(HomeTestTags.CARDS_SHEET).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_cards_sheet_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_cards_section_visible)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_cards_section_hidden)).assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(context.getString(R.string.test_app_title_alpha)).fetchSemanticsNodes().isEmpty(),
            "编辑小组件面板不出现应用条目",
        )
    }

    @Test
    fun addRemoveAndMoveCallbacksFire() {
        render(HomeCardsUiState(visibleCards = visibleCards, hiddenCards = hiddenCards))

        composeRule.onNodeWithText(context.getString(R.string.home_cards_action_add)).performClick()
        composeRule.onAllNodesWithText(context.getString(R.string.home_cards_action_remove)).onFirst().performClick()
        composeRule
            .onAllNodes(hasContentDescription(context.getString(R.string.home_action_move_down)) and isEnabled())
            .onFirst()
            .performClick()
        composeRule
            .onAllNodes(hasContentDescription(context.getString(R.string.home_action_move_up)) and isEnabled())
            .onFirst()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("extra"), recorded.added)
        assertEquals(listOf("status"), recorded.removed)
        assertEquals(listOf("status"), recorded.movedDown)
        assertEquals(listOf("news"), recorded.movedUp)
    }

    @Test
    fun doneClosesThePanelWithoutExtraState() {
        render(HomeCardsUiState(visibleCards = visibleCards))

        composeRule.onNodeWithText(context.getString(R.string.home_cards_action_done)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, recorded.doneClicks)
    }

    @Test
    fun manyWidgetsScrollWhileDoneStaysReachable() {
        val manyCards: List<HomeCard> =
            (1..tallListSize()).map { index ->
                testCard(
                    id = "card-$index",
                    order = index,
                    title = if (index % 2 == 0) R.string.test_widget_title_status else R.string.test_widget_title_news,
                )
            }
        render(HomeCardsUiState(visibleCards = manyCards))

        composeRule.onNodeWithText(context.getString(R.string.home_cards_action_done)).assertIsDisplayed()
        val scrollables: Int =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .fetchSemanticsNodes()
                .size
        assertEquals(1, scrollables, "小组件列表数量多时面板内容可滚动")
    }

    private fun tallListSize(): Int = 20

    private fun render(state: HomeCardsUiState) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                HomeCardsSheet(
                    state = state,
                    callbacks =
                        HomeCardsCallbacks(
                            onDone = { recorded.doneClicks += 1 },
                            onAddCard = { cardId -> recorded.added += cardId },
                            onRemoveCard = { cardId -> recorded.removed += cardId },
                            onMoveCardUp = { cardId -> recorded.movedUp += cardId },
                            onMoveCardDown = { cardId -> recorded.movedDown += cardId },
                        ),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
