package io.github.chinokou.maipanel.core.common.platform

/**
 * 应用锁的解锁入口（docs/ARCHITECTURE.md §5.1、§9.2 第 3 条）。
 *
 * 由应用外壳以生物识别与设备凭据实现，破坏性操作在确认前调用。接口放在 JVM 模块，
 * `core:testing` 的替身因此可以直接实现它（docs/ARCHITECTURE.md §13 第 2 条）。
 */
public fun interface UnlockGate {
    /** 请求用户解锁；返回解锁是否成功。 */
    public suspend fun unlock(): Boolean
}
