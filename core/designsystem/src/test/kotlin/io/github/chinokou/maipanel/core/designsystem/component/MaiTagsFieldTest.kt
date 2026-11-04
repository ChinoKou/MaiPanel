package io.github.chinokou.maipanel.core.designsystem.component

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 标签列表的删除、添加与内容描述（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiTagsFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun tagsRemoveByContentDescription() {
        val values = mutableStateOf(listOf("maibot", "chat"))
        composeRule.setContent {
            MaiTheme {
                MaiTagsField(
                    values = values.value,
                    onValuesChange = { updated -> values.value = updated },
                    label = "关键词",
                )
            }
        }

        val removeDescription: String = context.getString(R.string.mai_tags_remove, "maibot")
        composeRule
            .onNode(hasClickAction() and hasAnyDescendant(hasContentDescription(removeDescription)), useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription(removeDescription, useUnmergedTree = true).performClick()

        assertEquals(listOf("chat"), values.value)
    }

    @Test
    fun tagsAddFromInput() {
        val values = mutableStateOf(listOf("maibot"))
        composeRule.setContent {
            MaiTheme {
                MaiTagsField(
                    values = values.value,
                    onValuesChange = { updated -> values.value = updated },
                    label = "关键词",
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("chat")
        composeRule
            .onNode(
                hasClickAction() and hasAnyDescendant(hasContentDescription(context.getString(R.string.mai_tags_add))),
                useUnmergedTree = true,
            ).assertHeightIsAtLeast(48.dp)
        composeRule
            .onNodeWithContentDescription(context.getString(R.string.mai_tags_add), useUnmergedTree = true)
            .performClick()

        assertEquals(listOf("maibot", "chat"), values.value)
    }

    @Test
    fun tagsShowErrorText() {
        composeRule.setContent {
            MaiTheme {
                MaiTagsField(
                    values = emptyList(),
                    onValuesChange = {},
                    label = "关键词",
                    errorText = "标签不能为空",
                )
            }
        }

        composeRule.onNodeWithText("标签不能为空").assertExists()
    }

    @Test
    fun tagsProvideSetTextActionForInput() {
        composeRule.setContent {
            MaiTheme {
                MaiTagsField(
                    values = emptyList(),
                    onValuesChange = {},
                    label = "关键词",
                )
            }
        }

        composeRule
            .onNode(hasSetTextAction())
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText))
    }
}
