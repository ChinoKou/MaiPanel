package io.github.chinokou.maipanel.feature.chat.ui.chat

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R.string.mai_action_back
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.R.string.mai_workspace_pane_detail
import io.github.chinokou.maipanel.core.ui.R.string.mai_workspace_pane_editor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 聊天骨架的页面行为（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 三个窗格显示同一空状态；骨架不出现输入框与发送操作；普通页面形态可以返回。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class ChatScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun emptyStateMentionsTheRealtimeChannel() {
        render()

        composeRule
            .onNode(hasText("实时通道接入后显示消息流、发送与各消息流管理", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun threePanesShowTheSameEmptyState() {
        render()

        composeRule
            .onNode(hasText("实时通道接入后显示消息流、发送与各消息流管理", substring = true))
            .assertIsDisplayed()

        composeRule.onNode(hasText(context.getString(mai_workspace_pane_editor)) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        composeRule
            .onNode(hasText("实时通道接入后显示消息流、发送与各消息流管理", substring = true))
            .assertIsDisplayed()

        composeRule.onNode(hasText(context.getString(mai_workspace_pane_detail)) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        composeRule
            .onNode(hasText("实时通道接入后显示消息流、发送与各消息流管理", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun skeletonHasNoInputFieldOrSendAction() {
        render()

        assertTrue(
            composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(),
            "骨架不应出现输入框",
        )
        assertTrue(
            composeRule.onAllNodes(hasText("发送") and hasClickAction()).fetchSemanticsNodes().isEmpty(),
            "骨架不应出现发送操作",
        )
    }

    @Test
    fun backButtonInvokesTheCallback() {
        var backCount: Int = 0
        render(onBack = { backCount += 1 })

        composeRule
            .onNodeWithContentDescription(context.getString(mai_action_back))
            .performClick()

        assertEquals(1, backCount, "普通页面形态的返回按钮调用回调")
    }

    @Test
    fun topLevelFormHasNoBackButton() {
        render(onBack = null)

        composeRule.onNodeWithContentDescription(context.getString(mai_action_back)).assertDoesNotExist()
    }

    private fun render(onBack: (() -> Unit)? = {}) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ChatScreen(state = ChatUiState(), onBack = onBack)
            }
        }
        composeRule.waitForIdle()
    }
}
