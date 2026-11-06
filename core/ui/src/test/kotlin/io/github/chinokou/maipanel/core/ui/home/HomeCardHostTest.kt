package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/** 首页卡片的跨度与状态跟随（docs/ARCHITECTURE.md §11.2）。 */
@RunWith(AndroidJUnit4::class)
class HomeCardHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun spansMapToColumns() {
        assertEquals(2, HomeCardSpan.Full.columns)
        assertEquals(1, HomeCardSpan.Half.columns)
    }

    @Test
    fun fullCardIsWiderThanHalfCard() {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LazyVerticalGrid(columns = GridCells.Fixed(4)) {
                    homeCards(
                        cards =
                            listOf(
                                card(id = "full", span = HomeCardSpan.Full) { MaiText(text = "full") },
                                card(id = "half", span = HomeCardSpan.Half) { MaiText(text = "half") },
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val fullWidth = composeRule.onNodeWithTag("card-full").getBoundsInRoot().let { bounds -> bounds.right - bounds.left }
        val halfWidth = composeRule.onNodeWithTag("card-half").getBoundsInRoot().let { bounds -> bounds.right - bounds.left }

        assertEquals("整行卡片占两列，宽度约为半行卡片的两倍", 2f, fullWidth.value / halfWidth.value, 0.2f)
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
        content: @Composable () -> Unit,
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
