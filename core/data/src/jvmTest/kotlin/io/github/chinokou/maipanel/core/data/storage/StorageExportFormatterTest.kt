package io.github.chinokou.maipanel.core.data.storage

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StorageExportFormatterTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val parser: Json = Json { ignoreUnknownKeys = true }

    @Test
    fun buildsDescriptiveSanitizedFileNamesAcrossFormats() {
        val metadata = sampleMetadata()

        assertEquals(
            "maipanel_bot-logs_Home-Bot-1_20261125-1902_to_20261126-1841_exp20261126-184512.jsonl",
            StorageExportFormatter.buildSuggestedFileName(metadata, StorageExportFormat.JsonLines),
        )
        assertEquals(
            "maipanel_bot-logs_Home-Bot-1_20261125-1902_to_20261126-1841_exp20261126-184512.json",
            StorageExportFormatter.buildSuggestedFileName(metadata, StorageExportFormat.JsonDocument),
        )
        assertEquals(
            "maipanel_bot-logs_Home-Bot-1_20261125-1902_to_20261126-1841_exp20261126-184512.csv",
            StorageExportFormatter.buildSuggestedFileName(metadata, StorageExportFormat.Csv),
        )
    }

    @Test
    fun formatsJsonLinesWithMetaHeaderAndStructuredRecords() {
        val metadata = sampleMetadata()
        val records = sampleRecords()
        val lines = StorageExportFormatter.formatLines(metadata, records, StorageExportFormat.JsonLines).toList()
        assertEquals(3, lines.size)

        val metaObj = parser.parseToJsonElement(lines[0]).jsonObject
        assertEquals("export_meta", metaObj["_type"]?.jsonPrimitive?.content)
        assertEquals("1", metaObj["schema_version"]?.jsonPrimitive?.content)
        assertEquals(
            "app_logs",
            metaObj["domain"]
                ?.jsonObject
                ?.get("id")
                ?.jsonPrimitive
                ?.content,
        )
        assertEquals(
            "2",
            metaObj["summary"]
                ?.jsonObject
                ?.get("record_count")
                ?.jsonPrimitive
                ?.content,
        )
        assertTrue(metaObj["summary"]?.jsonObject?.containsKey("actual_time_span") == true)

        val firstRecord = parser.parseToJsonElement(lines[1]).jsonObject
        assertEquals("record", firstRecord["_type"]?.jsonPrimitive?.content)
        assertEquals("ERROR", firstRecord["badge"]?.jsonPrimitive?.content)
        assertEquals(
            "llm_api",
            firstRecord["attributes"]
                ?.jsonObject
                ?.get("module")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun formatsValidJsonDocumentAndEscapedCsvWithBom() {
        val metadata = sampleMetadata()
        val records = sampleRecords()

        val jsonText = StorageExportFormatter.formatLines(metadata, records, StorageExportFormat.JsonDocument).joinToString("\n")
        val root = parser.parseToJsonElement(jsonText).jsonObject
        assertEquals("1", root["schema_version"]?.jsonPrimitive?.content)
        assertEquals(2, root["records"]?.jsonArray?.size)
        assertEquals(
            "Home / Bot:1",
            root["export_meta"]
                ?.jsonObject
                ?.get("profile")
                ?.jsonObject
                ?.get("display_name")
                ?.jsonPrimitive
                ?.content,
        )

        val csvLines = StorageExportFormatter.formatLines(metadata, records, StorageExportFormat.Csv).toList()
        assertEquals(3, csvLines.size)
        assertTrue(csvLines.first().startsWith("\uFEFFseq,timestamp,timestamp_ms"))
        assertTrue(csvLines[1].contains("\"line1, \"\"quoted\"\"\nline2\""))
    }

    private fun sampleMetadata(): StorageExportMetadata {
        val first = epochMillis(2026, 11, 25, 19, 2, 11)
        val last = epochMillis(2026, 11, 26, 18, 41, 9)
        val exported = epochMillis(2026, 11, 26, 18, 45, 12)
        return StorageExportMetadata(
            exportedAtEpochMillis = exported,
            zoneId = zone,
            appVersionName = "0.2.0",
            appVersionCode = 20L,
            domainId = StorageDomainIds.APP_LOGS,
            domainTitle = "麦麦运行日志",
            scope = StorageScopeKind.PerProfile,
            profileId = "bot-1",
            profileDisplayName = "Home / Bot:1",
            profileEndpoint = "http://192.168.100.3:8002",
            query = "timeout",
            timeRangeCanonicalLabel = "last_24h",
            timeRangeDisplayLabel = "近 24 小时",
            badges = setOf("ERROR"),
            excludedCount = 1,
            recordCount = 2,
            actualTimeSpan = StorageTimeSpan(earliestEpochMillis = first, latestEpochMillis = last),
        )
    }

    private fun sampleRecords(): List<StorageExportRecord> =
        listOf(
            StorageExportRecord(
                seq = 10L,
                timestampEpochMillis = epochMillis(2026, 11, 25, 19, 2, 11),
                primaryLabel = "生成API",
                secondaryLabel = "llm_api",
                badge = "ERROR",
                summary = "line1, \"quoted\"\nline2",
                detailPayload = "full detail",
                attributes =
                    mapOf(
                        "module" to JsonPrimitive("llm_api"),
                        "from_snapshot" to JsonPrimitive(false),
                    ),
            ),
            StorageExportRecord(
                seq = 11L,
                timestampEpochMillis = epochMillis(2026, 11, 26, 18, 41, 9),
                primaryLabel = "主程序",
                badge = "INFO",
                summary = "recovered",
                detailPayload = "recovered",
            ),
        )

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
    ): Long =
        LocalDateTime
            .of(year, month, day, hour, minute, second)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
}
