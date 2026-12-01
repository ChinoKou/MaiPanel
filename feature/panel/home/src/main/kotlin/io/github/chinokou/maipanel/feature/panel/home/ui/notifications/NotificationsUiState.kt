package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeState

/** 通知中心收件箱中的一条本机告警或系统事件展示模型（docs/ARCHITECTURE.md §11.2、§12）。 */
internal data class InboxNotificationItem(
    val id: String,
    val channelId: String,
    val title: String,
    val body: String,
    val details: String,
    val severity: String,
    val timestampEpochMillis: Long,
    val read: Boolean,
    val hasNavigationTarget: Boolean,
)

/**
 * 通知中心的状态（docs/ARCHITECTURE.md §11.2、§12）。
 *
 * 整合本机收件箱通知（系统崩溃报告、各功能模块实时告警）、服务端版本更新提示与公告流。
 */
internal data class NotificationsUiState(
    val isSignedIn: Boolean = false,
    val inboxEntries: List<InboxNotificationItem> = emptyList(),
    val unreadInboxCount: Int = 0,
    val news: ContentState<List<NewsEntry>> = ContentState.Loading,
    val updateNotice: UpdateNoticeState = UpdateNoticeState(),
)
