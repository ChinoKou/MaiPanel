package io.github.chinokou.maipanel.platform.lock

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor
import kotlin.coroutines.resume

/**
 * 用生物识别与设备凭据实现的解锁入口（docs/ARCHITECTURE.md §9.2 第 3 条、§12 第 3 条）。
 *
 * 生物识别可用的设备用 [BiometricPrompt]；只有设备凭据时启动系统的锁屏确认页。调用前后经
 * [AppLockState.beginAuthentication] 与 [AppLockState.endAuthentication] 标记认证期间，成功后
 * 调用 [AppLockState.onUnlocked]。取消、失败或宿主 Activity 不在前台时返回 false。
 *
 * 由 Activity 构造：生物识别需要宿主是 `FragmentActivity`，设备凭据确认页由 Activity 注册的结果
 * 回调启动，这里只接收它的挂起入口。
 *
 * @param activity 宿主 Activity。
 * @param appLockState 锁定状态；认证期间与成功解锁都写回它。
 * @param availabilityProbe 设备解锁能力探测。
 * @param requestDeviceCredential 启动设备凭据确认页并等待结果；返回是否确认成功。
 */
internal class BiometricUnlockGate(
    private val activity: FragmentActivity,
    private val appLockState: AppLockState,
    private val availabilityProbe: LockAvailabilityProbe,
    private val requestDeviceCredential: suspend () -> Boolean,
) : UnlockGate {
    private val mutex: Mutex = Mutex()

    private val executor: Executor = ContextCompat.getMainExecutor(activity)

    private var prompt: BiometricPrompt? = null

    private var pending: CancellableContinuation<Boolean>? = null

    override suspend fun unlock(): Boolean {
        if (mutex.isLocked) {
            return false
        }
        return mutex.withLock {
            if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                return@withLock false
            }
            appLockState.beginAuthentication()
            try {
                val success: Boolean =
                    when (availabilityProbe.availability()) {
                        LockAvailability.Available, LockAvailability.Unknown -> authenticateWithBiometric()
                        LockAvailability.DeviceCredentialOnly -> withContext(Dispatchers.Main.immediate) { requestDeviceCredential() }
                        LockAvailability.NoCredential -> false
                    }
                if (success) {
                    appLockState.onUnlocked()
                }
                success
            } finally {
                appLockState.endAuthentication()
            }
        }
    }

    private suspend fun authenticateWithBiometric(): Boolean =
        withContext(Dispatchers.Main.immediate) {
            val biometricPrompt: BiometricPrompt = prompt ?: createPrompt().also { prompt = it }
            suspendCancellableCoroutine { continuation ->
                pending = continuation
                continuation.invokeOnCancellation {
                    pending = null
                    biometricPrompt.cancelAuthentication()
                }
                biometricPrompt.authenticate(promptInfo())
            }
        }

    private fun createPrompt(): BiometricPrompt =
        BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    complete(success = true)
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    complete(success = false)
                }

                override fun onAuthenticationFailed() {
                    // 识别不匹配时系统提示重试，流程继续等待。
                }
            },
        )

    private fun promptInfo(): BiometricPrompt.PromptInfo =
        BiometricPrompt.PromptInfo
            .Builder()
            .setTitle(activity.getString(R.string.shell_lock_title))
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                } else {
                    setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    setNegativeButtonText(activity.getString(R.string.shell_lock_cancel))
                }
            }.build()

    private fun complete(success: Boolean) {
        val continuation: CancellableContinuation<Boolean> = pending ?: return
        pending = null
        continuation.resume(success)
    }
}
