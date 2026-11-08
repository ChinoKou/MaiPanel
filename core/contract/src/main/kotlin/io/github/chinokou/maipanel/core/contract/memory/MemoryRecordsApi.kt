package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆域「记录搜索与事实账本」「来源管理」的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族。全部方法需要鉴权。
 * 本族大量写操作失败时返回 HTTP 200 加 `success:false`，以业务失败呈现，调用方按 `ApiResult.Failure` 处理。
 * 列表端点没有游标与 offset，只有 `limit`；取值范围见 [MemoryRecordPages]。
 */
public interface MemoryRecordsApi {
    /**
     * 按归属对象列事实账本（`GET /api/webui/memory/facts`）。
     *
     * [scopeType] 取 `person` 或 `chat`，缺省由服务端按 `person` 处理；[statuses] 是逗号分隔的状态，
     * 缺省只查 `active`。[scopeId] 必填。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/facts")
    public suspend fun factClaims(
        @Query("scope_id") scopeId: String,
        @Query("scope_type") scopeType: String?,
        @Query("statuses") statuses: String?,
        @Query("limit") limit: Int?,
    ): ApiResult<FactListResponseDto>

    /**
     * 新建一条事实 claim（`POST /api/webui/memory/facts`）。
     *
     * 同一 `conflict_group` 内按 `cardinality` 处理冲突；人物归属的 claim 会顺带排一次画像刷新。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/facts")
    public suspend fun createFactClaim(
        @Body request: FactCreateRequestDto,
    ): ApiResult<FactClaimMutationResponseDto>

    /** 读单条事实 claim（`GET /api/webui/memory/facts/{claim_id}`）；claim 不存在时是业务失败，不是 404。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/facts/{claim_id}")
    public suspend fun factClaim(
        @Path("claim_id") claimId: String,
    ): ApiResult<FactDetailResponseDto>

    /**
     * 修改一条事实 claim（`PATCH /api/webui/memory/facts/{claim_id}`）。
     *
     * 改动身份字段会走「旧 claim 退役加新建」，响应里 [FactUpdateResponseDto.replaced] 为 true 时，
     * 后续操作改用 [FactUpdateResponseDto.claim] 的 `claim_id`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/memory/facts/{claim_id}")
    public suspend fun updateFactClaim(
        @Path("claim_id") claimId: String,
        @Body request: FactUpdateRequestDto,
    ): ApiResult<FactUpdateResponseDto>

    /** 把已撤回或已被取代的 claim 恢复为有效（`POST /api/webui/memory/facts/{claim_id}/restore`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/facts/{claim_id}/restore")
    public suspend fun restoreFactClaim(
        @Path("claim_id") claimId: String,
        @Body request: FactAuditRequestDto,
    ): ApiResult<FactClaimMutationResponseDto>

    /** 把 claim 标记为已撤回（`POST /api/webui/memory/facts/{claim_id}/retract`）；行仍在账本里，可用恢复撤回。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/facts/{claim_id}/retract")
    public suspend fun retractFactClaim(
        @Path("claim_id") claimId: String,
        @Body request: FactAuditRequestDto,
    ): ApiResult<FactClaimMutationResponseDto>

    /**
     * 聚合检索（`GET /api/webui/memory/query/aggregate`）。
     *
     * [query] 为空且没有时间范围时服务端直接返回空结果；本端点不写库，也没有记忆范围过滤。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/query/aggregate")
    public suspend fun aggregateQuery(
        @Query("query") query: String?,
        @Query("limit") limit: Int?,
        @Query("chat_id") chatId: String?,
        @Query("person_id") personId: String?,
        @Query("time_start") timeStart: Double?,
        @Query("time_end") timeEnd: Double?,
    ): ApiResult<MemoryAggregateResponseDto>

    /**
     * 在五类长期记忆记录上做关键词搜索（`GET /api/webui/memory/records/search`）。
     *
     * [types] 是逗号分隔的记录类型，空串表示五类全查；[includeInactive] 为 true 时包含非 active 的记录。
     * 每类各查 `limit` 条再合并截断，因此响应里的 `counts` 只统计进入 `items` 的记录数。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/records/search")
    public suspend fun searchRecords(
        @Query("query") query: String?,
        @Query("types") types: String?,
        @Query("limit") limit: Int?,
        @Query("include_inactive") includeInactive: Boolean?,
    ): ApiResult<MemoryRecordSearchResponseDto>

    /**
     * 取一条记录及其关联上下文（`GET /api/webui/memory/records/{record_type}/{record_id}`）。
     *
     * [recordType] 取 `paragraph`、`entity`、`relation`、`fact` 或 `episode`；`entity` 的 [recordId] 也接受实体名。
     * 可执行动作以响应里的 `available_actions` 为准。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/records/{record_type}/{record_id}")
    public suspend fun recordDetail(
        @Path("record_type") recordType: String,
        @Path("record_id") recordId: String,
        @Query("limit") limit: Int?,
    ): ApiResult<MemoryRecordDetailResponseDto>

    /**
     * 按聊天流取记忆变更时间线（`GET /api/webui/memory/timeline`）。
     *
     * [chatId] 必填；[types] 同时匹配 `event_type` 与 `category`，含 `all` 视为不过滤。
     * 时间范围倒置由服务端返回 400。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/timeline")
    public suspend fun timeline(
        @Query("chat_id") chatId: String,
        @Query("time_start") timeStart: Double?,
        @Query("time_end") timeEnd: Double?,
        @Query("types") types: String?,
        @Query("limit") limit: Int?,
    ): ApiResult<MemoryTimelineResponseDto>

    /** 列出全部记忆来源（`GET /api/webui/memory/sources`）；没有请求参数。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/sources")
    public suspend fun sources(): ApiResult<MemorySourceListResponseDto>

    /**
     * 批量删除多个来源下的全部记忆（`POST /api/webui/memory/sources/batch-delete`）。
     *
     * 空数组等于什么都不做，服务端按业务失败返回「未命中可删除内容」。删除不可逆，响应里的
     * `operation_id` 可用于回查删除操作。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/sources/batch-delete")
    public suspend fun deleteSources(
        @Body request: SourceBatchDeleteRequestDto,
    ): ApiResult<MemoryRecordDeleteResultDto>

    /** 删除单个来源下的全部记忆（`POST /api/webui/memory/sources/delete`）；来源标记要与来源列表完全一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/sources/delete")
    public suspend fun deleteSource(
        @Body request: SourceDeleteRequestDto,
    ): ApiResult<MemoryRecordDeleteResultDto>
}
