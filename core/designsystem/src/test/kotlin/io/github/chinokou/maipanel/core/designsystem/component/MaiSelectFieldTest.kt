package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 下拉选择的选项显示与选择回调（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiSelectFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val options: List<MaiSelectOption> =
        listOf(
            MaiSelectOption(id = "openai", label = "OpenAI", description = "兼容 OpenAI 接口"),
            MaiSelectOption(id = "gemini", label = "Gemini", description = "Google Gemini 接口"),
        )

    @Test
    fun selectFieldShowsOptionsAndReturnsSelection() {
        val selectedId = mutableStateOf("openai")
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = selectedId.value,
                    onSelect = { id -> selectedId.value = id },
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                )
            }
        }

        composeRule.onNodeWithText("OpenAI").assertExists()
        composeRule.onNodeWithTag("mai-select").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("OpenAI").performClick()
        composeRule.onNodeWithText("Gemini").performClick()

        assertEquals("gemini", selectedId.value)
        composeRule.onNodeWithText("Gemini").assertExists()
    }

    @Test
    fun stateDescriptionAnnouncesCurrentValue() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "gemini",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                    stateDescription = "Gemini",
                )
            }
        }

        composeRule
            .onNodeWithTag("mai-select")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Gemini"))
    }
}
