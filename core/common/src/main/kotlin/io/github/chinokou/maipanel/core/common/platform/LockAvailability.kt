package io.github.chinokou.maipanel.core.common.platform

/**
 * 设备可用的解锁方式（docs/ARCHITECTURE.md §9.2 第 3 条）。
 *
 * 取值由 `:app` 的 `platform/lock` 按 `BiometricManager.canAuthenticate` 与
 * `KeyguardManager.isDeviceSecure` 的返回值映射。
 */
public enum class LockAvailability {
    /** 生物识别或设备凭据任一种可用。 */
    Available,

    /** 生物识别硬件存在但未登记，设备设有锁屏，可用设备凭据验证。 */
    DeviceCredentialOnly,

    /** 无法确定认证能力：`canAuthenticate` 返回 `BIOMETRIC_STATUS_UNKNOWN`。 */
    Unknown,

    /** 既没有已登记的生物识别也没有锁屏：无法完成验证，应用锁不能启用。 */
    NoCredential,
}

/** 设备解锁能力的探测入口（docs/ARCHITECTURE.md §5.1）。 */
public fun interface LockAvailabilityProbe {
    /** 当前的解锁能力。 */
    public fun availability(): LockAvailability
}
