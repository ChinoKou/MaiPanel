package io.github.chinokou.maipanel.core.navigation.home.notifications

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 通知中心初始展示的页签。 */
@Serializable
public enum class NotificationCenterTab {
    /** 本机告警、崩溃报告与系统提醒收件箱。 */
    Inbox,

    /** 服务端版本更新提示与官方公告。 */
    Announcements,
}

/**
 * 通知中心目的地（docs/ARCHITECTURE.md §10.2、§12）。
 *
 * @param initialTab 默认定位的页签；首页通知铃铛默认打开本机通知收件箱，公告卡「查看全部」直达公告页签。
 */
@Serializable
public data class Notifications(
    public val initialTab: NotificationCenterTab = NotificationCenterTab.Inbox,
) : Destination

/**
 * 公告与更新提示详情。
 *
 * @param noticeId 通知标识；更新提示使用固定标识 `update-notice`，公告使用公告 id。
 */
@Serializable
public data class NotificationDetail(
    public val noticeId: String,
) : Destination
