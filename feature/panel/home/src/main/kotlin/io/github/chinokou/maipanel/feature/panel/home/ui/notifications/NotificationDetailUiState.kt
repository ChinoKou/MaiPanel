package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeState

/**
 * 通知详情的状态（docs/ARCHITECTURE.md §11.2）。
 *
 * @param noticeId 通知标识；更新提示使用固定标识。
 * @param news 公告列表；按公告 id 找到要显示的条目。
 * @param updateNotice 更新提示的共享状态。
 * @param acknowledgeSucceeded 确认成功的一次性结果；页面处理后清除。
 */
internal data class NotificationDetailUiState(
    val noticeId: String = "",
    val news: ContentState<List<NewsEntry>> = ContentState.Loading,
    val updateNotice: UpdateNoticeState = UpdateNoticeState(),
    val acknowledgeSucceeded: Boolean = false,
)
