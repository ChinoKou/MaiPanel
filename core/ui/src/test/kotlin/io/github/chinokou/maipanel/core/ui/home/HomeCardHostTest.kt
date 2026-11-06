package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 首页小组件的相对跨度与状态跟随（docs/ARCHITECTURE.md §11.2）。 */
@RunWith(AndroidJUnit4::class)
class HomeCardHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fullCardTakesTheWholeRow() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(5)) {
                    homeCards(cards = listOf(card(id = "full", span = HomeCardSpan.Full)))
                }
            }
        }
        composeRule.waitForIdle()

        val fullWidth: Float =
            composeRule
                .onNodeWithTag("card-full")
                .getBoundsInRoot()
                .let { bounds -> bounds.right.value - bounds.left.value }
        assertTrue("整行小组件有可读宽度", fullWidth > 0f)
    }

    @Test
    fun fullCardFillsTheWholeRow() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                Box(modifier = Modifier.width(300.dp).testTag("grid-host")) {
                    LazyVerticalGrid(columns = GridCells.Fixed(5)) {
                        homeCards(cards = listOf(card(id = "full", span = HomeCardSpan.Full)))
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val hostWidth: Float =
            composeRule
                .onNodeWithTag("grid-host")
                .getBoundsInRoot()
                .let { bounds -> bounds.right.value - bounds.left.value }
        val fullWidth: Float =
            composeRule
                .onNodeWithTag("card-full")
                .getBoundsInRoot()
                .let { bounds -> bounds.right.value - bounds.left.value }

        assertEquals("整行小组件占满网格的当前整行", hostWidth.toDouble(), fullWidth.toDouble(), 1.0)
    }

    @Test
    fun twoHalfCardsShareOneRowInFiveColumns() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(5)) {
                    homeCards(
                        cards =
                            listOf(
                                card(id = "first", span = HomeCardSpan.Half),
                                card(id = "second", span = HomeCardSpan.Half),
                                card(id = "full", span = HomeCardSpan.Full),
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val first = composeRule.onNodeWithTag("card-first").getBoundsInRoot()
        val second = composeRule.onNodeWithTag("card-second").getBoundsInRoot()
        val full = composeRule.onNodeWithTag("card-full").getBoundsInRoot()
        val firstWidth: Float = first.right.value - first.left.value
        val secondWidth: Float = second.right.value - second.left.value
        val fullWidth: Float = full.right.value - full.left.value

        assertEquals("两张半行小组件同排", first.top.value.toDouble(), second.top.value.toDouble(), 0.5)
        assertEquals("两张半行小组件等宽", firstWidth.toDouble(), secondWidth.toDouble(), 0.5)
        assertTrue("半行小组件宽度小于整行的一半以上", fullWidth > firstWidth * 2)
    }

    @Test
    fun twoHalfCardsShareOneRowInFourColumns() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(4)) {
                    homeCards(
                        cards =
                            listOf(
                                card(id = "first", span = HomeCardSpan.Half),
                                card(id = "second", span = HomeCardSpan.Half),
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val first = composeRule.onNodeWithTag("card-first").getBoundsInRoot()
        val second = composeRule.onNodeWithTag("card-second").getBoundsInRoot()
        val firstWidth: Float = first.right.value - first.left.value
        val secondWidth: Float = second.right.value - second.left.value
        assertEquals("四列时两张半行小组件同排", first.top.value.toDouble(), second.top.value.toDouble(), 0.5)
        assertEquals(firstWidth.toDouble(), secondWidth.toDouble(), 0.5)
    }

    @Test
    fun stateFollowsCardIdentifierWhenOrderChanges() {
        var cards by mutableStateOf(
            listOf(
                card(id = "first") { CounterCard(id = "first") },
                card(id = "second") { CounterCard(id = "second") },
            ),
        )
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(2)) {
                    homeCards(cards = cards)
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

    private fun card(
        id: String,
        span: HomeCardSpan = HomeCardSpan.Half,
        content: @Composable () -> Unit = { MaiText(text = id) },
    ): HomeCard =
        HomeCard(
            id = id,
            title = android.R.string.ok,
            defaultOrder = 0,
            defaultSpan = span,
            content = {
                Column(modifier = Modifier.fillMaxWidth().height(80.dp).testTag("card-$id")) { content() }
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
