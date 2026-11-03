package io.github.chinokou.maipanel.core.ui.risk

import io.github.chinokou.maipanel.core.common.platform.UnlockGate

/**
 * 预览用的解锁入口（docs/ARCHITECTURE.md §11.10）。
 *
 * 预览环境没有应用外壳，读取 `LocalUnlockGate` 的默认值会抛出；`core:ui` 与 feature 的页面预览把它
 * 提供给需要解锁的确认流程。生产代码不使用本实现，测试使用 `core:testing` 的 `FakeUnlockGate`。
 */
public object PreviewUnlockGate : UnlockGate {
    override suspend fun unlock(): Boolean = true
}
