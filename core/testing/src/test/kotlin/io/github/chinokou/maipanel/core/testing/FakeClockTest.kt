package io.github.chinokou.maipanel.core.testing

import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals

/** [FakeClock] 的用例。 */
class FakeClockTest {
    @Test
    fun advancesTime() {
        val start: Instant = Instant.parse("2026-11-03T00:00:00Z")
        val clock: FakeClock = FakeClock(start)

        clock.advanceBy(Duration.ofSeconds(90))

        assertEquals(start.plusSeconds(90), clock.now())
    }
}
