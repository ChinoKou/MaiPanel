package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import java.time.Duration

/** 可推进、可设定的测试时钟（[MonotonicClock] 的替身）。 */
public class FakeMonotonicClock(
    start: Duration = Duration.ZERO,
) : MonotonicClock {
    /** 当前经过的时间。 */
    public var current: Duration = start
        private set

    override fun elapsed(): Duration = current

    /** 把当前经过的时间向后推进 [duration]。 */
    public fun advance(by: Duration) {
        current += by
    }

    /** 把当前经过的时间设为 [value]。 */
    public fun set(value: Duration) {
        current = value
    }
}
