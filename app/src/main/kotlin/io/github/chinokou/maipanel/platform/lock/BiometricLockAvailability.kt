package io.github.chinokou.maipanel.platform.lock

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import android.hardware.biometrics.BiometricManager.Authenticators as PlatformAuthenticators

/**
 * 设备解锁能力的探测（docs/ARCHITECTURE.md §9.2 第 3 条、§12 第 3 条）。
 *
 * API 30 及以上按生物识别与设备凭据的组合判断；API 29 的组合常量不受支持，分开判定生物识别与
 * 锁屏。返回码到 [LockAvailability] 的映射见 [lockAvailabilityFor]。
 *
 * 直接读取框架的 `android.hardware.biometrics.BiometricManager`：`androidx.biometric` 在 API 29 的
 * 兼容分支会先调用隐藏方法，结果与本项目的判定无关；返回码与 `androidx.biometric` 的常量取值一致。
 */
internal class BiometricLockAvailability(
    private val context: Context,
) : LockAvailabilityProbe {
    override fun availability(): LockAvailability {
        val deviceSecure: Boolean = keyguardManager()?.isDeviceSecure() == true
        val manager: android.hardware.biometrics.BiometricManager =
            context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                ?: return lockAvailabilityFor(biometricStatus = BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE, deviceSecure = deviceSecure)
        val status: Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manager.canAuthenticate(
                    PlatformAuthenticators.BIOMETRIC_STRONG or PlatformAuthenticators.DEVICE_CREDENTIAL,
                )
            } else {
                @Suppress("DEPRECATION") // API 29 没有组合认证器，只能读取整体生物识别状态。
                manager.canAuthenticate()
            }
        return lockAvailabilityFor(biometricStatus = status, deviceSecure = deviceSecure)
    }

    private fun keyguardManager(): KeyguardManager? = context.getSystemService(KeyguardManager::class.java)
}

/**
 * 生物识别返回码与锁屏状态的映射（§9.2 第 3 条）。
 *
 * 无法确定认证能力时返回 [LockAvailability.Unknown]；没有可用认证方式时返回
 * [LockAvailability.NoCredential]；其余失败按设备是否设有锁屏给出 [LockAvailability.DeviceCredentialOnly]。
 *
 * @param biometricStatus `BiometricManager.canAuthenticate` 的返回值。
 * @param deviceSecure 设备是否设有锁屏。
 */
internal fun lockAvailabilityFor(
    biometricStatus: Int,
    deviceSecure: Boolean,
): LockAvailability =
    when (biometricStatus) {
        BiometricManager.BIOMETRIC_SUCCESS -> LockAvailability.Available
        BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> LockAvailability.Unknown
        else -> credentialOnly(deviceSecure = deviceSecure)
    }

private fun credentialOnly(deviceSecure: Boolean): LockAvailability =
    if (deviceSecure) LockAvailability.DeviceCredentialOnly else LockAvailability.NoCredential
