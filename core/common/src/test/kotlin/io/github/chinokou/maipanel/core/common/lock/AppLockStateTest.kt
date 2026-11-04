package io.github.chinokou.maipanel.core.common.lock

import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 应用锁的锁定判定（docs/ARCHITECTURE.md §9.2 第 3 条）。 */
class AppLockStateTest {
    private val clock: FakeMonotonicClock = FakeMonotonicClock()

    private val lock: AppLockState = AppLockState(clock)

    private val timeout: Duration = Duration.ofMinutes(1)

    @Test
    fun startsInitializing() {
        assertEquals(LockState.Initializing, lock.state.value, "偏好读出之前不能假设开关已关闭")
    }

    @Test
    fun disabledPreferencesStartUnlocked() {
        lock.onPreferences(enabled = false, timeout = timeout)

        assertEquals(LockState.Unlocked, lock.state.value)
    }

    @Test
    fun enabledPreferencesStartLocked() {
        lock.onPreferences(enabled = true, timeout = timeout)

        assertEquals(LockState.Locked, lock.state.value, "冷启动时开关开启即锁定")
    }

    @Test
    fun noCredentialStartsUnlocked() {
        lock.onPreferences(enabled = true, timeout = timeout, availability = LockAvailability.NoCredential)

        assertEquals(LockState.Unlocked, lock.state.value, "设备无法完成验证时一律不锁定")
    }

    @Test
    fun foregroundWithinTimeoutStaysUnlocked() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onUnlocked()
        lock.onBackground()
        clock.advance(by = Duration.ofSeconds(30))

        lock.onForeground()

        assertEquals(LockState.Unlocked, lock.state.value)
    }

    @Test
    fun foregroundAfterTimeoutLocks() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onUnlocked()
        lock.onBackground()
        clock.advance(by = timeout)

        lock.onForeground()

        assertEquals(LockState.Locked, lock.state.value)
    }

    @Test
    fun zeroTimeoutLocksOnFirstForeground() {
        lock.onPreferences(enabled = true, timeout = Duration.ZERO)
        lock.onUnlocked()
        lock.onBackground()

        lock.onForeground()

        assertEquals(LockState.Locked, lock.state.value)
    }

    @Test
    fun foregroundWithoutBackgroundStaysUnlocked() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onUnlocked()
        clock.advance(by = Duration.ofHours(1))

        lock.onForeground()

        assertEquals(LockState.Unlocked, lock.state.value, "没有记录后台时刻时回到前台不判定")
    }

    @Test
    fun authenticationPeriodIgnoresBackgroundAndForeground() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onUnlocked()
        lock.beginAuthentication()
        lock.onBackground()
        clock.advance(by = Duration.ofMinutes(5))

        lock.onForeground()

        assertEquals(LockState.Unlocked, lock.state.value, "设备凭据确认页期间不判定")
        lock.endAuthentication()
        lock.onForeground()
        assertEquals(LockState.Unlocked, lock.state.value, "认证结束后没有被记录的后台时刻")
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()
        assertEquals(LockState.Locked, lock.state.value, "认证结束后的前后台变化照常判定")
    }

    @Test
    fun nestedAuthenticationCounts() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onUnlocked()
        lock.beginAuthentication()
        lock.beginAuthentication()
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()
        lock.endAuthentication()
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()

        assertEquals(LockState.Unlocked, lock.state.value, "结束一层认证后仍然忽略")
        lock.endAuthentication()
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()
        assertEquals(LockState.Locked, lock.state.value, "全部认证结束后照常判定")
    }

    @Test
    fun endingAuthenticationWithoutBeginningFails() {
        assertFailsWith<IllegalStateException> { lock.endAuthentication() }
    }

    @Test
    fun disablingClearsLockedState() {
        lock.onPreferences(enabled = true, timeout = timeout)
        assertEquals(LockState.Locked, lock.state.value)

        lock.onPreferences(enabled = false, timeout = timeout)

        assertEquals(LockState.Unlocked, lock.state.value, "锁定期间关闭开关立即解锁")
    }

    @Test
    fun repeatedPreferencesKeepState() {
        lock.onPreferences(enabled = true, timeout = timeout)
        lock.onPreferences(enabled = true, timeout = Duration.ofMinutes(5), availability = LockAvailability.DeviceCredentialOnly)

        assertEquals(LockState.Locked, lock.state.value, "开关仍然开启时保持锁定")
        lock.onPreferences(enabled = false, timeout = timeout)
        lock.onPreferences(enabled = true, timeout = timeout)
        assertEquals(LockState.Unlocked, lock.state.value, "从关闭变为开启时保持当前状态")
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()
        assertEquals(LockState.Locked, lock.state.value, "重新开启后按新的前后台变化判定")
    }

    @Test
    fun noCredentialAfterLockedUnlocksImmediately() {
        lock.onPreferences(enabled = true, timeout = timeout)
        assertEquals(LockState.Locked, lock.state.value)

        lock.onPreferences(enabled = true, timeout = timeout, availability = LockAvailability.NoCredential)

        assertEquals(LockState.Unlocked, lock.state.value, "可用性变为无凭据时立即解锁")
    }

    @Test
    fun availabilityRecoveryKeepsCurrentState() {
        lock.onPreferences(enabled = true, timeout = timeout, availability = LockAvailability.NoCredential)
        assertEquals(LockState.Unlocked, lock.state.value)

        lock.onPreferences(enabled = true, timeout = timeout, availability = LockAvailability.Available)
        assertEquals(LockState.Unlocked, lock.state.value, "可用性恢复后等下一次前后台变化再判定")
        lock.onBackground()
        clock.advance(by = timeout)
        lock.onForeground()
        assertEquals(LockState.Locked, lock.state.value)
    }

    @Test
    fun noCredentialNeverLocksOnForeground() {
        lock.onPreferences(enabled = true, timeout = timeout, availability = LockAvailability.NoCredential)
        assertEquals(LockState.Unlocked, lock.state.value)

        lock.onBackground()
        clock.advance(by = Duration.ofMinutes(5))
        lock.onForeground()

        assertEquals(LockState.Unlocked, lock.state.value, "设备无法完成验证时回到前台也不锁定")
    }

    @Test
    fun negativeTimeoutIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            lock.onPreferences(enabled = true, timeout = Duration.ofSeconds(-1))
        }
    }
}
