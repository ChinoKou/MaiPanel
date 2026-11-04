package io.github.chinokou.maipanel.shell

import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration

/**
 * 锁定页与窗口保护（docs/ARCHITECTURE.md §9.2、§10.1）。
 *
 * 锁定期间内容在组合中但读屏软件不可达，返回键不改变界面；解锁成功与失败、没有可用凭据与偏好
 * 读取失败的分支各自显示对应内容；应用锁开启期间窗口设置 `FLAG_SECURE`。
 */
@RunWith(AndroidJUnit4::class)
class AppLockTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lockedOverlayHidesContentAndIgnoresBack() {
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                MaiTheme(dynamicColor = false) {
                    ShellLayout(
                        overlay = ShellOverlay.Locked,
                        availability = LockAvailability.Available,
                        startupFailed = false,
                        onRetryStartup = {},
                        onDisableLock = {},
                    ) {
                        Text(text = "内容标记")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("内容标记").assertDoesNotExist()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertIsDisplayed()
        assertFalse("返回键不应结束宿主 Activity", composeRule.activity.isFinishing)
    }

    @Test
    fun successfulUnlockRevealsContent() {
        val appLockState = AppLockState(FakeMonotonicClock())
        appLockState.onPreferences(enabled = true, timeout = Duration.ZERO, availability = LockAvailability.Available)
        val unlockGate = FakeUnlockGate(result = true)
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides unlockGate) {
                MaiTheme(dynamicColor = false) {
                    val lockState by appLockState.state.collectAsState()
                    ShellLayout(
                        overlay = shellOverlayFor(lockState = lockState),
                        availability = LockAvailability.Available,
                        startupFailed = false,
                        onRetryStartup = {},
                        onDisableLock = {},
                    ) {
                        Text(text = "内容标记")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertIsDisplayed()

        composeRule.onNodeWithText(textOf(R.string.shell_lock_unlock)).performClick()
        composeRule.waitForIdle()
        assertTrue("解锁应调用解锁门禁", unlockGate.calls == 1)

        // 计划 3.6：FakeUnlockGate 返回成功后由测试调用 onUnlocked，界面随锁定状态显示内容。
        composeRule.runOnIdle { appLockState.onUnlocked() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("内容标记").assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertDoesNotExist()
    }

    @Test
    fun initializingShowsOnlyTheStartupPage() {
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                MaiTheme(dynamicColor = false) {
                    ShellLayout(
                        overlay = ShellOverlay.Startup,
                        availability = LockAvailability.Available,
                        startupFailed = false,
                        onRetryStartup = {},
                        onDisableLock = {},
                    ) {
                        Text(text = "内容标记")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("内容标记").assertDoesNotExist()
        composeRule.onNodeWithText(textOf(R.string.app_name)).assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_startup_message)).assertIsDisplayed()
    }

    @Test
    fun failedUnlockShowsFailure() {
        renderAppLock(unlockGate = FakeUnlockGate(result = false))
        composeRule.onNodeWithText(textOf(R.string.shell_lock_unlock)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_unlock_failed)).assertIsDisplayed()
    }

    @Test
    fun noCredentialOffersDisablingTheLock() {
        var disableCalls: Int = 0
        renderAppLock(
            availability = LockAvailability.NoCredential,
            onDisableLock = { disableCalls++ },
        )
        composeRule.onNodeWithText(textOf(R.string.shell_lock_no_credential_title)).assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_unlock)).assertDoesNotExist()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_disable)).performClick()
        composeRule.waitForIdle()
        assertTrue("关闭应用锁应写入偏好", disableCalls == 1)
    }

    @Test
    fun startupFailureOffersRetry() {
        var retryCalls: Int = 0
        renderAppLock(
            startupFailed = true,
            onRetryStartup = { retryCalls++ },
        )
        composeRule.onNodeWithText(textOf(R.string.shell_lock_startup_error)).assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_retry)).performClick()
        composeRule.waitForIdle()
        assertTrue("重试应重新读取偏好", retryCalls == 1)
    }

    @Test
    fun lockEnabledAppliesSecureFlag() {
        var lockEnabled: Boolean by mutableStateOf(true)
        var window: Window? = null
        composeRule.setContent {
            window = composeRule.activity.window
            MaiTheme(dynamicColor = false) {
                LockSecureWindow(lockEnabled = lockEnabled) {
                    Text(text = "内容标记")
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue("应用锁开启时窗口应有 FLAG_SECURE", hasSecureFlag(checkNotNull(window)))

        composeRule.runOnIdle { lockEnabled = false }
        composeRule.waitForIdle()
        assertFalse("关闭应用锁后窗口不应再有 FLAG_SECURE", hasSecureFlag(checkNotNull(window)))
    }

    private fun renderAppLock(
        unlockGate: FakeUnlockGate = FakeUnlockGate(result = true),
        availability: LockAvailability = LockAvailability.Available,
        startupFailed: Boolean = false,
        onRetryStartup: () -> Unit = {},
        onDisableLock: () -> Unit = {},
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides unlockGate) {
                MaiTheme(dynamicColor = false) {
                    AppLock(
                        availability = availability,
                        startupFailed = startupFailed,
                        onRetryStartup = onRetryStartup,
                        onDisableLock = onDisableLock,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun hasSecureFlag(window: Window): Boolean = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    private fun textOf(resourceId: Int): String = composeRule.activity.getString(resourceId)
}
