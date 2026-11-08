package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 首页卡片的宿主外框、可见条件与状态跟随（docs/ARCHITECTURE.md §11.2）。 */
@RunWith(AndroidJUnit4::class)
class HomeCardHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cardsOccupyTheColumnWidth() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                val prepared = preparedCards(listOf(card(id = "single")))
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(1),
                    modifier = Modifier.width(320.dp).testTag("grid-host"),
                ) {
                    homeCards(cards = prepared)
                }
            }
        }
        composeRule.waitForIdle()

        val hostWidth: Float =
            composeRule
                .onNodeWithTag("grid-host")
                .getBoundsInRoot()
                .let { bounds -> bounds.right.value - bounds.left.value }
        val cardWidth: Float =
            composeRule
                .onNodeWithTag("home-card-single")
                .getBoundsInRoot()
                .let { bounds -> bounds.right.value - bounds.left.value }

        assertEquals("卡片宿主占满网格的当前整行", hostWidth.toDouble(), cardWidth.toDouble(), 1.0)
    }

    @Test
    fun invisibleCardCreatesNoItem() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                val prepared =
                    preparedCards(
                        listOf(
                            card(id = "shown"),
                            card(id = "hidden", visible = false),
                        ),
                    )
                LazyVerticalStaggeredGrid(columns = StaggeredGridCells.Fixed(2)) {
                    homeCards(cards = prepared)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card-shown").assertIsDisplayed()
        composeRule.onNodeWithTag("card-hidden").assertDoesNotExist()
    }

    @Test
    fun stateFollowsCardIdentifierWhenOrderChanges() {
        var cards by
            mutableStateOf(
                listOf(
                    card(id = "first") { CounterCard(id = "first") },
                    card(id = "second") { CounterCard(id = "second") },
                ),
            )
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                val prepared = preparedCards(cards)
                LazyVerticalStaggeredGrid(columns = StaggeredGridCells.Fixed(2)) {
                    homeCards(cards = prepared)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("count-first").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle { cards = cards.reversed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calls-first").assertIsDisplayed()
        composeRule.onNodeWithTag("calls-first").assertTextEquals("调用 1")
        composeRule.onNodeWithTag("calls-second").assertTextEquals("调用 0")
    }

    @Composable
    private fun preparedCards(cards: List<HomeCard>): List<PreparedHomeCard> =
        rememberPreparedHomeCards(cards = cards, viewportIds = emptySet(), homeActive = true)

    private fun card(
        id: String,
        visible: Boolean = true,
        content: @Composable () -> Unit = { MaiText(text = id) },
    ): HomeCard =
        HomeCard(
            id = id,
            title = android.R.string.ok,
            icon = null,
            defaultOrder = 0,
            defaultVisible = true,
            prepare = {
                HomeCardPresentation(
                    visible = visible,
                    content = {
                        Box(modifier = Modifier.fillMaxWidth().height(80.dp).testTag("card-$id")) { content() }
                    },
                )
            },
        )

    @Composable
    private fun CounterCard(id: String) {
        var count: Int by rememberSaveable { mutableIntStateOf(0) }
        MaiButton(
            text = "点击",
            onClick = { count += 1 },
            modifier = Modifier.testTag("count-$id"),
        )
        MaiText(text = "调用 $count", modifier = Modifier.testTag("calls-$id"))
    }
}
