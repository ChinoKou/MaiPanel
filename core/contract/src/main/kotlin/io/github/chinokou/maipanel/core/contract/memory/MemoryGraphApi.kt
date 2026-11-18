package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆图谱与 Episode 的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照 第 2、4 节）。
 *
 * 全部方法需要鉴权，响应都带 `success` 信封。业务失败是 HTTP 200 加 `success:false`，原因在 DTO 的
 * `message` 上；只有边与节点的详情在目标不存在时返回 404，段落详情的参数为空时返回 400。
 * 选填查询参数传 null 表示交给服务端默认值，不把默认值固定到客户端。
 */
public interface MemoryGraphApi {
    /**
     * 整张知识图谱的快照（`GET /api/webui/memory/graph`）。
     *
     * [limit] 为 1–5000，只截断节点列表、不截断边；响应的 `total_nodes` 是全量节点数，与截断结果会不一致。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/graph")
    public suspend fun graph(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryGraphResponseDto>

    /**
     * 新建一条关系（`POST /api/webui/memory/graph/edge`）。
     *
     * 同时写元数据、图谱投影与关系向量；三元组已存在时返回 `created:false` 并只做更新，属于正常的幂等结果。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/graph/edge")
    public suspend fun createEdge(
        @Body request: MemoryGraphEdgeCreateRequestDto,
    ): ApiResult<MemoryGraphEdgeCreateResponseDto>

    /**
     * 删除关系（`DELETE /api/webui/memory/graph/edge`）。
     *
     * 真实删除并清理外部向量，返回的 `operation_id` 可在宽限期内回查与恢复。什么都没命中时 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @HTTP(method = "DELETE", path = "/api/webui/memory/graph/edge", hasBody = true)
    public suspend fun deleteEdge(
        @Body request: MemoryGraphEdgeDeleteRequestDto,
    ): ApiResult<MemoryGraphEdgeDeleteResponseDto>

    /**
     * 一条边的详情与证据（`GET /api/webui/memory/graph/edge-detail`）。
     *
     * 边不存在时返回 404；`paragraph_limit` 取 1–100，`evidence_node_limit` 取 12–200。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/graph/edge-detail")
    public suspend fun edgeDetail(
        @Query("source") source: String,
        @Query("target") target: String,
        @Query("paragraph_limit") paragraphLimit: Int? = null,
        @Query("evidence_node_limit") evidenceNodeLimit: Int? = null,
    ): ApiResult<MemoryGraphEdgeDetailResponseDto>

    /**
     * 修改关系权重（`POST /api/webui/memory/graph/edge/weight`）。
     *
     * 权重直接写入关系的置信度；按 `subject` + `object` 命中时可能一次改多条，用 `updated` 判断影响面。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/graph/edge/weight")
    public suspend fun updateEdgeWeight(
        @Body request: MemoryGraphEdgeWeightRequestDto,
    ): ApiResult<MemoryGraphEdgeWeightResponseDto>

    /**
     * 新建实体节点（`POST /api/webui/memory/graph/node`）。
     *
     * 同名已删除节点会被复活；节点本来就在时 `created` 与 `revived` 同时为 false，不改任何数据。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/graph/node")
    public suspend fun createNode(
        @Body request: MemoryGraphNodeCreateRequestDto,
    ): ApiResult<MemoryGraphNodeCreateResponseDto>

    /**
     * 删除实体节点（`DELETE /api/webui/memory/graph/node`）。
     *
     * 关联关系的存活由服务端删除协调器统一判定；这是真实删除，可用返回的 `operation_id` 回查与恢复。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @HTTP(method = "DELETE", path = "/api/webui/memory/graph/node", hasBody = true)
    public suspend fun deleteNode(
        @Body request: MemoryGraphNodeDeleteRequestDto,
    ): ApiResult<MemoryGraphNodeDeleteResponseDto>

    /**
     * 节点详情、相关关系与证据（`GET /api/webui/memory/graph/node-detail`）。
     *
     * 节点不存在时返回 404；`hash` 为空串表示实体只出现在关系里、entities 表没有对应行。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/graph/node-detail")
    public suspend fun nodeDetail(
        @Query("node_id") nodeId: String,
        @Query("relation_limit") relationLimit: Int? = null,
        @Query("paragraph_limit") paragraphLimit: Int? = null,
        @Query("evidence_node_limit") evidenceNodeLimit: Int? = null,
    ): ApiResult<MemoryGraphNodeDetailResponseDto>

    /**
     * 重命名实体（`POST /api/webui/memory/graph/node/rename`）。
     *
     * 服务端改写实体与关系的 subject/object、重算关系 hash，并失效、重建受影响的向量；这属于修改操作，不删除记录。
     * 向量投影失败时权威数据已经改好，客户端只等向量重建，不要重发重命名。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/graph/node/rename")
    public suspend fun renameNode(
        @Body request: MemoryGraphNodeRenameRequestDto,
    ): ApiResult<MemoryGraphNodeRenameResponseDto>

    /**
     * 段落与证据子图（`GET /api/webui/memory/graph/paragraph-detail`）。
     *
     * `paragraph_hash` 为空返回 400，段落不存在或已软删除返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/graph/paragraph-detail")
    public suspend fun paragraphDetail(
        @Query("paragraph_hash") paragraphHash: String,
        @Query("evidence_node_limit") evidenceNodeLimit: Int? = null,
    ): ApiResult<MemoryGraphParagraphDetailResponseDto>

    /**
     * 搜索图谱的实体与关系（`GET /api/webui/memory/graph/search`）。
     *
     * `limit` 取 1–200；`query` 为空或全空白时返回业务失败，仍回显 `query`、`limit` 与空结果。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/graph/search")
    public suspend fun searchGraph(
        @Query("query") query: String,
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryGraphSearchResponseDto>

    /**
     * Episode 列表（`GET /api/webui/memory/episodes`）。
     *
     * `person_id` 为空但 `platform` 与 `user_id` 齐全时，服务端先反查 person_id 再查；`time_start`、`time_end`
     * 是按事件时间窗过滤的 UTC epoch 秒。传 `query` 时结果带内部词法得分并按分数排序。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/episodes")
    public suspend fun episodes(
        @Query("query") query: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("source") source: String? = null,
        @Query("person_id") personId: String? = null,
        @Query("platform") platform: String? = null,
        @Query("user_id") userId: String? = null,
        @Query("time_start") timeStart: Double? = null,
        @Query("time_end") timeEnd: Double? = null,
    ): ApiResult<MemoryEpisodeListResponseDto>

    /**
     * 查看升级迁移遗留的 Episode 重建任务可丢弃多少（`GET /api/webui/memory/episodes/migration-backfill`）。
     *
     * 只读预览，响应的 `dry_run` 恒为 true、`discarded` 恒为 0。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/episodes/migration-backfill")
    public suspend fun episodeBackfill(): ApiResult<MemoryEpisodeBackfillResponseDto>

    /**
     * 真正丢弃迁移遗留的 Episode 重建任务（`POST /api/webui/memory/episodes/migration-backfill/discard`）。
     *
     * 没有请求体；已有 Episode 与后续增量任务不受影响。只看不删请用 [episodeBackfill]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/episodes/migration-backfill/discard")
    public suspend fun discardEpisodeBackfill(): ApiResult<MemoryEpisodeBackfillResponseDto>

    /**
     * 手动推进 Episode 重建队列（`POST /api/webui/memory/episodes/process-pending`）。
     *
     * 按来源领取任务并物化 Episode，用于队列卡住后的分轮补跑；`success:false` 可能来自个别来源失败，
     * 进度要看 `failures` 与 `unfinished`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 150)
    @POST("/api/webui/memory/episodes/process-pending")
    public suspend fun processPendingEpisodes(
        @Body request: MemoryEpisodeProcessPendingRequestDto,
    ): ApiResult<MemoryEpisodeRebuildResponseDto>

    /**
     * 按来源重建 Episode（`POST /api/webui/memory/episodes/rebuild`）。
     *
     * 同步等待本轮跑完，来源多时很慢；大范围重建优先用 [processPendingEpisodes] 分轮推进。
     * 一个来源都没给且 `all` 为 false 时返回业务失败。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 150)
    @POST("/api/webui/memory/episodes/rebuild")
    public suspend fun rebuildEpisodes(
        @Body request: MemoryEpisodeRebuildRequestDto,
    ): ApiResult<MemoryEpisodeRebuildResponseDto>

    /**
     * Episode 重建队列的总体状态（`GET /api/webui/memory/episodes/status`）。
     *
     * [limit] 取 1–200，限制失败样本条数。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/episodes/status")
    public suspend fun episodeStatus(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryEpisodeStatusResponseDto>

    /**
     * 单条 Episode 详情及其组成段落（`GET /api/webui/memory/episodes/{episode_id}`）。
     *
     * Episode 不存在时返回 HTTP 200 加 `success:false`，不返回 404；段落最多 100 条，是服务端硬编码上限。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/episodes/{episode_id}")
    public suspend fun episode(
        @Path("episode_id") episodeId: String,
    ): ApiResult<MemoryEpisodeDetailResponseDto>
}
