package io.github.chinokou.maipanel.core.designsystem.component

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 底部面板的展开状态与内容保持（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiBottomSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomSheetHandleExposesStateAndKeepsContent() {
        var expanded: Boolean by mutableStateOf(false)
        composeRule.setContent {
            MaiTheme {
                MaiBottomSheet(
                    expanded = expanded,
                    onExpandedChange = { next -> expanded = next },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    MaiText(text = "面板内容")
                }
            }
        }

        val context: Context = ApplicationProvider.getApplicationContext()
        val collapsedState: String = context.getString(R.string.mai_bottom_sheet_collapsed)
        val expandedState: String = context.getString(R.string.mai_bottom_sheet_expanded)

        composeRule.onNodeWithText("面板内容").assertExists()
        // 把手是可点击节点，状态描述随展开状态变化。
        composeRule
            .onNodeWithTag(MaiTestTags.BOTTOM_SHEET_HANDLE)
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedState))
            .performClick()
        composeRule.waitForIdle()
        composeRule
            .onNodeWithTag(MaiTestTags.BOTTOM_SHEET_HANDLE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedState))
        composeRule.onNodeWithText("面板内容").assertExists()
    }
}
