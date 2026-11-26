package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.system.IncompatiblePluginDto
import io.github.chinokou.maipanel.core.contract.system.NewsDto
import io.github.chinokou.maipanel.core.contract.system.NewsItemDto
import io.github.chinokou.maipanel.core.contract.system.SystemApi
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.contract.system.UpdateNoticeDto
import io.github.chinokou.maipanel.core.contract.system.publishedLocalDateTime
import io.github.chinokou.maipanel.core.contract.system.startLocalDateTime
import io.github.chinokou.maipanel.core.contract.system.updateStatusKind
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import java.time.Duration
import kotlin.math.roundToLong

/**
 * 首页卡片的领域入口（docs/ARCHITECTURE.md §7.1 的系统行）。
 *
 * 经当前会话调用 `SystemApi`，把 DTO 映射为领域模型；`ApiResult` 原样传递。首页只在 `Ready` 状态下显示，
 * 此时活动会话必然存在，不存在属于编程错误。
 */
internal class HomeRepository(
    private val sessionController: SessionController,
) {
    /** 读取实例状态。 */
    suspend fun instanceStatus(): ApiResult<InstanceStatus> = systemApi().status().map { dto -> dto.toDomain() }

    /** 读取公告列表；[force] 为 true 时跳过服务端缓存。 */
    suspend fun news(force: Boolean): ApiResult<List<NewsEntry>> =
        systemApi().news(force = force).map { dto: NewsDto -> dto.items.map { item -> item.toDomain() } }

    /** 读取更新提示；没有待展示的公告时为 null。 */
    suspend fun updateNotice(): ApiResult<UpdateNotice?> =
        systemApi().updateNotice(force = false).map { dto: UpdateNoticeDto ->
            if (dto.pending) dto.toDomain() else null
        }

    /** 确认更新提示；确认状态是服务端的全局状态。 */
    suspend fun acknowledgeUpdateNotice(): ApiResult<Unit> = systemApi().acknowledgeUpdateNotice().map { }

    private fun systemApi(): SystemApi = activeSession().api(SystemApi::class)

    private fun activeSession(): BackendSession =
        sessionController.activeSession.value
            ?: throw IllegalStateException("首页要求存在活动会话：${sessionController.state.value}")
}

internal fun SystemStatusDto.toDomain(): InstanceStatus =
    InstanceStatus(
        running = running,
        uptime = Duration.ofMillis((uptime * MILLIS_PER_SECOND).roundToLong()),
        version = version,
        startedAt = startLocalDateTime(),
    )

internal fun NewsItemDto.toDomain(): NewsEntry =
    NewsEntry(
        id = id,
        title = title,
        summary = summary,
        content = content,
        url = url,
        source = source,
        publishedAt = publishedLocalDateTime(),
        pinned = pinned,
    )

private fun UpdateNoticeDto.toDomain(): UpdateNotice =
    UpdateNotice(
        currentVersion = currentVersion,
        fromVersion = fromVersion,
        versions = versions,
        content = content,
        incompatiblePlugins = incompatiblePlugins.map { plugin -> plugin.toDomain() },
    )

private fun IncompatiblePluginDto.toDomain(): IncompatiblePlugin =
    IncompatiblePlugin(
        pluginId = pluginId,
        name = name,
        installedVersion = installedVersion,
        hostMinVersion = hostMinVersion,
        hostMaxVersion = hostMaxVersion,
        updateStatus = updateStatusKind(),
        updateVersion = updateVersion,
    )

private const val MILLIS_PER_SECOND: Double = 1_000.0
