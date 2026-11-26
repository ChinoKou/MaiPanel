package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.result.ApiError

/**
 * 服务器维护操作的结果（docs/ARCHITECTURE.md §6.3 第 5 条）。
 */
public sealed interface MaintenanceOutcome<out T> {
    /**
     * 服务器请求已完成且本机令牌已同步保存。
     *
     * @param value 操作的返回值。
     * @param sessionState 重新握手之后的会话状态。
     */
    public data class Completed<out T>(
        val value: T,
        val sessionState: SessionState,
    ) : MaintenanceOutcome<T>

    /** 服务器请求失败，原因见 [error]；会话状态由现有转移处理（含 401 与 429 的鉴权事件）。 */
    public data class Failed(
        val error: ApiError,
    ) : MaintenanceOutcome<Nothing>

    /**
     * 目标实例已经不是当前实例，没有向任何实例发送请求。
     */
    public data object TargetChanged : MaintenanceOutcome<Nothing>
}
