package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 文字的语义（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun textRolesExposeContent() {
        composeRule.setContent {
            MaiTheme {
                Column {
                    MaiText(text = "标题", role = MaiTextRole.Title)
                    MaiText(text = "说明", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                    MaiText(text = "数值", role = MaiTextRole.Number)
                    MaiText(text = "代码", role = MaiTextRole.Code)
                }
            }
        }

        composeRule.onNodeWithText("标题").assertExists()
        composeRule.onNodeWithText("说明").assertExists()
        composeRule.onNodeWithText("数值").assertExists()
        composeRule.onNodeWithText("代码").assertExists()
    }
}
