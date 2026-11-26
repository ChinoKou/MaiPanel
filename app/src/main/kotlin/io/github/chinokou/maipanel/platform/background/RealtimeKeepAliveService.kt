package io.github.chinokou.maipanel.platform.background

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.chinokou.maipanel.MainActivity
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 用户开启的实例监控前台服务（docs/ARCHITECTURE.md §12）。
 *
 * 仅在系统后台就绪、用户主动开启后台保活且存在就绪实例会话时启动；采用 `START_STICKY` 允许系统在内存
 * 回收后重建服务，并在重建时核对保活偏好与系统就绪状态；关闭保活开关、退出登录、系统权限撤销或点击
 * 通知栏“停止”按钮后立即撤除前台通知并退出服务。
 */
@AndroidEntryPoint
internal class RealtimeKeepAliveService : Service() {
    @Inject
    lateinit var controller: AndroidBackgroundKeepAliveController

    @Inject
    lateinit var preferencesStore: PreferencesStore

    @Inject
    lateinit var profileStore: ProfileStore

    @Inject
    lateinit var sessionController: SessionController

    @Inject
    lateinit var dispatchers: AppDispatchers

    @Inject
    lateinit var logger: Logger

    private val serviceScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + dispatchers.io)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_STOP_AND_DISABLE -> {
                serviceScope.launch {
                    try {
                        preferencesStore.update { prefs ->
                            prefs.copy(realtimeBackgroundKeepAlive = false)
                        }
                    } finally {
                        stopForegroundService()
                    }
                }
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                stopForegroundService()
                return START_NOT_STICKY
            }

            null -> {
                // 系统在内存压力回收后经 START_STICKY 重建服务：立即绑定前台通知再核对偏好与会话状态。
                startForegroundWithNotification(instanceName = null)
                serviceScope.launch {
                    controller.refreshReadiness()
                    val keepAliveEnabled: Boolean = preferencesStore.preferences.first().realtimeBackgroundKeepAlive
                    if (!keepAliveEnabled || !controller.readiness.value.isReady) {
                        stopForegroundService()
                        return@launch
                    }
                    val profile: BackendProfile? = profileStore.currentProfile()
                    if (profile == null) {
                        stopForegroundService()
                        return@launch
                    }
                    startForegroundWithNotification(instanceName = profile.displayName)
                    controller.reportRunning(true)
                    logger.info("后台保活前台服务已随系统重建恢复运行")
                    if (profile.autoLogin && sessionController.state.value is SessionState.NoProfile) {
                        sessionController.connect()
                    }
                }
                return START_STICKY
            }

            else -> {
                val instanceName: String? = intent.getStringExtra(EXTRA_INSTANCE_NAME)
                startForegroundWithNotification(instanceName = instanceName)
                controller.reportRunning(true)
                logger.info("后台保活前台服务已进入运行状态")
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        controller.reportRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithNotification(instanceName: String?) {
        NotificationChannels.ensureCreated(this)
        val notification: Notification = buildNotification(instanceName)
        val serviceType: Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun stopForegroundService() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        logger.info("后台保活前台服务已停止")
    }

    private fun buildNotification(instanceName: String?): Notification {
        val openIntent =
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        val contentPendingIntent: PendingIntent =
            PendingIntent.getActivity(
                this,
                REQUEST_CODE_OPEN,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val stopIntent =
            Intent(this, RealtimeKeepAliveService::class.java).apply {
                action = ACTION_STOP_AND_DISABLE
            }
        val stopPendingIntent: PendingIntent =
            PendingIntent.getService(
                this,
                REQUEST_CODE_STOP,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val body: String =
            if (!instanceName.isNullOrBlank()) {
                getString(R.string.keepalive_notification_body_instance, instanceName)
            } else {
                getString(R.string.keepalive_notification_body_generic)
            }
        return NotificationCompat
            .Builder(this, NotificationChannels.CHANNEL_KEEPALIVE)
            .setSmallIcon(R.drawable.ic_stat_maipanel)
            .setContentTitle(getString(R.string.keepalive_notification_title))
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                getString(R.string.keepalive_notification_stop_action),
                stopPendingIntent,
            ).build()
    }

    companion object {
        private const val NOTIFICATION_ID: Int = 1001
        private const val REQUEST_CODE_OPEN: Int = 1001
        private const val REQUEST_CODE_STOP: Int = 1002
        private const val ACTION_START: String = "io.github.chinokou.maipanel.action.KEEPALIVE_START"
        private const val ACTION_STOP: String = "io.github.chinokou.maipanel.action.KEEPALIVE_STOP"
        private const val ACTION_STOP_AND_DISABLE: String =
            "io.github.chinokou.maipanel.action.KEEPALIVE_STOP_AND_DISABLE"
        private const val EXTRA_INSTANCE_NAME: String = "extra_instance_name"

        fun startIntent(
            context: Context,
            instanceName: String?,
        ): Intent =
            Intent(context, RealtimeKeepAliveService::class.java).apply {
                action = ACTION_START
                if (!instanceName.isNullOrBlank()) {
                    putExtra(EXTRA_INSTANCE_NAME, instanceName)
                }
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, RealtimeKeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
    }
}
