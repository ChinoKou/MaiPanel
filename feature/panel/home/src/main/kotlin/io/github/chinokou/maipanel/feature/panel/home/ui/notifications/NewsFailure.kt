package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry

/**
 * 公告读取失败时的状态映射（docs/ARCHITECTURE.md §11.6 第 1 条）。
 *
 * 已有内容时把错误记入部分可用；还没有内容时进入失败状态。通知页与通知详情共用这一份映射。
 *
 * @param current 当前状态。
 * @param error 读取失败的错误。
 */
internal fun failedNews(
    current: ContentState<List<NewsEntry>>,
    error: ApiError,
): ContentState<List<NewsEntry>> =
    if (current is ContentState.Content) {
        current.copy(partialErrors = listOf(error))
    } else {
        ContentState.Failed(error)
    }
