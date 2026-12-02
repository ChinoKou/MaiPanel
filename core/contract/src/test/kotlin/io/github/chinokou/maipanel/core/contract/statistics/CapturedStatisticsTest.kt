package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertTrue

class CapturedStatisticsTest {
    @Test
    fun dashboardDecodesRealResponse() {
        val dto = ContractJson.decodeFromString<DashboardDto>(Fixtures.read("statistics", "dashboard-real"))
        assertTrue(dto.summary.totalRequests > 0L, "真实流量后请求总数应大于 0")
        assertTrue(dto.summary.totalTokens > 0L, "真实流量后 token 总数应大于 0")
        assertTrue(dto.modelStats.isNotEmpty(), "真实流量后应包含模型维度统计")
        assertTrue(dto.recentActivity.isNotEmpty(), "真实流量后应包含最近调用记录")
        assertTrue(dto.hourlyData.isNotEmpty() || dto.dailyData.isNotEmpty(), "时间序列应包含统计桶")
    }
}
