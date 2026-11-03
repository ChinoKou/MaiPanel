package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 空状态的文字与操作语义（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiEmptyStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateExposesAction() {
        var actionCount: Int = 0
        composeRule.setContent {
            MaiTheme {
                MaiEmptyState(
                    title = "还没有记录",
                    description = "创建第一条记录后会显示在这里。",
                    actionLabel = "新建",
                    onAction = { actionCount++ },
                )
            }
        }

        composeRule.onNodeWithText("还没有记录").assertExists()
        composeRule.onNodeWithText("创建第一条记录后会显示在这里。").assertExists()
        composeRule.onNodeWithText("新建").assertHasClickAction().performClick()
        assertEquals(1, actionCount)
    }
}
