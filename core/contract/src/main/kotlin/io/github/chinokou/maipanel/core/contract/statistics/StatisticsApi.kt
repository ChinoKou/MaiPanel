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

    /**
     * 全量详细统计快照（`GET /api/webui/statistics/detailed`）。
     *
     * 快照与统计报告页来自同一次计算，最差 15 分钟更新一次；启动后首轮统计完成前服务端返回 503，
     * 调用方据此提示稍后再试。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/statistics/detailed")
    public suspend fun detailed(): ApiResult<DetailedStatisticsDto>

    /** 模型维度统计（`GET /api/webui/statistics/models`）；服务端按请求次数只取前 10 名。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/statistics/models")
    public suspend fun models(
        @Query("hours") hours: Int,
    ): ApiResult<List<ModelStatDto>>

    /**
     * 统计摘要（`GET /api/webui/statistics/summary`）。
     *
     * 响应与 [DashboardDto] 的 `summary` 同字段；服务端每次实时聚合，没有缓存。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/statistics/summary")
    public suspend fun summary(
        @Query("hours") hours: Int,
    ): ApiResult<DashboardSummaryDto>

    /**
     * 按任务名聚合的近期调用统计（`GET /api/webui/statistics/task-usage`）。
     *
     * [taskName] 为任务名，例如 `replyer`、`planner`；[hours] 的有效范围是 1 到 168，底层只保留最近
     * 7 天的分钟桶，无数据时 `models` 为空数组。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/statistics/task-usage")
    public suspend fun taskUsage(
        @Query("task_name") taskName: String,
        @Query("hours") hours: Int,
    ): ApiResult<TaskUsageDto>
}
