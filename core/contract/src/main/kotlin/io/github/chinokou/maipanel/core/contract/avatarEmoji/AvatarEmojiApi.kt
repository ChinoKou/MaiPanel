package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 头像与表情域中返回 JSON 的 Api 方法（docs/ARCHITECTURE.md §7.1 的头像与表情行）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族，响应信封按方法标注。
 * 全部方法需要鉴权。同一分组里的图片字节端点见 [ImageEndpoints]，multipart 上传端点见
 * [TransferEndpoints]，每个端点只在三处之一登记一种声明。
 *
 * 表情包标识是整数；本地用户表情的标识是 32 位十六进制文本，按快照原样区分。
 */
public interface AvatarEmojiApi {
    /**
     * 批量删除表情包（`POST /api/webui/emoji/batch/delete`）。
     *
     * 单条失败不中断整批，也不改 HTTP 状态码；结果读 `deleted_count`、`failed_count` 与
     * `failed_ids`。不存在的 ID 计入 `failed_ids`，不算请求错误。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/emoji/batch/delete")
    public suspend fun batchDeleteEmoji(
        @Body request: EmojiBatchDeleteRequestDto,
    ): ApiResult<EmojiBatchDeleteResponseDto>

    /**
     * 分页列出表情包库（`GET /api/webui/emoji/list`）。
     *
     * [page] 从 1 开始；[pageSize] 取值 1–100。`status` 取 `known`、`unknown`、`adopted` 或
     * `discarded`，传了它就忽略 `is_registered` 与 `is_banned`；`format` 传 `unknown` 表示筛
     * 没有后缀的文件。[sortBy] 只认 `usage_count`、`query_count`、`register_time`、`record_time`
     * 与 `last_used_time`，未识别值由服务端按 `register_time` 处理；[sortOrder] 只有 `asc` 是
     * 升序，其余取值一律降序。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/emoji/list")
    public suspend fun emojiList(
        @Query("page") page: Int?,
        @Query("page_size") pageSize: Int?,
        @Query("search") search: String?,
        @Query("is_registered") isRegistered: Boolean?,
        @Query("is_banned") isBanned: Boolean?,
        @Query("status") status: String?,
        @Query("format") format: String?,
        @Query("sort_by") sortBy: String?,
        @Query("sort_order") sortOrder: String?,
    ): ApiResult<EmojiListResponseDto>

    /**
     * 表情包库总览统计（`GET /api/webui/emoji/stats/summary`）。
     *
     * `adopted` 与 `registered`、`discarded` 与 `banned` 是成对的同值别名；`top_used` 按使用次数
     * 降序取前 10 条，含已封禁记录。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/emoji/stats/summary")
    public suspend fun emojiStatsSummary(): ApiResult<EmojiStatsSummaryResponseDto>

    /**
     * 清理孤立缩略图缓存（`POST /api/webui/emoji/thumbnail-cache/cleanup`）。
     *
     * 缓存文件名对应的表情包记录已不存在时删除该文件；缓存目录不存在时两项计数都为 0。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/emoji/thumbnail-cache/cleanup")
    public suspend fun cleanupThumbnailCache(): ApiResult<ThumbnailCacheCleanupResponseDto>

    /**
     * 清空全部缩略图缓存（`DELETE /api/webui/emoji/thumbnail-cache/clear`）。
     *
     * 只删 `*.webp`，目录里其它文件不受影响；`kept_count` 恒为 0。清空后首次访问缩略图会重新
     * 走 202 异步生成。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/emoji/thumbnail-cache/clear")
    public suspend fun clearThumbnailCache(): ApiResult<ThumbnailCacheCleanupResponseDto>

    /**
     * 按使用频率预热缩略图（`POST /api/webui/emoji/thumbnail-cache/preheat`）。
     *
     * [limit] 取值 1–1000，超出由服务端以 422 结束；请求内同步生成并等待每张缩略图，`limit` 大时
     * 耗时明显，调用方的超时要相应放宽。`generated_count` 达到 `limit` 后停止生成，跳过与失败的
     * 计数不受 `limit` 限制。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 300)
    @POST("/api/webui/emoji/thumbnail-cache/preheat")
    public suspend fun preheatThumbnailCache(
        @Query("limit") limit: Int?,
    ): ApiResult<ThumbnailCachePreheatResponseDto>

    /**
     * 缩略图缓存的占用与覆盖率（`GET /api/webui/emoji/thumbnail-cache/stats`）。
     *
     * 覆盖率是缓存文件数除库内表情包记录数；同一内容的多条记录只对应一张缓存。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/emoji/thumbnail-cache/stats")
    public suspend fun thumbnailCacheStats(): ApiResult<ThumbnailCacheStatsResponseDto>

    /** 读单条表情包（`GET /api/webui/emoji/{emoji_id}`）；不存在时是 404。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/emoji/{emoji_id}")
    public suspend fun emojiDetail(
        @Path("emoji_id") emojiId: Long,
    ): ApiResult<EmojiDetailResponseDto>

    /**
     * 增量修改表情包（`PATCH /api/webui/emoji/{emoji_id}`）。
     *
     * 空对象由服务端以 400 结束。改为已注册会先走内容审核并刷新 `register_time`；改为封禁或
     * 取消注册会立即把该表情从运行中的表情管理器内存列表移除。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/emoji/{emoji_id}")
    public suspend fun updateEmoji(
        @Path("emoji_id") emojiId: Long,
        @Body request: EmojiUpdateRequestDto,
    ): ApiResult<EmojiMutationResponseDto>

    /**
     * 删除单条表情包（`DELETE /api/webui/emoji/{emoji_id}`）。
     *
     * 原文件不存在按已删除处理；文件删除失败时是 500，数据库行保留，调用方可重试。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/emoji/{emoji_id}")
    public suspend fun deleteEmoji(
        @Path("emoji_id") emojiId: Long,
    ): ApiResult<MessageResponseDto>

    /** 封禁表情包（`POST /api/webui/emoji/{emoji_id}/ban`）；连带清掉注册态，文件与缓存保留。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/emoji/{emoji_id}/ban")
    public suspend fun banEmoji(
        @Path("emoji_id") emojiId: Long,
    ): ApiResult<EmojiMutationResponseDto>

    /** 注册表情包（`POST /api/webui/emoji/{emoji_id}/register`）；已注册时幂等返回成功。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/emoji/{emoji_id}/register")
    public suspend fun registerEmoji(
        @Path("emoji_id") emojiId: Long,
    ): ApiResult<EmojiMutationResponseDto>

    /**
     * 列出本地用户保存的表情（`GET /api/webui/user-emojis`）。
     *
     * 响应没有 `success` 字段，空数组表示该用户还没有上传过；[userId] 必须匹配
     * `^webui_[A-Za-z0-9_-]+$`。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/user-emojis")
    public suspend fun userEmojiList(
        @Query("user_id") userId: String,
    ): ApiResult<UserEmojiListResponseDto>

    /**
     * 删除一条本地用户表情（`DELETE /api/webui/user-emojis/{emoji_id}`）。
     *
     * 不存在时是 404，不是幂等成功；[emojiId] 按 32 位十六进制文本传入，大小写不敏感。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/user-emojis/{emoji_id}")
    public suspend fun deleteUserEmoji(
        @Path("emoji_id") emojiId: String,
        @Query("user_id") userId: String,
    ): ApiResult<UserEmojiDeleteResponseDto>
}
