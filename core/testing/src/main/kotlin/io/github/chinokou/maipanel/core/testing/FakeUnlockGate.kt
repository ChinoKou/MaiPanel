package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.UnlockGate

/** 结果固定、记录调用次数的 [UnlockGate] 替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class FakeUnlockGate(
    private val result: Boolean,
) : UnlockGate {
    /** 已经收到的解锁请求次数。 */
    public var calls: Int = 0
        private set

    override suspend fun unlock(): Boolean {
        calls++
        return result
    }
}
