package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.home.ui.home.newsSubtitle

/** 通知页的回调；由 Route 传给无状态的页面。 */
internal class NotificationsCallbacks(
    val onBack: () -> Unit,
    val onOpenNotice: (noticeId: String) -> Unit,
    val onRetry: () -> Unit,
    val onViewRawData: (RequestSummary) -> Unit,
)

/**
 * 通知页（docs/ARCHITECTURE.md §11.2 的集合模板）。
 *
 * 更新提示只有存在待展示的提示时出现；公告按服务端给的行列出。点开条目进入详情，本页不写入任何状态。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun NotificationsScreen(
    state: NotificationsUiState,
    callbacks: NotificationsCallbacks,
    modifier: Modifier = Modifier,
) {
    MaiCollectionTemplate(
        title = stringResource(R.string.home_notifications_title),
        modifier = modifier,
        onBack = callbacks.onBack,
        items = {
            if (state.updateNotice.notice != ContentState.Empty) {
                item(key = "notifications-update-notice") {
                    MaiStateContainer(
                        state = state.updateNotice.notice,
                        onRetry = callbacks.onRetry,
                        onViewRawData = state.updateNotice.notice.viewRawData(callbacks.onViewRawData),
                        empty = {},
                    ) { notice: UpdateNotice ->
                        MaiListRow(
                            title = stringResource(R.string.home_update_title),
                            subtitle =
                                if (notice.versions.isEmpty()) {
                                    null
                                } else {
                                    stringResource(R.string.home_update_versions, notice.versions.joinToString(", "))
                                },
                            leading = { MaiIcon(ref = MaiIcons.Action.notifications, contentDescription = null) },
                            trailing = {
                                MaiStatusPill(
                                    text = stringResource(R.string.home_notifications_unread),
                                    status = MaiStatus.Info,
                                )
                            },
                            onClick = { callbacks.onOpenNotice(UPDATE_NOTICE_ID) },
                        )
                    }
                }
            }
            item(key = "notifications-news") {
                MaiText(
                    text = stringResource(R.string.home_news_title),
                    role = MaiTextRole.Subtitle,
                    modifier = Modifier.padding(horizontal = MaiSpacing.page),
                )
                MaiStateContainer(
                    state = state.news,
                    onRetry = callbacks.onRetry,
                    onViewRawData = state.news.viewRawData(callbacks.onViewRawData),
                    empty = {
                        MaiText(
                            text = stringResource(R.string.home_news_empty),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                    },
                ) { entries: List<NewsEntry> ->
                    entries.forEach { entry ->
                        MaiListRow(
                            title = entry.title,
                            subtitle = newsSubtitle(entry),
                            onClick = { callbacks.onOpenNotice(entry.id) },
                        )
                    }
                }
            }
        },
    )
}

private fun ContentState<*>.viewRawData(onViewRawData: (RequestSummary) -> Unit): (() -> Unit)? =
    (this as? ContentState.Failed)?.error?.request?.let { request ->
        { onViewRawData(request) }
    }
