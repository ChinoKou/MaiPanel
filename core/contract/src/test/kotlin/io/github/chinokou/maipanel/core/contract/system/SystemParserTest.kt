package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `system` 域的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class SystemParserTest {
    @Test
    fun startInstantParsesMicroseconds() {
        val status: SystemStatusDto = statusOf(startTime = "2026-11-03T08:12:45.123456")
        val expected: Instant =
            LocalDateTime.parse("2026-11-03T08:12:45.123456").atZone(ZoneId.systemDefault()).toInstant()

        assertEquals(expected, status.startInstant())
    }

    @Test
    fun startInstantParsesWholeSeconds() {
        val status: SystemStatusDto = statusOf(startTime = "2026-11-03T08:12:45")
        val expected: Instant =
            LocalDateTime.parse("2026-11-03T08:12:45").atZone(ZoneId.systemDefault()).toInstant()

        assertEquals(expected, status.startInstant())
    }

    @Test
    fun startInstantIsNullWhenTextCannotBeParsed() {
        assertNull(statusOf(startTime = "启动时间未知").startInstant())
        assertNull(statusOf(startTime = "").startInstant())
    }

    @Test
    fun updateStatusesAreNormalized() {
        assertEquals(PluginUpdateStatus.Available, parsePluginUpdateStatus("available"))
        assertEquals(PluginUpdateStatus.Unavailable, parsePluginUpdateStatus("unavailable"))
        assertEquals(PluginUpdateStatus.NotFound, parsePluginUpdateStatus("not_found"))
        assertEquals(PluginUpdateStatus.CheckFailed, parsePluginUpdateStatus("check_failed"))
    }

    @Test
    fun unknownUpdateStatusesBecomeUnknown() {
        assertEquals(PluginUpdateStatus.Unknown, parsePluginUpdateStatus("checking"))
        assertEquals(PluginUpdateStatus.Unknown, parsePluginUpdateStatus(null))
        assertEquals(PluginUpdateStatus.Unknown, parsePluginUpdateStatus(""))
    }

    @Test
    fun updateStatusIgnoresAsciiCase() {
        assertEquals(PluginUpdateStatus.Available, parsePluginUpdateStatus("AVAILABLE"))
    }

    @Test
    fun publishedInstantParsesMicroseconds() {
        val item: NewsItemDto = newsItem(publishedAt = "2026-10-31T12:00:00.123456")
        val expected: Instant =
            LocalDateTime.parse("2026-10-31T12:00:00.123456").atZone(ZoneId.systemDefault()).toInstant()

        assertEquals(expected, item.publishedInstant())
    }

    @Test
    fun publishedInstantParsesWholeSeconds() {
        val item: NewsItemDto = newsItem(publishedAt = "2026-10-31T12:00:00")
        val expected: Instant =
            LocalDateTime.parse("2026-10-31T12:00:00").atZone(ZoneId.systemDefault()).toInstant()

        assertEquals(expected, item.publishedInstant())
    }

    @Test
    fun publishedInstantIsNullWhenMissingOrUnparseable() {
        assertNull(newsItem(publishedAt = "").publishedInstant())
        assertNull(newsItem(publishedAt = "发布时间未知").publishedInstant())
    }

    @Test
    fun fixtureNewsItemsUseTheParser() {
        val news: NewsDto = ContractJson.decodeFromString(Fixtures.read("system", "news"))
        val expected: Instant =
            LocalDateTime.parse("2026-10-31T12:00:00").atZone(ZoneId.systemDefault()).toInstant()

        assertEquals(expected, news.items.first().publishedInstant())
        assertNull(news.items.last().publishedInstant(), "缺省发布时间映射为 null")
    }

    @Test
    fun fixturePluginStatusUsesTheParser() {
        val notice: UpdateNoticeDto = ContractJson.decodeFromString(Fixtures.read("system", "update-notice-pending"))

        assertEquals(PluginUpdateStatus.Available, notice.incompatiblePlugins.single().updateStatusKind())
    }

    private fun statusOf(startTime: String): SystemStatusDto =
        SystemStatusDto(
            running = true,
            uptime = 0.0,
            version = "1.2.4",
            startTime = startTime,
        )

    private fun newsItem(publishedAt: String): NewsItemDto =
        NewsItemDto(
            id = "news-1",
            title = "公告",
            publishedAt = publishedAt,
        )
}
