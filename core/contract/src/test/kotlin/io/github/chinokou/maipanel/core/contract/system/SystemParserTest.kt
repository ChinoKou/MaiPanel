package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `system` 域的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class SystemParserTest {
    @Test
    fun startTimeParsesMicroseconds() {
        val status: SystemStatusDto = statusOf(startTime = "2026-11-03T08:12:45.123456")

        assertEquals(
            LocalDateTime.parse("2026-11-03T08:12:45.123456"),
            status.startLocalDateTime(),
        )
    }

    @Test
    fun startTimeParsesWholeSeconds() {
        val status: SystemStatusDto = statusOf(startTime = "2026-11-03T08:12:45")

        assertEquals(LocalDateTime.parse("2026-11-03T08:12:45"), status.startLocalDateTime())
    }

    @Test
    fun offsetValueKeepsItsOwnWallTime() {
        val status: SystemStatusDto = statusOf(startTime = "2026-11-03T08:12:45+08:00")

        assertEquals(LocalDateTime.parse("2026-11-03T08:12:45"), status.startLocalDateTime())
    }

    @Test
    fun startTimeIsNullWhenTextCannotBeParsed() {
        assertNull(statusOf(startTime = "启动时间未知").startLocalDateTime())
        assertNull(statusOf(startTime = "").startLocalDateTime())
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
    fun publishedTimeParsesMicroseconds() {
        val item: NewsItemDto = newsItem(publishedAt = "2026-10-31T12:00:00.123456")

        assertEquals(
            LocalDateTime.parse("2026-10-31T12:00:00.123456"),
            item.publishedLocalDateTime(),
        )
    }

    @Test
    fun publishedTimeParsesWholeSeconds() {
        val item: NewsItemDto = newsItem(publishedAt = "2026-10-31T12:00:00")

        assertEquals(LocalDateTime.parse("2026-10-31T12:00:00"), item.publishedLocalDateTime())
    }

    @Test
    fun publishedTimeIsNullWhenMissingOrUnparseable() {
        assertNull(newsItem(publishedAt = "").publishedLocalDateTime())
        assertNull(newsItem(publishedAt = "发布时间未知").publishedLocalDateTime())
    }

    @Test
    fun fixtureNewsItemsUseTheParser() {
        val news: NewsDto = ContractJson.decodeFromString(Fixtures.read("system", "news"))

        assertEquals(
            LocalDateTime.parse("2026-10-31T12:00:00"),
            news.items.first().publishedLocalDateTime(),
        )
        assertNull(news.items.last().publishedLocalDateTime(), "缺省发布时间映射为 null")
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
