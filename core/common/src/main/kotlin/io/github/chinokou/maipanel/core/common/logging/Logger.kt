package io.github.chinokou.maipanel.core.common.logging

/**
 * 应用日志接口（docs/ARCHITECTURE.md §9.1 第 3 条、`AGENTS.md` §6.4）。
 *
 * 日志只接收文字与异常：Token、Cookie 与消息正文不得传入。凭证只以 `Secret` 的形式存在，
 * 请求日志只记录方法、路径模板、状态码与耗时。
 */
public interface Logger {
    /** 调试信息。 */
    public fun debug(message: String)

    /** 一般信息。 */
    public fun info(message: String)

    /** 警告；[error] 为可选的关联异常。 */
    public fun warn(
        message: String,
        error: Throwable? = null,
    )

    /** 错误；[error] 为可选的关联异常。 */
    public fun error(
        message: String,
        error: Throwable? = null,
    )
}
