package io.github.chinokou.maipanel.feature.home.ui.notifications

import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UpdateNoticeState

/**
 * 通知页的状态（docs/ARCHITECTURE.md §11.2）。
 *
 * @param news 公告列表。
 * @param updateNotice 更新提示的共享状态；没有待展示的提示时是 `Empty`。
 */
internal data class NotificationsUiState(
    val news: ContentState<List<NewsEntry>> = ContentState.Loading,
    val updateNotice: UpdateNoticeState = UpdateNoticeState(),
)
