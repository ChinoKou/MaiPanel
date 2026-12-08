package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆域「图片记忆与图片任务」的 Api 方法与图片读取声明（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照 第 14 节）。
 *
 * 方法、路径与端点索引逐字相同；返回值全部属于 `ApiResult` 家族，全部方法需要鉴权。内核透传类端点的
 * 业务失败是 HTTP 200 加 `success:false`；`images/backfill` 与 `image-jobs/retry` 在运行时未就绪时
 * 返回 503，`images/{asset_id}/search` 在内核检索失败时返回 502，按 HTTP 错误处理。
 * 图片文件本体是字节响应，声明为 [MemoryImageContentEndpoint]，由 `app/platform/image` 经当前会话加载。
 */
public interface MemoryImageApi {
    /**
     * 图片后台任务列表：嵌入任务与描述补偿任务合并，按更新时间倒序（`GET /api/webui/memory/image-jobs`）。
     *
     * `kind=description` 的任务行 `asset_id` 恒空；`total` 是满足状态过滤的总数。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/image-jobs")
    public suspend fun imageJobs(
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("status") status: String? = null,
    ): ApiResult<MemoryImageJobListResponseDto>

    /**
     * 把失败的图片嵌入任务与描述补偿任务重置为等待（`POST /api/webui/memory/image-jobs/retry`）。
     *
     * 只重置资产与出现记录仍为有效的任务；本端点只重新入队，推进要靠 `images/reindex` 或后台循环。
     * 内核返回业务失败时服务端改回 503。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/image-jobs/retry")
    public suspend fun retryImageJobs(): ApiResult<MemoryImageJobRetryResponseDto>

    /**
     * 图片接收侧写回队列（`GET /api/webui/memory/image-writeback-jobs`）。
     *
     * 直连本地 SQLite，内核未启用也能返回；[status] 非空时按 `pending`、`done` 或 `failed` 精确过滤。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/image-writeback-jobs")
    public suspend fun imageWritebackJobs(
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("status") status: String? = null,
    ): ApiResult<MemoryImageWritebackJobListResponseDto>

    /** 把全部失败的写回任务重置为等待并立即可被消费（`POST /api/webui/memory/image-writeback-jobs/retry`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/image-writeback-jobs/retry")
    public suspend fun retryImageWritebackJobs(): ApiResult<MemoryImageWritebackRetryResponseDto>

    /**
     * 分页列出图片资产，按最近出现时间倒序（`GET /api/webui/memory/images`）。
     *
     * [chatId] 非空时只列在该聊天出现过的可见资产，不包含共享记忆聊天流。响应里资产列表与图片空间
     * 状态块同层平铺；失败时没有 `items`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/images")
    public suspend fun images(
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("chat_id") chatId: String? = null,
    ): ApiResult<MemoryImageListResponseDto>

    /**
     * 扫描历史消息补建图片记忆（`POST /api/webui/memory/images/backfill`）。
     *
     * [preview] 为 true 时只检查不写库；非预览会真实写库，同图按内容哈希去重。翻页直到
     * [MemoryImageBackfillResponseDto.nextBeforeId] 为 null；运行时未就绪时返回 503。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/images/backfill")
    public suspend fun backfillImages(
        @Query("limit") limit: Int? = null,
        @Query("before_id") beforeId: Int? = null,
        @Query("upper_id") upperId: Int? = null,
        @Query("preview") preview: Boolean? = null,
    ): ApiResult<MemoryImageBackfillResponseDto>

    /** 按聊天聚合图片资产数量（`GET /api/webui/memory/images/chats`）；全局记忆不出现在结果里。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/images/chats")
    public suspend fun imageChats(): ApiResult<MemoryImageChatsResponseDto>

    /**
     * 使一条图片与文本记忆的关联失效（`DELETE /api/webui/memory/images/links/{link_id}`）。
     *
     * 软失效：状态置为 invalid，不物理删除；对已失效的关联重复调用返回业务失败且不报错。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/images/links/{link_id}")
    public suspend fun invalidateImageLink(
        @Path("link_id") linkId: String,
    ): ApiResult<MemoryImageLinkInvalidateResponseDto>

    /**
     * 为图片出现记录新增人工认知，或修正该记录上的一条旧认知（`POST /api/webui/memory/images/observations`）。
     *
     * 服务端固定 `source_kind=manual` 与 `evidence_json={"source":"webui"}`；修正链上只有最新一条
     * 会出现在资产详情的 `observations` 里。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/images/observations")
    public suspend fun createImageObservation(
        @Body request: MemoryImageObservationRequestDto,
    ): ApiResult<MemoryImageObservationResponseDto>

    /**
     * 软删一条图片出现记录（`DELETE /api/webui/memory/images/occurrences/{occurrence_id}`）。
     *
     * 该资产不再被任何有效出现记录引用时，连带删除资产行、向量与磁盘文件，`asset_released` 为 true。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/images/occurrences/{occurrence_id}")
    public suspend fun deleteImageOccurrence(
        @Path("occurrence_id") occurrenceId: String,
    ): ApiResult<MemoryImageOccurrenceDeleteResponseDto>

    /**
     * 手动跑一轮图片嵌入任务（`POST /api/webui/memory/images/reindex`）。
     *
     * 一轮只处理服务端 `job_batch_size` 条，大批积压要循环调用或等后台循环；成功响应没有
     * `success` 字段，判可用性看 `status`、判产出看 `processed`。服务端超时放宽到 600 秒。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 620)
    @POST("/api/webui/memory/images/reindex")
    public suspend fun reindexImages(): ApiResult<MemoryImageReindexResponseDto>

    /**
     * 读取图片索引空间、任务队列与图片语义记录的状态（`GET /api/webui/memory/images/status`）。
     *
     * `status` 是内核自报的向量空间状态，与 HTTP 状态码无关；`success:true` 不代表空间就绪。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/images/status")
    public suspend fun imageStatus(): ApiResult<MemoryImageStatusResponseDto>

    /**
     * 单张图片资产详情（`GET /api/webui/memory/images/{asset_id}`）。
     *
     * 返回出现记录、当前有效认知与文本记忆关联；本端点不做共享范围裁剪。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/images/{asset_id}")
    public suspend fun imageAsset(
        @Path("asset_id") assetId: String,
    ): ApiResult<MemoryImageAssetDetailResponseDto>

    /**
     * 以一张已登记图片检索同图与相似图（`POST /api/webui/memory/images/{asset_id}/search`）。
     *
     * [limit] 取 1–100，[threshold] 取 -1 到 1（-1 表示不过滤），[chatId] 非空时限定聊天范围。
     * 查询图未建索引时服务端现场重新编码，首次较慢；聊天流不存在返回 400，资产无效返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/images/{asset_id}/search")
    public suspend fun searchImages(
        @Path("asset_id") assetId: String,
        @Query("limit") limit: Int? = null,
        @Query("threshold") threshold: Double? = null,
        @Query("chat_id") chatId: String? = null,
    ): ApiResult<MemoryImageSearchResponseDto>
}

/**
 * 读取图片资产文件本体（`GET /api/webui/memory/images/{asset_id}/content`）。
 *
 * 服务端按资产登记的 `mime_type` 返回内容类型；[contentType] 是推不出时的回落提示。`asset_id`
 * 只能来自图片列表或检索命中，传入文件路径一律返回 404。
 */
public object MemoryImageContentEndpoint : ImageEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/webui/memory/images/{asset_id}/content"

    override val contentType: String = "image/*"

    /** 用实际 `assetId` 填充图片资产内容路径。 */
    public fun resolvePath(assetId: String): String = pathTemplate.replace("{asset_id}", assetId)
}
