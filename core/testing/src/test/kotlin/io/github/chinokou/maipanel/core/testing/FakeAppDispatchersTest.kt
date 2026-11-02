package io.github.chinokou.maipanel.core.testing

import kotlinx.coroutines.Dispatchers
import org.junit.Test
import kotlin.test.assertSame

/** [FakeAppDispatchers] 的属性返回注入的调度器（docs/ARCHITECTURE.md §13 第 2 条）。 */
class FakeAppDispatchersTest {
    @Test
    fun dispatchersAreInjected() {
        val io = Dispatchers.Unconfined
        val default = Dispatchers.Default

        val dispatchers: FakeAppDispatchers = FakeAppDispatchers(io = io, default = default)

        assertSame(io, dispatchers.io, "io 应返回构造时注入的调度器")
        assertSame(default, dispatchers.default, "default 应返回构造时注入的调度器")
    }
}
