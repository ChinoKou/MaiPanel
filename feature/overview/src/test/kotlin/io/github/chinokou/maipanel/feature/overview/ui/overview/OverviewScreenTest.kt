package io.github.chinokou.maipanel.feature.overview.ui.overview

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.overview.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.overview.domain.NewsEntry
import io.github.chinokou.maipanel.feature.overview.domain.UpdateNotice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 概览页面的语义与布局（docs/ARCHITECTURE.md §11.2、§11.6 第 1 条、§11.7）。
 *
 * 覆盖两处只能由页面确认的行为：链接失败提示画在底部面板之上的叠加层，确认更新提示走
 * `RiskConfirmation` 的对话框链路。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class OverviewScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var acknowledged: Int = 0

    private var dismissedFeedback: Int = 0

    @Test
    fun linkFeedbackIsDrawnAboveOpenSheet() {
        setScreen(
            state = sampleState(sheet = OverviewSheet.NewsDetail(entry = NEWS_ENTRY), linkFeedback = LinkResult.NoBrowser),
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithText("没有可用的浏览器").assertIsDisplayed()
        val textBounds = composeRule.onNodeWithText("没有可用的浏览器").getUnclippedBoundsInRoot()
        val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue(
            textBounds.top.value > rootBounds.bottom.value / 2,
            "提示应在页面底部、覆盖在展开的面板之上：$textBounds / $rootBounds",
        )

        composeRule.onNodeWithContentDescription("关闭链接提示").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissedFeedback, "点击提示的关闭按钮应清除链接结果")
    }

    @Test
    fun acknowledgeOpensConfirmationAndCallsBack() {
        setScreen(
            state = sampleState(sheet = OverviewSheet.UpdateNoticeDetail),
        )
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("知道了").assertCountEquals(1)
        composeRule.onNodeWithText("知道了").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(isDialog()).assertExists()
        composeRule.onNode(hasText("确认更新提示")).assertIsDisplayed()
        composeRule
            .onNode(hasText("知道了") and hasAnyAncestor(isDialog()))
            .performClick()
        composeRule.waitForIdle()

        assertEquals(1, acknowledged, "确认对话框的确认操作应触发 ack 回调")
    }

    private fun setScreen(state: OverviewUiState) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.NoBrowser),
            ) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    OverviewScreen(
                        state = state,
                        callbacks =
                            OverviewCallbacks(
                                onRefresh = {},
                                onRefreshUpdateNotice = {},
                                onOpenNews = {},
                                onOpenUpdateNotice = {},
                                onOpenPinnedPicker = {},
                                onTogglePinned = {},
                                onAcknowledge = { acknowledged += 1 },
                                onDismissAcknowledge = {},
                                onSheetExpandedChange = {},
                                onDismissSheet = {},
                                onOpenArea = {},
                                onLinkResult = {},
                                onDismissLinkFeedback = { dismissedFeedback += 1 },
                                onViewRawData = {},
                            ),
                    )
                }
            }
        }
    }

    private fun sampleState(
        sheet: OverviewSheet,
        linkFeedback: LinkResult? = null,
    ): OverviewUiState =
        OverviewUiState(
            status =
                ContentState.Content(
                    InstanceStatus(
                        running = true,
                        uptime = Duration.ofMinutes(5),
                        version = "1.2.4",
                        startedAt = null,
                    ),
                ),
            compatibility = CompatibilityUi(verified = true, minSupported = "1.2.0", maxSupported = "1.2.4"),
            news = ContentState.Content(listOf(NEWS_ENTRY)),
            updateNotice = ContentState.Content(NOTICE),
            sheet = sheet,
            sheetExpanded = true,
            linkFeedback = linkFeedback,
        )

    private companion object {
        private val NEWS_ENTRY: NewsEntry =
            NewsEntry(
                id = "news-1",
                title = "公告标题",
                summary = "公告摘要",
                content = "公告正文",
                url = "",
                source = "官方公告",
                publishedAt = null,
                pinned = false,
            )

        private val NOTICE: UpdateNotice =
            UpdateNotice(
                currentVersion = "1.2.4",
                fromVersion = null,
                versions = listOf("1.2.4"),
                content = "更新内容",
                incompatiblePlugins = emptyList(),
            )
    }
}
