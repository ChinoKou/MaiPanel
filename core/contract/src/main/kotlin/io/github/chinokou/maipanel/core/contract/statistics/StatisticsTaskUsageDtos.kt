package io.github.chinokou.maipanel.core.contract.statistics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `GET /api/webui/statistics/task-usage` 的响应（契约快照 `statistics.md` 的 task-usage）。
 *
 * [requestCount] 是各模型请求数的合计；[models] 按请求量降序、同名次按模型名排序，无数据时为空数组。
 */
@Serializable
public data class TaskUsageDto(
    @SerialName("task_name") public val taskName: String = "",
    @SerialName("hours") public val hours: Int = 0,
    @SerialName("request_count") public val requestCount: Long = 0,
    @SerialName("models") public val models: List<TaskUsageModelDto> = emptyList(),
)

/**
 * 一个模型在任务下的调用统计（契约快照的 task-usage.models 元素）。
 *
 * [requestCount] 含失败尝试；[avgDurationSeconds] 只统计成功调用，没有成功调用时为 null；
 * [failureRate] 等于失败数除以请求数。
 */
@Serializable
public data class TaskUsageModelDto(
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("model_identifier") public val modelIdentifier: String = "",
    @SerialName("provider_name") public val providerName: String = "",
    @SerialName("request_count") public val requestCount: Long = 0,
    @SerialName("failure_count") public val failureCount: Long = 0,
    @SerialName("avg_duration") public val avgDurationSeconds: Double? = null,
    @SerialName("failure_rate") public val failureRate: Double = 0.0,
)
