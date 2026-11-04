package io.github.chinokou.maipanel.core.ui.json

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.common.json.PrimitiveKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * JSON 树（docs/ARCHITECTURE.md §11.6 第 9 条）。
 *
 * 懒展开、搜索、遮蔽键与复制路径、值；遮蔽值在显示之前不能复制。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiJsonTreeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val copies: MutableList<Pair<String, String>> = mutableListOf()

    @Test
    fun childrenAppearOnlyAfterExpandingTheContainer() {
        render()

        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.token")).assertDoesNotExist()

        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已展开"))
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.token")).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.nested")).assertExists()
    }

    @Test
    fun searchKeepsMatchingNodesAndTheirAncestors() {
        render()

        composeRule.onNodeWithTag(MaiJsonTestTags.SEARCH).performTextInput("needle")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.name")).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.token")).assertDoesNotExist()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.nested")).assertDoesNotExist()
    }

    @Test
    fun maskedValueNeedsRevealBeforeItCanBeCopied() {
        render()
        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("secret-value").assertDoesNotExist()
        composeRule.onNodeWithText("••••••（已遮蔽）", substring = true).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.token")).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.token")).assertIsNotEnabled()

        composeRule.onNodeWithTag(MaiJsonTestTags.reveal("$.token")).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("\"secret-value\"", substring = true).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.token")).performClick()
        assertEquals(listOf("JSON 值" to "secret-value"), copies)
    }

    @Test
    fun pathAndValueCanBeCopied() {
        render()
        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(MaiJsonTestTags.copyPath("$.name")).performClick()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.name")).performClick()

        assertEquals(listOf("JSON 路径" to "$.name", "JSON 值" to "needle"), copies)
    }

    @Test
    fun keysWithDotsDoNotCollideWithNestedPaths() {
        val tree: MaiJsonNode =
            MaiJsonNode.Object(
                entries =
                    listOf(
                        MaiJsonNode.Object.Entry(
                            key = "a.b",
                            value = MaiJsonNode.Primitive(text = "flat", kind = PrimitiveKind.String),
                        ),
                        MaiJsonNode.Object.Entry(
                            key = "a",
                            value =
                                MaiJsonNode.Object(
                                    entries =
                                        listOf(
                                            MaiJsonNode.Object.Entry(
                                                key = "b",
                                                value = MaiJsonNode.Primitive(text = "nested", kind = PrimitiveKind.String),
                                            ),
                                        ),
                                ),
                        ),
                    ),
            )
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiJsonTree(root = tree, onCopy = { label, text -> copies += label to text })
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.a")).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(MaiJsonTestTags.node("$[\"a.b\"]")).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.node("$.a.b")).assertExists()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyPath("$[\"a.b\"]")).performClick()
        assertEquals(listOf("JSON 路径" to "$[\"a.b\"]"), copies)
    }

    @Test
    fun revealingIsResetWhenTheRootChanges() {
        var tree: MaiJsonNode by mutableStateOf(sampleTree)
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiJsonTree(root = tree, onCopy = { _, _ -> })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(MaiJsonTestTags.node(JSON_ROOT_PATH)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(MaiJsonTestTags.reveal("$.token")).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.token")).assertIsEnabled()

        tree =
            MaiJsonNode.Object(
                entries =
                    listOf(
                        MaiJsonNode.Object.Entry(
                            key = "token",
                            value = MaiJsonNode.Primitive(text = "next-secret", kind = PrimitiveKind.String),
                        ),
                    ),
            )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(MaiJsonTestTags.copyValue("$.token")).assertIsNotEnabled()
    }

    private fun render() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiJsonTree(
                    root = sampleTree,
                    onCopy = { label, text -> copies += label to text },
                )
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        private val sampleTree: MaiJsonNode =
            MaiJsonNode.Object(
                entries =
                    listOf(
                        MaiJsonNode.Object.Entry(
                            key = "token",
                            value = MaiJsonNode.Primitive(text = "secret-value", kind = PrimitiveKind.String),
                        ),
                        MaiJsonNode.Object.Entry(
                            key = "name",
                            value = MaiJsonNode.Primitive(text = "needle", kind = PrimitiveKind.String),
                        ),
                        MaiJsonNode.Object.Entry(
                            key = "nested",
                            value =
                                MaiJsonNode.Object(
                                    entries =
                                        listOf(
                                            MaiJsonNode.Object.Entry(
                                                key = "count",
                                                value = MaiJsonNode.Primitive(text = "42", kind = PrimitiveKind.Number),
                                            ),
                                        ),
                                ),
                        ),
                    ),
            )
    }
}
