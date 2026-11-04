package io.github.chinokou.maipanel.feature.expert.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.network.raw.RawRequest
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController

/**
 * 专家模式的领域入口（docs/ARCHITECTURE.md §6.6 第 7 条、§7.4）。
 *
 * 原始请求经当前会话的同一套请求管线执行；页面只在会话就绪时显示，因此没有活动会话属于装配缺陷，
 * 就地抛出。
 */
internal class ExpertRepository(
    private val sessionController: SessionController,
) {
    /** 当前活动会话。 */
    fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("专家模式要求存在活动会话")

    /** 执行一次原始请求；`ApiResult` 原样返回。 */
    suspend fun execute(request: RawRequest): ApiResult<RawResponse> = activeSession().raw.execute(request)
}
