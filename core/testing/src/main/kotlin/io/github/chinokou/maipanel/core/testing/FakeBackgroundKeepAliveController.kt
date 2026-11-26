package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 记录后台保活服务与权限申请调用的测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class FakeBackgroundKeepAliveController(
    initialReadiness: BackgroundReadinessStatus =
        BackgroundReadinessStatus(
            notificationPermissionGranted = true,
            ignoringBatteryOptimizations = true,
            backgroundRestricted = false,
        ),
) : BackgroundKeepAliveController {
    private val mutableReadiness: MutableStateFlow<BackgroundReadinessStatus> =
        MutableStateFlow(initialReadiness)

    private val mutableRunning: MutableStateFlow<Boolean> = MutableStateFlow(false)

    public var refreshCalls: Int = 0
        private set

    public var notificationPermissionRequests: Int = 0
        private set

    public var notificationSettingsOpens: Int = 0
        private set

    public var batteryOptimizationRequests: Int = 0
        private set

    public var appBatterySettingsOpens: Int = 0
        private set

    public var lastInstanceName: String? = null
        private set

    override val readiness: StateFlow<BackgroundReadinessStatus> = mutableReadiness.asStateFlow()

    override val foregroundServiceRunning: StateFlow<Boolean> = mutableRunning.asStateFlow()

    public fun setReadiness(status: BackgroundReadinessStatus) {
        mutableReadiness.value = status
    }

    override fun refreshReadiness() {
        refreshCalls += 1
    }

    override fun requestNotificationPermission() {
        notificationPermissionRequests += 1
    }

    override fun openNotificationSettings() {
        notificationSettingsOpens += 1
    }

    override fun requestIgnoreBatteryOptimizations() {
        batteryOptimizationRequests += 1
    }

    override fun openAppBatterySettings() {
        appBatterySettingsOpens += 1
    }

    override fun setKeepAliveActive(
        active: Boolean,
        instanceName: String?,
    ) {
        mutableRunning.value = active
        lastInstanceName = instanceName
    }
}
