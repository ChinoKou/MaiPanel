package io.github.chinokou.maipanel.platform.background

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.MainActivity
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertChannel
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 实时错误与未来聊天消息推送的系统通知实现（docs/ARCHITECTURE.md §12）。
 */
@Singleton
internal class AndroidRealtimeAlertNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val logger: Logger,
    ) : RealtimeAlertNotifier {
        override fun notify(alert: RealtimeAlert) {
            if (!hasNotificationPermission()) {
                return
            }
            NotificationChannels.ensureCreated(context)
            val channelId: String = channelIdOf(alert.channel)
            val tapIntent =
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    alert.destinationTag?.let { target ->
                        putExtra(NotificationChannels.EXTRA_NAV_DESTINATION, target)
                    }
                }
            val notificationId: Int = alert.id.hashCode()
            val pendingIntent: PendingIntent =
                PendingIntent.getActivity(
                    context,
                    notificationId,
                    tapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val notification =
                NotificationCompat
                    .Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_stat_maipanel)
                    .setContentTitle(alert.title)
                    .setContentText(alert.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                    .setWhen(alert.timestampEpochMillis)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()
            try {
                NotificationManagerCompat.from(context).notify(channelId, notificationId, notification)
            } catch (error: SecurityException) {
                logger.warn("发送实时通知被系统权限拒绝", error)
            }
        }

        override fun clearChannel(channel: RealtimeAlertChannel) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                NotificationManagerCompat.from(context).cancelAll()
                return
            }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            val targetChannelId: String = channelIdOf(channel)
            manager.activeNotifications
                .filter { statusBarNotification -> statusBarNotification.notification.channelId == targetChannelId }
                .forEach { statusBarNotification -> manager.cancel(statusBarNotification.tag, statusBarNotification.id) }
        }

        private fun hasNotificationPermission(): Boolean {
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) {
                return false
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        private fun channelIdOf(channel: RealtimeAlertChannel): String =
            when (channel) {
                RealtimeAlertChannel.LogsError -> NotificationChannels.CHANNEL_LOGS_ALERT
                RealtimeAlertChannel.ChatMessage -> NotificationChannels.CHANNEL_CHAT_MESSAGE
            }
    }
