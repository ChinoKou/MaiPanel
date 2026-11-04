package io.github.chinokou.maipanel.core.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

/**
 * 记录调度次数的调度器替身（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 委托给 [delegate] 执行；[dispatchCount] 用于断言实现确实经过注入的调度器。
 */
public class RecordingDispatcher(
    private val delegate: CoroutineDispatcher = Dispatchers.Default,
) : CoroutineDispatcher() {
    private val dispatches: AtomicInteger = AtomicInteger()

    /** 已经发生的调度次数。 */
    public val dispatchCount: Int
        get() = dispatches.get()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        dispatches.incrementAndGet()
        delegate.dispatch(context, block)
    }
}
