package io.github.chinokou.maipanel.core.contract

/**
 * 单个 Api 方法的请求时限（docs/ARCHITECTURE.md §6.4）。
 *
 * 普通请求按 `core:network` 的默认时限结束；会等待服务端调用外部供应商的端点用本注解声明更长的
 * 整体时限。值是整个调用的上限秒数，覆盖连接、等待响应与读取响应体。
 *
 * @param seconds 整个调用的上限秒数。
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
public annotation class RequestTimeout(
    public val seconds: Long,
)
