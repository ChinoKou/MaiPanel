package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.contract.realtime.RealtimeEnvelope
import io.github.chinokou.maipanel.core.contract.realtime.parseRealtimeEnvelope
import kotlinx.serialization.json.JsonNull

/**
 * WebSocket 文本帧的信封（docs/ARCHITECTURE.md §6.5 第 1 条）。
 *
 * 通道只解析网络层用到的字段：`op`、`domain`、`event`、`topic`、`session` 与 `data`。契约侧的
 * `RealtimeEnvelope` 与各域 DTO 由 `core:contract` 表达，域解码器把 [Event.data] 还原成 contract 类型。
 */
public sealed interface RealtimeFrame {
    /** 外层 `op`。 */
    public val op: String

    /** 订阅域下发的域事件。 */
    public data class Event(
        public val domain: String,
        public val session: String?,
        public val topic: String?,
        public val event: String,
        /** `data` 成员的 JSON 文本；缺省时为 `null`。 */
        public val data: String,
    ) : RealtimeFrame {
        public override val op: String
            get() = "event"
    }

    /** 调用应答。 */
    public data class Response(
        public val id: String?,
        public val ok: Boolean,
        /** 成功时 `data` 成员的 JSON 文本；缺省时为 null。 */
        public val data: String?,
        public val error: RealtimeFrameError?,
    ) : RealtimeFrame {
        public override val op: String
            get() = "response"
    }

    /** 心跳应答；没有 id，不能与请求配对。 */
    public data object Pong : RealtimeFrame {
        public override val op: String
            get() = "pong"
    }

    /** 不认识的 `op`：由通道转成 `Undecodable`。 */
    public data class Unknown(
        public override val op: String,
        public val raw: String,
    ) : RealtimeFrame
}

/** 调用应答中的错误对象（`error.code` 与 `error.message`）。 */
public data class RealtimeFrameError(
    public val code: String,
    public val message: String,
)

/**
 * 把一帧文本解析成 [RealtimeFrame]（docs/ARCHITECTURE.md §6.5 第 8 条）。
 *
 * 不是 JSON 对象、缺少 `op` 或事件帧缺少 `domain`/`event` 时返回 null，由调用方发出 `Undecodable`。
 * 解析只读取协议字段，不解释 `data` 的内容。
 */
internal fun parseRealtimeFrame(text: String): RealtimeFrame? {
    val envelope: RealtimeEnvelope = parseRealtimeEnvelope(text) ?: return null
    return when (envelope) {
        is RealtimeEnvelope.Event -> {
            RealtimeFrame.Event(
                domain = envelope.domain,
                session = envelope.session,
                topic = envelope.topic,
                event = envelope.event,
                data = envelope.data.toString(),
            )
        }

        is RealtimeEnvelope.Response -> {
            RealtimeFrame.Response(
                id = envelope.id,
                ok = envelope.ok,
                data = envelope.data?.takeIf { data -> data !is JsonNull }?.toString(),
                error =
                    envelope.error?.let { error ->
                        RealtimeFrameError(code = error.code, message = error.message)
                    },
            )
        }

        is RealtimeEnvelope.Pong -> {
            RealtimeFrame.Pong
        }

        is RealtimeEnvelope.Unknown -> {
            RealtimeFrame.Unknown(op = envelope.op, raw = envelope.raw)
        }
    }
}

/** 某一个实时域的订阅入口；域名称与事件解码器（docs/ARCHITECTURE.md §6.5、§7.2）。 */
public class RealtimeDomain<out T : Any> internal constructor(
    public val name: String,
    private val decoder: RealtimeEventDecoder<T>,
) {
    /**
     * 解码一帧域事件。
     *
     * 返回 null 表示该帧无法解码（未知事件、增量编码不完整等）；解码器内部解析失败时也可以抛出
     * [kotlinx.serialization.SerializationException]，通道同样按 `Undecodable` 处理。
     */
    internal fun decode(
        event: String,
        data: String,
    ): T? = decoder.decode(event = event, data = data)
}

/**
 * 域事件解码器：把信封的 `event` 与 `data` 还原成 contract 类型
 * （docs/ARCHITECTURE.md §6.5 第 6、8 条）。
 *
 * 解码器可以带状态（例如增量编码还原完整快照），状态按订阅生命周期使用。原始帧不写日志。
 */
public fun interface RealtimeEventDecoder<out T : Any> {
    /** 解码一帧；无法解码时返回 null。 */
    public fun decode(
        event: String,
        data: String,
    ): T?
}

/**
 * 有状态域解码器检测到增量基准损坏时抛出，通知实时通道立即重连以重新拉取完整基准
 * （docs/ARCHITECTURE.md §6.5 第 6、8 条）。
 */
public class RealtimeDecoderCorruptedException(
    message: String,
) : IllegalStateException(message)

/** 构造一个实时域的订阅入口（docs/ARCHITECTURE.md §6.5、§7.2）。 */
public fun <T : Any> realtimeDomain(
    name: String,
    decoder: RealtimeEventDecoder<T>,
): RealtimeDomain<T> = RealtimeDomain(name = name, decoder = decoder)

/**
 * 包装现有 [RealtimeDomain]，在调用原域解码器前同步通知原始事件帧。
 *
 * 供契约采集工具在不绕过产品解码器的前提下，录制服务端下发的原始帧（例如 `planner.delta`）。
 */
public fun <T : Any> RealtimeDomain<T>.observingRawFrames(onFrame: (event: String, data: String) -> Unit): RealtimeDomain<T> =
    RealtimeDomain(
        name = name,
        decoder =
            RealtimeEventDecoder { event, data ->
                onFrame(event, data)
                decode(event = event, data = data)
            },
    )
