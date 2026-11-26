package io.github.chinokou.maipanel.platform.background

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 后台保活与系统权限引导的 Android 平台实现（docs/ARCHITECTURE.md §5.1、§12）。
 */
@Singleton
internal class AndroidBackgroundKeepAliveController
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val logger: Logger,
    ) : BackgroundKeepAliveController {
        private val mutableReadiness: MutableStateFlow<BackgroundReadinessStatus> =
            MutableStateFlow(probeReadiness())

        private val mutableRunning: MutableStateFlow<Boolean> = MutableStateFlow(false)

        private val mainHandler: Handler = Handler(Looper.getMainLooper())
        private val stateLock: Any = Any()
        private var notificationPermissionRequester: WeakReference<() -> Unit>? = null
        private var targetActive: Boolean = false
        private var targetInstanceName: String? = null
        private var appliedInstanceName: String? = null
        private var startRequested = false

        fun reportRunning(running: Boolean) {
            startRequested = false
            mutableRunning.value = running
        }

        override val readiness: StateFlow<BackgroundReadinessStatus> = mutableReadiness.asStateFlow()

        override val foregroundServiceRunning: StateFlow<Boolean> = mutableRunning.asStateFlow()

        fun attachNotificationPermissionRequester(requester: () -> Unit) {
            notificationPermissionRequester = WeakReference(requester)
            refreshReadiness()
        }

        fun detachNotificationPermissionRequester() {
            notificationPermissionRequester = null
        }

        override fun refreshReadiness() {
            mutableReadiness.value = probeReadiness()
        }

        override fun requestNotificationPermission() {
            refreshReadiness()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted: Boolean =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    val requester: (() -> Unit)? = notificationPermissionRequester?.get()
                    if (requester != null) {
                        requester()
                        return
                    }
                }
            }
            openNotificationSettings()
        }

        override fun openNotificationSettings() {
            val intent: Intent =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                }
            startSettingsActivity(intent)
        }

        @SuppressLint("BatteryLife") // 开源应用不上架应用市场，用户主动配置后台保活时使用系统一键电池白名单确认框。
        override fun requestIgnoreBatteryOptimizations() {
            val directPrompt =
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            if (startSettingsActivity(directPrompt)) {
                return
            }
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            if (!startSettingsActivity(listIntent)) {
                openAppBatterySettings()
            }
        }

        override fun openAppBatterySettings() {
            val appDetails =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            startSettingsActivity(appDetails)
        }

        override fun setKeepAliveActive(
            active: Boolean,
            instanceName: String?,
        ) {
            synchronized(stateLock) {
                targetActive = active
                targetInstanceName = instanceName
            }
            // ProcessLifecycleOwner 与前台服务状态变更统一转交主线程执行，避免协程工作线程触发主线程检查异常。
            if (Looper.myLooper() == Looper.getMainLooper()) {
                applyKeepAliveStateOnMain()
            } else {
                mainHandler.post(::applyKeepAliveStateOnMain)
            }
        }

        private fun applyKeepAliveStateOnMain() {
            val desiredActive: Boolean
            val desiredInstance: String?
            synchronized(stateLock) {
                desiredActive = targetActive
                desiredInstance = targetInstanceName
            }
            val readinessReady: Boolean = mutableReadiness.value.isReady
            if (!desiredActive || !readinessReady) {
                if (mutableRunning.value || startRequested) {
                    try {
                        context.stopService(RealtimeKeepAliveService.stopIntent(context))
                    } catch (error: IllegalStateException) {
                        logger.warn("停止后台保活服务失败", error)
                    }
                }
                appliedInstanceName = null
                startRequested = false
                return
            }
            if ((mutableRunning.value || startRequested) && desiredInstance == appliedInstanceName) {
                return
            }
            val inForeground: Boolean =
                ProcessLifecycleOwner
                    .get()
                    .lifecycle
                    .currentState
                    .isAtLeast(Lifecycle.State.STARTED)
            if (!mutableRunning.value && !inForeground) {
                // 系统禁止从非豁免后台启动新的前台服务，等待下一次进入前台同步启动。
                logger.info("当前处于后台且保活服务未运行，等待回到前台后启动前台服务")
                return
            }
            try {
                ContextCompat.startForegroundService(
                    context,
                    RealtimeKeepAliveService.startIntent(context, desiredInstance),
                )
                appliedInstanceName = desiredInstance
                startRequested = true
            } catch (error: IllegalStateException) {
                logger.warn("启动后台保活服务受系统当前状态限制", error)
                mutableRunning.value = false
            } catch (error: SecurityException) {
                logger.warn("启动后台保活服务缺少所需权限", error)
                mutableRunning.value = false
            }
        }

        private fun probeReadiness(): BackgroundReadinessStatus {
            val notificationsEnabled: Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()
            val notificationGranted: Boolean =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationsEnabled &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED
                } else {
                    notificationsEnabled
                }
            val powerManager: PowerManager? = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val ignoringBattery: Boolean = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
            val activityManager: ActivityManager? = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val backgroundRestricted: Boolean = activityManager?.isBackgroundRestricted ?: false
            return BackgroundReadinessStatus(
                notificationPermissionGranted = notificationGranted,
                ignoringBatteryOptimizations = ignoringBattery,
                backgroundRestricted = backgroundRestricted,
            )
        }

        private fun startSettingsActivity(intent: Intent): Boolean {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(intent)
                true
            } catch (error: ActivityNotFoundException) {
                logger.warn("无法打开系统设置页面：${intent.action}", error)
                false
            }
        }
    }
