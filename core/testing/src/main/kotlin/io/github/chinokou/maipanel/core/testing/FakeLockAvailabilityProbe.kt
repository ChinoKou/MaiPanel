package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe

/** 结果可改写的 [LockAvailabilityProbe] 替身。 */
public class FakeLockAvailabilityProbe(
    initial: LockAvailability = LockAvailability.Available,
) : LockAvailabilityProbe {
    /** 下一次探测返回的取值。 */
    public var current: LockAvailability = initial

    override fun availability(): LockAvailability = current
}
