package io.github.chinokou.maipanel.feature.overview.ui.overview

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.state.ContentState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 概览的"查看原始数据"入口（docs/ARCHITECTURE.md §7.4 第 3 条、§11.1 第 5 条）。
 *
 * 每张数据卡片在契约错误时把失败请求的方法与路径模板交给回调；页面不自行解释错误。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w1280dp-h2000dp-mdpi")
class RawDataEntryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val requests: MutableList<RequestSummary> = mutableListOf()

    @Test
    fun failedDataCardsHandTheirRequestToTheRawDataEntry() {
        val statusRequest = RequestSummary(method = "GET", pathTemplate = "/api/webui/system/status")
        val newsRequest = RequestSummary(method = "GET", pathTemplate = "/api/webui/news")
        val updateRequest = RequestSummary(method = "GET", pathTemplate = "/api/webui/system/update-notice")

        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    OverviewScreen(
                        state =
                            OverviewUiState(
                                status = ContentState.Failed(ApiError.Contract(request = statusRequest, reason = "缺少字段 status")),
                                news = ContentState.Failed(ApiError.Contract(request = newsRequest, reason = "缺少字段 items")),
                                updateNotice = ContentState.Failed(ApiError.Contract(request = updateRequest, reason = "缺少字段 versions")),
                            ),
                        callbacks = callbacks(),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(3, composeRule.onAllNodesWithText("查看原始数据").fetchSemanticsNodes().size)
        composeRule.onAllNodesWithText("查看原始数据")[0].performClick()
        composeRule.onAllNodesWithText("查看原始数据")[1].performClick()
        composeRule.onAllNodesWithText("查看原始数据")[2].performClick()

        assertEquals(listOf(statusRequest, newsRequest, updateRequest), requests)
    }

    private fun callbacks(): OverviewCallbacks =
        OverviewCallbacks(
            onRefresh = {},
            onRefreshUpdateNotice = {},
            onOpenNews = {},
            onOpenUpdateNotice = {},
            onOpenPinnedPicker = {},
            onTogglePinned = {},
            onAcknowledge = {},
            onDismissAcknowledge = {},
            onSheetExpandedChange = {},
            onDismissSheet = {},
            onOpenArea = {},
            onLinkResult = {},
            onDismissLinkFeedback = {},
            onViewRawData = { request -> requests += request },
        )
}
