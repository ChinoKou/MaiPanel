package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * 统一 WebSocket 的外层操作名（契约快照 `websocket.md` 第 0 节）。
 *
 * 外层字段是 `op`，不是 `type`；取值区分大小写。
 */
public object RealtimeOps {
    /** 客户端心跳请求。 */
    public const val PING: String = "ping"

    /** 服务端心跳应答；没有 `id`，不能与请求配对。 */
    public const val PONG: String = "pong"

    /** 客户端订阅一个域。 */
    public const val SUBSCRIBE: String = "subscribe"

    /** 客户端取消订阅。 */
    public const val UNSUBSCRIBE: String = "unsubscribe"

    /** 客户端调用一个域方法。 */
    public const val CALL: String = "call"

    /** 服务端下发域事件。 */
    public const val EVENT: String = "event"

    /** 服务端返回调用应答。 */
    public const val RESPONSE: String = "response"
}

/**
 * 服务端下行帧的信封（契约快照 `websocket.md` 第 0 节、`docs/ARCHITECTURE.md` §6.5 第 1 条）。
 *
 * `data` 保留解析后的 JSON 树，域类型由 `core:contract` 的域 DTO 表达；单帧解析失败不抛异常，
 * 由调用方按 `Undecodable` 处理。
 */
public sealed interface RealtimeEnvelope {
    /** 外层 `op`。 */
    public val op: String

    /** 域事件帧；`data` 是原样的 JSON 树。 */
    public data class Event(
        /** 域名称，取值见 [RealtimeDomainNames]。 */
        public val domain: String,
        /** 事件名，同一个域内区分消息种类。 */
        public val event: String,
        /** 客户端会话标识；只有 `chat` 域的推送事件带。 */
        public val session: String?,
        /** 订阅的 topic；只有订阅类域带，固定为 `main`。 */
        public val topic: String?,
        /** 事件载荷。 */
        public val data: JsonElement,
    ) : RealtimeEnvelope {
        public override val op: String
            get() = RealtimeOps.EVENT
    }

    /** 调用应答帧；`ok=false` 时 [error] 给出错误码与说明。 */
    public data class Response(
        /** 对应请求的 `id`；心跳没有 id，其余应答可能缺省。 */
        public val id: String?,
        /** 处理是否成功。 */
        public val ok: Boolean,
        /** 成功时的响应数据。 */
        public val data: JsonElement?,
        /** 失败时的错误对象。 */
        public val error: RealtimeError?,
    ) : RealtimeEnvelope {
        public override val op: String
            get() = RealtimeOps.RESPONSE
    }

    /** 心跳应答帧；`ts` 是服务端时钟的秒数。 */
    public data class Pong(
        public val timestamp: Double?,
    ) : RealtimeEnvelope {
        public override val op: String
            get() = RealtimeOps.PONG
    }

    /** 不认识的 `op`；保留原文供专家模式的实时域控制台显示。 */
    public data class Unknown(
        public override val op: String,
        public val raw: String,
    ) : RealtimeEnvelope
}

/** 帧级错误对象；错误不关闭连接，错误码见契约快照 `websocket.md` 第 8 节。 */
public data class RealtimeError(
    /** 错误码，例如 `missing_session`、`unsupported_method`。 */
    public val code: String,
    /** 面向用户的说明。 */
    public val message: String,
)

/**
 * 客户端上行帧（契约快照 `websocket.md` 第 0 节）。
 *
 * 帧构造统一走 [encodeRealtimeRequest]；`core:network` 的 `RealtimeChannel` 在实现内部按下发协议
 * 构造同样的帧，本类型用于专家模式的实时域控制台与协议测试。
 */
public sealed interface RealtimeRequest {
    /** 外层 `op`。 */
    public val op: String

    /** 心跳请求。 */
    public data object Ping : RealtimeRequest {
        public override val op: String
            get() = RealtimeOps.PING
    }

    /** 订阅请求；[data] 是订阅参数，按域而定。 */
    public data class Subscribe(
        /** 请求标识，应答里原样带回。 */
        public val id: String,
        /** 订阅的域。 */
        public val domain: String,
        /** 订阅的 topic，订阅类域固定为 `main`。 */
        public val topic: String,
        /** 订阅参数。 */
        public val data: JsonObject? = null,
    ) : RealtimeRequest {
        public override val op: String
            get() = RealtimeOps.SUBSCRIBE
    }

    /** 取消订阅。 */
    public data class Unsubscribe(
        public val id: String,
        public val domain: String,
        public val topic: String,
    ) : RealtimeRequest {
        public override val op: String
            get() = RealtimeOps.UNSUBSCRIBE
    }

    /** 域方法调用；[session] 只在 `chat` 域带。 */
    public data class Call(
        public val id: String,
        public val domain: String,
        public val method: String,
        public val session: String? = null,
        public val data: JsonObject? = null,
    ) : RealtimeRequest {
        public override val op: String
            get() = RealtimeOps.CALL
    }
}

/**
 * 解析一帧服务端下行文本（契约快照 `websocket.md` 第 0 节）。
 *
 * 不是 JSON 对象、缺少 `op`、事件帧缺少 `domain` 或 `event`、应答帧缺少 `ok` 时返回 null；
 * 未知 `op` 返回 [RealtimeEnvelope.Unknown]。字段缺省按 null 处理，未知字段忽略。
 */
public fun parseRealtimeEnvelope(text: String): RealtimeEnvelope? {
    val element: JsonElement =
        try {
            ContractJson.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return null
        }
    val frame: JsonObject = element as? JsonObject ?: return null
    val op: String = frame.string("op") ?: return null
    return when (op) {
        RealtimeOps.EVENT -> {
            val domain: String = frame.string("domain") ?: return null
            val event: String = frame.string("event") ?: return null
            RealtimeEnvelope.Event(
                domain = domain,
                event = event,
                session = frame.string("session"),
                topic = frame.string("topic"),
                data = frame["data"] ?: JsonNull,
            )
        }

        RealtimeOps.RESPONSE -> {
            val ok: Boolean = (frame["ok"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() ?: return null
            RealtimeEnvelope.Response(
                id = frame.string("id"),
                ok = ok,
                data = frame["data"]?.takeIf { data -> data !is JsonNull },
                error = (frame["error"] as? JsonObject)?.toError(),
            )
        }

        RealtimeOps.PONG -> {
            RealtimeEnvelope.Pong(timestamp = (frame["ts"] as? JsonPrimitive)?.doubleOrNull)
        }

        else -> {
            RealtimeEnvelope.Unknown(op = op, raw = text)
        }
    }
}

/** 把客户端上行帧编码成紧凑 JSON 文本；`data` 为 null 时省略该字段。 */
public fun encodeRealtimeRequest(request: RealtimeRequest): String =
    when (request) {
        RealtimeRequest.Ping -> {
            """{"op":"ping"}"""
        }

        is RealtimeRequest.Subscribe -> {
            buildJsonObject {
                put("op", request.op)
                put("id", request.id)
                put("domain", request.domain)
                put("topic", request.topic)
                request.data?.let { data -> put("data", data) }
            }.toString()
        }

        is RealtimeRequest.Unsubscribe -> {
            buildJsonObject {
                put("op", request.op)
                put("id", request.id)
                put("domain", request.domain)
                put("topic", request.topic)
            }.toString()
        }

        is RealtimeRequest.Call -> {
            buildJsonObject {
                put("op", request.op)
                put("id", request.id)
                put("domain", request.domain)
                put("method", request.method)
                request.session?.let { session -> put("session", session) }
                request.data?.let { data -> put("data", data) }
            }.toString()
        }
    }

private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.toError(): RealtimeError =
    RealtimeError(
        code = string("code").orEmpty(),
        message = string("message").orEmpty(),
    )
