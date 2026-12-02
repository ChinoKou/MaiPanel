package io.github.chinokou.maipanel.feature.panel.home.domain.statistics

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 统计仓库的请求、去重与失败分支。 */
class StatisticsRepositoryTest {
    @Test
    fun dashboardUsesTheRequestedRange() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/statistics/dashboard") {
                    FakeResponse(body = Fixtures.read("statistics", "dashboard-normal"))
                }
                val repository = newRepository(environment)

                val result: ApiResult<StatisticsDashboard> = repository.dashboard(StatisticsRange.Last7Days)

                val dashboard: StatisticsDashboard = requireSuccess(result)
                assertEquals(1280L, dashboard.summary.totalRequests)
                assertEquals(2, dashboard.modelStats.size)
                assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), dashboard.hourly.first().time)
                val dashboardRequests: List<mockwebserver3.RecordedRequest> =
                    environment.server.requests().filter { request ->
                        request.url.encodedPath == "/api/webui/statistics/dashboard"
                    }
                assertEquals(1, dashboardRequests.size)
                assertEquals("168", dashboardRequests.single().url.queryParameter("hours"))
            } finally {
                environment.close()
            }
        }

    @Test
    fun concurrentCallsShareOneRequest() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/statistics/dashboard") {
                    FakeResponse(body = Fixtures.read("statistics", "dashboard-normal"))
                }
                val repository = newRepository(environment)

                val first = async { repository.dashboard(StatisticsRange.Last24Hours) }
                val second = async { repository.dashboard(StatisticsRange.Last24Hours) }
                first.await()
                second.await()

                val requests: Int =
                    environment.server.requests().count { request ->
                        request.url.encodedPath == "/api/webui/statistics/dashboard"
                    }
                assertEquals(1, requests, "同会话同范围的并发调用只发一次请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun cachedResultIsReusedWithinTheTtl() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/statistics/dashboard") {
                    FakeResponse(body = Fixtures.read("statistics", "dashboard-normal"))
                }
                val clock = FakeMonotonicClock(Duration.ZERO)
                val repository = newRepository(environment, clock)

                repository.dashboard(StatisticsRange.Last24Hours)
                clock.advance(Duration.ofSeconds(5))
                repository.dashboard(StatisticsRange.Last24Hours)

                val requests: Int =
                    environment.server.requests().count { request ->
                        request.url.encodedPath == "/api/webui/statistics/dashboard"
                    }
                assertEquals(1, requests, "缓存有效期内不重复请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun serverFailureIsReturnedWithoutCache() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/statistics/dashboard") {
                    FakeResponse(status = 500, body = """{"detail": "获取统计数据失败: 数据库不可用"}""")
                }
                val repository = newRepository(environment)

                val first: ApiResult<StatisticsDashboard> = repository.dashboard(StatisticsRange.Last24Hours)
                val second: ApiResult<StatisticsDashboard> = repository.dashboard(StatisticsRange.Last24Hours)

                assertTrue(first is ApiResult.Failure, "500 应返回失败：$first")
                assertTrue(second is ApiResult.Failure, "失败结果不缓存，重试应重新请求并返回失败：$second")
                val requests: Int =
                    environment.server.requests().count { request ->
                        request.url.encodedPath == "/api/webui/statistics/dashboard"
                    }
                assertEquals(2, requests, "失败结果不缓存，两次调用各发一次请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun dashboardReplaysCapturedRealResponse() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/statistics/dashboard") {
                    FakeResponse(body = Fixtures.read("statistics", "dashboard-real"))
                }
                val repository = newRepository(environment)

                val dashboard: StatisticsDashboard = requireSuccess(repository.dashboard(StatisticsRange.Last24Hours))
                assertTrue(dashboard.summary.onlineSeconds >= 0.0)
                assertTrue(dashboard.hourly.isNotEmpty() || dashboard.daily.isNotEmpty(), "真实统计样本应包含时间序列")
            } finally {
                environment.close()
            }
        }

    private suspend fun connectedEnvironment(): TestSessionEnvironment {
        val environment = TestSessionEnvironment()
        environment.routeHandshake()
        environment.seedProfile(accessToken = Secret.of("token-1"))
        environment.controller.connect()
        return environment
    }

    private fun newRepository(
        environment: TestSessionEnvironment,
        clock: FakeMonotonicClock = FakeMonotonicClock(Duration.ZERO),
    ): StatisticsRepository = StatisticsRepository(sessionController = environment.controller, clock = clock)

    private fun requireSuccess(result: ApiResult<StatisticsDashboard>): StatisticsDashboard =
        when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("请求应成功：${result.error}")
        }
}
