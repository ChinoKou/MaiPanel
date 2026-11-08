package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 语料域的 Api 方法（docs/ARCHITECTURE.md §7.1 的语料行）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族；47 个端点全部需要 Cookie 鉴权。
 * 46 个 JSON 端点按五组分段：人物与画像、表达方式与审核、黑话、文本学习语料、导入与导出；
 * 第 47 个端点（旧库文件上传预览）是 multipart，声明在 [LegacyExpressionImportPreviewFileEndpoint]。
 * 分页端点的 `page`、`page_size` 与各筛选参数传 null 表示不传，默认值由服务端决定，客户端不另定默认值。
 * 查询串里的多值参数按服务端要求重复传参（如 `chat_ids=...&chat_ids=...`）。
 */
public interface CorpusApi {
    // ------------------------------------------------------------ 一、人物与画像

    /**
     * 批量删除人物档案（`POST /api/webui/person/batch/delete`）。
     *
     * 不存在的 `person_id` 计入响应的 `failed_ids`，单条失败不中断其余条目。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/person/batch/delete")
    public suspend fun batchDeletePersons(
        @Body request: PersonBatchDeleteRequestDto,
    ): ApiResult<PersonBatchDeleteResponseDto>

    /**
     * 分页列出人物档案（`GET /api/webui/person/list`），按 `last_know` 倒序，没有接触记录的排在最后。
     *
     * [search] 模糊匹配 `person_name`、`nickname` 与 `user_id`；[isKnown]、[platform]、[userId] 是精确筛选。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/person/list")
    public suspend fun personList(
        @Query("page") page: Int?,
        @Query("page_size") pageSize: Int?,
        @Query("search") search: String?,
        @Query("is_known") isKnown: Boolean?,
        @Query("platform") platform: String?,
        @Query("user_id") userId: String?,
    ): ApiResult<PersonListResponseDto>

    /** 人物档案统计（`GET /api/webui/person/stats/summary`）；统计全库，不受聊天流账号可见范围限制。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/person/stats/summary")
    public suspend fun personStats(): ApiResult<PersonStatsResponseDto>

    /** 单个人物详情（`GET /api/webui/person/{person_id}`）；路径标识是跨平台的 `person_id`。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/person/{person_id}")
    public suspend fun personDetail(
        @Path("person_id") personId: String,
    ): ApiResult<PersonDetailResponseDto>

    /**
     * 增量更新人物档案（`PATCH /api/webui/person/{person_id}`）；只传要改的字段。
     *
     * 更新成功后服务端总会刷新 `last_know`；空请求体返回 400。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/person/{person_id}")
    public suspend fun updatePerson(
        @Path("person_id") personId: String,
        @Body request: PersonUpdateRequestDto,
    ): ApiResult<PersonUpdateResponseDto>

    /** 删除单个人物档案（`DELETE /api/webui/person/{person_id}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/person/{person_id}")
    public suspend fun deletePerson(
        @Path("person_id") personId: String,
    ): ApiResult<PersonDeleteResponseDto>

    // ------------------------------------------------------------ 二、表达方式与审核

    /**
     * 手动创建表达方式（`POST /api/webui/expression/`），路径带尾斜杠。
     *
     * [ExpressionCreateRequestDto.isGlobal] 为 true 时不能同时传 `chat_id`；全局记录自动视为已人工审核。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/")
    public suspend fun createExpression(
        @Body request: ExpressionCreateRequestDto,
    ): ApiResult<ExpressionCreateResponseDto>

    /**
     * 按 ID 批量删除表达方式（`POST /api/webui/expression/batch/delete`）。
     *
     * 不存在的 ID 静默忽略；响应没有删除数量字段，数量只能在 `message` 里。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/batch/delete")
    public suspend fun batchDeleteExpressions(
        @Body request: ExpressionBatchDeleteRequestDto,
    ): ApiResult<ExpressionDeleteResponseDto>

    /**
     * 列出可作为导入与迁移目标的全部已知聊天流（`GET /api/webui/expression/chat-targets`）。
     *
     * 以会话表为准，不要求已有表达方式记录；`expression_count` 恒为 null。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/chat-targets")
    public suspend fun expressionChatTargets(
        @Query("include_legacy") includeLegacy: Boolean?,
    ): ApiResult<ChatListResponseDto>

    /**
     * 列出有表达方式记录且归属可解码的聊天流（`GET /api/webui/expression/chats`），附表达方式数量。
     *
     * [includeLegacy] 为 true 时也返回旧格式与非当前账号的聊天流。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/chats")
    public suspend fun expressionChats(
        @Query("include_legacy") includeLegacy: Boolean?,
    ): ApiResult<ChatListResponseDto>

    /**
     * 清空指定聊天流下的全部表达方式（`POST /api/webui/expression/clear`）。
     *
     * 只校验 `chat_id` 非空，不校验会话存在性；全局记录不受影响。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/clear")
    public suspend fun clearExpressionChat(
        @Body request: ExpressionClearRequestDto,
    ): ApiResult<ExpressionClearResponseDto>

    /**
     * 读取表达向量索引的聚类摘要（`GET /api/webui/expression/clusters`）。
     *
     * 索引不存在时仍返回 200，`index_exists=false` 且 `clusters` 为空。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/clusters")
    public suspend fun expressionClusters(): ApiResult<ExpressionClusterListResponseDto>

    /**
     * 读取指定聚类的完整成员（`GET /api/webui/expression/clusters/{cluster_id}/members`）。
     *
     * [profileMarker] 用于同名 `cluster_id` 跨 embedding 分组时消歧；索引不存在时返回 `cluster=null` 与空列表。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/clusters/{cluster_id}/members")
    public suspend fun expressionClusterMembers(
        @Path("cluster_id") clusterId: Long,
        @Query("profile_marker") profileMarker: String?,
    ): ApiResult<ExpressionClusterMemberListResponseDto>

    /**
     * 按主配置的表达共享组解析组成员（`GET /api/webui/expression/groups`）。
     *
     * 非全局组的 `chat_ids` 是配置目标解析结果与可见聊天流的交集，可能为空数组；`members` 与它顺序一致。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/groups")
    public suspend fun expressionGroups(
        @Query("include_legacy") includeLegacy: Boolean?,
    ): ApiResult<ExpressionGroupListResponseDto>

    /**
     * 分页列出表达方式（`GET /api/webui/expression/list`），默认只含当前账号可见聊天流与全局记录。
     *
     * `review_filter` 取 `all`、`user_checked`、`unchecked`；`sort_by` 取 `time`、`time_asc`、`created`、
     * `created_asc`。`chat_ids` 会先与可见集合求交；交集为空时返回空列表，不是错误。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/list")
    public suspend fun expressionList(
        @Query("page") page: Int?,
        @Query("page_size") pageSize: Int?,
        @Query("search") search: String?,
        @Query("chat_id") chatId: String?,
        @Query("chat_ids") chatIds: List<String>?,
        @Query("review_filter") reviewFilter: String?,
        @Query("sort_by") sortBy: String?,
        @Query("include_legacy") includeLegacy: Boolean?,
    ): ApiResult<ExpressionListResponseDto>

    /**
     * 批量审核表达方式（`POST /api/webui/expression/review/batch`）。
     *
     * `approved=false` 会物理删除记录；单条不存在或失败只进 `results`，整体仍返回 200。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/review/batch")
    public suspend fun batchReviewExpressions(
        @Body request: ExpressionReviewBatchRequestDto,
    ): ApiResult<ExpressionReviewBatchResponseDto>

    /**
     * 待审核与已审核表达方式列表（`GET /api/webui/expression/review/list`），不受账号可见范围过滤。
     *
     * `filter_type` 取 `unchecked`、`passed`、`all`；`order` 取 `latest`、`random`，非法值按 `latest` 处理。
     * `order=random` 时 `page` 失效，客户端用 [excludeIds] 自行去重。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/review/list")
    public suspend fun expressionReviewList(
        @Query("page") page: Int?,
        @Query("page_size") pageSize: Int?,
        @Query("filter_type") filterType: String?,
        @Query("order") order: String?,
        @Query("search") search: String?,
        @Query("chat_id") chatId: String?,
        @Query("exclude_ids") excludeIds: List<Long>?,
    ): ApiResult<ExpressionListResponseDto>

    /**
     * 最近的表达方式 AI 审核记录（`GET /api/webui/expression/review/logs`）。
     *
     * `limit` 取 1–200；`total` 就是本次返回条数，没有跨页。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/review/logs")
    public suspend fun expressionReviewLogs(
        @Query("limit") limit: Int?,
        @Query("passed") passed: Boolean?,
        @Query("chat_id") chatId: String?,
    ): ApiResult<ExpressionReviewLogListResponseDto>

    /**
     * 把 AI 审核日志对应的表达方式设为人工通过（`POST /api/webui/expression/review/logs/{review_log_id}/approve`）。
     *
     * 原记录已被删除时从日志内容重建；路径标识是字符串形式的审核日志 ID。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/review/logs/{review_log_id}/approve")
    public suspend fun approveExpressionReviewLog(
        @Path("review_log_id") reviewLogId: String,
    ): ApiResult<ExpressionReviewLogApproveResponseDto>

    /** 审核状态统计（`GET /api/webui/expression/review/stats`）；响应体没有 `success` 信封，字段在顶层。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/expression/review/stats")
    public suspend fun expressionReviewStats(): ApiResult<ExpressionReviewStatsDto>

    /**
     * 查询表达向量索引的分组清单与补建状态（`GET /api/webui/expression/runtime/vectors/spaces`）。
     *
     * 未声明 response_model，形状来自向量索引服务；删除分组前先看 `can_delete`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/runtime/vectors/spaces")
    public suspend fun expressionVectorSpaces(): ApiResult<ExpressionVectorSpacesResponseDto>

    /**
     * 删除一个未在使用的表达向量分组（`DELETE /api/webui/expression/runtime/vectors/spaces/{space_id}`）。
     *
     * [spaceId] 来自清单的 `space_id`，由 Retrofit 按路径段编码；使用中或正在补建时服务端返回 409。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/expression/runtime/vectors/spaces/{space_id}")
    public suspend fun deleteExpressionVectorSpace(
        @Path("space_id") spaceId: String,
    ): ApiResult<ExpressionVectorSpaceDeleteResponseDto>

    /**
     * 表达方式总量统计（`GET /api/webui/expression/stats/summary`）；端点未声明 response_model。
     *
     * `total` 含全局记录，`chat_count` 与 `top_chats` 只统计有归属的记录。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/stats/summary")
    public suspend fun expressionStats(
        @Query("include_legacy") includeLegacy: Boolean?,
    ): ApiResult<ExpressionStatsSummaryResponseDto>

    /**
     * 读取表达向量历史补建进度（`GET /api/webui/expression/vector-build-progress`），不触发重建。
     *
     * 响应体没有 `success` 信封；每次调用都会全量比对表达方式表与索引文件，不适合高频轮询。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/expression/vector-build-progress")
    public suspend fun expressionVectorBuildProgress(): ApiResult<ExpressionVectorBuildProgressDto>

    /** 单条表达方式详情（`GET /api/webui/expression/{expression_id}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/expression/{expression_id}")
    public suspend fun expressionDetail(
        @Path("expression_id") expressionId: Long,
    ): ApiResult<ExpressionDetailResponseDto>

    /**
     * 增量更新表达方式（`PATCH /api/webui/expression/{expression_id}`）；只传要改的字段。
     *
     * 任何更新都会刷新 `last_active_time`；`chat_id` 必须是真实会话，传空串不能改成全局。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/expression/{expression_id}")
    public suspend fun updateExpression(
        @Path("expression_id") expressionId: Long,
        @Body request: ExpressionUpdateRequestDto,
    ): ApiResult<ExpressionUpdateResponseDto>

    /** 删除单条表达方式（`DELETE /api/webui/expression/{expression_id}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/expression/{expression_id}")
    public suspend fun deleteExpression(
        @Path("expression_id") expressionId: Long,
    ): ApiResult<ExpressionDeleteResponseDto>

    /**
     * 切换单条表达方式的人工审核状态（`PATCH /api/webui/expression/{expression_id}/review-status`）。
     *
     * 与批量审核不同，`approved=false` 只取消通过标记，不删除记录。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/expression/{expression_id}/review-status")
    public suspend fun updateExpressionReviewStatus(
        @Path("expression_id") expressionId: Long,
        @Body request: ExpressionReviewStatusRequestDto,
    ): ApiResult<ExpressionUpdateResponseDto>

    // ------------------------------------------------------------ 三、黑话

    /**
     * 手动创建黑话（`POST /api/webui/jargon/`），路径带尾斜杠。
     *
     * 非全局创建必须提供至少一个真实存在的聊天流；`session_ids` 传了就以它为准。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/jargon/")
    public suspend fun createJargon(
        @Body request: JargonCreateRequestDto,
    ): ApiResult<JargonCreateResponseDto>

    /** 按 ID 批量删除黑话（`POST /api/webui/jargon/batch/delete`）；不存在的 ID 静默忽略。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/jargon/batch/delete")
    public suspend fun batchDeleteJargons(
        @Body request: JargonBatchDeleteRequestDto,
    ): ApiResult<JargonDeleteResponseDto>

    /**
     * 批量设置「是否为黑话」判定（`POST /api/webui/jargon/batch/set-jargon`）。
     *
     * 参数在查询串而不是请求体；响应 `data` 恒为 null，实际命中条数在 `message` 里。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/jargon/batch/set-jargon")
    public suspend fun batchSetJargon(
        @Query("ids") ids: List<Long>,
        @Query("is_jargon") isJargon: Boolean,
    ): ApiResult<JargonUpdateResponseDto>

    /**
     * 列出可作为黑话筛选与新增目标的聊天流（`GET /api/webui/jargon/chats`）。
     *
     * [includeEmpty] 为 true 时包含没有任何黑话记录的聊天流；`jargon_count` 按记录数计，不看 `count`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/jargon/chats")
    public suspend fun jargonChats(
        @Query("include_empty") includeEmpty: Boolean?,
    ): ApiResult<JargonChatListResponseDto>

    /** 按主配置的黑话共享组解析组成员（`GET /api/webui/jargon/groups`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/jargon/groups")
    public suspend fun jargonGroups(): ApiResult<JargonGroupListResponseDto>

    /**
     * 分页列出黑话词条（`GET /api/webui/jargon/list`）。
     *
     * `jargon_status` 取 `confirmed_jargon`、`confirmed_not_jargon`、`manual_jargon`、`pending`，它与
     * `is_jargon` 同时传时以 `jargon_status` 为准；`sort_by` 取 `time`、`time_asc`、`created`、`created_asc`，
     * 非法 `sort_by` 在这里被服务端转成 500。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/jargon/list")
    public suspend fun jargonList(
        @Query("page") page: Int?,
        @Query("page_size") pageSize: Int?,
        @Query("search") search: String?,
        @Query("session_id") sessionId: String?,
        @Query("session_ids") sessionIds: List<String>?,
        @Query("jargon_status") jargonStatus: String?,
        @Query("is_jargon") isJargon: Boolean?,
        @Query("is_complete") isComplete: Boolean?,
        @Query("is_global") isGlobal: Boolean?,
        @Query("sort_by") sortBy: String?,
    ): ApiResult<JargonListResponseDto>

    /** 黑话统计总览（`GET /api/webui/jargon/stats/summary`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/jargon/stats/summary")
    public suspend fun jargonStats(): ApiResult<JargonStatsResponseDto>

    /** 单条黑话详情（`GET /api/webui/jargon/{jargon_id}`），含全部归属聊天流与显示名。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/jargon/{jargon_id}")
    public suspend fun jargonDetail(
        @Path("jargon_id") jargonId: Long,
    ): ApiResult<JargonDetailResponseDto>

    /**
     * 增量更新黑话（`PATCH /api/webui/jargon/{jargon_id}`）；只传要改的字段。
     *
     * 空请求体也会返回 200 且不刷新 `updated_timestamp`；`content` 为空白时返回 400。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/jargon/{jargon_id}")
    public suspend fun updateJargon(
        @Path("jargon_id") jargonId: Long,
        @Body request: JargonUpdateRequestDto,
    ): ApiResult<JargonUpdateResponseDto>

    /** 删除单条黑话（`DELETE /api/webui/jargon/{jargon_id}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/jargon/{jargon_id}")
    public suspend fun deleteJargon(
        @Path("jargon_id") jargonId: Long,
    ): ApiResult<JargonDeleteResponseDto>

    // ------------------------------------------------------------ 四、文本学习语料

    /**
     * 把长文切成模型可处理的段落（`POST /api/webui/learning/text/prepare`）。
     *
     * 原文 1–200000 字符，每段不超过 4500 字符，优先在空行、换行与句末标点切分，超长单句硬切；
     * 全部段落按序拼接等于原文。响应没有 `success` 信封，且无副作用。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/learning/text/prepare")
    public suspend fun prepareTextLearning(
        @Body request: PrepareTextRequestDto,
    ): ApiResult<PrepareTextResponseDto>

    /**
     * 对单个分段抽取表达方式或黑话候选（`POST /api/webui/learning/text/extract`）。
     *
     * 文段 1–4500 字符，正好是一段 chunk；单段最多 30 条候选；不写数据库，失败可安全重试。
     * 响应没有 `success` 信封；模型失败时服务端返回 502。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/learning/text/extract")
    public suspend fun extractTextLearning(
        @Body request: ExtractTextRequestDto,
    ): ApiResult<ExtractTextResponseDto>

    // ------------------------------------------------------------ 五、导入与导出

    /**
     * 按所选记录、聊天范围或全部导出表达方式（`POST /api/webui/expression/export`）。
     *
     * 三个过滤条件 AND 叠加，都不传即导出全库；全局记录只能"全部导出"或"按 `ids` 导出"带出。
     * [ExpressionExportRequestDto.chatIds] 传空数组表示过滤为空。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/export")
    public suspend fun exportExpressions(
        @Body request: ExpressionExportRequestDto,
    ): ApiResult<ExpressionExportResponseDto>

    /**
     * 把导出文件导入到指定聊天流或全局（`POST /api/webui/expression/import`）。
     *
     * 同目标内按 `(situation, style)` 去重；目标不是全局时必须提供真实会话。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/import")
    public suspend fun importExpressions(
        @Body request: ExpressionImportRequestDto,
    ): ApiResult<ExpressionImportResponseDto>

    /**
     * 按预览得到的映射，从旧版数据库导入表达方式（`POST /api/webui/expression/legacy-import/import`）。
     *
     * 成功导入后服务端会删除上传产生的临时数据库文件；`ignored_group_count` 是没给映射的旧聊天流数。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/legacy-import/import")
    public suspend fun importLegacyExpressions(
        @Body request: LegacyExpressionImportRequestDto,
    ): ApiResult<LegacyExpressionImportResponseDto>

    /**
     * 按服务端本地路径预览旧版表达方式库的导入分组（`POST /api/webui/expression/legacy-import/preview`）。
     *
     * 只读、无副作用；多候选时 `matched=true` 但 `matched_session_id` 为 null，由客户端让用户选择。
     * 没有服务器文件系统访问能力时改用 multipart 声明 [LegacyExpressionImportPreviewFileEndpoint]，
     * 两者的响应同形。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/expression/legacy-import/preview")
    public suspend fun previewLegacyExpressionImport(
        @Body request: LegacyExpressionPreviewRequestDto,
    ): ApiResult<LegacyExpressionImportPreviewResponseDto>

    /**
     * 导出黑话为可迁移 JSON（`POST /api/webui/jargon/export`）。
     *
     * 不要求指定聊天流，全局与分聊天记录一起导出；`include_chat_info=true` 时附带迁移目标。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/jargon/export")
    public suspend fun exportJargons(
        @Body request: JargonExportRequestDto,
    ): ApiResult<JargonExportResponseDto>

    /**
     * 把黑话 JSON 导入到指定聊天流或全局（`POST /api/webui/jargon/import`）。
     *
     * 冲突按作用域重叠判定；非全局时至少一个真实聊天流；[JargonImportRequestDto.conflictStrategy]
     * 决定碰到同内容记录时跳过还是覆盖。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/jargon/import")
    public suspend fun importJargons(
        @Body request: JargonImportRequestDto,
    ): ApiResult<JargonImportResponseDto>
}
