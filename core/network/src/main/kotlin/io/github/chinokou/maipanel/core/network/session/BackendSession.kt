package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.raw.RawRequests
import kotlin.reflect.KClass

/** 运行期会话的标识；每次构建都不同（docs/ARCHITECTURE.md §6.1 第 4 条）。 */
@JvmInline
public value class SessionId(
    public val value: String,
)

/**
 * 一个实例的运行期会话（docs/ARCHITECTURE.md §6.1）。
 *
 * 会话持有一套 OkHttp 客户端与 Retrofit 实例。[api] 按接口类型返回 Retrofit 生成的实现，
 * [raw] 对同一端点执行原始请求。会话关闭后不得再调用任何成员；[close] 释放连接池与调度器。
 */
public interface BackendSession : AutoCloseable {
    /** 会话标识。 */
    public val id: SessionId

    /** 会话的端点。 */
    public val endpoint: ServerEndpoint

    /** 原始请求入口（docs/ARCHITECTURE.md §6.6 第 7 条）。 */
    public val raw: RawRequests

    /** 取得 [service] 的 Retrofit 实现。 */
    public fun <T : Any> api(service: KClass<T>): T

    /** 关闭会话：取消全部调用并释放连接池与调度器。 */
    override fun close()
}
