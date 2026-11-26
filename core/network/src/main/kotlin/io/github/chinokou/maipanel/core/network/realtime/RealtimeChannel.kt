package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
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

/** 实时通道的连接阶段（docs/ARCHITECTURE.md §6.5）。 */
public enum class RealtimeConnectionStatus {
    /** 未启动、已关闭或没有保持需求的空闲状态。 */
    Idle,

    /** 正在获取握手 token 或建立 WebSocket 连接。 */
    Connecting,

    /** WebSocket 已建立且正在收发。 */
    Connected,

    /** 连接断开，等待或正在退避重连。 */
    Reconnecting,

    /** 因退后台暂停策略等原因主动挂起，保留订阅等待恢复。 */
    Paused,

    /** 鉴权失败（如 401 或 WS 4001），已停止重连。 */
    Unauthorized,
}

/** 实时通道的连接状态快照，供应用壳层与首页展示连接指示。 */
public data class RealtimeConnectionState(
    public val status: RealtimeConnectionStatus = RealtimeConnectionStatus.Idle,
    public val reconnectAttempt: Int = 0,
    public val connectedSinceEpochMillis: Long? = null,
    public val lastInboundEpochMillis: Long? = null,
    public val lastErrorMessage: String? = null,
    public val suspended: Boolean = false,
)

/**
 * 一个会话的实时通道（docs/ARCHITECTURE.md §6.5）。
 *
 * 每个会话一条 WebSocket，复用于全部实时域。调用 [start] 进入持久连接模式后，即使没有活跃订阅
 * 也不会在空闲宽限期后关闭；未调用 [start] 时保留按需建连与空闲宽限期关闭语义。连接断开后
 * 按退避重连并恢复全部订阅。实现由 `BackendSession.realtime` 创建。
 */
public interface RealtimeChannel : AutoCloseable {
    /** 当前实时连接状态流。 */
    public val connectionState: StateFlow<RealtimeConnectionState>

    /** 进入持久连接模式；连接未建立时立即发起连接。 */
    public fun start()

    /** 解除退避等待与暂停状态，立即发起一次重连；已处于鉴权失败状态时不做任何事。 */
    public fun reconnectNow()

    /**
     * 主动挂起底层连接。
     *
     * 关闭当前 WebSocket 并停止退避重连，但保留已注册的订阅与回调流；调用 [resumeConnection] 后
     * 自动重新握手、恢复订阅并向原订阅发出 [RealtimeEvent.Reconnected]。
     */
    public fun suspendConnection()

    /** 从挂起状态恢复实时连接。 */
    public fun resumeConnection()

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
