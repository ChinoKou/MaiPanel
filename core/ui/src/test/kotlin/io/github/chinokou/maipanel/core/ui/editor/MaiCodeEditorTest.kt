package io.github.chinokou.maipanel.core.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hrm.codehigh.ast.TokenType
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 语法高亮的代码编辑器（docs/ARCHITECTURE.md §11.6 第 6 条）。
 *
 * 分词区间覆盖全文并给出语法分类；高亮不改写原文；超大文本进入只读分块模式；注册表只在首次组合
 * 初始化一次。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiCodeEditorTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun jsonTokensCoverTheWholeTextWithCategories() {
        val json: String = """{"name": "value", "count": 42, "ok": true}"""

        val tokens: List<HighlightRange> = tokenize(text = json, lexer = CodeLanguages.lexerOf(CodeLanguage.Json))

        var nextStart: Int = 0
        tokens.forEach { token ->
            assertEquals("分词区间之间有间隙", nextStart, token.range.first)
            nextStart = token.range.last + 1
        }
        assertEquals("分词区间没有覆盖全文", json.length, nextStart)
        assertTrue("JSON 的键没有被标成关键字", tokens.any { token -> token.type == TokenType.KEYWORD })
        assertTrue("JSON 的字符串值没有被标成字符串", tokens.any { token -> token.type == TokenType.STRING })
        assertTrue("JSON 的数字没有被标成数字", tokens.any { token -> token.type == TokenType.NUMBER })
    }

    @Test
    fun highlightingKeepsTheOriginalText() {
        val json: String = """{"name": "value"}"""
        val state = TextFieldState(json)

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiCodeEditor(
                    state = state,
                    language = CodeLanguage.Json,
                    modifier = Modifier.height(160.dp),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertTextEquals(json)
        state.setTextAndPlaceCursorAtEnd("{}")
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertTextEquals("{}")
    }

    @Test
    fun largeTextIsReadOnlyAndExplained() {
        val large: String = "x".repeat(512 * 1024 + 1)
        val state = TextFieldState(large)

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiCodeEditor(state = state, language = CodeLanguage.Json)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("文本超过编辑上限，已切换为只读分块显示。").assertExists()
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun registryInitializesOnceOnTheMainThread() {
        val first = TextFieldState("{}")
        val second = TextFieldState("{}")

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                Column {
                    MaiCodeEditor(state = first, language = CodeLanguage.Json)
                    MaiCodeEditor(state = second, language = CodeLanguage.Json)
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals("同一语言的分词器初始化了多次", 1, CodeLanguages.initializationCount(CodeLanguage.Json))
        assertTrue("注册表初始化没有发生在主线程", CodeLanguages.initializedOnMainThread())
    }
}
