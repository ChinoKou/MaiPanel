package io.github.chinokou.maipanel.core.common.lock

/** 应用锁的状态（docs/ARCHITECTURE.md §9.2 第 3 条）。 */
public sealed interface LockState {
    /** 偏好尚未读出；应用外壳显示启动页，不显示内容。 */
    public data object Initializing : LockState

    /** 已锁定；应用外壳显示锁定页。 */
    public data object Locked : LockState

    /** 未锁定；应用外壳按会话状态显示内容。 */
    public data object Unlocked : LockState
}
