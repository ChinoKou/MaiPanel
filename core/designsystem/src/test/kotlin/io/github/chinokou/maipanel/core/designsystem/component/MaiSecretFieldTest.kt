package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 密码输入的语义（docs/ARCHITECTURE.md §9.2、§11.4 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiSecretFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val plaintext: String = "hunter2"

    @Test
    fun secretFieldHidesValue() {
        val state = TextFieldState(plaintext)
        composeRule.setContent {
            MaiTheme {
                MaiSecretField(
                    state = state,
                    label = "访问令牌",
                    modifier = Modifier.testTag("mai-secret-field"),
                )
            }
        }

        // 合并与未合并语义树都遍历，任何节点都不出现明文。
        assertNoPlaintextInTree(plaintext, useUnmergedTree = false)
        assertNoPlaintextInTree(plaintext, useUnmergedTree = true)
        composeRule.onNodeWithTag("mai-secret-field").assertContentDescriptionEquals("访问令牌")

        // 读屏软件经 SetText 写入 TextFieldState；写入后语义里仍是等长遮挡文字。
        composeRule
            .onNodeWithTag("mai-secret-field")
            .assert(hasSetTextAction())
            .performSemanticsAction(SemanticsActions.SetText) { action ->
                action(AnnotatedString("newsecret"))
            }
        composeRule.waitForIdle()
        assertEquals("newsecret", state.text.toString())
        assertNoPlaintextInTree("newsecret", useUnmergedTree = false)
        assertNoPlaintextInTree("newsecret", useUnmergedTree = true)
        composeRule.onNodeWithTag("mai-secret-field").assert(maskedEditableText("newsecret"))

        // 显示切换后语义恢复为原文，隐藏后再次遮挡。
        composeRule.onNodeWithTag(MaiTestTags.SECRET_TOGGLE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertPlaintextInMergedTree("newsecret")

        composeRule.onNodeWithTag(MaiTestTags.SECRET_TOGGLE, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertNoPlaintextInTree("newsecret", useUnmergedTree = false)
        assertNoPlaintextInTree("newsecret", useUnmergedTree = true)
    }

    @Test
    fun notRevealableSecretFieldHasNoVisibilityToggle() {
        val state = TextFieldState(plaintext)
        composeRule.setContent {
            MaiTheme {
                MaiSecretField(
                    state = state,
                    label = "访问令牌",
                    modifier = Modifier.testTag("mai-secret-field"),
                    revealable = false,
                )
            }
        }

        composeRule.onNodeWithTag(MaiTestTags.SECRET_TOGGLE, useUnmergedTree = true).assertDoesNotExist()
        assertNoPlaintextInTree(plaintext, useUnmergedTree = false)
        assertNoPlaintextInTree(plaintext, useUnmergedTree = true)
    }

    private fun maskedEditableText(value: String): SemanticsMatcher =
        SemanticsMatcher("可编辑文本为等长遮挡文字") { node ->
            node.config.getOrNull(SemanticsProperties.EditableText)?.text == "•".repeat(value.length)
        }

    private fun assertNoPlaintextInTree(
        value: String,
        useUnmergedTree: Boolean,
    ) {
        val texts: List<String> = allSemanticsTexts(useUnmergedTree)
        assertTrue(
            "语义树（useUnmergedTree = $useUnmergedTree）中出现明文：$texts",
            texts.none { text -> text.contains(value) },
        )
    }

    private fun assertPlaintextInMergedTree(value: String) {
        val texts: List<String> = allSemanticsTexts(useUnmergedTree = false)
        assertTrue("合并语义树中没有出现明文：$texts", texts.any { text -> text.contains(value) })
    }

    private fun allSemanticsTexts(useUnmergedTree: Boolean): List<String> =
        composeRule
            .onAllNodes(SemanticsMatcher("全部节点") { true }, useUnmergedTree)
            .fetchSemanticsNodes()
            .flatMap { node ->
                val values: List<String> =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.map { annotated -> annotated.text }
                        .orEmpty()
                buildList {
                    addAll(values)
                    addAll(node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty())
                    node.config.getOrNull(SemanticsProperties.EditableText)?.let { add(it.text) }
                    node.config.getOrNull(SemanticsProperties.InputText)?.let { add(it.text) }
                    node.config.getOrNull(SemanticsProperties.StateDescription)?.let { add(it) }
                }
            }
}
