package io.github.chinokou.maipanel.core.contract.statistics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `GET /api/webui/statistics/dashboard` 的响应（契约快照 `statistics.md` 的 DashboardData）。
 *
 * 字段缺失按缺省处理，未知字段忽略；缺失与非法取值不抛异常，界面按空数据或未知状态显示。
 * 数量与 Token 使用 `Long`，费用、比率与时长使用 `Double`，时间标签保留服务端原文。
 */
@Serializable
public data class DashboardDto(
    @SerialName("summary") public val summary: DashboardSummaryDto = DashboardSummaryDto(),
    @SerialName("model_stats") public val modelStats: List<ModelStatDto> = emptyList(),
    @SerialName("hourly_data") public val hourlyData: List<TimeSeriesPointDto> = emptyList(),
    @SerialName("daily_data") public val dailyData: List<TimeSeriesPointDto> = emptyList(),
    @SerialName("recent_activity") public val recentActivity: List<RecentActivityDto> = emptyList(),
)

/** 汇总数据（契约快照 `statistics.md` 的 summary）。 */
@Serializable
public data class DashboardSummaryDto(
    @SerialName("total_requests") public val totalRequests: Long = 0,
    @SerialName("total_cost") public val totalCost: Double = 0.0,
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
    @SerialName("cache_hit_rate") public val cacheHitRate: Double? = null,
    @SerialName("chat_cache_hit_tokens") public val chatCacheHitTokens: Long = 0,
    @SerialName("chat_cache_miss_tokens") public val chatCacheMissTokens: Long = 0,
    @SerialName("chat_cache_hit_rate") public val chatCacheHitRate: Double? = null,
    @SerialName("online_time") public val onlineSeconds: Double = 0.0,
    @SerialName("total_messages") public val totalMessages: Long = 0,
    @SerialName("total_replies") public val totalReplies: Long = 0,
    @SerialName("avg_response_time") public val avgResponseTimeSeconds: Double = 0.0,
    @SerialName("cost_per_hour") public val costPerHour: Double = 0.0,
    @SerialName("tokens_per_hour") public val tokensPerHour: Double = 0.0,
)

/** 按模型聚合的一项（契约快照的 model_stats 元素）。 */
@Serializable
public data class ModelStatDto(
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("request_count") public val requestCount: Long = 0,
    @SerialName("total_cost") public val totalCost: Double = 0.0,
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
    @SerialName("cache_hit_rate") public val cacheHitRate: Double? = null,
    @SerialName("avg_response_time") public val avgResponseTimeSeconds: Double = 0.0,
)

/** 小时或日粒度的时间序列点（契约快照的 TimeSeriesData）。 */
@Serializable
public data class TimeSeriesPointDto(
    @SerialName("timestamp") public val label: String = "",
    @SerialName("online_seconds") public val onlineSeconds: Double = 0.0,
    @SerialName("requests") public val requests: Long = 0,
    @SerialName("cost") public val cost: Double = 0.0,
    @SerialName("tokens") public val tokens: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
)

/** 最近一次模型调用的原始记录（契约快照的 recent_activity 元素）。 */
@Serializable
public data class RecentActivityDto(
    @SerialName("timestamp") public val timestamp: String = "",
    @SerialName("model") public val model: String = "",
    @SerialName("request_type") public val requestType: String = "",
    @SerialName("tokens") public val tokens: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
    @SerialName("cost") public val cost: Double = 0.0,
    @SerialName("time_cost") public val timeCostSeconds: Double = 0.0,
    @SerialName("status") public val status: String? = null,
)
