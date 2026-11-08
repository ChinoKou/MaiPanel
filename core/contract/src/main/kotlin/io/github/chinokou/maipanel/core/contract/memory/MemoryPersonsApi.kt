package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆域「人物画像」「反馈纠错」「模糊修正」的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族。全部方法需要鉴权。
 * 修改计划的两套路径（`corrections` 与 `fuzzy-modify`）是同一套实现，这里两套都声明，界面固定只用其中一套，
 * 避免同一个计划被两次预览创建成两条记录。
 */
public interface MemoryPersonsApi {
    /** 列出全部人物画像的最新快照（`GET /api/webui/memory/profiles`）；`profile_text` 是未截断的全文。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/profiles")
    public suspend fun profiles(
        @Query("limit") limit: Int?,
    ): ApiResult<MemoryProfileListResponseDto>

    /**
     * 写入或覆盖某个人物的手工画像文本（`POST /api/webui/memory/profiles/override`）。
     *
     * 空串文本表示覆盖成空文本；撤销覆盖用 [deleteProfileOverride]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/profiles/override")
    public suspend fun overrideProfile(
        @Body request: ProfileOverrideRequestDto,
    ): ApiResult<ProfileOverrideResponseDto>

    /**
     * 删除某个人物的手工画像覆盖（`DELETE /api/webui/memory/profiles/override/{person_id}`）。
     *
     * 本来没有覆盖时返回业务失败，界面不要按错误弹窗处理。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/profiles/override/{person_id}")
    public suspend fun deleteProfileOverride(
        @Path("person_id") personId: String,
    ): ApiResult<ProfileOverrideDeleteResponseDto>

    /**
     * 查询某个人物的画像（`GET /api/webui/memory/profiles/query`）。
     *
     * `person_id` 与 `person_keyword` 给一个即可；`platform` 与 `user_id` 齐全时会先反查 person_id。
     * [forceRefresh] 会调用模型重算画像，不要在列表轮询里使用。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/profiles/query")
    public suspend fun queryProfile(
        @Query("person_id") personId: String?,
        @Query("person_keyword") personKeyword: String?,
        @Query("platform") platform: String?,
        @Query("user_id") userId: String?,
        @Query("limit") limit: Int?,
        @Query("force_refresh") forceRefresh: Boolean?,
    ): ApiResult<ProfileQueryResponseDto>

    /** 在画像快照上做关键词过滤（`GET /api/webui/memory/profiles/search`）；只覆盖最近更新的 200 条快照。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/profiles/search")
    public suspend fun searchProfiles(
        @Query("person_id") personId: String?,
        @Query("person_keyword") personKeyword: String?,
        @Query("platform") platform: String?,
        @Query("user_id") userId: String?,
        @Query("limit") limit: Int?,
    ): ApiResult<ProfileSearchResponseDto>

    /** 读某个人物的别名体系（`GET /api/webui/memory/profiles/{person_id}/aliases`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/profiles/{person_id}/aliases")
    public suspend fun profileAliases(
        @Path("person_id") personId: String,
    ): ApiResult<ProfileAliasesResponseDto>

    /**
     * 整体替换某个人物的人工别名集合（`PUT /api/webui/memory/profiles/{person_id}/aliases`）。
     *
     * 覆盖式写入；空数组由服务端以 422 拒绝，要清空人工别名请用 [deleteProfileAliases]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/webui/memory/profiles/{person_id}/aliases")
    public suspend fun writeProfileAliases(
        @Path("person_id") personId: String,
        @Body request: ProfileAliasesWriteRequestDto,
    ): ApiResult<ProfileAliasesWriteResponseDto>

    /** 删除某个人物的人工别名覆盖（`DELETE /api/webui/memory/profiles/{person_id}/aliases`）；返回里带删除后的别名全貌。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/profiles/{person_id}/aliases")
    public suspend fun deleteProfileAliases(
        @Path("person_id") personId: String,
    ): ApiResult<ProfileAliasesDeleteResponseDto>

    /**
     * 读某个人物画像的证据清单（`GET /api/webui/memory/profiles/{person_id}/evidence`）。
     *
     * 每条证据带 `deletable` 与 `not_deletable_reason`，纠错入口可用它判断是否可用。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/profiles/{person_id}/evidence")
    public suspend fun profileEvidence(
        @Path("person_id") personId: String,
        @Query("limit") limit: Int?,
        @Query("force_refresh") forceRefresh: Boolean?,
    ): ApiResult<ProfileEvidenceResponseDto>

    /**
     * 把某条画像证据判定为错误（`POST /api/webui/memory/profiles/{person_id}/evidence/correct`）。
     *
     * 服务端删除对应的关系或段落，并默认立刻重算画像；`success` 只反映删除是否成功。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/profiles/{person_id}/evidence/correct")
    public suspend fun correctProfileEvidence(
        @Path("person_id") personId: String,
        @Body request: ProfileEvidenceCorrectRequestDto,
    ): ApiResult<ProfileEvidenceCorrectResponseDto>

    /**
     * 列出反馈纠错任务（`GET /api/webui/memory/feedback-corrections`）。
     *
     * [status] 与 [rollbackStatus] 是逗号分隔的过滤值，空串表示不过滤；[query] 匹配查询文本等内容。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/feedback-corrections")
    public suspend fun feedbackCorrections(
        @Query("limit") limit: Int?,
        @Query("status") status: String?,
        @Query("rollback_status") rollbackStatus: String?,
        @Query("query") query: String?,
    ): ApiResult<FeedbackCorrectionListResponseDto>

    /** 取单个反馈纠错任务的完整详情（`GET /api/webui/memory/feedback-corrections/{task_id}`）；任务不存在时是业务失败，不是 404。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/feedback-corrections/{task_id}")
    public suspend fun feedbackCorrection(
        @Path("task_id") taskId: Long,
    ): ApiResult<FeedbackCorrectionDetailResponseDto>

    /**
     * 回退一个已应用的反馈纠错任务（`POST /api/webui/memory/feedback-corrections/{task_id}/rollback`）。
     *
     * 恢复被遗忘的关系、撤销纠正写入并重新排队派生任务；已在回退中的任务会被拒绝。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/feedback-corrections/{task_id}/rollback")
    public suspend fun rollbackFeedbackCorrection(
        @Path("task_id") taskId: Long,
        @Body request: MemoryAuditRequestDto,
    ): ApiResult<FeedbackRollbackResponseDto>

    /**
     * 执行一个待确认的修改计划（`POST /api/webui/memory/corrections/execute`）。
     *
     * 计划状态必须是等待确认、失败或执行中；执行是破坏性的，回退只能在执行成功后做。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/corrections/execute")
    public suspend fun executeCorrection(
        @Body request: MemoryCorrectionExecuteRequestDto,
    ): ApiResult<MemoryCorrectionExecuteResponseDto>

    /** 列出修改计划（`GET /api/webui/memory/corrections/plans`）；[status] 与 [scope] 是逗号分隔的过滤值。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/corrections/plans")
    public suspend fun correctionPlans(
        @Query("limit") limit: Int?,
        @Query("status") status: String?,
        @Query("scope") scope: String?,
    ): ApiResult<MemoryCorrectionPlanListResponseDto>

    /** 取单个修改计划的完整记录（`GET /api/webui/memory/corrections/plans/{plan_id}`）；不存在时是业务失败，不是 404。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/corrections/plans/{plan_id}")
    public suspend fun correctionPlan(
        @Path("plan_id") planId: String,
    ): ApiResult<MemoryCorrectionPlanDetailResponseDto>

    /**
     * 回滚一个已执行的修改计划（`POST /api/webui/memory/corrections/plans/{plan_id}/rollback`）。
     *
     * 删除计划新增的段落与关系、恢复被取代的目标，并重新排队画像刷新；状态不是已执行时由服务端拒绝。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/corrections/plans/{plan_id}/rollback")
    public suspend fun rollbackCorrectionPlan(
        @Path("plan_id") planId: String,
        @Body request: MemoryAuditRequestDto,
    ): ApiResult<MemoryCorrectionPlanRollbackResponseDto>

    /**
     * 预览并把一个待确认的修改计划写入服务端（`POST /api/webui/memory/corrections/preview`）。
     *
     * 预览会把计划写入服务端并占用一个 `plan_id`；`cascade_preview` 才是「会发生什么」的预览。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/corrections/preview")
    public suspend fun previewCorrection(
        @Body request: MemoryCorrectionPreviewRequestDto,
    ): ApiResult<MemoryCorrectionPreviewResponseDto>

    /** 执行模糊修正计划（`POST /api/webui/memory/fuzzy-modify/execute`）；与 [executeCorrection] 语义、请求体与响应一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/fuzzy-modify/execute")
    public suspend fun executeFuzzyModify(
        @Body request: MemoryCorrectionExecuteRequestDto,
    ): ApiResult<MemoryCorrectionExecuteResponseDto>

    /** 列出模糊修正计划（`GET /api/webui/memory/fuzzy-modify/plans`）；与 [correctionPlans] 一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/fuzzy-modify/plans")
    public suspend fun fuzzyModifyPlans(
        @Query("limit") limit: Int?,
        @Query("status") status: String?,
        @Query("scope") scope: String?,
    ): ApiResult<MemoryCorrectionPlanListResponseDto>

    /** 取单个模糊修正计划（`GET /api/webui/memory/fuzzy-modify/plans/{plan_id}`）；与 [correctionPlan] 一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/fuzzy-modify/plans/{plan_id}")
    public suspend fun fuzzyModifyPlan(
        @Path("plan_id") planId: String,
    ): ApiResult<MemoryCorrectionPlanDetailResponseDto>

    /** 回滚模糊修正计划（`POST /api/webui/memory/fuzzy-modify/plans/{plan_id}/rollback`）；与 [rollbackCorrectionPlan] 一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/fuzzy-modify/plans/{plan_id}/rollback")
    public suspend fun rollbackFuzzyModifyPlan(
        @Path("plan_id") planId: String,
        @Body request: MemoryAuditRequestDto,
    ): ApiResult<MemoryCorrectionPlanRollbackResponseDto>

    /** 预览并把模糊修正计划写入服务端（`POST /api/webui/memory/fuzzy-modify/preview`）；与 [previewCorrection] 一致。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/fuzzy-modify/preview")
    public suspend fun previewFuzzyModify(
        @Body request: MemoryCorrectionPreviewRequestDto,
    ): ApiResult<MemoryCorrectionPreviewResponseDto>
}
