package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeBackfillResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeRebuildResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeStatusResponseDto
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Episode DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryEpisodeDtoTest {
    @Test
    fun episodeListKeepsLongTextAndWindow() {
        val list: MemoryEpisodeListResponseDto = decode("episodes")

        assertTrue(list.success)
        assertEquals(2, list.count)
        assertEquals(2, list.items.size)
        val episode: MemoryEpisodeDto = list.items.first()
        assertEquals("ep_20261106_001", episode.episodeId)
        assertTrue(episode.summary.length >= 200, "Episode 长文本不截断")
        assertTrue(episode.summary.contains("红烧排骨"))
        assertTrue(episode.summary.endsWith("再喝。"), "正文尾部同样保留")
        assertEquals(5, episode.paragraphCount)
        val start: Double = assertNotNull(episode.eventTimeStart)
        val end: Double = assertNotNull(episode.eventTimeEnd)
        assertEquals(1700000000.0, start)
        assertEquals(1762400000.0, end)
        assertTrue(end - start > 365.0 * 24 * 3600, "事件时间窗可以跨越多年，按原值保留")
        assertEquals(3.5, episode.lexicalScore)
        assertEquals("person_zhang", episode.personId)
        assertEquals("张老师", episode.personName)
        assertEquals(3, episode.participants.size)
        assertTrue(episode.paragraphs.isEmpty(), "列表项不带组成段落")
    }

    @Test
    fun episodeListMissingFieldsUseDefaults() {
        val list: MemoryEpisodeListResponseDto = decode("episodes")

        val episode: MemoryEpisodeDto = list.items.last()
        assertNull(episode.eventTimeStart)
        assertNull(episode.eventTimeEnd)
        assertNull(episode.createdAt)
        assertEquals(0.0, episode.lexicalScore)
        assertEquals("", episode.personId)
        assertTrue(episode.participants.isEmpty())
    }

    @Test
    fun episodeDetailKeepsParagraphOrder() {
        val detail: MemoryEpisodeDetailResponseDto = decode("episode-detail")

        assertTrue(detail.success)
        val episode: MemoryEpisodeDto = assertNotNull(detail.episode)
        assertEquals(4, episode.paragraphCount)
        assertEquals(4, episode.paragraphs.size)
        assertEquals(listOf(1, 2, 3, 4), episode.paragraphs.map { paragraph -> paragraph.position })
        assertEquals(
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            episode.paragraphs.first().hash,
        )
        assertTrue(
            episode.paragraphs
                .first()
                .content
                .contains("红烧排骨"),
        )
        assertEquals(1700000000.0, episode.paragraphs.first().createdAt)
        assertEquals(1762400000.0, episode.paragraphs.last().createdAt)
    }

    @Test
    fun episodeNotFoundIsBusinessFailure() {
        val detail: MemoryEpisodeDetailResponseDto = decode("episode-error")

        assertFalse(detail.success)
        assertEquals("episode 不存在", detail.message)
        assertNull(detail.episode)
    }

    @Test
    fun episodeQueueStatus() {
        val status: MemoryEpisodeStatusResponseDto = decode("episode-status")

        assertTrue(status.success)
        assertEquals(48, status.counts.total)
        assertEquals(2, status.counts.failed)
        val running = status.running.single()
        assertEquals("chat_summary:group_100", running.source)
        assertEquals("lease_ab12cd34", running.leaseToken)
        assertEquals(1762402000.0, running.leaseUntil)
        assertNull(running.lastError)
        assertEquals(3, running.desiredRevision)
        val failed = status.failed.single()
        assertEquals("rebuild timeout", failed.lastError)
        assertEquals(1762403600.0, failed.nextAttemptAt)
    }

    @Test
    fun episodeRebuildPartialFailure() {
        val rebuild: MemoryEpisodeRebuildResponseDto = decode("episode-rebuild")

        assertFalse(rebuild.success, "有来源失败时整体不成功")
        assertNull(rebuild.message, "整体失败的原因在 failures 与 unfinished 里")
        assertEquals(3, rebuild.processed)
        assertEquals(2, rebuild.rebuilt)
        assertEquals(1, rebuild.superseded)
        assertEquals(1, rebuild.failed)
        assertEquals(5, rebuild.episodeCount)
        assertEquals(2, rebuild.items.size)
        assertEquals("chat_summary:group_300", rebuild.failures.single().source)
        assertEquals("provider unavailable", rebuild.failures.single().error)
        assertEquals(1, rebuild.unfinished)
        assertEquals("chat_summary:group_400", rebuild.unfinishedItems.single().source)
        assertEquals(3, rebuild.sources.size)
    }

    @Test
    fun episodeBackfillPreview() {
        val backfill: MemoryEpisodeBackfillResponseDto = decode("episode-backfill")

        assertTrue(backfill.success)
        assertTrue(backfill.dryRun)
        assertEquals(4, backfill.candidates)
        assertEquals(0, backfill.discarded, "预览不写")
        assertEquals(1, backfill.activeSkipped)
        assertEquals(3, backfill.byStatus["pending"])
        assertEquals(2, backfill.sampleSources.size)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/graph", name))
}
