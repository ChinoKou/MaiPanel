package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.security.Secret
import kotlinx.coroutines.flow.Flow
import java.time.Duration

/**
 * 实时握手 token 的来源（docs/ARCHITECTURE.md §6.5 第 2 条）。
 *
 * 每次建立连接前由通道调用；实现通常是对 `GET /api/webui/ws-token` 的 Api 方法包装。失败时通道按
 * 连接失败处理并退避重试，401 仍由请求管线经 AuthEvents 发出。
 */
public fun interface WsTokenSource {
    /** 换取一次性握手 token。 */
    public suspend fun fetch(): ApiResult<Secret>
}

/** 实时通道向订阅方发出的条目（docs/ARCHITECTURE.md §6.5 第 5、8 条）。 */
public sealed interface RealtimeEvent<out T : Any> {
    /** 域事件；[payload] 是域解码器解出的 contract 类型。 */
    public data class Domain<T : Any>(
        public val domain: String,
        public val session: String?,
        public val topic: String?,
        public val event: String,
        public val payload: T,
    ) : RealtimeEvent<T>

    /** 重连成功、订阅已恢复；订阅方按域语义恢复状态（例如重新打开聊天会话）。 */
    public data object Reconnected : RealtimeEvent<Nothing>

    /** 单帧解码失败；[raw] 是原始帧文本，原始帧不写日志。订阅继续。 */
    public data class Undecodable(
        public val domain: String?,
        public val raw: String,
    ) : RealtimeEvent<Nothing>
}

/**
 * 实时通道的时间参数（docs/ARCHITECTURE.md §6.5 第 2、4 条）。
 *
 * 默认值取 websocket 协议的客户端取值：ping 间隔 30 秒、无下行 90 秒判定断开、退避按尝试次数
 * 线性增长且上限 30 秒。测试可以缩短这些值。
 */
public data class RealtimeTiming(
    /** 发送 ping 的间隔。 */
    public val pingInterval: Duration = Duration.ofSeconds(30),
    /** 没有收到任何下行帧的判定超时。 */
    public val readTimeout: Duration = Duration.ofSeconds(90),
    /** 最后一个订阅结束后保持连接的宽限期。 */
    public val gracePeriod: Duration = Duration.ofSeconds(5),
    /** 重连退避的基数；第 n 次重连等待 n 倍。 */
    public val backoffBase: Duration = Duration.ofSeconds(1),
    /** 重连退避的上限。 */
    public val backoffMax: Duration = Duration.ofSeconds(30),
    /** 等待连接建立完成的超时。 */
    public val connectTimeout: Duration = Duration.ofSeconds(15),
    /** 单个调用的应答超时。 */
    public val callTimeout: Duration = Duration.ofSeconds(30),
)

/** 订阅类域固定的 `topic`；推送型域（例如 `chat`）不带 topic，订阅时传 null。 */
public const val REALTIME_MAIN_TOPIC: String = "main"

/**
 * 一个会话的实时通道（docs/ARCHITECTURE.md §6.5）。
 *
 * 每个会话一条 WebSocket，复用于全部实时域。第一个订阅或调用建立连接，最后一个订阅结束后经过
 * 宽限期关闭；连接断开后按退避重连并恢复全部订阅。实现由 `BackendSession.realtime` 创建。
 */
public interface RealtimeChannel : AutoCloseable {
    /**
     * 订阅一个域的 [topic]。
     *
     * [topic] 为 null 时只注册本地接收者、不发送 `op=subscribe`（推送型域，例如 `chat`）；非 null 时
     * 发送订阅请求并接收该 tuple 的事件。[data] 是订阅请求的 `data` JSON 对象的文本，必须是合法 JSON
     * 且顶层为对象；数组、标量与非法文本都抛 [IllegalArgumentException]。
     *
     * 流在通道关闭时结束；连接断开期间不产生事件，重连成功后先收到 [RealtimeEvent.Reconnected]。
     */
    public fun <T : Any> subscribe(
        domain: RealtimeDomain<T>,
        topic: String? = null,
        data: String? = null,
    ): Flow<RealtimeEvent<T>>

    /**
     * 在通道上调用域方法，等待应答并解码。
     *
     * [payload] 是请求的 `data` JSON 对象的文本；[session] 是顶层 `session`（`chat` 域必需，其余域为 null），
     * 不是 `data` 的成员。[decode] 把应答的 `data` JSON 文本解成 contract 类型。
     * 连接失败、应答超时、服务端 `ok=false` 与解码失败都返回 [ApiResult.Failure]。
     */
    public suspend fun <T : Any> call(
        domain: String,
        method: String,
        payload: String? = null,
        session: String? = null,
        decode: (String) -> T,
    ): ApiResult<T>

    /** 关闭通道：停止重连、结束全部订阅并关闭连接。 */
    override fun close()
}
