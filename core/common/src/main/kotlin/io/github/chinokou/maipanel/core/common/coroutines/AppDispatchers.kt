package io.github.chinokou.maipanel.core.common.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * 协程调度器的注入点（docs/ARCHITECTURE.md §5.1）。
 *
 * 调度器作为构造参数传递，测试注入 `StandardTestDispatcher`，`runTest` 的虚拟时间因此生效。
 * [CoroutineDispatcher] 不当作协程上下文的键使用：当前协程版本已废弃这种用法。
 */
public interface AppDispatchers {
    /** 磁盘与网络等会阻塞的操作。 */
    public val io: CoroutineDispatcher

    /** 计算与状态收集。 */
    public val default: CoroutineDispatcher
}

/** 使用系统调度器的默认实现。 */
public object DefaultAppDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher = Dispatchers.IO

    override val default: CoroutineDispatcher = Dispatchers.Default
}
