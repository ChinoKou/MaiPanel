package io.github.chinokou.maipanel.shell

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 把应用设置与前后台事件接入 [AppLockState]（docs/ARCHITECTURE.md §9.2 第 3 条）。
 *
 * `start()` 注册进程级生命周期观察者并开始收集偏好：每次变化调用
 * [AppLockState.onPreferences]；可用性为 [LockAvailability.NoCredential] 且开关为开时把
 * `appLockEnabled` 写回 false 并记日志。`ON_STOP` 记录后台时刻，`ON_START` 先重新探测设备解锁
 * 能力再判定是否锁定（凭据变化而偏好没有变化时 `onPreferences` 不会自动重发）。
 *
 * 收集失败（[IOException]）时记日志并按锁定处理，[startupFailure] 供外壳显示可重试的启动错误；
 * [retryStartup] 重新开始收集。
 */
@Singleton
public class AppLockObserver
    @Inject
    constructor(
        private val preferencesStore: PreferencesStore,
        private val appLockState: AppLockState,
        private val lockAvailabilityProbe: LockAvailabilityProbe,
        private val logger: Logger,
    ) : DefaultLifecycleObserver {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        private val mutableStartupFailure: MutableStateFlow<Boolean> = MutableStateFlow(false)

        /** 偏好读取失败时为 true；外壳据此显示可重试的启动错误。 */
        public val startupFailure: StateFlow<Boolean> = mutableStartupFailure.asStateFlow()

        private var collectionJob: Job? = null

        private var lastPreferences: AppPreferences? = null

        /** 注册前后台观察者并开始收集偏好；在 `Application.onCreate` 中调用。 */
        public fun start() {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
            collectPreferences()
        }

        /** 偏好读取失败后重试；正在收集时不重复启动。 */
        public fun retryStartup() {
            if (collectionJob?.isActive == true) {
                return
            }
            collectPreferences()
        }

        override fun onStart(owner: LifecycleOwner) {
            val preferences: AppPreferences? = lastPreferences
            if (preferences != null) {
                appLockState.onPreferences(
                    enabled = preferences.appLockEnabled,
                    timeout = preferences.appLockTimeout,
                    availability = lockAvailabilityProbe.availability(),
                )
            }
            appLockState.onForeground()
        }

        override fun onStop(owner: LifecycleOwner) {
            appLockState.onBackground()
        }

        private fun collectPreferences() {
            collectionJob =
                scope.launch {
                    try {
                        preferencesStore.preferences.collect { preferences ->
                            mutableStartupFailure.value = false
                            lastPreferences = preferences
                            apply(preferences)
                        }
                    } catch (error: IOException) {
                        logger.error("读取应用设置失败，按锁定状态处理", error)
                        mutableStartupFailure.value = true
                        applyLockedFallback()
                    }
                }
        }

        private fun apply(preferences: AppPreferences) {
            val availability: LockAvailability = lockAvailabilityProbe.availability()
            appLockState.onPreferences(
                enabled = preferences.appLockEnabled,
                timeout = preferences.appLockTimeout,
                availability = availability,
            )
            if (preferences.appLockEnabled && availability == LockAvailability.NoCredential) {
                logger.warn("设备没有可用的锁屏或生物识别，已关闭应用锁")
                scope.launch {
                    preferencesStore.update { current -> current.copy(appLockEnabled = false) }
                }
            }
        }

        private fun applyLockedFallback() {
            appLockState.onPreferences(
                enabled = true,
                timeout = AppLockTimeouts.default,
                availability = lockAvailabilityProbe.availability(),
            )
        }
    }
