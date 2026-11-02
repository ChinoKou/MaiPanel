package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import kotlinx.coroutines.CoroutineDispatcher

/**
 * 注入指定调度器的 [AppDispatchers] 替身（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 测试传入 `StandardTestDispatcher(testScheduler)` 时，`runTest` 的虚拟时间在 DataStore 与
 * 会话控制器的内部 scope 上同样生效。
 */
public class FakeAppDispatchers(
    override val io: CoroutineDispatcher,
    override val default: CoroutineDispatcher,
) : AppDispatchers
