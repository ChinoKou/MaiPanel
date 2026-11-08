package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import kotlin.test.assertEquals

/** 通知页与通知详情（docs/ARCHITECTURE.md §11.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class NotificationsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened: MutableList<String> = mutableListOf()

    @Test
    fun listShowsUpdateNoticeAndNewsWithoutWriting() {
        renderList(
            NotificationsUiState(
                news = ContentState.Content(listOf(newsEntry(id = "release", title = "发布公告"))),
                updateNotice =
                    UpdateNoticeState(
                        notice = ContentState.Content(updateNotice()),
                        acknowledge = SubmitState.Idle,
                    ),
            ),
        )

        composeRule.onNodeWithText("版本更新提示").performClick()
        composeRule.onNodeWithText("发布公告").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(UPDATE_NOTICE_ID, "release"), opened, "点开条目只打开详情")
    }

    @Test
    fun emptyNewsShowsEmptyState() {
        renderList(NotificationsUiState(news = ContentState.Empty, updateNotice = UpdateNoticeState(notice = ContentState.Empty)))

        composeRule.onNodeWithText("暂无公告").assertExists()
    }

    @Test
    fun detailAcknowledgeGoesThroughConfirmation() {
        var acknowledged: Int = 0
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    NotificationDetailScreen(
                        state =
                            NotificationDetailUiState(
                                noticeId = UPDATE_NOTICE_ID,
                                updateNotice =
                                    UpdateNoticeState(
                                        notice = ContentState.Content(updateNotice()),
                                        acknowledge = SubmitState.Idle,
                                    ),
                            ),
                        callbacks =
                            NotificationDetailCallbacks(
                                onBack = {},
                                onAcknowledge = { acknowledged += 1 },
                                onDismissAcknowledge = {},
                                onRetry = {},
                                onViewRawData = {},
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("知道了").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("知道了").onLast().performClick()
        composeRule.waitForIdle()

        assertEquals(1, acknowledged, "确认面板确认后调用确认操作")
    }

    @Test
    fun newsDetailShowsContent() {
        renderDetail(
            NotificationDetailUiState(
                noticeId = "release",
                news = ContentState.Content(listOf(newsEntry(id = "release", title = "发布公告"))),
                updateNotice = UpdateNoticeState(notice = ContentState.Empty),
            ),
        )

        composeRule.onNodeWithText("发布公告").assertExists()
    }

    private fun renderList(state: NotificationsUiState) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    NotificationsScreen(
                        state = state,
                        callbacks =
                            NotificationsCallbacks(
                                onBack = {},
                                onOpenNotice = { noticeId -> opened += noticeId },
                                onRetry = {},
                                onViewRawData = {},
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun renderDetail(state: NotificationDetailUiState) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUnlockGate provides FakeUnlockGate(result = true),
                LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
            ) {
                MaiTheme(darkTheme = false, dynamicColor = false) {
                    NotificationDetailScreen(
                        state = state,
                        callbacks =
                            NotificationDetailCallbacks(
                                onBack = {},
                                onAcknowledge = {},
                                onDismissAcknowledge = {},
                                onRetry = {},
                                onViewRawData = {},
                            ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun newsEntry(
        id: String,
        title: String,
    ): NewsEntry =
        NewsEntry(
            id = id,
            title = title,
            summary = "摘要",
            content = "# 正文",
            url = "",
            source = "官方公告",
            publishedAt = LocalDateTime.parse("2026-10-31T12:00:00"),
            pinned = false,
        )

    private fun updateNotice(): UpdateNotice =
        UpdateNotice(
            currentVersion = "1.2.4",
            fromVersion = "1.2.3",
            versions = listOf("1.2.4"),
            content = "# 更新内容",
            incompatiblePlugins = emptyList(),
        )
}
