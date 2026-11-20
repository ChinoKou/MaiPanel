package io.github.chinokou.maipanel.platform.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import io.github.chinokou.maipanel.R

/**
 * 统一创建和管理实时连接与告警推送的系统通知渠道（docs/ARCHITECTURE.md §12）。
 */
internal object NotificationChannels {
    const val CHANNEL_KEEPALIVE: String = "realtime_keepalive"
    const val CHANNEL_LOGS_ALERT: String = "logs_error_alerts"
    const val CHANNEL_CHAT_MESSAGE: String = "chat_messages"

    const val EXTRA_NAV_DESTINATION: String = "maipanel_nav_destination"
    const val NAV_TARGET_LOGS: String = "logs"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val manager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels: List<NotificationChannel> =
            listOf(
                NotificationChannel(
                    CHANNEL_KEEPALIVE,
                    context.getString(R.string.notification_channel_keepalive_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.notification_channel_keepalive_desc)
                    setShowBadge(false)
                },
                NotificationChannel(
                    CHANNEL_LOGS_ALERT,
                    context.getString(R.string.notification_channel_logs_alert_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notification_channel_logs_alert_desc)
                },
                NotificationChannel(
                    CHANNEL_CHAT_MESSAGE,
                    context.getString(R.string.notification_channel_chat_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.notification_channel_chat_desc)
                },
            )
        manager.createNotificationChannels(channels)
    }
}
