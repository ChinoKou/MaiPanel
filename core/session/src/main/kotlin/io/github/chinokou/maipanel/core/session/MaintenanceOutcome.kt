package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.result.ApiError

/**
 * 服务器维护操作的结果（docs/ARCHITECTURE.md §6.3 第 5 条）。
 *
 * 服务器请求、本机凭证保存与随后的握手是三个可以分别失败的部分，界面按 [Completed] 的两个标志分别
 * 显示：服务器已经生效的新令牌不能被当作整体失败处理。
 */
public sealed interface MaintenanceOutcome<out T> {
    /**
     * 服务器请求完成。
     *
     * @param value 操作的返回值。
     * @param localSaveFailed 新凭证没有写入本机存储；服务器侧已经生效，界面提供重试保存。
     * @param sessionState 重新握手之后的会话状态；不是 [SessionState.Ready] 时界面提供重新连接。
     */
    public data class Completed<out T>(
        val value: T,
        val localSaveFailed: Boolean,
        val sessionState: SessionState,
    ) : MaintenanceOutcome<T>

    /** 服务器请求失败，原因见 [error]；会话状态由现有转移处理（含 401 与 429 的鉴权事件）。 */
    public data class Failed(
        val error: ApiError,
    ) : MaintenanceOutcome<Nothing>

    /**
     * 目标实例已经不是当前实例，没有向任何实例发送请求。
     *
     * 维护动作发起时绑定实例 id，取得会话互斥量后再检查一次：排队期间用户切换实例时以这个结果结束。
     */
    public data object TargetChanged : MaintenanceOutcome<Nothing>
}
