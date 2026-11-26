package io.github.chinokou.maipanel.feature.apps.modelmanager.domain

import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorBuildProgressDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeConfigResponseDto
import io.github.chinokou.maipanel.core.contract.statistics.TaskUsageDto
import io.github.chinokou.maipanel.core.contract.statistics.TaskUsageModelDto

/** 向量构建进度；总数与完成数来自服务端，不推断为完成。 */
public data class VectorProgressSummary(
    public val status: String,
    public val completed: Int,
    public val total: Int,
    public val percent: Double,
)

/** 任务用量中的一项模型统计。 */
public data class TaskUsageModelSummary(
    public val modelName: String,
    public val modelIdentifier: String = "",
    public val providerName: String,
    public val requestCount: Long,
    public val failureCount: Long,
    public val avgDurationSeconds: Double?,
    public val failureRate: Double,
)

/** 一个任务最近 24 小时的用量。 */
public data class TaskUsageSummary(
    public val taskName: String,
    public val requestCount: Long,
    public val models: List<TaskUsageModelSummary> = emptyList(),
)

/** 一个任务当前分配的模型摘要（运行时摘要）。 */
public data class TaskRuntimeModelSummary(
    public val modelName: String,
    public val modelIdentifier: String,
    public val providerName: String,
    public val modelType: String,
)

/** 表达库的构建进度。 */
public fun expressionProgressSummary(dto: ExpressionVectorBuildProgressDto): VectorProgressSummary =
    VectorProgressSummary(
        status = dto.status,
        completed = dto.completed,
        total = dto.total,
        percent = dto.percent,
    )

/**
 * 记忆库的构建进度。
 *
 * 完成数取已完成的分段，总数是待处理、进行中、失败与已完成之和；总数为 0 时视为已全部完成。
 * 读取失败时调用方显示未知，不调用本函数。
 */
public fun memoryProgressSummary(dto: MemoryRuntimeConfigResponseDto): VectorProgressSummary {
    val pending: Int = dto.paragraphVectorBackfillPending
    val running: Int = dto.paragraphVectorBackfillRunning
    val failed: Int = dto.paragraphVectorBackfillFailed
    val done: Int = dto.paragraphVectorBackfillDone
    val total: Int = pending + running + failed + done
    val status: String =
        when {
            running > 0 -> STATUS_RUNNING
            failed > 0 -> STATUS_FAILED
            pending > 0 -> STATUS_PENDING
            else -> STATUS_COMPLETED
        }
    val percent: Double = if (total == 0) 100.0 else (done.toDouble() / total) * 100.0
    return VectorProgressSummary(status = status, completed = done, total = total, percent = percent)
}

/** 把任务用量 DTO 映射为摘要。 */
public fun taskUsageSummary(dto: TaskUsageDto): TaskUsageSummary =
    TaskUsageSummary(
        taskName = dto.taskName,
        requestCount = dto.requestCount,
        models = dto.models.map(::taskUsageModelSummary),
    )

private fun taskUsageModelSummary(dto: TaskUsageModelDto): TaskUsageModelSummary =
    TaskUsageModelSummary(
        modelName = dto.modelName,
        modelIdentifier = dto.modelIdentifier,
        providerName = dto.providerName,
        requestCount = dto.requestCount,
        failureCount = dto.failureCount,
        avgDurationSeconds = dto.avgDurationSeconds,
        failureRate = dto.failureRate,
    )

/** 记忆库构建的进行中状态。 */
public const val STATUS_RUNNING: String = "running"

/** 记忆库构建的失败状态。 */
public const val STATUS_FAILED: String = "failed"

/** 记忆库构建的等待状态。 */
public const val STATUS_PENDING: String = "pending"

/** 记忆库构建的完成状态。 */
public const val STATUS_COMPLETED: String = "completed"
