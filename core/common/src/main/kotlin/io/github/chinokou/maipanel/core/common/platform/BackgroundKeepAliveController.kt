package io.github.chinokou.maipanel.core.common.platform

import kotlinx.coroutines.flow.StateFlow

/**
 * 设备后台保活就绪状态（docs/ARCHITECTURE.md §5.1）。
 *
 * @param notificationPermissionGranted 是否已授予通知权限（Android 13 以下恒为 true）。
 * @param ignoringBatteryOptimizations 应用是否已加入系统电池优化白名单。
 */
public data class BackgroundReadinessStatus(
    public val notificationPermissionGranted: Boolean = false,
    public val ignoringBatteryOptimizations: Boolean = false,
) {
    /** 是否缺少通知权限。 */
    public val needsNotificationPermission: Boolean
        get() = !notificationPermissionGranted

    /** 是否仍受系统电池优化限制。 */
    public val needsBatteryExemption: Boolean
        get() = !ignoringBatteryOptimizations

    /** 两项条件均满足时返回 true，后台前台服务可稳定保持连接。 */
    public val isReady: Boolean
        get() = notificationPermissionGranted && ignoringBatteryOptimizations
}

/**
 * 后台保活与系统就绪检查控制器（docs/ARCHITECTURE.md §5.1）。
 *
 * 接口在 `core:common` 定义，`:app` 通过前台服务与系统设置 Intent 实现，`core:testing` 提供替身。
 */
public interface BackgroundKeepAliveController {
    /** 当前设备通知权限与电池优化白名单状态。 */
    public val readiness: StateFlow<BackgroundReadinessStatus>

    /** 后台保活前台服务当前是否正在运行。 */
    public val foregroundServiceRunning: StateFlow<Boolean>

    /** 立即重新检测系统权限与电池优化白名单状态。 */
    public fun refreshReadiness()

    /** 触发通知权限申请，或在已永久拒绝时跳转系统通知设置页。 */
    public fun requestNotificationPermission()

    /** 打开当前应用的系统通知设置页。 */
    public fun openNotificationSettings()

    /** 打开系统忽略电池优化请求或省电策略设置页。 */
    public fun requestIgnoreBatteryOptimizations()

    /** 同步当前会话是否需要保持后台前台服务运行。 */
    public fun setKeepAliveActive(
        active: Boolean,
        instanceName: String? = null,
    )
}
