package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 筛选条的选中语义与选择回调（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiFilterBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val options: List<MaiFilterOption> =
        listOf(
            MaiFilterOption(id = "all", label = "全部"),
            MaiFilterOption(id = "person", label = "人物"),
            MaiFilterOption(id = "jargon", label = "表达方式"),
        )

    @Test
    fun filterBarMarksSelectedOption() {
        var selectedId: String = "all"
        composeRule.setContent {
            MaiTheme {
                MaiFilterBar(
                    options = options,
                    selectedId = selectedId,
                    onSelect = { id -> selectedId = id },
                )
            }
        }

        composeRule.onNodeWithText("全部").assertIsSelected().assertHasClickAction()
        composeRule.onNodeWithText("人物").assertIsNotSelected()
        composeRule.onNodeWithText("人物").performClick()
        assertEquals("person", selectedId)
    }
}
