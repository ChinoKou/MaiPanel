package io.github.chinokou.maipanel.core.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * 把 `Dispatchers.Main` 换成测试调度器的 JUnit 4 规则（docs/ARCHITECTURE.md §13）。
 *
 * 默认使用 [UnconfinedTestDispatcher]：测试 ViewModel 时新建协程立即开始执行。需要观察调度顺序时
 * 传入 `StandardTestDispatcher(testScheduler)`，它与 `runTest` 共享虚拟时间。
 */
@OptIn(ExperimentalCoroutinesApi::class) // setMain、resetMain 与 UnconfinedTestDispatcher 是协程库的实验 API。
public class MainDispatcherRule(
    public val testDispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
