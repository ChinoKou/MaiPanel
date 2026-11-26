package io.github.chinokou.maipanel.feature.panel.home.domain.statistics

import io.github.chinokou.maipanel.core.contract.statistics.DashboardDto
import io.github.chinokou.maipanel.core.contract.statistics.DashboardSummaryDto
import io.github.chinokou.maipanel.core.contract.statistics.ModelStatDto
import io.github.chinokou.maipanel.core.contract.statistics.RecentActivityDto
import io.github.chinokou.maipanel.core.contract.statistics.TimeSeriesPointDto
import io.github.chinokou.maipanel.core.contract.statistics.localDateTime
import java.time.LocalDateTime

/** 首页统计范围（docs/ARCHITECTURE.md §7.1 的统计行）。 */
internal enum class StatisticsRange(
    val hours: Int,
) {
    /** 最近 24 小时。 */
    Last24Hours(24),

    /** 最近 7 天。 */
    Last7Days(168),

    /** 最近 30 天。 */
    Last30Days(720),
}

/** 一张统计卡需要的仪表盘数据。 */
internal data class StatisticsDashboard(
    val summary: StatisticsSummary,
    val modelStats: List<ModelStat>,
    val hourly: List<TimeSeriesPoint>,
    val daily: List<TimeSeriesPoint>,
    val recentActivity: List<RecentActivity>,
)

/** 汇总数据。 */
internal data class StatisticsSummary(
    val totalRequests: Long,
    val totalCost: Double,
    val totalTokens: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheHitTokens: Long,
    val cacheMissTokens: Long,
    val cacheHitRate: Double?,
    val chatCacheHitTokens: Long,
    val chatCacheMissTokens: Long,
    val chatCacheHitRate: Double?,
    val onlineSeconds: Double,
    val totalMessages: Long,
    val totalReplies: Long,
    val avgResponseTimeSeconds: Double,
    val costPerHour: Double,
    val tokensPerHour: Double,
)

/** 按模型聚合的一项。 */
internal data class ModelStat(
    val modelName: String,
    val requestCount: Long,
    val totalCost: Double,
    val totalTokens: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheHitTokens: Long,
    val cacheMissTokens: Long,
    val cacheHitRate: Double?,
    val avgResponseTimeSeconds: Double,
)

/** 小时或日粒度的时间序列点；[label] 保留服务端原文，[time] 是解析出的时间。 */
internal data class TimeSeriesPoint(
    val label: String,
    val time: LocalDateTime?,
    val onlineSeconds: Double,
    val requests: Long,
    val cost: Double,
    val tokens: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheHitTokens: Long,
    val cacheMissTokens: Long,
)

/** 最近一次模型调用。 */
internal data class RecentActivity(
    val timestamp: LocalDateTime?,
    val model: String,
    val requestType: String,
    val tokens: Long,
    val cost: Double,
    val timeCostSeconds: Double,
)

internal fun DashboardDto.toDomain(): StatisticsDashboard =
    StatisticsDashboard(
        summary = summary.toDomain(),
        modelStats = modelStats.map { stat -> stat.toDomain() },
        hourly = hourlyData.map { point -> point.toDomain() },
        daily = dailyData.map { point -> point.toDomain() },
        recentActivity = recentActivity.map { activity -> activity.toDomain() },
    )

private fun DashboardSummaryDto.toDomain(): StatisticsSummary =
    StatisticsSummary(
        totalRequests = totalRequests,
        totalCost = totalCost,
        totalTokens = totalTokens,
        inputTokens = inputTokens,
        outputTokens = outputTokens,
        cacheHitTokens = cacheHitTokens,
        cacheMissTokens = cacheMissTokens,
        cacheHitRate = cacheHitRate,
        chatCacheHitTokens = chatCacheHitTokens,
        chatCacheMissTokens = chatCacheMissTokens,
        chatCacheHitRate = chatCacheHitRate,
        onlineSeconds = onlineSeconds,
        totalMessages = totalMessages,
        totalReplies = totalReplies,
        avgResponseTimeSeconds = avgResponseTimeSeconds,
        costPerHour = costPerHour,
        tokensPerHour = tokensPerHour,
    )

private fun ModelStatDto.toDomain(): ModelStat =
    ModelStat(
        modelName = modelName,
        requestCount = requestCount,
        totalCost = totalCost,
        totalTokens = totalTokens,
        inputTokens = inputTokens,
        outputTokens = outputTokens,
        cacheHitTokens = cacheHitTokens,
        cacheMissTokens = cacheMissTokens,
        cacheHitRate = cacheHitRate,
        avgResponseTimeSeconds = avgResponseTimeSeconds,
    )

private fun TimeSeriesPointDto.toDomain(): TimeSeriesPoint =
    TimeSeriesPoint(
        label = label,
        time = localDateTime(),
        onlineSeconds = onlineSeconds,
        requests = requests,
        cost = cost,
        tokens = tokens,
        inputTokens = inputTokens,
        outputTokens = outputTokens,
        cacheHitTokens = cacheHitTokens,
        cacheMissTokens = cacheMissTokens,
    )

private fun RecentActivityDto.toDomain(): RecentActivity =
    RecentActivity(
        timestamp = localDateTime(),
        model = model,
        requestType = requestType,
        tokens = tokens,
        cost = cost,
        timeCostSeconds = timeCostSeconds,
    )
