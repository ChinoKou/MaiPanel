package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorBuildProgressDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeConfigResponseDto
import io.github.chinokou.maipanel.core.contract.statistics.TaskUsageDto
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelStatusRepository
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.TaskUsageSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.VectorProgressSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.expressionProgressSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.memoryProgressSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.taskUsageSummary

/**
 * 任务用量与向量构建进度的只读读取（docs/ARCHITECTURE.md §7.1 的统计、语料与记忆三行）。
 *
 * 读取失败显示未知，不推断为完成；两路向量进度分别读取，任何一路失败不影响另一路。
 */
internal class ModelStatusViewModel(
    private val repository: ModelStatusRepository,
) {
    /**
     * 读取指定任务的最近 24 小时用量。
     *
     * @param taskNames 需要读取用量的任务名。
     * @param includeEmbedding 是否同时读取表达库与记忆库两路向量构建进度。
     */
    suspend fun load(
        taskNames: List<String>,
        includeEmbedding: Boolean,
    ): ModelStatusUiState {
        var state: ModelStatusUiState = ModelStatusUiState()
        taskNames.distinct().forEach { taskName ->
            when (val result: ApiResult<TaskUsageDto> = repository.taskUsage(taskName)) {
                is ApiResult.Success -> {
                    state = state.copy(usages = state.usages + (taskName to usageUi(taskUsageSummary(result.value))))
                }

                is ApiResult.Failure -> {
                    // 没有用量的任务与读取失败在界面上都显示未知，不伪装成 0。
                }
            }
        }
        if (!includeEmbedding) {
            return state
        }
        when (val result: ApiResult<ExpressionVectorBuildProgressDto> = repository.expressionProgress()) {
            is ApiResult.Success -> {
                state = state.copy(expression = progressUi(expressionProgressSummary(result.value)))
            }

            is ApiResult.Failure -> {
                state = state.copy(expressionFailed = true)
            }
        }
        when (val result: ApiResult<MemoryRuntimeConfigResponseDto> = repository.memoryRuntime()) {
            is ApiResult.Success -> {
                if (result.value.success) {
                    state = state.copy(memory = progressUi(memoryProgressSummary(result.value)))
                } else {
                    state = state.copy(memoryFailed = true)
                }
            }

            is ApiResult.Failure -> {
                state = state.copy(memoryFailed = true)
            }
        }
        return state
    }
}

/** 向量进度转界面摘要。 */
internal fun progressUi(summary: VectorProgressSummary): VectorProgressUi =
    VectorProgressUi(
        status = summary.status,
        completed = summary.completed,
        total = summary.total,
        percent = summary.percent,
    )

/** 任务用量转界面摘要。 */
internal fun usageUi(summary: TaskUsageSummary): TaskUsageUi =
    TaskUsageUi(
        taskName = summary.taskName,
        requestCount = summary.requestCount,
        models =
            summary.models.map { model ->
                TaskUsageModelUi(
                    modelName = model.modelName,
                    modelIdentifier = model.modelIdentifier,
                    providerName = model.providerName,
                    requestCount = model.requestCount,
                    failureCount = model.failureCount,
                    avgDurationSeconds = model.avgDurationSeconds,
                    failureRate = model.failureRate,
                )
            },
    )
