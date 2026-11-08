package io.github.chinokou.maipanel.core.contract.memory.import

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageAssetDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageAssetStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageBackfillCategory
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageBackfillResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageChatsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobKind
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobRetryResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageJobStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageLinkInvalidateResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageLinkStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageLinkTargetType
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageObservationConfirmStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageObservationResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageObservationSource
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageOccurrenceDeleteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageOccurrenceSource
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageReindexResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageSearchMatchKind
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageSearchResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageSpaceState
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageStatusResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageWritebackJobListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageWritebackRetryResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageWritebackStatus
import io.github.chinokou.maipanel.core.contract.memory.categoryKind
import io.github.chinokou.maipanel.core.contract.memory.confirmStatusKind
import io.github.chinokou.maipanel.core.contract.memory.kind
import io.github.chinokou.maipanel.core.contract.memory.leaseUntilInstant
import io.github.chinokou.maipanel.core.contract.memory.matchKind
import io.github.chinokou.maipanel.core.contract.memory.retryInstant
import io.github.chinokou.maipanel.core.contract.memory.sourceKind
import io.github.chinokou.maipanel.core.contract.memory.statusKind
import io.github.chinokou.maipanel.core.contract.memory.targetTypeKind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 图片记忆与图片任务的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryImageDtoTest {
    @Test
    fun statusCarriesSpaceBlock() {
        val response: MemoryImageStatusResponseDto = decode("image-status")

        assertTrue(response.success)
        assertEquals(MemoryImageSpaceState.Ready, response.statusKind())
        assertEquals("图片索引就绪", response.serverMessage)
        assertEquals(512, response.dimension)
        assertEquals(3, response.generation)
        assertEquals(3, response.stats.assetCount)
        assertEquals(2, response.stats.readyVectorCount)
        assertEquals(1, response.indexProgress.remaining)
        assertTrue(response.recovery.issues.isEmpty())
        assertTrue(response.fingerprint.isNotEmpty())
    }

    @Test
    fun disabledStatusKeepsFailureReason() {
        val response: MemoryImageStatusResponseDto = decode("image-status-failed")

        assertFalse(response.success)
        assertEquals(false, response.enabled)
        assertEquals(true, response.disabled)
        assertEquals("a_memorix_disabled", response.reason)
        assertEquals("A_Memorix 未启用，请在长期记忆配置中开启后再使用。", response.message)
        assertEquals(MemoryImageSpaceState.Unknown, response.statusKind())
    }

    @Test
    fun imageListCarriesAssetsAndStatusBlock() {
        val response: MemoryImageListResponseDto = decode("images-list")

        assertTrue(response.success)
        assertEquals(2, response.items.size)
        val active = response.items.first()
        assertEquals("asset-sample-0001", active.assetId)
        assertEquals(MemoryImageAssetStatus.Active, active.statusKind())
        assertEquals(2, active.occurrenceCount)
        assertNotNull(active.latestOccurrenceAt)
        val deleted = response.items.last()
        assertEquals(MemoryImageAssetStatus.Deleted, deleted.statusKind())
        assertEquals(MemoryImageSpaceState.Ready, response.statusKind())
        assertEquals(2, response.stats.assetCount)
    }

    @Test
    fun assetDetailDecodesOccurrencesObservationsAndLinks() {
        val response: MemoryImageAssetDetailResponseDto = decode("image-detail")

        val asset = assertNotNull(response.asset)
        assertEquals(MemoryImageAssetStatus.Active, asset.statusKind())
        assertEquals(2048L, asset.byteSize)
        val occurrence = response.occurrences.single()
        assertEquals(MemoryImageOccurrenceSource.Chat, occurrence.sourceKind())
        assertEquals(MemoryImageAssetStatus.Active, occurrence.statusKind())
        assertEquals("示例聊天流甲", occurrence.chatName)
        val observation = response.observations.single()
        assertEquals(MemoryImageObservationSource.Manual, observation.sourceKind())
        assertEquals(MemoryImageObservationConfirmStatus.Confirmed, observation.confirmStatusKind())
        val link = response.links.single()
        assertEquals(MemoryImageLinkTargetType.Paragraph, link.targetTypeKind())
        assertEquals(MemoryImageLinkStatus.Active, link.statusKind())
        assertEquals("示例关联段落内容", link.memory?.content)
    }

    @Test
    fun imageJobsMergeEmbeddingAndDescriptionRows() {
        val response: MemoryImageJobListResponseDto = decode("image-jobs")

        assertEquals(3, response.total)
        assertEquals(MemoryImageJobKind.Embedding, response.items.first().kind())
        assertEquals(MemoryImageJobStatus.Pending, response.items.first().statusKind())
        assertNotNull(response.items.first().updatedAt)
        val failed = response.items[1]
        assertEquals(MemoryImageJobStatus.Failed, failed.statusKind())
        assertEquals(3, failed.attemptCount)
        val description = response.items.last()
        assertEquals(MemoryImageJobKind.Description, description.kind())
        assertEquals(MemoryImageJobStatus.Done, description.statusKind())
        assertEquals("", description.assetId)
        assertNull(description.leaseUntilInstant())
    }

    @Test
    fun imageJobsFailureKeepsInitializingReason() {
        val response: MemoryImageJobListResponseDto = decode("image-jobs-failed")

        assertFalse(response.success)
        assertEquals("a_memorix_initializing", response.reason)
        assertEquals("长期记忆内核正在启动", response.serverMessage)
        assertNull(response.message)
        assertTrue(response.items.isEmpty())
    }

    @Test
    fun imageJobRetryCounts() {
        val response: MemoryImageJobRetryResponseDto = decode("image-job-retry")

        assertEquals(2, response.counts.embedding)
        assertEquals(1, response.counts.description)
        assertEquals(3, response.count)
    }

    @Test
    fun writebackJobsDecodeFallbackChatName() {
        val response: MemoryImageWritebackJobListResponseDto = decode("image-writeback-jobs")

        assertEquals(2, response.total)
        assertEquals(MemoryImageWritebackStatus.Pending, response.items.first().statusKind())
        assertEquals(MemoryImageWritebackStatus.Failed, response.items.last().statusKind())
        assertNotNull(response.items.last().retryInstant())
        assertEquals("来源聊天流已移除", response.items.last().chatName)
    }

    @Test
    fun writebackRetryCount() {
        val response: MemoryImageWritebackRetryResponseDto = decode("image-writeback-retry")

        assertEquals(2, response.count)
    }

    @Test
    fun backfillPreviewCarriesPagingCursor() {
        val response: MemoryImageBackfillResponseDto = decode("image-backfill")

        assertTrue(response.success)
        assertTrue(response.preview)
        assertEquals(3, response.scannedMessages)
        assertEquals(0, response.processedMessages)
        assertEquals(1002, response.upperId)
        assertEquals(1001, response.nextBeforeId)
        assertEquals(1, response.counts["ready"])
        assertEquals(MemoryImageBackfillCategory.Ready, response.items.first().categoryKind())
        assertEquals(MemoryImageBackfillCategory.MissingChat, response.items.last().categoryKind())
    }

    @Test
    fun backfillPartialFailureIsBusinessFailure() {
        val response: MemoryImageBackfillResponseDto = decode("image-backfill-partial")

        assertFalse(response.success)
        assertFalse(response.preview)
        assertEquals(1, response.processedMessages)
        assertEquals(1, response.failedMessages)
        assertEquals(MemoryImageBackfillCategory.WriteFailed, response.items.last().categoryKind())
        assertNull(response.nextBeforeId)
    }

    @Test
    fun chatsAggregateAssets() {
        val response: MemoryImageChatsResponseDto = decode("image-chats")

        assertEquals(3, response.items.first().assetCount)
        assertEquals("示例聊天流甲", response.items.first().chatName)
        assertEquals("sample-session-2", response.items.last().chatName)
    }

    @Test
    fun searchDecodesHitsAndTimings() {
        val response: MemoryImageSearchResponseDto = decode("image-search")

        assertTrue(response.success)
        assertEquals(MemoryImageSpaceState.Ready, response.statusKind())
        assertEquals("asset-sample-0001", response.queryAssetId)
        assertEquals(2, response.hits.size)
        assertEquals(MemoryImageSearchMatchKind.ExactHash, response.hits.first().matchKind())
        assertEquals(1.0, response.hits.first().similarity)
        assertEquals(
            "示例关联段落内容",
            response.hits
                .first()
                .relatedMemories
                .single()
                .content,
        )
        assertEquals(MemoryImageSearchMatchKind.VisualSimilar, response.hits.last().matchKind())
        assertEquals(19.25, response.timingsMs.total)
        assertEquals(1, response.relatedMemoryCount)
        assertEquals("", response.message)
    }

    @Test
    fun observationDecodesVersionChain() {
        val response: MemoryImageObservationResponseDto = decode("image-observation")

        val observation = assertNotNull(response.observation)
        assertEquals(2, observation.version)
        assertEquals("observation-sample-0001", observation.supersedesId)
        assertEquals(MemoryImageObservationSource.Manual, observation.sourceKind())
        assertEquals(MemoryImageObservationConfirmStatus.Confirmed, observation.confirmStatusKind())
        assertEquals("{\"source\":\"webui\"}", observation.evidenceJson)
    }

    @Test
    fun observationFailureCarriesError() {
        val response: MemoryImageObservationResponseDto = decode("image-observation-failed")

        assertFalse(response.success)
        assertEquals("被修正的图片认知不存在", response.message)
        assertNull(response.observation)
    }

    @Test
    fun occurrenceDeleteReleasesAsset() {
        val response: MemoryImageOccurrenceDeleteResponseDto = decode("image-occurrence-deleted")

        assertTrue(response.assetReleased)
    }

    @Test
    fun occurrenceDeleteFailureCarriesError() {
        val response: MemoryImageOccurrenceDeleteResponseDto = decode("image-occurrence-delete-failed")

        assertFalse(response.success)
        assertEquals("图片出现记录不存在", response.message)
    }

    @Test
    fun linkInvalidationIsIdempotentBusinessResult() {
        val invalidated: MemoryImageLinkInvalidateResponseDto = decode("image-link-invalidated")
        assertTrue(invalidated.success)
        assertEquals(1, invalidated.invalidated)
        assertEquals("", invalidated.message)

        val failed: MemoryImageLinkInvalidateResponseDto = decode("image-link-invalidate-failed")
        assertFalse(failed.success)
        assertEquals(0, failed.invalidated)
        assertEquals("图片记忆关联不存在或已失效", failed.message)
    }

    @Test
    fun reindexSuccessOmitsSuccessFlag() {
        val response: MemoryImageReindexResponseDto = decode("image-reindex")

        assertTrue(response.success)
        assertEquals(4, response.claimed)
        assertEquals(3, response.processed)
        assertEquals(MemoryImageSpaceState.Ready, response.statusKind())
        assertEquals(3, response.indexProgress.ready)
        assertEquals(0, response.indexProgress.remaining)
    }

    @Test
    fun reindexFailureCarriesError() {
        val response: MemoryImageReindexResponseDto = decode("image-reindex-failed")

        assertFalse(response.success)
        assertEquals("图片记忆未启用", response.message)
        assertEquals(0, response.claimed)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/import", name))
}
