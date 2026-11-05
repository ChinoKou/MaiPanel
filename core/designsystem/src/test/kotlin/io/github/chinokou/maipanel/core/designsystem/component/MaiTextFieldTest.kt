package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 输入框的标签、错误文字与文字写入（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiTextFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun textFieldCarriesLabelAndAcceptsInput() {
        var value: String by mutableStateOf("原值")
        composeRule.setContent {
            MaiTheme {
                MaiTextField(
                    value = value,
                    onValueChange = { updated -> value = updated },
                    label = "实例名称",
                    helperText = "显示在连接列表里",
                    modifier = Modifier.testTag("mai-text-field"),
                )
            }
        }

        composeRule.onNodeWithText("实例名称").assertExists()
        composeRule.onNodeWithText("显示在连接列表里").assertExists()
        composeRule.onNodeWithTag("mai-text-field").assert(hasSetTextAction())
        composeRule.onNodeWithTag("mai-text-field").performTextReplacement("新名称")
        composeRule.waitForIdle()
        assertEquals("新名称", value)
        composeRule.onNodeWithTag("mai-text-field").assertTextContains("新名称")
    }

    @Test
    fun errorTextIsAnnouncedByLiveRegion() {
        composeRule.setContent {
            MaiTheme {
                MaiTextField(
                    value = "",
                    onValueChange = {},
                    label = "实例名称",
                    errorText = "必填",
                )
            }
        }

        composeRule
            .onNodeWithText("必填", useUnmergedTree = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun stateFieldInsertsTextAtTheCursorPosition() {
        val state = TextFieldState("abcd")
        state.edit { selection = TextRange(2) }
        composeRule.setContent {
            MaiTheme {
                MaiTextField(
                    state = state,
                    label = "备注",
                    modifier = Modifier.testTag("mai-text-field"),
                )
            }
        }

        composeRule.onNodeWithTag("mai-text-field").performInsertAtCursor("XY")

        assertEquals("abXYcd", state.text.toString())
    }

    @Test
    fun valueFieldInsertsTextAtTheCursorInsteadOfAppending() {
        var value: String by mutableStateOf("abcd")
        composeRule.setContent {
            MaiTheme {
                MaiTextField(
                    value = value,
                    onValueChange = { updated -> value = updated },
                    label = "实例名称",
                    modifier = Modifier.testTag("mai-text-field"),
                )
            }
        }

        // 初始光标的默认位置在文字开头；追加实现会得到 abcdXY，光标处插入得到 XYabcd。
        composeRule.onNodeWithTag("mai-text-field").performInsertAtCursor("XY")

        assertEquals("XYabcd", value)
    }

    private fun SemanticsNodeInteraction.performInsertAtCursor(text: String) {
        performSemanticsAction(SemanticsActions.InsertTextAtCursor) { action ->
            action(AnnotatedString(text))
        }
    }
}
