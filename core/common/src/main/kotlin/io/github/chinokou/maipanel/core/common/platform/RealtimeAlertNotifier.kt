package io.github.chinokou.maipanel.core.common.platform

/**
 * 实时消息提醒通知渠道分类（docs/ARCHITECTURE.md §5.1）。
 *
 * 供后台实时采集器（如日志严重错误提醒、未来聊天消息推送）共用。
 */
public enum class RealtimeAlertChannel {
    /** 日志模块严重错误或故障通知。 */
    LogsError,

    /** 麦麦聊天消息通知（预留扩展）。 */
    ChatMessage,
}

/**
 * 一条待发送的本地系统通知（docs/ARCHITECTURE.md §5.1）。
 *
 * @param id 稳定去重与更新标识。
 * @param channel 所属通知渠道。
 * @param title 通知标题。
 * @param body 通知正文摘要。
 * @param timestampEpochMillis 事件时间戳（毫秒）。
 * @param profileId 所属实例档案标识。
 * @param destinationTag 可选的页面跳转标识（例如 `"logs"`）。
 */
public data class RealtimeAlert(
    public val id: String,
    public val channel: RealtimeAlertChannel,
    public val title: String,
    public val body: String,
    public val timestampEpochMillis: Long,
    public val profileId: String,
    public val destinationTag: String? = null,
)

/** 实时系统通知发送器，实现放在 `:app`，`core:testing` 提供替身。 */
public interface RealtimeAlertNotifier {
    /** 发送或更新一条系统通知；没有权限时安全忽略。 */
    public fun notify(alert: RealtimeAlert)

    /** 清除指定渠道下已发出的通知。 */
    public fun clearChannel(channel: RealtimeAlertChannel)
}
