package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 进度指示的数值语义与百分比文字（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiProgressTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun progressExposesRangeAndLabel() {
        composeRule.setContent {
            MaiTheme {
                MaiProgress(progress = 0.42f)
            }
        }

        composeRule
            .onNode(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(current = 0.42f, range = 0f..1f, steps = 0),
                ),
            ).assertExists()
        composeRule.onNodeWithText("42 %").assertExists()
    }
}
