package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkNavigationBinding

/** 保存与恢复的次数使运行器的 finally 释放行为可以直接断言。 */
public class FakeBenchmarkNavigationBinding(
    override var editInProgress: Boolean = false,
) : BenchmarkNavigationBinding {
    public var unavailablePreconditions: Map<String, String> = emptyMap()

    override fun unavailableReason(preconditionId: String): String? = unavailablePreconditions[preconditionId]

    public var captures: Int = 0
        private set
    public var restores: Int = 0
        private set

    override fun captureRestore(): () -> Unit {
        captures += 1
        return { restores += 1 }
    }
}
