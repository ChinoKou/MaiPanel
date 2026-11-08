package io.github.chinokou.maipanel.core.contract.statistics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `GET /api/webui/statistics/detailed` 的响应（契约快照 `statistics.md` 的 DetailedStatisticsData）。
 *
 * [generatedAt] 是快照生成时刻，不是请求时刻；[periods] 固定 8 个时段，[trends] 的键固定为
 * `6h`、`12h`、`24h`、`48h`，[metrics] 的键固定为 `24h`、`7d`、`30d`。缺失与非法取值按空数据或
 * 缺省处理，不抛异常。
 */
@Serializable
public data class DetailedStatisticsDto(
    @SerialName("generated_at") public val generatedAt: String = "",
    @SerialName("periods") public val periods: List<DetailedPeriodDto> = emptyList(),
    @SerialName("trends") public val trends: Map<String, DetailedTrendDto> = emptyMap(),
    @SerialName("metrics") public val metrics: Map<String, DetailedMetricDto> = emptyMap(),
)

/** 一个统计时段（契约快照的 periods 元素）；[key] 取快照固定的 8 个时段之一。 */
@Serializable
public data class DetailedPeriodDto(
    @SerialName("key") public val key: String = "",
    @SerialName("start_time") public val startTime: String = "",
    @SerialName("end_time") public val endTime: String = "",
    @SerialName("summary") public val summary: DetailedPeriodSummaryDto = DetailedPeriodSummaryDto(),
    @SerialName("models") public val models: List<DetailedBreakdownDto> = emptyList(),
    @SerialName("modules") public val modules: List<DetailedBreakdownDto> = emptyList(),
    @SerialName("task_groups") public val taskGroups: List<DetailedBreakdownDto> = emptyList(),
    @SerialName("request_types") public val requestTypes: List<DetailedBreakdownDto> = emptyList(),
    @SerialName("chats") public val chats: List<DetailedChatCountDto> = emptyList(),
    @SerialName("distributions") public val distributions: DetailedDistributionsDto = DetailedDistributionsDto(),
)

/** 时段汇总（契约快照的 periods[].summary）；比率与时长单位见字段名。 */
@Serializable
public data class DetailedPeriodSummaryDto(
    @SerialName("online_time") public val onlineSeconds: Double = 0.0,
    @SerialName("total_messages") public val totalMessages: Long = 0,
    @SerialName("total_replies") public val totalReplies: Long = 0,
    @SerialName("total_requests") public val totalRequests: Long = 0,
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
    @SerialName("cache_hit_rate") public val cacheHitRate: Double? = null,
    @SerialName("total_cost") public val totalCost: Double = 0.0,
    @SerialName("cost_per_100_messages") public val costPer100Messages: Double = 0.0,
    @SerialName("cost_per_100_messages_excluding_replies") public val costPer100MessagesExcludingReplies: Double = 0.0,
    @SerialName("cost_per_100_replies") public val costPer100Replies: Double = 0.0,
    @SerialName("cost_per_hour") public val costPerHour: Double = 0.0,
    @SerialName("tokens_per_hour") public val tokensPerHour: Double = 0.0,
)

/**
 * 按模型、模块、任务组或请求类型聚合的一行（契约快照的 DetailedStatisticsBreakdown）。
 *
 * [isEmbedding] 为 true 的行是向量化调用，界面可以把它从成本排行里单独过滤。
 */
@Serializable
public data class DetailedBreakdownDto(
    @SerialName("name") public val name: String = "",
    @SerialName("is_embedding") public val isEmbedding: Boolean = false,
    @SerialName("request_count") public val requestCount: Long = 0,
    @SerialName("input_tokens") public val inputTokens: Long = 0,
    @SerialName("output_tokens") public val outputTokens: Long = 0,
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("cache_hit_tokens") public val cacheHitTokens: Long = 0,
    @SerialName("cache_miss_tokens") public val cacheMissTokens: Long = 0,
    @SerialName("cache_hit_rate") public val cacheHitRate: Double? = null,
    @SerialName("total_cost") public val totalCost: Double = 0.0,
    @SerialName("avg_time_cost") public val avgTimeCostSeconds: Double = 0.0,
    @SerialName("std_time_cost") public val stdTimeCostSeconds: Double = 0.0,
    @SerialName("avg_calls_per_reply") public val avgCallsPerReply: Double? = null,
    @SerialName("avg_tokens_per_reply") public val avgTokensPerReply: Double? = null,
    @SerialName("avg_tokens_per_call") public val avgTokensPerCall: Double? = null,
)

/** 一个聊天流的消息数（契约快照的 periods[].chats 元素）。 */
@Serializable
public data class DetailedChatCountDto(
    @SerialName("name") public val name: String = "",
    @SerialName("message_count") public val messageCount: Long = 0,
)

/** 饼图数据：11 组 `{name, value}` 列表（契约快照的 periods[].distributions）。 */
@Serializable
public data class DetailedDistributionsDto(
    @SerialName("owner_tokens") public val ownerTokens: List<DistributionSliceDto> = emptyList(),
    @SerialName("model_tokens") public val modelTokens: List<DistributionSliceDto> = emptyList(),
    @SerialName("module_tokens") public val moduleTokens: List<DistributionSliceDto> = emptyList(),
    @SerialName("request_type_tokens") public val requestTypeTokens: List<DistributionSliceDto> = emptyList(),
    @SerialName("chat_tokens") public val chatTokens: List<DistributionSliceDto> = emptyList(),
    @SerialName("owner_costs") public val ownerCosts: List<DistributionSliceDto> = emptyList(),
    @SerialName("model_costs") public val modelCosts: List<DistributionSliceDto> = emptyList(),
    @SerialName("module_costs") public val moduleCosts: List<DistributionSliceDto> = emptyList(),
    @SerialName("request_type_costs") public val requestTypeCosts: List<DistributionSliceDto> = emptyList(),
    @SerialName("chat_messages") public val chatMessages: List<DistributionSliceDto> = emptyList(),
    @SerialName("chat_costs") public val chatCosts: List<DistributionSliceDto> = emptyList(),
)

/** 饼图的一项（契约快照的 `{name, value}`）；份额与“其他”由领域层计算，DTO 不预计算。 */
@Serializable
public data class DistributionSliceDto(
    @SerialName("name") public val name: String = "",
    @SerialName("value") public val value: Double = 0.0,
)

/** 一个趋势窗口（契约快照的 trends 元素）；时间标签与各序列按下标对应。 */
@Serializable
public data class DetailedTrendDto(
    @SerialName("time_labels") public val timeLabels: List<String> = emptyList(),
    @SerialName("total_cost_data") public val totalCostData: List<Double> = emptyList(),
    @SerialName("cost_by_model") public val costByModel: Map<String, List<Double>> = emptyMap(),
    @SerialName("cost_by_module") public val costByModule: Map<String, List<Double>> = emptyMap(),
    @SerialName("message_by_chat") public val messageByChat: Map<String, List<Long>> = emptyMap(),
)

/** 一个指标窗口（契约快照的 metrics 元素）；时间标签与各序列按下标对应。 */
@Serializable
public data class DetailedMetricDto(
    @SerialName("time_labels") public val timeLabels: List<String> = emptyList(),
    @SerialName("cost_per_100_messages") public val costPer100Messages: List<Double> = emptyList(),
    @SerialName("cost_per_hour") public val costPerHour: List<Double> = emptyList(),
    @SerialName("tokens_per_hour") public val tokensPerHour: List<Double> = emptyList(),
    @SerialName("cost_per_100_replies") public val costPer100Replies: List<Double> = emptyList(),
)
