package io.github.chinokou.maipanel.core.designsystem.component

import android.content.Context
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 对话框的标题、正文与两个操作（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dialogExposesContentAndActions() {
        var confirmCount: Int = 0
        var dismissCount: Int = 0
        composeRule.setContent {
            MaiTheme {
                MaiDialog(
                    title = "删除记录",
                    text = "删除后无法恢复，确定继续吗？",
                    confirmLabel = "删除",
                    onConfirm = { confirmCount++ },
                    onDismiss = { dismissCount++ },
                )
            }
        }

        val dismissLabel: String = ApplicationProvider.getApplicationContext<Context>().getString(R.string.mai_action_cancel)

        composeRule.onNodeWithText("删除记录").assertExists()
        composeRule.onNodeWithText("删除后无法恢复，确定继续吗？").assertExists()
        composeRule.onNodeWithText("删除").assertHasClickAction().performClick()
        assertEquals(1, confirmCount)
        composeRule.onNodeWithText(dismissLabel).assertHasClickAction().performClick()
        assertEquals(1, dismissCount)
    }
}
