package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.time.Clock
import java.time.Duration
import java.time.Instant

/** 可推进的测试时钟（[Clock] 的替身）。 */
public class FakeClock(
    current: Instant,
) : Clock {
    /** 当前时刻。 */
    public var current: Instant = current

    override fun now(): Instant = current

    /** 把当前时刻向后推进 [duration]。 */
    public fun advanceBy(duration: Duration) {
        current = current.plus(duration)
    }
}
