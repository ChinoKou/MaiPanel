package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.businessError
import io.github.chinokou.maipanel.core.ui.networkError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 写入操作的进度与结果（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiSubmitFeedbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setFeedback(
        state: SubmitState,
        onDismiss: () -> Unit = {},
    ) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiSubmitFeedback(state = state, onDismiss = onDismiss)
            }
        }
    }

    @Test
    fun submittingShowsProgress() {
        setFeedback(SubmitState.Submitting)

        composeRule.onNodeWithText("正在提交").assertIsDisplayed()
        composeRule
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertExists()
        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
    }

    @Test
    fun succeededAnnouncesAndDismisses() {
        var dismissed: Boolean = false
        setFeedback(SubmitState.Succeeded, onDismiss = { dismissed = true })

        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
        composeRule.onNodeWithText("提交成功").assertIsDisplayed()
        composeRule.onNodeWithTag(MaiStateTestTags.SUBMIT_DISMISS).performClick()
        assertTrue(dismissed)
    }

    @Test
    fun failedAnnouncesErrorAndDismisses() {
        var dismissed: Boolean = false
        setFeedback(SubmitState.Failed(networkError), onDismiss = { dismissed = true })

        composeRule.onNodeWithText("无法连接").assertExists()
        composeRule.onNodeWithText("检查网络与实例地址后重试。").assertExists()
        composeRule.onNodeWithTag(MaiStateTestTags.SUBMIT_DISMISS).performClick()
        assertTrue(dismissed)
    }

    @Test
    fun idleShowsNothing() {
        setFeedback(SubmitState.Idle)

        assertEquals(0, composeRule.onAllNodesWithText("提交成功").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("正在提交").fetchSemanticsNodes().size)
    }

    @Test
    fun businessErrorUsesServerMessage() {
        setFeedback(SubmitState.Failed(businessError))

        composeRule.onNodeWithText("操作未完成").assertExists()
        composeRule.onNodeWithText("服务端拒绝了这次操作").assertExists()
    }
}
