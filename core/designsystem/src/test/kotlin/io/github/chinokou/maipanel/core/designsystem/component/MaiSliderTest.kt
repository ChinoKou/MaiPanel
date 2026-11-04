package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 滑块的当前值与状态描述（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiSliderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sliderCarriesValueAsStateDescription() {
        composeRule.setContent {
            MaiTheme {
                MaiSlider(
                    value = 0.7f,
                    onValueChange = {},
                    range = 0f..2f,
                    steps = 19,
                    label = "温度",
                    valueText = "0.70",
                    modifier = Modifier.testTag("mai-slider"),
                )
            }
        }

        composeRule.onNodeWithTag("mai-slider", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("mai-slider").assertHeightIsAtLeast(48.dp)
        composeRule
            .onNode(stateDescription("0.70"), useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun discreteSliderCarriesIndexText() {
        composeRule.setContent {
            MaiTheme {
                MaiSlider(
                    value = 2f,
                    onValueChange = {},
                    range = 0f..4f,
                    steps = 3,
                    label = "重试次数",
                    valueText = "2",
                    modifier = Modifier.testTag("mai-slider"),
                )
            }
        }

        composeRule
            .onNode(stateDescription("2"), useUnmergedTree = true)
            .assertExists()
    }

    private fun stateDescription(value: String): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)
}
