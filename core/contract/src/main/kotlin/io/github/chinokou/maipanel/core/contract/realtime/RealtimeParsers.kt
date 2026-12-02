package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import java.time.Instant
import java.time.LocalDateTime
import java.time.Year
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoField

private const val MILLIS_PER_SECOND: Double = 1000.0

private const val IDLE_OPERATION: String = "idle"

private val LOG_TIMESTAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 不含年份的日志时间格式（`MM-dd HH:mm:ss`，例如 `12-02 16:14:53`），按当前年份补全。 */
private fun shortLogTimestampFormatter(): DateTimeFormatter =
    DateTimeFormatterBuilder()
        .appendPattern("MM-dd HH:mm:ss")
        .parseDefaulting(ChronoField.YEAR, Year.now().value.toLong())
        .toFormatter()

private val MEDIA_SEGMENT_TYPES: Set<String> =
    setOf(ChatSegmentTypes.IMAGE, ChatSegmentTypes.EMOJI, ChatSegmentTypes.VOICE)

/**
 * 把服务端的秒级时间戳转换为 [Instant]（契约快照 的 `timestamp` 字段）。
 *
 * 缺省、零与负数表示服务端没有给出时间，返回 null；带小数的秒保留到毫秒。
 */
public fun realtimeTimestampInstant(seconds: Double?): Instant? {
    if (seconds == null || seconds <= 0.0) {
        return null
    }
    return Instant.ofEpochMilli((seconds * MILLIS_PER_SECOND).toLong())
}

/** 历史消息的时间（秒）。 */
public fun ChatHistoryMessageDto.timestampInstant(): Instant? = realtimeTimestampInstant(timestamp)

/** 用户消息的时间（秒）。 */
public fun ChatUserMessageEventDto.timestampInstant(): Instant? = realtimeTimestampInstant(timestamp)

/** Bot 回复的时间（秒）。 */
public fun ChatBotMessageEventDto.timestampInstant(): Instant? = realtimeTimestampInstant(timestamp)

/** 日志等级归一：忽略 ASCII 大小写，未知取值返回 null。 */
public fun parseLogLevel(value: String?): LogLevel? {
    val wireValue: String = value?.uppercase() ?: return null
    return LogLevel.entries.firstOrNull { level -> level.wireValue == wireValue }
}

/** 日志条目的等级；未知取值按缺少等级处理。 */
public fun LogEntryDto.levelKind(): LogLevel? = parseLogLevel(level)

/**
 * 日志条目的本地日期时间（契约快照 第 4 节）。
 *
 * 兼容服务端写出的 `YYYY-MM-DD HH:MM:SS`、`MM-DD HH:MM:SS`（按当年补全年份）与带 `T` 分隔符的 ISO 文本；
 * 无法解析时返回 null。
 */
public fun LogEntryDto.localDateTime(): LocalDateTime? {
    if (timestamp.isBlank()) {
        return null
    }
    return try {
        LocalDateTime.parse(timestamp, LOG_TIMESTAMP_FORMAT)
    } catch (_: DateTimeParseException) {
        try {
            LocalDateTime.parse(timestamp, shortLogTimestampFormatter())
        } catch (_: DateTimeParseException) {
            parseServerLocalDateTime(timestamp)
        }
    }
}

/** `text` 段的文本；其余类型返回 null。 */
public fun ChatMessageSegmentDto.asText(): String? {
    if (type != ChatSegmentTypes.TEXT) {
        return null
    }
    return (data as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
}

/** `image`、`emoji`、`voice` 段的 data-URL 整串；其余类型返回 null。 */
public fun ChatMessageSegmentDto.asMediaDataUrl(): String? {
    if (type !in MEDIA_SEGMENT_TYPES) {
        return null
    }
    return (data as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
}

/** `file` 段的内容描述；其余类型或形状不符时返回 null。 */
public fun ChatMessageSegmentDto.asFile(): ChatSegmentFileDto? {
    if (type != ChatSegmentTypes.FILE) {
        return null
    }
    return decodeSegmentData(data)
}

/** `at` 段的提及目标；其余类型或形状不符时返回 null。 */
public fun ChatMessageSegmentDto.asAt(): ChatSegmentAtDto? {
    if (type != ChatSegmentTypes.AT) {
        return null
    }
    return decodeSegmentData(data)
}

/** `reply` 段的被引用消息；其余类型或形状不符时返回 null。 */
public fun ChatMessageSegmentDto.asReply(): ChatSegmentReplyDto? {
    if (type != ChatSegmentTypes.REPLY) {
        return null
    }
    return decodeSegmentData(data)
}

/** `forward` 段的节点数组；元素保持原始 JSON，其余类型返回空数组。 */
public fun ChatMessageSegmentDto.forwardNodes(): List<JsonObject> {
    if (type != ChatSegmentTypes.FORWARD) {
        return emptyList()
    }
    val nodes: JsonArray = data as? JsonArray ?: return emptyList()
    return nodes.mapNotNull { node -> node as? JsonObject }
}

/** `bot_qq` 只在 `bot.qq_account` 大于零时出现，形态可能是字符串或数字；读取文本，缺少时返回 null。 */
public fun ChatSessionInfoEventDto.botQqText(): String? = (botQq as? JsonPrimitive)?.contentOrNull

/** 订阅应答是否成功选定了域与 topic；两者都非空才算成功。 */
public fun RealtimeSubscriptionAckDto.isBound(): Boolean = domain.isNotEmpty() && topic.isNotEmpty()

/** 插件进度是否处于空闲状态；空闲时没有正在进行的安装或更新。 */
public fun PluginProgressDto.isIdle(): Boolean = operation == IDLE_OPERATION

/** 推理监控订阅的会话概要是分页形态，历史经 `history.load` 逐页加载。 */
public fun MonitorSubscribeResponseDto.isPaged(): Boolean = mode == MonitorModes.PAGED

/** 解析一个段的 `data`；形状与服务端版本不匹配时按无法识别处理。 */
private inline fun <reified T> decodeSegmentData(element: JsonElement): T? =
    try {
        ContractJson.decodeFromJsonElement<T>(element)
    } catch (_: SerializationException) {
        null
    }
