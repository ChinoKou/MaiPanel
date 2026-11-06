package io.github.chinokou.maipanel.core.navigation.notifications

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 通知页：公告与更新提示的列表（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public data object Notifications : Destination

/**
 * 通知详情。
 *
 * @param noticeId 通知标识；更新提示使用固定标识 `update-notice`，公告使用公告 id。
 */
@Serializable
public data class NotificationDetail(
    public val noticeId: String,
) : Destination
