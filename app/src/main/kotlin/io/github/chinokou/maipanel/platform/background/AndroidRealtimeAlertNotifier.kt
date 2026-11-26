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
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import javax.inject.Inject
import javax.inject.Singleton

/** 系统通知栏派发抽象；供统一提醒路由器调度并在纯 JVM 单测中替身验证。 */
internal interface SystemAlertDispatcher {
    fun notifySystem(alert: RealtimeAlert)

    fun clearSystemChannel(channelId: String)
}

/**
 * Android 系统状态栏通知发送器；仅在进程处于后台或显式要求推送状态栏时由 [UnifiedAlertRouter] 调用。
 */
@Singleton
internal class AndroidRealtimeAlertNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val channelSpecs: Set<@JvmSuppressWildcards NotificationChannelUiSpec>,
        private val logger: Logger,
    ) : SystemAlertDispatcher {
        fun ensureChannelsCreated() {
            NotificationChannels.ensureCreated(context, channelSpecs)
        }

        override fun notifySystem(alert: RealtimeAlert) {
            if (!hasNotificationPermission()) {
                return
            }
            NotificationChannels.ensureCreated(context, channelSpecs)
            val androidChannelId: String = NotificationChannels.systemChannelId(alert.channelId, channelSpecs)
            val tapIntent =
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    identifier = alert.id
                    NotificationNavigation.write(
                        intent = this,
                        alertId = alert.id,
                        target = alert.target,
                        systemRoute = alert.systemRoute,
                    )
                }
            val notificationId: Int = alert.id.hashCode()
            val pendingIntent: PendingIntent =
                PendingIntent.getActivity(
                    context,
                    notificationId,
                    tapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val priority: Int =
                when (alert.importance) {
                    AlertImportance.Low -> NotificationCompat.PRIORITY_LOW
                    AlertImportance.Default -> NotificationCompat.PRIORITY_DEFAULT
                    AlertImportance.High -> NotificationCompat.PRIORITY_HIGH
                }
            val notification =
                NotificationCompat
                    .Builder(context, androidChannelId)
                    .setSmallIcon(R.drawable.ic_stat_maipanel)
                    .setContentTitle(alert.title)
                    .setContentText(alert.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                    .setPriority(priority)
                    .setWhen(alert.timestampEpochMillis)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .build()
            try {
                NotificationManagerCompat.from(context).notify(alert.id, notificationId, notification)
            } catch (error: SecurityException) {
                logger.warn("发送实时通知被系统权限拒绝", error)
            }
        }

        override fun clearSystemChannel(channelId: String) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                NotificationManagerCompat.from(context).cancelAll()
                return
            }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            val targetChannelId: String = NotificationChannels.systemChannelId(channelId, channelSpecs)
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
    }
