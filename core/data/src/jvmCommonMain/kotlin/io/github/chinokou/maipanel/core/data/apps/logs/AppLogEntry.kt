package io.github.chinokou.maipanel.core.data.apps.logs

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private val plainLogTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun parseLogTimestampMillis(
    raw: String,
    zoneId: ZoneId,
): Long? {
    val trimmed: String = raw.trim()
    if (trimmed.isEmpty()) {
        return null
    }
    return try {
        LocalDateTime
            .parse(trimmed, plainLogTimeFormatter)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    } catch (_: DateTimeParseException) {
        try {
            LocalDateTime
                .parse(trimmed)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            try {
                OffsetDateTime.parse(trimmed).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                try {
                    Instant.parse(trimmed).toEpochMilli()
                } catch (_: DateTimeParseException) {
                    null
                }
            }
        }
    }
}

/** 持久化在 `app_logs_entries` 表中的单条麦麦实例实时日志条目（docs/ARCHITECTURE.md §8）。 */
@Serializable
public data class AppLogEntry(
    public val id: String = "",
    public val timestamp: String = "",
    public val level: String = "INFO",
    public val module: String = "",
    public val message: String = "",
    public val moduleColor: String? = null,
    public val moduleBackgroundColor: String? = null,
    public val moduleBold: Boolean? = null,
    public val moduleDisplayName: String? = null,
    public val fromSnapshot: Boolean = false,
    public val recordedAtEpochMillis: Long = 0L,
) {
    /** 将服务端时间字符串解析为毫秒时间戳；缺失或无法解析时回退至 [recordedAtEpochMillis]。 */
    public fun eventMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        parseLogTimestampMillis(timestamp, zoneId) ?: recordedAtEpochMillis

    /** 本机留存期判定使用的毫秒时间戳：优先取客户端写入时刻，未提供时回退至事件时刻。 */
    public fun retentionMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        if (recordedAtEpochMillis > 0L) recordedAtEpochMillis else eventMillis(zoneId)

    /** 构造用于跨快照与实时推送去重的规范内容键。 */
    public fun snapshotIdentity(): String = "${level.trim().uppercase()}|$timestamp|$module|$message"
}

/** 带数据库自增序号的实时日志应用记录，供统一存储浏览与按序号删除使用。 */
public data class StoredAppLog(
    public val seq: Long,
    public val entry: AppLogEntry,
)
