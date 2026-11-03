package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 错误状态的重试操作（docs/ARCHITECTURE.md §11.5、§11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiErrorStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun errorStateHasRetry() {
        var retried: Boolean = false
        composeRule.setContent {
            MaiTheme {
                MaiErrorState(
                    title = "无法连接实例",
                    description = "检查网络与实例地址后重试。",
                    onRetry = { retried = true },
                    modifier = Modifier.testTag("mai-error-state"),
                )
            }
        }

        composeRule.onNodeWithTag("mai-error-state").assertIsDisplayed()

        // 标记放在重试按钮的可点击节点上。
        composeRule
            .onNodeWithTag(MaiTestTags.ERROR_RETRY)
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertIsEnabled()
            .performClick()

        assertTrue(retried)
    }
}
