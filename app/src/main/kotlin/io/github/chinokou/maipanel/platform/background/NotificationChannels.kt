package io.github.chinokou.maipanel.platform.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec

/**
 * 统一创建和管理后台保活及模块注册的系统通知渠道（docs/ARCHITECTURE.md §12）。
 */
internal object NotificationChannels {
    const val CHANNEL_KEEPALIVE: String = "realtime_keepalive"
    const val CHANNEL_FALLBACK_ALERTS: String = "maipanel_alerts"

    fun systemChannelId(
        channelId: String,
        channelSpecs: Set<NotificationChannelUiSpec> = emptySet(),
    ): String {
        val trimmed: String = channelId.trim()
        if (trimmed.isEmpty()) return CHANNEL_FALLBACK_ALERTS
        if (trimmed == CHANNEL_KEEPALIVE) return CHANNEL_KEEPALIVE
        if (channelSpecs.isEmpty() || channelSpecs.any { spec -> spec.channelId == trimmed }) {
            return trimmed
        }
        return CHANNEL_FALLBACK_ALERTS
    }

    fun ensureCreated(
        context: Context,
        channelSpecs: Set<NotificationChannelUiSpec> = emptySet(),
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val manager: NotificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels: MutableList<NotificationChannel> =
            mutableListOf(
                NotificationChannel(
                    CHANNEL_KEEPALIVE,
                    context.getString(R.string.notification_channel_keepalive_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.notification_channel_keepalive_desc)
                    setShowBadge(false)
                },
                NotificationChannel(
                    CHANNEL_FALLBACK_ALERTS,
                    context.getString(R.string.notification_channel_general_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.notification_channel_general_desc)
                },
            )
        val registeredIds: MutableSet<String> = hashSetOf(CHANNEL_KEEPALIVE, CHANNEL_FALLBACK_ALERTS)
        channelSpecs
            .sortedWith(compareBy<NotificationChannelUiSpec> { spec -> spec.order }.thenBy { spec -> spec.channelId })
            .forEach { spec ->
                val id: String = spec.channelId.trim()
                if (id.isNotEmpty() && registeredIds.add(id)) {
                    channels +=
                        NotificationChannel(
                            id,
                            context.getString(spec.titleRes),
                            spec.importance.toAndroidImportance(),
                        ).apply {
                            description = context.getString(spec.descriptionRes)
                        }
                }
            }
        manager.createNotificationChannels(channels)
    }

    private fun AlertImportance.toAndroidImportance(): Int =
        when (this) {
            AlertImportance.Low -> NotificationManager.IMPORTANCE_LOW
            AlertImportance.Default -> NotificationManager.IMPORTANCE_DEFAULT
            AlertImportance.High -> NotificationManager.IMPORTANCE_HIGH
        }
}
