package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.nio.file.Path

private val credentialName = Regex("(?i)(?:.*[_-])?(?:token|secret|password|api[_-]?key|cookie|authorization)")
private val tokenValue = Regex("\\b[0-9a-fA-F]{64}\\b")

private const val FIXED_EPOCH_SECONDS: Long = 1_762_576_800L
private const val FIXED_EPOCH_MILLIS: Long = 1_762_576_800_000L
private const val FIXED_ISO_TIMESTAMP: String = "2025-11-08T12:00:00+08:00"
private const val FIXED_LOCAL_DATETIME: String = "2025-11-08 12:00:00"
private const val FIXED_SHORT_DATETIME: String = "11-08 12:00:00"
private const val FIXED_TIME_HMS: String = "12:00:00"
private const val FIXED_TIME_HM: String = "12:00"
private val timeHmRegex = Regex("^\\d{2}:\\d{2}$")
private const val FIXED_DURATION_MS: Double = 42.0
private const val FIXED_UPTIME_SECONDS: Double = 60.0
private const val FIXED_TIME_RECORD_SECONDS: Double = 0.05
private const val MAX_CAPTURED_LOG_ENTRIES: Int = 10

private val uuidRegex = Regex("\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b")
private val hex32Regex = Regex("\\b[0-9a-fA-F]{32}\\b")
private val stem13Regex = Regex("(?<!\\d)1[6-9]\\d{11}(?!\\d)")
private val loopbackPortRegex = Regex("127\\.0\\.0\\.1:\\d+")
private val isoDateTimeRegex = Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:\\d{2})?")
private val spaceDateTimeRegex = Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?")
private val shortDateTimeRegex = Regex("(?<!\\d-)\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?")
private val versionTimestampRegex = Regex("\\bv20\\d{12}\\b")
private val queryVersionParamRegex = Regex("([?&]v=)\\d{10,}")
private val logPidRegex = Regex("\\bpid=\\d+\\b")
private val logElapsedSecRegex = Regex("耗时=\\d+(?:\\.\\d+)?s")
private val logTotalElapsedRegex = Regex("(LLM请求总耗时:\\s*)\\d+(?:\\.\\d+)?")
private val logWsTokenPreviewRegex = Regex("(WS(?:\\s+临时)?\\s*token(?:\\s*验证成功)?:\\s*)[A-Za-z0-9_-]{6,}\\.\\.\\.")
private val logIdRegex = Regex("^\\d{8,}_\\d+$")
private val messageTimeAttrRegex = Regex("""time="([^"]+)"""")
private val messageIdAttrRegex = Regex("""msg_id="([^"]+)"""")
private val prefixedDynamicIdRegex =
    Regex("\\b(webui_msg|msg|file|emoji|run|turn|item|req|attempt|ver|copy|chatcmpl)[-_](?=[0-9a-zA-Z_-]*\\d)[0-9a-zA-Z_-]{6,}\\b")
private val normalizedIdRegex = Regex("^(?:id|stem|msg|run|conn|item|file|emoji|ver|req)-\\d+$")

private val secondTimestampKeys =
    setOf(
        "timestamp",
        "created_at",
        "modified_at",
        "latest_modified_at",
        "updated_at",
        "last_active_at",
        "last_activity",
        "start_time",
        "started_at",
        "ended_at",
        "planner_started_at",
        "planner_ended_at",
        "stage_started_at",
        "last_updated",
        "accessed_at",
        "checked_at",
        "create_date",
        "last_active_time",
        "create_time",
        "register_time",
        "record_time",
        "last_used_time",
        "last_used_at",
        "embedding_last_check",
        "exported_at",
        "last_maintenance_at",
        "last_know",
        "know_since",
    )

private val millisTimestampKeys =
    setOf(
        "replyer_timestamp",
        "timestamp_ms",
        "created_at_ms",
    )

private val durationKeys =
    setOf(
        "duration_ms",
        "uptime",
        "uptime_seconds",
        "online_time",
        "online_seconds",
        "avg_response_time",
        "cost_per_hour",
        "tokens_per_hour",
        "elapsed_ms",
        "latency_ms",
        "response_time_ms",
        "time_cost",
    )

private val opaqueIdKeys =
    setOf(
        "connection_id",
        "run_id",
        "item_id",
        "logical_turn_id",
        "request_id",
        "attempt_id",
        "message_id",
        "msg_id",
        "origin",
        "file_ref",
        "emoji_id",
        "emoji_hash",
        "content_hash",
        "space_id",
    )

private val sizeKeys =
    setOf(
        "size",
        "size_bytes",
        "total_size",
        "total_size_bytes",
        "used_bytes",
        "reserved_bytes",
        "db_size",
        "file_size",
        "memory_usage_mb",
        "cpu_percent",
    )

internal fun sanitize(
    response: JsonObject,
    paths: List<Path>,
): JsonObject {
    val localPaths = paths.map(Path::toString) + System.getProperty("user.home")
    val privatePaths = localPaths.flatMap { listOf(it, it.replace('\\', '/')) }.distinct().sortedByDescending(String::length)

    fun scrub(
        element: JsonElement,
        field: String = "",
    ): JsonElement =
        when (element) {
            is JsonObject -> {
                val name = (element["name"] as? JsonPrimitive)?.content.orEmpty()
                val credential = credentialName.matches(field) || credentialName.matches(name)
                val sensitive = credential || element["x-widget"] == JsonPrimitive("password")
                JsonObject(
                    element.mapValues { (key, value) ->
                        val sensitiveValue = sensitive && key in setOf("default", "example", "examples", "value")
                        when {
                            sensitiveValue && (value.hasText() || value is JsonArray) -> maskSensitiveValue(value)
                            credentialName.matches(key) && value is JsonPrimitive && value.isString -> JsonPrimitive("<已脱敏>")
                            else -> scrub(value, key)
                        }
                    },
                )
            }

            is JsonArray -> {
                JsonArray(element.map { scrub(it, field) })
            }

            is JsonPrimitive -> {
                if (element.isString) {
                    val clean = tokenValue.replace(element.content, "<已脱敏>")
                    JsonPrimitive(privatePaths.fold(clean) { text, path -> text.replace(path, "<已脱敏>", ignoreCase = true) })
                } else {
                    element
                }
            }
        }
    return scrub(response).jsonObject
}

/**
 * 面向单次验证运行的确定性样本规范化器。
 *
 * 在保持字段结构、类型与跨样本关联引用完全真实的前提下，消除随机 ID、时间、随机端口与本机目录字节波动，
 * 确保连续两次运行 `verifyCore` 产出的 `*-real.json` 逐字节一致且重复调用幂等。
 */
internal class SampleNormalizer {
    private val idMap = LinkedHashMap<String, String>()
    private val stemMap = LinkedHashMap<String, String>()
    private val eventIdMap = LinkedHashMap<Long, Long>()

    fun normalize(
        spec: CapturedSampleSpec,
        source: JsonObject,
    ): JsonObject {
        if (spec.domain == "config" && spec.name in setOf("bot-schema-real", "model-schema-real")) {
            return source
        }
        val preProcessed =
            when {
                spec.domain == "realtime" && spec.name == "logs-snapshot-real" -> trimLogSnapshot(source)
                spec.domain == "realtime" && spec.name == "monitor-planner-sequence-real" -> normalizePlannerSequence(source)
                else -> source
            }
        return normalizeElement(preProcessed, field = "", domain = spec.domain) as JsonObject
    }

    private fun trimLogSnapshot(source: JsonObject): JsonObject {
        val entries = source["entries"] as? JsonArray ?: return source
        if (entries.size <= MAX_CAPTURED_LOG_ENTRIES) return source
        val selected = entries.takeLast(MAX_CAPTURED_LOG_ENTRIES)
        return JsonObject(source + ("entries" to JsonArray(selected)))
    }

    private fun normalizePlannerSequence(source: JsonObject): JsonObject {
        val frames = source["frames"] as? JsonArray ?: return source
        val mappedFrames =
            frames.map { frameElem ->
                val frame = frameElem as? JsonObject ?: return@map frameElem
                val data = frame["data"] as? JsonObject ?: return@map frame
                val mappedData = mapPlannerEventIds(data)
                JsonObject(frame + ("data" to mappedData))
            }
        return JsonObject(source + ("frames" to JsonArray(mappedFrames)))
    }

    private fun mapPlannerEventIds(obj: JsonObject): JsonObject =
        JsonObject(
            obj.mapValues { (key, value) ->
                when {
                    (key == "event_id" || key == "base_event_id") && value is JsonPrimitive && !value.isString -> {
                        val raw = value.longOrNull
                        if (raw != null && raw > 0L) JsonPrimitive(mapEventId(raw)) else value
                    }

                    key == "changes" && value is JsonObject -> {
                        mapPlannerEventIds(value)
                    }

                    else -> {
                        value
                    }
                }
            },
        )

    private fun mapEventId(raw: Long): Long {
        if (raw in 1L..1000L && raw !in eventIdMap) {
            eventIdMap[raw] = raw
            return raw
        }
        return eventIdMap.getOrPut(raw) { eventIdMap.size + 1L }
    }

    private fun mapOpaqueId(
        raw: String,
        prefix: String = "id",
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return raw
        if (normalizedIdRegex.matches(trimmed)) return trimmed
        if (trimmed.startsWith("call_maipanel_")) return trimmed
        if (trimmed == "verify-session" || trimmed == "webui_owner") return trimmed
        return idMap.getOrPut(trimmed) { "$prefix-${idMap.size + 1}" }
    }

    private fun mapStem(raw: String): String {
        val numeric = raw.toLongOrNull() ?: return raw
        if (numeric in FIXED_EPOCH_MILLIS..(FIXED_EPOCH_MILLIS + 100_000_000L)) {
            return raw
        }
        return stemMap.getOrPut(raw) { (FIXED_EPOCH_MILLIS + stemMap.size * 1_000L).toString() }
    }

    private fun normalizeElement(
        element: JsonElement,
        field: String,
        domain: String,
    ): JsonElement =
        when (element) {
            is JsonNull -> {
                element
            }

            is JsonArray -> {
                JsonArray(element.map { item -> normalizeElement(item, field = field, domain = domain) })
            }

            is JsonObject -> {
                normalizeObject(element, domain)
            }

            is JsonPrimitive -> {
                normalizePrimitive(element, field = field, domain = domain)
            }
        }

    private fun normalizeObject(
        obj: JsonObject,
        domain: String,
    ): JsonObject =
        JsonObject(
            obj.mapValues { (key, value) ->
                if (key == "fixtureSource") {
                    value
                } else if (domain == "reasoning" && key == "content" && value is JsonPrimitive && value.isString) {
                    JsonPrimitive(normalizeEmbeddedJson(value.content, domain))
                } else if (key == "stem" && value is JsonPrimitive && value.isString && stem13Regex.matches(value.content)) {
                    JsonPrimitive(mapStem(value.content))
                } else if (key == "id" && value is JsonPrimitive && value.isString && shouldNormalizeGenericId(domain, value.content)) {
                    JsonPrimitive(mapOpaqueId(value.content, prefix = "id"))
                } else if (key == "session_id" && value is JsonPrimitive && value.isString) {
                    JsonPrimitive(normalizeSessionId(value.content))
                } else if (key == "time_records" && value is JsonObject) {
                    JsonObject(
                        value.mapValues { (_, recordVal) ->
                            if (recordVal is JsonPrimitive && !recordVal.isString && recordVal.doubleOrNull != null) {
                                JsonPrimitive(FIXED_TIME_RECORD_SECONDS)
                            } else {
                                normalizeElement(recordVal, field = key, domain = domain)
                            }
                        },
                    )
                } else if (key == "versions" && domain == "config" && value is JsonArray) {
                    JsonArray(value.map { normalizeElement(it, field = key, domain = domain) })
                } else {
                    normalizeElement(value, field = key, domain = domain)
                }
            },
        )

    private fun shouldNormalizeGenericId(
        domain: String,
        value: String,
    ): Boolean {
        if (normalizedIdRegex.matches(value)) return false
        if (domain in setOf("realtime", "chat", "avatarEmoji", "config", "reasoning", "corpus", "memory")) {
            return uuidRegex.matches(value) ||
                hex32Regex.matches(value) ||
                prefixedDynamicIdRegex.matches(value) ||
                logIdRegex.matches(value) ||
                value.startsWith("log_") ||
                value.matches(Regex("^\\d{10,}$"))
        }
        return false
    }

    private fun normalizeSessionId(raw: String): String {
        if (raw.contains(':')) {
            val left = raw.substringBefore(':')
            val right = raw.substringAfter(':')
            val normalizedLeft = if (hex32Regex.matches(left) || uuidRegex.matches(left)) mapOpaqueId(left, "conn") else left
            return "$normalizedLeft:$right"
        }
        if (hex32Regex.matches(raw) || uuidRegex.matches(raw)) {
            return mapOpaqueId(raw, "id")
        }
        return raw
    }

    private fun normalizeEmbeddedJson(
        raw: String,
        domain: String,
    ): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return normalizeFreeString(raw)
        }
        val parsed = runCatching { Json.parseToJsonElement(trimmed) }.getOrNull() ?: return normalizeFreeString(raw)
        val normalized = normalizeElement(parsed, field = "", domain = domain)
        return Json.encodeToString(JsonElement.serializer(), normalized)
    }

    private fun normalizePrimitive(
        primitive: JsonPrimitive,
        field: String,
        domain: String,
    ): JsonPrimitive {
        if (!primitive.isString) {
            if (primitive.content == "true" || primitive.content == "false") {
                return primitive
            }
            if (field in millisTimestampKeys) {
                val value = primitive.longOrNull
                if (value != null && value > 1_000_000_000_000L) {
                    return JsonPrimitive(FIXED_EPOCH_MILLIS)
                }
            }
            if (field in secondTimestampKeys) {
                val longVal = primitive.longOrNull
                if (longVal != null) {
                    return when {
                        longVal > 1_000_000_000_000L -> JsonPrimitive(FIXED_EPOCH_MILLIS)
                        longVal > 1_000_000_000L -> JsonPrimitive(FIXED_EPOCH_SECONDS)
                        else -> primitive
                    }
                }
                val doubleVal = primitive.doubleOrNull
                if (doubleVal != null && doubleVal > 1_000_000_000.0) {
                    return JsonPrimitive(FIXED_EPOCH_SECONDS.toDouble())
                }
            }
            if (field in durationKeys) {
                val doubleVal = primitive.doubleOrNull
                if (doubleVal != null && doubleVal > 0.0) {
                    val target = if (field == "uptime" || field == "uptime_seconds") FIXED_UPTIME_SECONDS else FIXED_DURATION_MS
                    return if (primitive.intOrNull != null || primitive.longOrNull != null) {
                        JsonPrimitive(target.toLong())
                    } else {
                        JsonPrimitive(target)
                    }
                }
            }
            if (field in sizeKeys && domain in setOf("system", "reasoning", "config", "statistics", "avatarEmoji", "memory", "corpus")) {
                val longVal = primitive.longOrNull
                if (longVal != null && longVal > 0L) {
                    return JsonPrimitive(1024L)
                }
                val doubleVal = primitive.doubleOrNull
                if (doubleVal != null && doubleVal > 0.0) {
                    return JsonPrimitive(12.5)
                }
            }
            return primitive
        }

        val text = primitive.content
        if (field in opaqueIdKeys) {
            return JsonPrimitive(mapOpaqueId(text))
        }
        if (field == "current_time" && timeHmRegex.matches(text)) {
            return JsonPrimitive(FIXED_TIME_HM)
        }
        if (field in secondTimestampKeys || field == "lastModified") {
            return JsonPrimitive(normalizeTimestampString(text))
        }
        return JsonPrimitive(normalizeFreeString(text))
    }

    private fun normalizeTimestampString(text: String): String =
        when {
            isoDateTimeRegex.matches(text) -> FIXED_ISO_TIMESTAMP
            spaceDateTimeRegex.matches(text) -> FIXED_LOCAL_DATETIME
            shortDateTimeRegex.matches(text) -> FIXED_SHORT_DATETIME
            else -> normalizeFreeString(text)
        }

    private fun normalizeFreeString(text: String): String {
        var result = loopbackPortRegex.replace(text, "127.0.0.1:18080")
        result = isoDateTimeRegex.replace(result, FIXED_ISO_TIMESTAMP)
        result = spaceDateTimeRegex.replace(result, FIXED_LOCAL_DATETIME)
        result = shortDateTimeRegex.replace(result, FIXED_SHORT_DATETIME)
        result = versionTimestampRegex.replace(result, "v20251108120000")
        result = queryVersionParamRegex.replace(result, "$1${FIXED_EPOCH_MILLIS}000000")
        result = logPidRegex.replace(result, "pid=1000")
        result = logElapsedSecRegex.replace(result, "耗时=0.050s")
        result = logTotalElapsedRegex.replace(result, "${'$'}10.050")
        result = logWsTokenPreviewRegex.replace(result, "${'$'}1<已脱敏>...")
        result =
            messageTimeAttrRegex.replace(result) {
                """time="$FIXED_TIME_HMS""""
            }
        result =
            messageIdAttrRegex.replace(result) { match ->
                """msg_id="${mapOpaqueId(match.groupValues[1], prefix = "msg")}""""
            }
        result =
            stem13Regex.replace(result) { match ->
                mapStem(match.value)
            }
        result =
            uuidRegex.replace(result) { match ->
                mapOpaqueId(match.value, prefix = "id")
            }
        result =
            hex32Regex.replace(result) { match ->
                mapOpaqueId(match.value, prefix = "id")
            }
        result =
            prefixedDynamicIdRegex.replace(result) { match ->
                val prefix = match.groupValues[1]
                mapOpaqueId(match.value, prefix = if (prefix == "webui_msg") "msg" else "id")
            }
        return result
    }
}

internal fun normalizeCapturedSample(
    spec: CapturedSampleSpec,
    response: JsonObject,
    normalizer: SampleNormalizer = SampleNormalizer(),
): JsonObject = normalizer.normalize(spec, response)

private fun JsonElement.hasText(): Boolean = this is JsonPrimitive && isString && content.isNotEmpty()

private fun maskSensitiveValue(value: JsonElement): JsonElement =
    when (value) {
        is JsonPrimitive -> if (value.hasText()) JsonPrimitive("<已脱敏>") else value
        is JsonArray -> JsonArray(value.map(::maskSensitiveValue))
        is JsonObject -> JsonObject(value.mapValues { (_, entry) -> maskSensitiveValue(entry) })
    }
