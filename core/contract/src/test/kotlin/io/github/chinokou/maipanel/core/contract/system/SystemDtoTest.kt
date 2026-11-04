package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `system` 域 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class SystemDtoTest {
    @Test
    fun systemStatus() {
        val status: SystemStatusDto = decode("system-status")

        assertEquals(true, status.running)
        assertEquals(93784.5123, status.uptime)
        assertEquals("1.2.4", status.version)
        assertEquals("2026-11-03T08:12:45.123456", status.startTime)
    }

    @Test
    fun news() {
        val news: NewsDto = decode("news")

        assertEquals(2, news.total)
        assertEquals("2026-11-03T09:00:00", news.updatedAt)
        assertEquals(2, news.items.size)
        val first: NewsItemDto = news.items.first()
        assertEquals("release-1-2-4", first.id)
        assertEquals("主程序 1.2.4 发布", first.title)
        assertTrue(first.content.contains("changelog_dev.md"), "正文按原样保留 Markdown 链接")
        assertEquals("https://example.com/news/release-1-2-4", first.url)
        assertEquals("官方公告", first.source)
        assertEquals("2026-10-31T12:00:00", first.publishedAt)
        assertEquals(true, first.pinned)
    }

    @Test
    fun newsItemMissingFieldsUseDefaults() {
        val news: NewsDto = decode("news")

        val second: NewsItemDto = news.items.last()
        assertEquals("maintenance", second.id)
        assertEquals("", second.content)
        assertEquals("", second.url)
        assertEquals("", second.source)
        assertEquals("", second.publishedAt)
        assertEquals(false, second.pinned)
    }

    @Test
    fun newsEmpty() {
        val news: NewsDto = decode("news-empty")

        assertTrue(news.items.isEmpty())
        assertEquals(0, news.total)
        assertEquals("", news.updatedAt)
    }

    @Test
    fun updateNoticePending() {
        val notice: UpdateNoticeDto = decode("update-notice-pending")

        assertEquals(true, notice.pending)
        assertEquals("1.2.4", notice.currentVersion)
        assertEquals("1.2.3", notice.fromVersion)
        assertEquals(listOf("1.2.4", "1.2.3"), notice.versions)
        assertTrue(notice.content.contains("更新到 v1.2.4"))
        val plugin: IncompatiblePluginDto = notice.incompatiblePlugins.single()
        assertEquals("sample_plugin", plugin.pluginId)
        assertEquals("示例插件", plugin.name)
        assertEquals("0.9.0", plugin.installedVersion)
        assertEquals("1.2.0", plugin.hostMinVersion)
        assertEquals("1.2.3", plugin.hostMaxVersion)
        assertEquals("available", plugin.updateStatus)
        assertEquals("1.0.0", plugin.updateVersion)
        assertEquals(PluginUpdateStatus.Available, plugin.updateStatusKind())
    }

    @Test
    fun updateNoticeNone() {
        val notice: UpdateNoticeDto = decode("update-notice-none")

        assertEquals(false, notice.pending)
        assertEquals("1.2.4", notice.currentVersion)
        assertNull(notice.fromVersion)
        assertTrue(notice.versions.isEmpty())
        assertEquals("", notice.content)
        assertTrue(notice.incompatiblePlugins.isEmpty())
    }

    @Test
    fun updateNoticeAck() {
        val ack: UpdateNoticeAckDto = decode("update-notice-ack")

        assertEquals(true, ack.success)
        assertEquals("更新公告已确认", ack.message)
        assertEquals("1.2.4", ack.version)
        val envelope: SuccessEnvelope = ack
        assertEquals(true, envelope.success, "确认结果带 success 信封")
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("system", name))
}
