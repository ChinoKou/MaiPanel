package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals

/** 应用锁相关测试替身的用例。 */
class AppLockFakesTest {
    @Test
    fun monotonicClockAdvancesAndSets() {
        val clock: FakeMonotonicClock = FakeMonotonicClock()
        assertEquals(Duration.ZERO, clock.elapsed())

        clock.advance(by = Duration.ofSeconds(30))
        assertEquals(Duration.ofSeconds(30), clock.elapsed())

        clock.set(value = Duration.ofMinutes(2))
        assertEquals(Duration.ofMinutes(2), clock.elapsed())
    }

    @Test
    fun localeControllerRecordsApplyAndReturnsLastValue() {
        val controller: FakeLocaleController = FakeLocaleController()
        assertEquals(emptyList(), controller.current())

        controller.apply(tags = listOf("zh-CN"))
        controller.apply(tags = listOf("en-US"))

        assertEquals(listOf("en-US"), controller.current())
        assertEquals(listOf(listOf("zh-CN"), listOf("en-US")), controller.applied)
    }

    @Test
    fun lockAvailabilityProbeReturnsCurrentValue() {
        val probe: FakeLockAvailabilityProbe = FakeLockAvailabilityProbe(LockAvailability.Unknown)
        assertEquals(LockAvailability.Unknown, probe.availability())

        probe.current = LockAvailability.NoCredential

        assertEquals(LockAvailability.NoCredential, probe.availability())
    }

    @Test
    fun fixedAppVersionCarriesNameAndCode() {
        assertEquals(AppVersion(name = "test", code = 1L), fixedAppVersion())
        assertEquals(AppVersion(name = "sample", code = 42L), fixedAppVersion(name = "sample", code = 42L))
    }
}
