package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆域「检索调优」的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照 `memory.md` 第 15 节）。
 *
 * 方法、路径与端点索引逐字相同；返回值全部属于 `ApiResult` 家族，全部方法需要鉴权。
 * 全部端点经内核的调优管理组件透传：业务与环境失败是 HTTP 200 加 `success:false`，不抛 HTTP 错误码，
 * 字段校验失败仍是 422。任务、轮次与应用前快照只存在内核进程内存里，服务端重启即清空。
 */
public interface MemoryTuningApi {
    /**
     * 当前生效的检索参数、可持久化版本与等价 TOML 片段（`GET /api/webui/memory/retrieval_tuning/profile`）。
     *
     * 参数已经服务端规范化：枚举回退默认、超范围数值夹取、权重归一化，读到的值不一定等于配置文件里的字面值。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/profile")
    public suspend fun profile(): ApiResult<MemoryTuningProfileResponseDto>

    /**
     * 手工热应用一份检索参数，并在应用前保存当前快照供回滚（`POST .../profile/apply`）。
     *
     * 热应用不写盘，重启后回到配置文件里的参数；失败时快照已被本次应用覆盖，回滚目标仍是上一次
     * 成功应用前的状态。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/retrieval_tuning/profile/apply")
    public suspend fun applyProfile(
        @Body request: MemoryTuningProfileApplyRequestDto,
    ): ApiResult<MemoryTuningApplyResponseDto>

    /** 导出当前参数（`GET .../profile/export`）；响应与 [profile] 同构，返回 JSON 而不是文件。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/profile/export")
    public suspend fun exportProfile(): ApiResult<MemoryTuningProfileResponseDto>

    /**
     * 回滚到最近一次应用之前保存的参数快照（`POST .../profile/rollback`）。
     *
     * 快照只有一份且只存内存；从未应用过时返回业务失败，回滚本身不消费快照，可重复回滚。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/retrieval_tuning/profile/rollback")
    public suspend fun rollbackProfile(): ApiResult<MemoryTuningRollbackResponseDto>

    /** 调优中心的运行设置（`GET /api/webui/memory/retrieval_tuning/settings`）；数值已按硬编码上下限夹取。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/settings")
    public suspend fun settings(): ApiResult<MemoryTuningSettingsResponseDto>

    /**
     * 调优任务列表，按创建时间从新到旧（`GET .../tasks`）。
     *
     * 没有分页参数，只能配 [limit]（1–200，缺省 50）取最新若干条；任务只存内存，服务端重启后为空。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/tasks")
    public suspend fun tasks(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryTuningTaskListResponseDto>

    /**
     * 创建一次检索参数自动调优任务（`POST .../tasks`）。
     *
     * 重操作：采样加每轮真实检索评估，耗时按档位与轮数线性增长；队列上限默认 8，且与记忆导入互斥。
     * 返回的摘要状态通常是 queued。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/retrieval_tuning/tasks")
    public suspend fun createTask(
        @Body request: MemoryTuningTaskCreateRequestDto,
    ): ApiResult<MemoryTuningTaskResponseDto>

    /**
     * 单个调优任务详情（`GET .../tasks/{task_id}`）。
     *
     * [includeRounds] 为 true 时附全量轮次，大任务响应可能很大，常规轮询不要开启。任务不存在时是
     * 200 加业务失败与 `task:null`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/tasks/{task_id}")
    public suspend fun task(
        @Path("task_id") taskId: String,
        @Query("include_rounds") includeRounds: Boolean? = null,
    ): ApiResult<MemoryTuningTaskDetailResponseDto>

    /**
     * 应用某任务产出的最优参数（`POST .../tasks/{task_id}/apply-best`）。
     *
     * `persist=true` 会把当前运行时配置整体写回配置文件，失败时带 `persist_error`；`validate=true`
     * 时未通过 holdout 验证的任务会被拒，强制应用要显式传 false。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/retrieval_tuning/tasks/{task_id}/apply-best")
    public suspend fun applyBest(
        @Path("task_id") taskId: String,
        @Body request: MemoryTuningApplyBestRequestDto,
    ): ApiResult<MemoryTuningApplyResponseDto>

    /**
     * 取消调优任务（`POST .../tasks/{task_id}/cancel`）。
     *
     * 排队中立即变为已取消，运行中置 `cancel_requested` 由内核异步停下；对已终态的任务是幂等
     * 空操作，仍返回最新摘要。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/retrieval_tuning/tasks/{task_id}/cancel")
    public suspend fun cancelTask(
        @Path("task_id") taskId: String,
    ): ApiResult<MemoryTuningTaskResponseDto>

    /**
     * 取任务的落盘对比报告正文（`GET .../tasks/{task_id}/report`）。
     *
     * [format] 取 `md` 或 `json`，其它值由服务端回退 `md`；报告在任务完成时写盘，任务存在但尚未
     * 落盘时是 `success:true` 加空 `content`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/tasks/{task_id}/report")
    public suspend fun report(
        @Path("task_id") taskId: String,
        @Query("format") format: String? = null,
    ): ApiResult<MemoryTuningReportResponseDto>

    /**
     * 调优任务的轮次明细分页（`GET .../tasks/{task_id}/rounds`）。
     *
     * [offset] 从 0 起，[limit] 取 1–200；任务运行时轮次继续追加，分页期间 `total` 可能变大。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/retrieval_tuning/tasks/{task_id}/rounds")
    public suspend fun rounds(
        @Path("task_id") taskId: String,
        @Query("offset") offset: Int? = null,
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryTuningRoundsResponseDto>
}
