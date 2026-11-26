package io.github.chinokou.maipanel.core.common.time

import java.time.Duration

/**
 * 单调时钟（docs/ARCHITECTURE.md §5.1）。
 *
 * 耗时统计与缓存节流不使用 `Clock`：系统时间被调整时，两个时刻的差值会跳变。
 * 生产实现基于 `SystemClock.elapsedRealtime()`，两次读取的差就是经过的时间。
 */
public fun interface MonotonicClock {
    /** 从固定起点起经过的时间。 */
    public fun elapsed(): Duration
}
