package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 破坏性操作的确认形式（docs/ARCHITECTURE.md §11.7 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiConfirmPanelTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmPanelRequiresText() {
        composeRule.setContent {
            MaiTheme {
                MaiConfirmPanel(
                    riskLevel = MaiRiskLevel.Destructive,
                    title = "清空本机数据",
                    summary = "将删除全部实例档案、设置与草稿。",
                    confirmLabel = "清空",
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag(MaiTestTags.CONFIRM_ACTION).assertIsNotEnabled()

        composeRule.onNodeWithTag(MaiTestTags.CONFIRM_INPUT).performTextInput("清空")

        composeRule.onNodeWithTag(MaiTestTags.CONFIRM_ACTION).assertIsEnabled()
    }
}
