package io.github.chinokou.maipanel.core.common.time

import java.time.Instant

/** 当前时间的来源；测试用替身替换系统时钟。 */
public fun interface Clock {
    /** 取得当前时刻。 */
    public fun now(): Instant
}

/** 使用系统时钟的默认实现。 */
public object SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
