package io.github.chinokou.maipanel.platform.lock

import android.app.KeyguardManager
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBiometricManager

/**
 * 设备解锁能力的映射（docs/ARCHITECTURE.md §9.2 第 3 条、§12 第 3 条）。
 *
 * 返回码到 [LockAvailability] 的映射逐项穷举；API 30 与 API 29 的分支用 Robolectric 的
 * `ShadowBiometricManager` 与 `ShadowKeyguardManager` 控制框架返回值。API 29 的
 * `canAuthenticate()` 在服务已连接时恒为成功，非成功路径先关闭这个分支。
 */
@RunWith(AndroidJUnit4::class)
class BiometricLockAvailabilityTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun statusCodesMapToAvailability() {
        assertEquals(LockAvailability.Available, lockAvailabilityFor(BiometricManager.BIOMETRIC_SUCCESS, false))
        assertEquals(LockAvailability.Available, lockAvailabilityFor(BiometricManager.BIOMETRIC_SUCCESS, true))
        assertEquals(
            LockAvailability.DeviceCredentialOnly,
            lockAvailabilityFor(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED, true),
        )
        assertEquals(
            LockAvailability.NoCredential,
            lockAvailabilityFor(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED, false),
        )
        assertEquals(LockAvailability.Unknown, lockAvailabilityFor(BiometricManager.BIOMETRIC_STATUS_UNKNOWN, true))
        assertEquals(LockAvailability.Unknown, lockAvailabilityFor(BiometricManager.BIOMETRIC_STATUS_UNKNOWN, false))
        assertEquals(
            LockAvailability.DeviceCredentialOnly,
            lockAvailabilityFor(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE, true),
        )
        assertEquals(
            LockAvailability.NoCredential,
            lockAvailabilityFor(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE, false),
        )
    }

    @Test
    @Config(sdk = [30])
    fun api30BiometricSuccessIsAvailable() {
        setAuthenticatorType(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        assertEquals(LockAvailability.Available, probe().availability())
    }

    @Test
    @Config(sdk = [30])
    fun api30NoneEnrolledWithDeviceLockIsDeviceCredentialOnly() {
        setAuthenticatorType(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
        setDeviceSecure(true)
        assertEquals(LockAvailability.DeviceCredentialOnly, probe().availability())
    }

    @Test
    @Config(sdk = [30])
    fun api30NoneEnrolledWithoutDeviceLockIsNoCredential() {
        setAuthenticatorType(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
        setDeviceSecure(false)
        assertEquals(LockAvailability.NoCredential, probe().availability())
    }

    @Test
    @Config(sdk = [29])
    fun api29BiometricSuccessIsAvailable() {
        setAuthenticatorType(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        assertEquals(LockAvailability.Available, probe().availability())
    }

    @Test
    @Config(sdk = [29])
    fun api29NoBiometricWithDeviceLockIsDeviceCredentialOnly() {
        setBiometricServiceConnected(false)
        setAuthenticatorType(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
        setDeviceSecure(true)
        assertEquals(LockAvailability.DeviceCredentialOnly, probe().availability())
    }

    @Test
    @Config(sdk = [29])
    fun api29NoBiometricWithoutDeviceLockIsNoCredential() {
        setBiometricServiceConnected(false)
        setAuthenticatorType(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
        setDeviceSecure(false)
        assertEquals(LockAvailability.NoCredential, probe().availability())
    }

    private fun probe(): BiometricLockAvailability = BiometricLockAvailability(context = context)

    private fun setAuthenticatorType(type: Int) {
        biometricManagerShadow().setAuthenticatorType(type)
    }

    /** API 29 的 `canAuthenticate()` 在服务已连接时恒为成功，测试需要先关闭这个分支。 */
    private fun setBiometricServiceConnected(connected: Boolean) {
        biometricManagerShadow().setCanAuthenticate(connected)
    }

    private fun biometricManagerShadow(): ShadowBiometricManager {
        val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
        return Shadow.extract(manager)
    }

    private fun setDeviceSecure(secure: Boolean) {
        val keyguardManager: KeyguardManager = context.getSystemService(KeyguardManager::class.java)
        shadowOf(keyguardManager).setIsDeviceSecure(secure)
    }
}
