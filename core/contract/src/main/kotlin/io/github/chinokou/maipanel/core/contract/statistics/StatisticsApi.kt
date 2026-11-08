package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 统计域的 Api 方法（docs/ARCHITECTURE.md §7.1 的统计行）。
 *
 * 方法、路径与端点索引逐字一致；返回值属于 `ApiResult` 家族。响应没有 `success` 信封。
 */
public interface StatisticsApi {
    /**
     * 实时仪表盘（`GET /api/webui/statistics/dashboard`）。
     *
     * [hours] 为回看小时数；首页固定使用 24、168、720。服务端按相同 [hours] 命中本地缓存，
     * 客户端不把重复请求当作重新统计。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/statistics/dashboard")
    public suspend fun dashboard(
        @Query("hours") hours: Int,
    ): ApiResult<DashboardDto>
}
