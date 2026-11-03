package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.contractError
import io.github.chinokou.maipanel.core.ui.networkError
import io.github.chinokou.maipanel.core.ui.rateLimitedError
import io.github.chinokou.maipanel.core.ui.sampleRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration

/** 页面状态容器（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiStateContainerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setContainer(
        state: ContentState<String>,
        onRetry: () -> Unit = {},
        onViewRawData: (() -> Unit)? = null,
        modifier: Modifier = Modifier,
    ) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiStateContainer(
                    state = state,
                    onRetry = onRetry,
                    onViewRawData = onViewRawData,
                    modifier = modifier,
                    empty = { MaiText(text = "空状态内容") },
                    content = { value -> MaiText(text = value) },
                )
            }
        }
    }

    @Test
    fun loadingStateIsLiveRegion() {
        setContainer(ContentState.Loading)

        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
    }

    @Test
    fun emptyStateUsesPageContent() {
        setContainer(ContentState.Empty)

        composeRule.onNodeWithText("空状态内容").assertExists()
    }

    @Test
    fun emptyStateAppliesModifier() {
        setContainer(ContentState.Empty, modifier = Modifier.testTag("mai-state-empty"))

        composeRule.onNodeWithTag("mai-state-empty").assertExists()
    }

    @Test
    fun contentStateShowsValue() {
        setContainer(ContentState.Content(value = "内容值"))

        composeRule.onNodeWithText("内容值").assertExists()
    }

    @Test
    fun partialErrorsShowExpandableNoticeAndRetry() {
        var retried: Boolean = false
        setContainer(
            state = ContentState.Content(value = "内容值", partialErrors = listOf(networkError)),
            onRetry = { retried = true },
        )

        composeRule.onNodeWithText("内容值").assertExists()
        composeRule.onNodeWithText("部分内容加载失败").assertExists()
        composeRule.onNodeWithTag(MaiStateTestTags.PARTIAL_TOGGLE).performClick()
        composeRule.onNodeWithText("检查网络与实例地址后重试。").assertExists()

        composeRule.onNodeWithTag(MaiStateTestTags.PARTIAL_RETRY).performClick()
        assertTrue(retried)
    }

    @Test
    fun networkErrorShowsRetry() {
        var retried: Boolean = false
        setContainer(state = ContentState.Failed(networkError), onRetry = { retried = true })

        composeRule.onNodeWithText("无法连接").assertExists()
        composeRule.onNodeWithText("重试").assertIsEnabled().performClick()
        assertTrue(retried)
    }

    @Test
    fun rateLimitedKeepsRetryDisabledUntilCountdownEnds() {
        composeRule.mainClock.autoAdvance = false
        var retried: Boolean = false
        setContainer(
            state = ContentState.Failed(rateLimitedError(Duration.ofSeconds(30))),
            onRetry = { retried = true },
        )

        composeRule.onNodeWithText("重试").assertIsNotEnabled()
        composeRule.mainClock.advanceTimeBy(29_000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("重试").assertIsNotEnabled()
        assertFalse(retried)

        composeRule.mainClock.advanceTimeBy(2_000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("重试").assertIsEnabled().performClick()
        assertTrue(retried)
    }

    @Test
    fun rateLimitedWithoutRetryAfterAllowsRetryImmediately() {
        var retried: Boolean = false
        setContainer(state = ContentState.Failed(rateLimitedError(null)), onRetry = { retried = true })

        composeRule.onNodeWithText("重试").assertIsEnabled().performClick()
        assertTrue(retried)
    }

    @Test
    fun contractShowsEndpointAndRawDataEntry() {
        var rawDataViewed: Boolean = false
        setContainer(
            state = ContentState.Failed(contractError),
            onViewRawData = { rawDataViewed = true },
        )

        composeRule.onNodeWithText("服务端响应与契约不符").assertExists()
        composeRule.onNodeWithText("GET /api/webui/health").assertExists()
        composeRule.onNodeWithTag(MaiStateTestTags.ERROR_RAW_DATA).performClick()
        assertTrue(rawDataViewed)
    }

    @Test
    fun contractWithoutRawDataCallbackShowsNoEntry() {
        setContainer(state = ContentState.Failed(contractError))

        composeRule.onNodeWithText("GET /api/webui/health").assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("查看原始数据").fetchSemanticsNodes().size)
    }

    @Test
    fun unauthorizedShowsNothing() {
        setContainer(state = ContentState.Failed(ApiError.Unauthorized(request = sampleRequest)))

        assertEquals(0, composeRule.onAllNodesWithText("重试").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("无法连接").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("操作未完成").fetchSemanticsNodes().size)
    }
}
