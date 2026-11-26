package io.github.chinokou.maipanel.core.data.storage

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 本机存储记录支持的结构化导出格式。 */
public enum class StorageExportFormat(
    public val extension: String,
    public val mimeType: String,
) {
    /** JSON Lines（每行独立 JSON，首行携带导出元信息，适合流式解析与脚本分析）。 */
    JsonLines(extension = "jsonl", mimeType = "application/x-ndjson"),

    /** 标准结构化 JSON 文档（顶层包含 `export_meta` 与 `records` 数组）。 */
    JsonDocument(extension = "json", mimeType = "application/json"),

    /** 带 UTF-8 BOM 的 RFC 4180 CSV 表格（适合 Excel 与电子表格工具直接筛选）。 */
    Csv(extension = "csv", mimeType = "text/csv"),
}

/** 导出文件携带的完整自描述元信息（不含任何访问令牌或 Cookie）。 */
public data class StorageExportMetadata(
    public val exportedAtEpochMillis: Long,
    public val zoneId: ZoneId,
    public val appVersionName: String,
    public val appVersionCode: Long,
    public val domainId: String,
    public val domainTitle: String,
    public val scope: StorageScopeKind,
    public val profileId: String? = null,
    public val profileDisplayName: String? = null,
    public val profileEndpoint: String? = null,
    public val query: String = "",
    public val timeRangeCanonicalLabel: String = "all",
    public val timeRangeDisplayLabel: String = "",
    public val filterStartEpochMillis: Long? = null,
    public val filterEndEpochMillis: Long? = null,
    public val badges: Set<String> = emptySet(),
    public val stateFilter: String? = null,
    public val excludedCount: Int = 0,
    public val recordCount: Int = 0,
    public val actualTimeSpan: StorageTimeSpan? = null,
)

/**
 * 统一存储域多格式结构化导出编码器与文件名生成器（docs/ARCHITECTURE.md §8、§11.5）。
 */
public object StorageExportFormatter {
    private const val SCHEMA_VERSION: Int = 1
    private const val UTF8_BOM: String = "\uFEFF"
    private const val MAX_PROFILE_SLUG_LENGTH: Int = 32

    private val compactJson: Json =
        Json {
            encodeDefaults = true
            explicitNulls = false
        }

    private val fileMinuteFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)
    private val fileSecondFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT)
    private val invalidFileNameChars: Regex = Regex("""[/\\:*?"<>|\s\p{Cntrl}]+""")
    private val repeatedDashes: Regex = Regex("""-{2,}""")

    /** 生成包含域标识、实例名、实际数据时间段与导出时刻的自解释文件名。 */
    public fun buildSuggestedFileName(
        metadata: StorageExportMetadata,
        format: StorageExportFormat,
    ): String {
        val domainSlug: String = domainFileSlug(metadata.domainId)
        val profileSlug: String? =
            if (metadata.scope == StorageScopeKind.PerProfile) {
                sanitizeFileSegment(metadata.profileDisplayName ?: metadata.profileId.orEmpty())
                    .takeIf { segment -> segment.isNotEmpty() }
            } else {
                null
            }
        val spanSegment: String =
            metadata.actualTimeSpan?.let { span ->
                val startText: String = formatMinute(span.earliestEpochMillis, metadata.zoneId)
                val endText: String = formatMinute(span.latestEpochMillis, metadata.zoneId)
                if (startText == endText) startText else "${startText}_to_$endText"
            } ?: formatMinute(metadata.exportedAtEpochMillis, metadata.zoneId)
        val exportedSegment: String = "exp${formatSecond(metadata.exportedAtEpochMillis, metadata.zoneId)}"

        val parts: List<String> =
            listOfNotNull(
                "maipanel",
                domainSlug,
                profileSlug,
                spanSegment,
                exportedSegment,
            )
        return "${parts.joinToString(separator = "_")}.${format.extension}"
    }

    /** 将元信息与结构化记录流式格式化为逐行文本序列。 */
    public fun formatLines(
        metadata: StorageExportMetadata,
        records: List<StorageExportRecord>,
        format: StorageExportFormat,
    ): Sequence<String> =
        when (format) {
            StorageExportFormat.JsonLines -> formatJsonLines(metadata, records)
            StorageExportFormat.JsonDocument -> formatJsonDocument(metadata, records)
            StorageExportFormat.Csv -> formatCsvLines(metadata, records)
        }

    private fun formatJsonLines(
        metadata: StorageExportMetadata,
        records: List<StorageExportRecord>,
    ): Sequence<String> =
        sequence {
            val metaLine: JsonObject =
                buildJsonObject {
                    put("_type", "export_meta")
                    put("schema_version", SCHEMA_VERSION)
                    buildMetaBody(metadata).forEach { (key, value) -> put(key, value) }
                }
            yield(compactJson.encodeToString(JsonObject.serializer(), metaLine))

            records.forEach { record ->
                val recordLine: JsonObject =
                    buildJsonObject {
                        put("_type", "record")
                        buildRecordObject(record, metadata.zoneId).forEach { (key, value) -> put(key, value) }
                    }
                yield(compactJson.encodeToString(JsonObject.serializer(), recordLine))
            }
        }

    private fun formatJsonDocument(
        metadata: StorageExportMetadata,
        records: List<StorageExportRecord>,
    ): Sequence<String> =
        sequence {
            yield("{")
            yield("""  "schema_version": $SCHEMA_VERSION,""")
            val metaJson: String = compactJson.encodeToString(JsonObject.serializer(), buildMetaBody(metadata))
            yield("""  "export_meta": $metaJson,""")
            if (records.isEmpty()) {
                yield("""  "records": []""")
            } else {
                yield("""  "records": [""")
                records.forEachIndexed { index, record ->
                    val recordJson: String =
                        compactJson.encodeToString(
                            JsonObject.serializer(),
                            buildRecordObject(record, metadata.zoneId),
                        )
                    val suffix: String = if (index < records.lastIndex) "," else ""
                    yield("    $recordJson$suffix")
                }
                yield("  ]")
            }
            yield("}")
        }

    private fun formatCsvLines(
        metadata: StorageExportMetadata,
        records: List<StorageExportRecord>,
    ): Sequence<String> =
        sequence {
            yield(
                UTF8_BOM +
                    "seq,timestamp,timestamp_ms,domain,profile,badge,primary_label,secondary_label,summary,detail,attributes_json",
            )
            val profileLabel: String =
                if (metadata.scope == StorageScopeKind.PerProfile) {
                    metadata.profileDisplayName ?: metadata.profileId.orEmpty()
                } else {
                    ""
                }
            records.forEach { record ->
                val isoTime: String = formatIsoOffset(record.timestampEpochMillis, metadata.zoneId)
                val attributesJson: String =
                    if (record.attributes.isEmpty()) {
                        ""
                    } else {
                        compactJson.encodeToString(JsonObject.serializer(), JsonObject(record.attributes))
                    }
                val columns: List<String> =
                    listOf(
                        record.seq.toString(),
                        isoTime,
                        record.timestampEpochMillis.toString(),
                        metadata.domainId,
                        profileLabel,
                        record.badge,
                        record.primaryLabel,
                        record.secondaryLabel,
                        record.summary,
                        record.detailPayload,
                        attributesJson,
                    )
                yield(columns.joinToString(separator = ",") { value -> escapeCsvCell(value) })
            }
        }

    private fun buildMetaBody(metadata: StorageExportMetadata): JsonObject =
        buildJsonObject {
            put("exported_at", formatIsoOffset(metadata.exportedAtEpochMillis, metadata.zoneId))
            put("exported_at_ms", metadata.exportedAtEpochMillis)
            put("timezone", metadata.zoneId.id)
            put(
                "app",
                buildJsonObject {
                    put("name", "MaiPanel")
                    put("version", metadata.appVersionName)
                    put("version_code", metadata.appVersionCode)
                },
            )
            put(
                "domain",
                buildJsonObject {
                    put("id", metadata.domainId)
                    put("title", metadata.domainTitle)
                    put(
                        "scope",
                        when (metadata.scope) {
                            StorageScopeKind.Device -> "device"
                            StorageScopeKind.PerProfile -> "per_profile"
                        },
                    )
                },
            )
            if (metadata.scope == StorageScopeKind.PerProfile && !metadata.profileId.isNullOrBlank()) {
                put(
                    "profile",
                    buildJsonObject {
                        put("id", metadata.profileId)
                        metadata.profileDisplayName?.takeIf { it.isNotBlank() }?.let { put("display_name", it) }
                        metadata.profileEndpoint?.takeIf { it.isNotBlank() }?.let { put("endpoint", it) }
                    },
                )
            }
            put(
                "filter",
                buildJsonObject {
                    put("query", metadata.query)
                    put(
                        "badges",
                        JsonArray(metadata.badges.sorted().map(::JsonPrimitive)),
                    )
                    metadata.stateFilter?.takeIf { it.isNotBlank() }?.let { put("state", it) }
                    put(
                        "time_range",
                        buildJsonObject {
                            put("canonical", metadata.timeRangeCanonicalLabel)
                            metadata.timeRangeDisplayLabel.takeIf { it.isNotBlank() }?.let { put("label", it) }
                            metadata.filterStartEpochMillis?.let { start ->
                                put("start", formatIsoOffset(start, metadata.zoneId))
                                put("start_ms", start)
                            }
                            metadata.filterEndEpochMillis?.let { end ->
                                put("end", formatIsoOffset(end, metadata.zoneId))
                                put("end_ms", end)
                            }
                        },
                    )
                    put("excluded_count", metadata.excludedCount)
                },
            )
            put(
                "summary",
                buildJsonObject {
                    put("record_count", metadata.recordCount)
                    metadata.actualTimeSpan?.let { span ->
                        put(
                            "actual_time_span",
                            buildJsonObject {
                                put("first", formatIsoOffset(span.earliestEpochMillis, metadata.zoneId))
                                put("first_ms", span.earliestEpochMillis)
                                put("last", formatIsoOffset(span.latestEpochMillis, metadata.zoneId))
                                put("last_ms", span.latestEpochMillis)
                            },
                        )
                    }
                },
            )
        }

    private fun buildRecordObject(
        record: StorageExportRecord,
        zoneId: ZoneId,
    ): JsonObject =
        buildJsonObject {
            put("seq", record.seq)
            put("timestamp", formatIsoOffset(record.timestampEpochMillis, zoneId))
            put("timestamp_ms", record.timestampEpochMillis)
            if (record.badge.isNotBlank()) {
                put("badge", record.badge)
            }
            if (record.primaryLabel.isNotBlank()) {
                put("primary_label", record.primaryLabel)
            }
            if (record.secondaryLabel.isNotBlank()) {
                put("secondary_label", record.secondaryLabel)
            }
            put("summary", record.summary)
            if (record.detailPayload.isNotBlank() && record.detailPayload != record.summary) {
                put("detail", record.detailPayload)
            }
            if (record.attributes.isNotEmpty()) {
                put("attributes", JsonObject(record.attributes))
            }
        }

    private fun domainFileSlug(domainId: String): String =
        when (domainId) {
            StorageDomainIds.PANEL_LOGS -> "panel-logs"
            StorageDomainIds.PANEL_NOTIFICATIONS -> "notifications"
            StorageDomainIds.APP_LOGS -> "bot-logs"
            else -> sanitizeFileSegment(domainId.replace('_', '-')).ifEmpty { "records" }
        }

    private fun sanitizeFileSegment(raw: String): String {
        val cleaned: String =
            raw
                .trim()
                .replace(invalidFileNameChars, "-")
                .replace(repeatedDashes, "-")
                .trim('-', '.')
        return cleaned.take(MAX_PROFILE_SLUG_LENGTH).trim('-', '.')
    }

    private fun formatMinute(
        epochMillis: Long,
        zoneId: ZoneId,
    ): String = Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(fileMinuteFormatter)

    private fun formatSecond(
        epochMillis: Long,
        zoneId: ZoneId,
    ): String = Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(fileSecondFormatter)

    private fun formatIsoOffset(
        epochMillis: Long,
        zoneId: ZoneId,
    ): String = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))

    private fun escapeCsvCell(value: String): String {
        val needsQuotes: Boolean =
            value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) {
            return value
        }
        return buildString(value.length + 4) {
            append('"')
            value.forEach { ch ->
                if (ch == '"') {
                    append("\"\"")
                } else {
                    append(ch)
                }
            }
            append('"')
        }
    }
}
