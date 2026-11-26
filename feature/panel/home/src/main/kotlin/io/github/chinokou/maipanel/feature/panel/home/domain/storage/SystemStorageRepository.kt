package io.github.chinokou.maipanel.feature.panel.home.domain.storage

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.system.LocalCacheStatsDto
import io.github.chinokou.maipanel.core.contract.system.SystemApi
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController

/**
 * 服务端存储的领域入口（docs/ARCHITECTURE.md §7.1 的系统行）。
 *
 * 经当前会话调用 `SystemApi.localCache`，把 DTO 映射为领域模型；`ApiResult` 原样传递。
 */
internal class SystemStorageRepository(
    private val sessionController: SessionController,
) {
    /** 读取本地存储概览。 */
    suspend fun storage(): ApiResult<ServerStorage> =
        activeSession().api(SystemApi::class).localCache().map { dto: LocalCacheStatsDto -> dto.toDomain() }

    private fun activeSession(): BackendSession =
        sessionController.activeSession.value
            ?: throw IllegalStateException("存储卡片要求存在活动会话：${sessionController.state.value}")
}
