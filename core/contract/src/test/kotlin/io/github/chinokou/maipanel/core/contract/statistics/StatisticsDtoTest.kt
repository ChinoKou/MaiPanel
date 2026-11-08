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

/** `statistics` 域 DTO 的 fixtures 解码。 */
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

    @Test
    fun detailedDecodesPeriodsTrendsAndDistributions() {
        val detailed: DetailedStatisticsDto = decode("detailed")

        assertEquals("2026-11-08T12:00:00.123456", detailed.generatedAt)
        assertEquals(2, detailed.periods.size)
        val period: DetailedPeriodDto = detailed.periods.first()
        assertEquals("all_time", period.key)
        assertEquals("2026-10-01T00:00:00", period.startTime)
        assertEquals("2026-11-08T12:00:00", period.endTime)
        assertEquals(43210L, period.summary.totalRequests)
        assertEquals(321.4567, period.summary.totalCost)
        assertEquals(0.2495, period.summary.cacheHitRate)
        assertEquals(98765L, period.summary.totalMessages)
        assertEquals(0.1241, period.summary.costPerHour)
        assertEquals(12399.5, period.summary.tokensPerHour)

        val chatModel: DetailedBreakdownDto = period.models.first()
        assertEquals("deepseek-chat", chatModel.name)
        assertEquals(false, chatModel.isEmbedding)
        assertEquals(1.2, chatModel.avgCallsPerReply)
        val embeddingModel: DetailedBreakdownDto = period.models.last()
        assertEquals(true, embeddingModel.isEmbedding)
        assertNull(embeddingModel.avgCallsPerReply)
        assertNull(embeddingModel.avgTokensPerReply)
        assertEquals("示例群聊", period.chats.single().name)
        assertEquals(65432L, period.chats.single().messageCount)
        assertEquals(
            12000000.0,
            period.distributions.ownerTokens
                .single()
                .value,
        )
        assertEquals(
            "示例用户",
            period.distributions.ownerTokens
                .single()
                .name,
        )
        assertEquals(
            65432.0,
            period.distributions.chatMessages
                .single()
                .value,
        )
        assertEquals(
            180.25,
            period.distributions.chatCosts
                .single()
                .value,
        )

        val nextPeriod: DetailedPeriodDto = detailed.periods.last()
        assertNull(nextPeriod.summary.cacheHitRate, "null 命中率按缺省处理")
        assertTrue(nextPeriod.models.isEmpty())
        assertTrue(nextPeriod.distributions.ownerTokens.isEmpty())

        val trend: DetailedTrendDto = detailed.trends.getValue("24h")
        assertEquals(listOf("2026-11-08T10:00:00", "2026-11-08T11:00:00"), trend.timeLabels)
        assertEquals(listOf(0.4, 0.5), trend.totalCostData)
        assertEquals(listOf(0.3, 0.4), trend.costByModel.getValue("deepseek-chat"))
        assertEquals(listOf(12L, 15L), trend.messageByChat.getValue("示例群聊"))

        val metric: DetailedMetricDto = detailed.metrics.getValue("24h")
        assertEquals(listOf(0.4, 0.5), metric.costPerHour)
        assertEquals(listOf(0.33, 0.35), metric.costPer100Messages)
    }

    @Test
    fun detailedMissingFieldsUseDefaults() {
        val detailed: DetailedStatisticsDto =
            ContractJson.decodeFromString("""{"generated_at":"2026-11-08T12:00:00"}""")

        assertEquals("2026-11-08T12:00:00", detailed.generatedAt)
        assertTrue(detailed.periods.isEmpty())
        assertTrue(detailed.trends.isEmpty())
        assertTrue(detailed.metrics.isEmpty())
        assertEquals(0L, DetailedPeriodSummaryDto().totalRequests)
    }

    @Test
    fun modelsEndpointReturnsBareArray() {
        val models: List<ModelStatDto> = decode("models")

        assertEquals(2, models.size)
        assertEquals("deepseek-chat", models.first().modelName)
        assertEquals(900L, models.first().requestCount)
        assertNull(models.last().cacheHitRate)
    }

    @Test
    fun summaryDecodesReusedSummaryShape() {
        val summary: DashboardSummaryDto = decode("summary")

        assertEquals(1280L, summary.totalRequests)
        assertEquals(0.2126, summary.cacheHitRate)
        assertNull(summary.chatCacheHitRate)
        assertEquals(86400.0, summary.onlineSeconds)
        assertEquals(41152.25, summary.tokensPerHour)
    }

    @Test
    fun taskUsageDecodesModelsAndFailureRate() {
        val usage: TaskUsageDto = decode("task-usage")

        assertEquals("replyer", usage.taskName)
        assertEquals(24, usage.hours)
        assertEquals(42L, usage.requestCount)
        assertEquals(2, usage.models.size)
        val first: TaskUsageModelDto = usage.models.first()
        assertEquals("回复模型", first.modelName)
        assertEquals("deepseek-chat", first.modelIdentifier)
        assertEquals("DeepSeek", first.providerName)
        assertEquals(30L, first.requestCount)
        assertEquals(3L, first.failureCount)
        assertEquals(1.25, first.avgDurationSeconds)
        assertEquals(0.1, first.failureRate)
        assertNull(usage.models.last().avgDurationSeconds, "没有成功调用时平均耗时为 null")
    }

    @Test
    fun taskUsageMissingModelsUseDefaults() {
        val usage: TaskUsageDto = ContractJson.decodeFromString("""{"task_name":"planner"}""")

        assertEquals("planner", usage.taskName)
        assertEquals(0, usage.hours)
        assertEquals(0L, usage.requestCount)
        assertTrue(usage.models.isEmpty())
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("statistics", name))
}
