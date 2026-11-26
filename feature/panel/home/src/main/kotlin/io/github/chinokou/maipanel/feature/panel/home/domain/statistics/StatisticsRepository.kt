package io.github.chinokou.maipanel.feature.panel.home.domain.statistics

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.contract.statistics.StatisticsApi
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration

/**
 * 首页统计数据的共享入口（docs/ARCHITECTURE.md §7.1 的统计行）。
 *
 * 全部统计卡按范围订阅同一份响应：同一会话与范围的并发调用复用同一个请求，成功结果在内存中短暂缓存。
 * 缓存与会话标识绑定，实例或会话切换后旧数据不再返回；调用方据此丢弃迟到结果。
 */
internal class StatisticsRepository(
    private val sessionController: SessionController,
    private val clock: MonotonicClock,
) {
    private val mutex: Mutex = Mutex()
    private val inFlight: MutableMap<RequestKey, Deferred<ApiResult<StatisticsDashboard>>> = mutableMapOf()
    private val cached: MutableMap<RequestKey, CachedDashboard> = mutableMapOf()

    /**
     * 读取一个范围的仪表盘数据。
     *
     * 相同会话与范围的并发调用共用一个请求；成功结果在缓存有效期内直接返回，失败结果不缓存，
     * 下一次调用重新请求。[force] 为 true 时跳过缓存读取，仍与进行中的请求共用结果。迟到的结果不会
     * 写入其他会话的缓存。
     */
    suspend fun dashboard(
        range: StatisticsRange,
        force: Boolean = false,
    ): ApiResult<StatisticsDashboard> {
        val session: BackendSession = activeSession()
        val key: RequestKey = RequestKey(sessionId = session.id.value, range = range)
        mutex.withLock {
            cached[key]?.let { entry ->
                if (!force && clock.elapsed() - entry.fetchedAt <= CACHE_TTL) {
                    return entry.result
                }
                cached.remove(key)
            }
        }
        return coroutineScope {
            val deferred: Deferred<ApiResult<StatisticsDashboard>> =
                mutex.withLock {
                    inFlight[key]
                        ?: async {
                            session.api(StatisticsApi::class).dashboard(hours = range.hours).map { dto -> dto.toDomain() }
                        }.also { created -> inFlight[key] = created }
                }
            try {
                val result: ApiResult<StatisticsDashboard> = deferred.await()
                if (result is ApiResult.Success) {
                    mutex.withLock {
                        if (sessionController.activeSession.value?.id == session.id) {
                            cached[key] = CachedDashboard(result = result, fetchedAt = clock.elapsed())
                        }
                    }
                }
                result
            } finally {
                mutex.withLock {
                    if (inFlight[key] === deferred) {
                        inFlight.remove(key)
                    }
                }
            }
        }
    }

    private fun activeSession(): BackendSession =
        sessionController.activeSession.value
            ?: throw IllegalStateException("统计卡片要求存在活动会话：${sessionController.state.value}")

    private data class RequestKey(
        val sessionId: String,
        val range: StatisticsRange,
    )

    private data class CachedDashboard(
        val result: ApiResult<StatisticsDashboard>,
        val fetchedAt: Duration,
    )

    private companion object {
        /** 内存缓存有效期；服务端自身缓存 20 分钟，这里只避免连续的卡片组合重复取数。 */
        private val CACHE_TTL: Duration = Duration.ofSeconds(30)
    }
}
