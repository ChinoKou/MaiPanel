package io.github.chinokou.maipanel.core.contract.memory.import

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleFormatVersion
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobKind
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageOccurrenceSource
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportCancelOrigin
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportDedupePolicy
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportInputMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportPages
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportPasteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskRetryRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskSource
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskSummaryResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryScopeType
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningObjective
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.cancelOriginKind
import io.github.chinokou.maipanel.core.contract.memory.createdInstant
import io.github.chinokou.maipanel.core.contract.memory.kind
import io.github.chinokou.maipanel.core.contract.memory.objectiveKind
import io.github.chinokou.maipanel.core.contract.memory.parseIsoInstant
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryBundleFormatVersion
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImageJobKind
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImageJobStatus
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImageOccurrenceSource
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImportCancelOrigin
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImportDedupePolicy
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImportInputMode
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImportTaskSource
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryImportTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryScopeType
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryTuningObjective
import io.github.chinokou.maipanel.core.contract.memory.parseMemoryTuningTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.sourceKind
import io.github.chinokou.maipanel.core.contract.memory.statusKind
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 记忆域第三组的解析与请求序列化用例（docs/ARCHITECTURE.md §2 第 6 条、§6.4 第 3 条）。 */
class MemoryImportParserTest {
    @Test
    fun unknownTaskStateKeepsWireValue() {
        val json: String =
            """
            {
              "success": true,
              "task": {
                "task_id": "import-task-unknown",
                "source": "scheduled_sync",
                "status": "paused_by_admin",
                "cancel_origin": "operator_stop",
                "created_at": 1762000000.5
              }
            }
            """.trimIndent()

        val response: MemoryImportTaskSummaryResponseDto = ContractJson.decodeFromString(json)
        val task = assertNotNull(response.task)
        assertEquals("paused_by_admin", task.status)
        assertEquals(MemoryImportTaskStatus.Unknown, task.statusKind())
        assertEquals("scheduled_sync", task.source)
        assertEquals(MemoryImportTaskSource.Unknown, task.sourceKind())
        assertEquals(MemoryImportCancelOrigin.Unknown, task.cancelOriginKind())
        assertEquals(Instant.ofEpochSecond(1762000000L, 500_000_000L), task.createdInstant())
    }

    @Test
    fun unknownImageJobStateKeepsWireValue() {
        val json: String =
            """
            {
              "success": true,
              "items": [
                {
                  "kind": "thumbnail",
                  "id": "image-job-unknown",
                  "status": "deferred",
                  "updated_at": 1762000000
                }
              ],
              "total": 1
            }
            """.trimIndent()

        val response: MemoryImageJobListResponseDto = ContractJson.decodeFromString(json)
        val job = response.items.single()
        assertEquals("thumbnail", job.kind)
        assertEquals(MemoryImageJobKind.Unknown, job.kind())
        assertEquals("deferred", job.status)
        assertEquals(MemoryImageJobStatus.Unknown, job.statusKind())
        assertEquals(1, response.total)
    }

    @Test
    fun unknownTuningStateKeepsWireValue() {
        val json: String =
            """
            {
              "success": true,
              "items": [
                {
                  "task_id": "tuning-task-unknown",
                  "status": "paused",
                  "objective": "custom_metric"
                }
              ],
              "count": 1
            }
            """.trimIndent()

        val response: MemoryTuningTaskListResponseDto = ContractJson.decodeFromString(json)
        val task = response.items.single()
        assertEquals("paused", task.status)
        assertEquals(MemoryTuningTaskStatus.Unknown, task.statusKind())
        assertEquals("custom_metric", task.objective)
        assertEquals(MemoryTuningObjective.Unknown, task.objectiveKind())
    }

    @Test
    fun parserNormalizesKnownValuesCaseInsensitively() {
        assertEquals(MemoryImportTaskStatus.CancelRequested, parseMemoryImportTaskStatus("CANCEL_REQUESTED"))
        assertEquals(MemoryImportTaskSource.RawScan, parseMemoryImportTaskSource("Raw_Scan"))
        assertEquals(MemoryImportInputMode.Json, parseMemoryImportInputMode("JSON"))
        assertEquals(MemoryImportDedupePolicy.ContentHash, parseMemoryImportDedupePolicy("Content_Hash"))
        assertEquals(MemoryScopeType.Chat, parseMemoryScopeType("CHAT"))
        assertEquals(MemoryImageOccurrenceSource.Bundle, parseMemoryImageOccurrenceSource("BUNDLE"))
        assertEquals(MemoryImageJobKind.Description, parseMemoryImageJobKind("DESCRIPTION"))
        assertEquals(MemoryImageJobStatus.Ready, parseMemoryImageJobStatus("READY"))
        assertEquals(MemoryTuningTaskStatus.CancelRequested, parseMemoryTuningTaskStatus("cancel_requested"))
        assertEquals(MemoryTuningObjective.RecallPriority, parseMemoryTuningObjective("recall_priority"))
        assertEquals(MemoryImportTaskStatus.Unknown, parseMemoryImportTaskStatus(null))
    }

    @Test
    fun cancelOriginDistinguishesEmptyFromMissing() {
        assertEquals(MemoryImportCancelOrigin.Empty, parseMemoryImportCancelOrigin(""))
        assertEquals(MemoryImportCancelOrigin.Unknown, parseMemoryImportCancelOrigin(null))
        assertEquals(MemoryImportCancelOrigin.ParentCancel, parseMemoryImportCancelOrigin("parent_cancel"))
    }

    @Test
    fun isoInstantAndFormatVersionParse() {
        assertEquals(Instant.parse("2026-11-08T12:00:00Z"), parseIsoInstant("2026-11-08T12:00:00Z"))
        assertNull(parseIsoInstant("2026-11-08 12:00:00"))
        assertNull(parseIsoInstant(""))
        assertNull(parseIsoInstant(null))
        assertEquals(MemoryBundleFormatVersion.V1, parseMemoryBundleFormatVersion(1))
        assertEquals(MemoryBundleFormatVersion.V2, parseMemoryBundleFormatVersion(2))
        assertEquals(MemoryBundleFormatVersion.Unknown, parseMemoryBundleFormatVersion(3))
        assertEquals(MemoryBundleFormatVersion.Unknown, parseMemoryBundleFormatVersion(null))
    }

    @Test
    fun requestDtoOmitsUnsetFields() {
        val paste: String = ContractJson.encodeToString(MemoryImportPasteRequestDto(content = "示例粘贴内容"))
        val pasteObject: JsonObject = ContractJson.decodeFromString(paste)
        assertEquals(setOf("content"), pasteObject.keys)
        assertEquals("示例粘贴内容", (pasteObject["content"] as JsonPrimitive).content)

        val retry: String =
            ContractJson.encodeToString(
                MemoryImportTaskRetryRequestDto(
                    overrides = buildJsonObject { put("force", JsonPrimitive(true)) },
                ),
            )
        val retryObject: JsonObject = ContractJson.decodeFromString(retry)
        assertEquals(setOf("overrides"), retryObject.keys)
        assertEquals("true", ((retryObject["overrides"] as JsonObject)["force"] as JsonPrimitive).content)
    }

    @Test
    fun paginationDefaultsMatchContract() {
        assertEquals(50, MemoryImportPages.IMPORT_TASK_LIST_DEFAULT)
        assertEquals(200, MemoryImportPages.IMPORT_TASK_LIST_MAX)
        assertEquals(50, MemoryImportPages.IMPORT_CHUNKS_DEFAULT)
        assertEquals(200, MemoryImportPages.IMPORT_CHUNKS_MAX)
        assertEquals(50, MemoryImportPages.BUNDLE_LIST_DEFAULT)
        assertEquals(200, MemoryImportPages.BUNDLE_LIST_MAX)
        assertEquals(50, MemoryImportPages.IMAGE_LIST_DEFAULT)
        assertEquals(500, MemoryImportPages.IMAGE_LIST_MAX)
        assertEquals(50, MemoryImportPages.IMAGE_JOB_LIST_DEFAULT)
        assertEquals(200, MemoryImportPages.IMAGE_JOB_LIST_MAX)
        assertEquals(25, MemoryImportPages.IMAGE_WRITEBACK_LIST_DEFAULT)
        assertEquals(200, MemoryImportPages.IMAGE_WRITEBACK_LIST_MAX)
        assertEquals(8, MemoryImportPages.IMAGE_SEARCH_DEFAULT)
        assertEquals(100, MemoryImportPages.IMAGE_SEARCH_MAX)
        assertEquals(500, MemoryImportPages.IMAGE_BACKFILL_DEFAULT)
        assertEquals(5000, MemoryImportPages.IMAGE_BACKFILL_MAX)
        assertEquals(50, MemoryImportPages.TUNING_TASK_LIST_DEFAULT)
        assertEquals(200, MemoryImportPages.TUNING_TASK_LIST_MAX)
        assertEquals(50, MemoryImportPages.TUNING_ROUNDS_DEFAULT)
        assertEquals(200, MemoryImportPages.TUNING_ROUNDS_MAX)
    }
}
