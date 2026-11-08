package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteExecuteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteOperationDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteOperationsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeletePreviewResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeletePurgeResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteRestoreResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleRestoreResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleState
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleStatusResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceReinforceResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceWriteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecycleBinResponseDto
import io.github.chinokou.maipanel.core.contract.memory.stateKind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 关系维护、V5 生命周期与删除回收 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryMaintenanceDtoTest {
    @Test
    fun maintenanceFreeze() {
        val result: MemoryMaintenanceWriteResponseDto = decode("maintenance-write")

        assertTrue(result.success)
        assertEquals("freeze 3 条关系", result.message)
        assertTrue(result.storedIds.isEmpty(), "本端点只改生命周期状态，不新建记录")
        assertTrue(result.skippedIds.isEmpty())
    }

    @Test
    fun maintenanceNoMatchIsBusinessFailure() {
        val result: MemoryMaintenanceWriteResponseDto = decode("maintenance-error")

        assertFalse(result.success)
        assertEquals("未命中可维护关系", result.message)
    }

    @Test
    fun maintenanceReinforceWritesAudit() {
        val result: MemoryMaintenanceReinforceResponseDto = decode("maintenance-reinforce")

        assertTrue(result.success)
        assertEquals("reinforce 2 条关系", result.message)
        val operation = assertNotNull(result.operation)
        assertEquals("v5_reinforce_ab12", operation.operationId)
        assertEquals("reinforce", operation.action)
        assertEquals(2, operation.resolvedHashes.size)
        assertEquals(2, result.count)
        assertEquals(2, result.hashes.size)
        assertEquals(0.87, result.retentionScores[result.hashes.first()])
        val pinned = assertNotNull(result.statuses[result.hashes.first()])
        assertEquals(true, (pinned["is_pinned"] as JsonPrimitive).content.toBoolean())
    }

    @Test
    fun recycleBinSoftDeletedRelations() {
        val bin: MemoryRecycleBinResponseDto = decode("recycle-bin")

        assertTrue(bin.success)
        assertEquals(2, bin.count)
        val first = bin.items.first()
        assertEquals("张老师", first.subject)
        assertEquals("唱歌", first.objectName)
        assertEquals(0.92, first.confidence)
        assertEquals(3, first.reinforcementCount)
        assertEquals(0.45, first.retentionStrength)
        assertNotNull(first.metadata)
        assertEquals("manual_delete", (assertNotNull(first.metadata)["deleted_reason"] as JsonPrimitive).content)
        assertEquals(1762405000.0, first.deletedAt)
        val second = bin.items.last()
        assertNull(second.sourceParagraph)
        assertTrue(second.isPinned)
        assertEquals(0.0, second.protectedUntil)
    }

    @Test
    fun lifecycleStatusKeepsOverallAndTargetParts() {
        val status: MemoryLifecycleStatusResponseDto = decode("v5-status")

        assertTrue(status.success)
        assertEquals(120, status.activeCount)
        assertEquals(8, status.inactiveCount)
        assertEquals(2, status.deletedCount)
        assertEquals(3, status.pinnedCount)
        assertEquals(1, status.tempProtectedCount)
        assertEquals(168.0, status.config.halfLifeHours)
        assertEquals(30.0, status.config.accessReinforcementCooldownMinutes)
        assertEquals(1762400000.0, status.lastMaintenanceAt)
        assertEquals(2, status.items.size)
        val active = status.items.first()
        assertEquals(MemoryLifecycleState.Active, active.stateKind())
        assertEquals(0.87, active.retentionScore)
        assertNull(active.retentionStrength, "活跃项给保留分数，不给强度快照")
        val deleted = status.items.last()
        assertEquals(MemoryLifecycleState.Deleted, deleted.stateKind())
        assertEquals(0.3, deleted.retentionStrength)
        assertNull(deleted.retentionScore)
        assertEquals("manual_delete", deleted.inactiveReason)
        assertEquals(2, status.count)
        assertEquals("张老师 喜欢 唱歌", status.target)
    }

    @Test
    fun lifecycleRestoreWritesOperationAndStatus() {
        val restored: MemoryLifecycleRestoreResponseDto = decode("v5-restore")

        assertTrue(restored.success)
        assertEquals("restore_ab12cd34", restored.operationId)
        assertEquals("v5_restore_ab12", assertNotNull(restored.operation).operationId)
        assertEquals("restored", restored.status)
        assertEquals(1, restored.restoredCount)
        assertEquals(1, restored.restoredHashes.size)
        assertTrue(restored.failures.isEmpty())
        assertNotNull(restored.cleanup)
        assertEquals(listOf("person_zhang"), restored.profileRefreshPersonIds)
    }

    @Test
    fun deleteExecute() {
        val deleted: MemoryDeleteExecuteResponseDto = decode("delete-execute")

        assertTrue(deleted.success)
        assertEquals("relation", deleted.mode)
        assertEquals("del_ab12cd34", deleted.operationId)
        assertEquals(2, deleted.counts.relations)
        assertEquals(2, deleted.deletedRelationCount)
        assertEquals(2, deleted.deletedVectorCount)
        val cleanup = assertNotNull(deleted.cleanup)
        assertEquals(2, cleanup.claimed)
        assertEquals(2, cleanup.completed)
        assertEquals(0, cleanup.failed)
        assertEquals(2, cleanup.deletedVectors)
        assertNotNull(cleanup.operations)
        assertEquals(listOf("person_zhang"), deleted.profileRefreshPersonIds)
        assertNull(deleted.manifestInvalidation, "删除关系不涉及来源清单")
    }

    @Test
    fun deleteExecuteNoMatchIsBusinessFailure() {
        val deleted: MemoryDeleteExecuteResponseDto = decode("delete-execute-failed")

        assertFalse(deleted.success)
        assertEquals("未命中可删除内容", deleted.message)
        assertEquals("", deleted.operationId)
        assertEquals(0, deleted.deletedCount)
        assertEquals(0, deleted.counts.relations)
        assertNull(deleted.cleanup, "业务失败时可能缺少清理字段")
    }

    @Test
    fun deletePreviewKeepsFullItemCount() {
        val preview: MemoryDeletePreviewResponseDto = decode("delete-preview")

        assertTrue(preview.success)
        assertEquals("paragraph", preview.mode)
        assertNotNull(preview.selector)
        assertTrue(preview.dryRun)
        assertEquals(3, preview.items.size)
        assertEquals(137, preview.itemCount, "items 只回前 100 条，全量命中数在 item_count")
        assertTrue(preview.itemCount > preview.items.size)
        assertEquals(1, preview.counts.paragraphs)
        assertEquals(2, preview.vectorIds.size)
        assertEquals("paragraph", preview.items.first().itemType)
        assertTrue(
            preview.items
                .first()
                .preview
                .contains("保温桶"),
        )
        assertEquals("chat_summary:group_100", preview.items.first().source)
        assertEquals("", preview.items.last().source, "只有段落项带来源")
    }

    @Test
    fun deleteOperationDetail() {
        val detail: MemoryDeleteOperationDetailResponseDto = decode("delete-operation-detail")

        assertTrue(detail.success)
        val operation = assertNotNull(detail.operation)
        assertEquals("del_ab12cd34", operation.operationId)
        assertEquals("restored", operation.status)
        assertEquals("清理过期关系", operation.reason)
        assertNotNull(operation.selector)
        assertNotNull(operation.summary)
        val item = operation.items.single()
        assertEquals("relation", item.itemType)
        assertEquals("张老师", (assertNotNull(item.payload)["subject"] as JsonPrimitive).content)
        assertEquals(1762408000.0, operation.restoredAt)
    }

    @Test
    fun deleteOperationsList() {
        val operations: MemoryDeleteOperationsResponseDto = decode("delete-operations")

        assertTrue(operations.success)
        assertEquals(2, operations.count)
        assertEquals(2, operations.items.size)
        assertEquals("restored", operations.items.first().status)
        assertNotNull(operations.items.first().restoredAt)
        assertTrue(
            operations.items
                .first()
                .items
                .isEmpty(),
            "列表项不含快照明细",
        )
        assertEquals("pending_cleanup", operations.items.last().status)
        assertNull(operations.items.last().restoredAt)
    }

    @Test
    fun deleteRestoreByOperation() {
        val restored: MemoryDeleteRestoreResponseDto = decode("delete-restore")

        assertTrue(restored.success)
        assertEquals("del_ab12cd34", restored.operationId)
        assertEquals("restored", restored.status)
        assertEquals(1, restored.restoredEntities.size)
        assertEquals(2, restored.restoredRelations.size)
        assertEquals(2, restored.restoredRelationCount)
        assertEquals(listOf("chat_summary:group_100"), restored.sources)
        assertTrue(restored.relationFailures.isEmpty())
        assertNotNull(restored.cleanup)
    }

    @Test
    fun deleteRestoreRejectedByStatus() {
        val restored: MemoryDeleteRestoreResponseDto = decode("delete-restore-failed")

        assertFalse(restored.success)
        assertEquals("operation 当前状态不允许恢复: restored", restored.message)
        assertEquals("restored", restored.status)
        assertEquals(0, restored.restoredCount)
    }

    @Test
    fun deletePurge() {
        val purged: MemoryDeletePurgeResponseDto = decode("delete-purge")

        assertTrue(purged.success)
        assertEquals(24.0, purged.graceHours)
        assertEquals(1, purged.purgedDeletedRelations.size)
        assertEquals(1, purged.purgedCounts.relations)
        assertEquals(1, purged.purgedCounts.paragraphs)
        assertEquals(0, purged.purgedCounts.entities)
        assertEquals(2, purged.skippedWithoutSnapshot.relation)
        assertEquals(1, purged.skippedWithoutSnapshot.entity)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/graph", name))
}
