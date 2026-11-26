package io.github.chinokou.maipanel.feature.apps.modelmanager.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorBuildProgressDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeConfigResponseDto
import io.github.chinokou.maipanel.core.contract.statistics.StatisticsApi
import io.github.chinokou.maipanel.core.contract.statistics.TaskUsageDto
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import javax.inject.Inject

/**
 * 模型配置页的只读状态入口（docs/ARCHITECTURE.md §7.1 的统计、语料与记忆三行）。
 *
 * 任务用量、表达向量构建进度与记忆运行时配置都只读；失败原样返回，页面显示未知。
 */
internal class ModelStatusRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        /** 一个任务最近 24 小时的用量。 */
        suspend fun taskUsage(taskName: String): ApiResult<TaskUsageDto> =
            statisticsApi().taskUsage(taskName = taskName, hours = TASK_USAGE_HOURS)

        /** 表达库的向量构建进度。 */
        suspend fun expressionProgress(): ApiResult<ExpressionVectorBuildProgressDto> = corpusApi().expressionVectorBuildProgress()

        /** 记忆运行时配置；用于换算记忆库构建进度。 */
        suspend fun memoryRuntime(): ApiResult<MemoryRuntimeConfigResponseDto> = memoryApi().runtimeConfig()

        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: throw IllegalStateException("模型状态摘要要求存在活动会话：${sessionController.state.value}")

        private fun statisticsApi(): StatisticsApi = activeSession().api(StatisticsApi::class)

        private fun corpusApi(): CorpusApi = activeSession().api(CorpusApi::class)

        private fun memoryApi(): MemoryRuntimeApi = activeSession().api(MemoryRuntimeApi::class)

        private companion object {
            private const val TASK_USAGE_HOURS: Int = 24
        }
    }
