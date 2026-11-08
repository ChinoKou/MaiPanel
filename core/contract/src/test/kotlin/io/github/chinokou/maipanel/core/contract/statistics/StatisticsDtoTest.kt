package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `statistics` 域 DTO 的 fixtures 解码（契约快照 `statistics.md`）。 */
class StatisticsDtoTest {
    @Test
    fun dashboardDecodesSummaryAndSeries() {
        val dashboard: DashboardDto = decode("dashboard-normal")

        val summary: DashboardSummaryDto = dashboard.summary
        assertEquals(1280L, summary.totalRequests)
        assertEquals(12.3456, summary.totalCost)
        assertEquals(987654L, summary.totalTokens)
        assertEquals(0.2126, summary.cacheHitRate)
        assertEquals(86400.0, summary.onlineSeconds)
        assertEquals(2, dashboard.modelStats.size)
        val first: ModelStatDto = dashboard.modelStats.first()
        assertEquals("deepseek-chat", first.modelName)
        assertEquals(900L, first.requestCount)
        assertEquals(0.2143, first.cacheHitRate)
        assertEquals(2, dashboard.hourlyData.size)
        assertEquals("2026-11-08T10:00:00", dashboard.hourlyData.first().label)
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), dashboard.hourlyData.first().localDateTime())
        assertEquals(40L, dashboard.hourlyData.first().requests)
        assertEquals(1, dashboard.dailyData.size)
        assertEquals("2026-11-07T00:00:00", dashboard.dailyData.single().label)
        assertEquals(LocalDateTime.of(2026, 11, 7, 0, 0), dashboard.dailyData.single().localDateTime())
        val activity: RecentActivityDto = dashboard.recentActivity.single()
        assertEquals("deepseek-chat", activity.model)
        assertEquals("replyer", activity.requestType)
        assertEquals(800L, activity.tokens)
        assertEquals(1.2, activity.timeCostSeconds)
        assertNull(activity.status, "服务端当前固定 null")
    }

    @Test
    fun emptyDashboardUsesDefaultsAndNullRates() {
        val dashboard: DashboardDto = decode("dashboard-empty")

        assertEquals(0L, dashboard.summary.totalRequests)
        assertEquals(0.0, dashboard.summary.totalCost)
        assertNull(dashboard.summary.cacheHitRate)
        assertNull(dashboard.summary.chatCacheHitRate)
        assertTrue(dashboard.modelStats.isEmpty())
        assertTrue(dashboard.hourlyData.isEmpty())
        assertTrue(dashboard.dailyData.isEmpty())
        assertTrue(dashboard.recentActivity.isEmpty())
    }

    @Test
    fun nullHitRateStaysNull() {
        val dashboard: DashboardDto = decode("dashboard-null-hit-rate")

        assertNull(dashboard.summary.cacheHitRate)
        assertNull(dashboard.modelStats.single().cacheHitRate)
    }

    @Test
    fun longModelNamesRoundTrip() {
        val dashboard: DashboardDto = decode("dashboard-long-model")

        assertTrue(
            dashboard.modelStats
                .single()
                .modelName.length > 40,
        )
    }

    @Test
    fun malformedDashboardFailsAsContractError() {
        assertFailsWith<SerializationException> { decode("dashboard-malformed") }
    }

    @Test
    fun recentActivityKeepsServerLocalTime() {
        val dashboard: DashboardDto = decode("dashboard-normal")

        assertEquals(
            LocalDateTime.parse("2026-11-08T11:53:20.123456"),
            dashboard.recentActivity.single().localDateTime(),
        )
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("statistics", name))
}
