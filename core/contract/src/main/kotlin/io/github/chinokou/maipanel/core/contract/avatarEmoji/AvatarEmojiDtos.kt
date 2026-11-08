package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * 头像与表情域的 DTO（docs/ARCHITECTURE.md §2 第 6 条、§7.1 的头像与表情行）。
 *
 * 表情包条目、统计与缓存状态取契约快照的字段原文：表情包标识是整数，本地用户表情的标识是
 * 32 位十六进制文本，数量用 Long，时间是 UTC epoch 秒（浮点）。带 success 的响应实现
 * SuccessEnvelope；批量操作的部分失败仍是 HTTP 200，由 deleted_count、failed_ids 与 details 表达。
 * 四个 multipart 上传端点的成功响应也在这里建模，由 core:network 的 TransferChannel 解码。
 */

/** 表情包库的一条记录（契约快照的 EmojiResponse）；`status` 是服务端派生值。 */
@Serializable
public data class EmojiResponseDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("full_path") public val fullPath: String = "",
    @SerialName("format") public val format: String = "",
    @SerialName("emoji_hash") public val emojiHash: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("query_count") public val queryCount: Long = 0,
    @SerialName("usage_count") public val usageCount: Long = 0,
    @SerialName("is_registered") public val isRegistered: Boolean = false,
    @SerialName("is_banned") public val isBanned: Boolean = false,
    @SerialName("status") public val status: String = "",
    @SerialName("emotion") public val emotion: String? = null,
    @SerialName("record_time") public val recordTime: Double = 0.0,
    @SerialName("register_time") public val registerTime: Double? = null,
    @SerialName("last_used_time") public val lastUsedTime: Double? = null,
)

/** 表情包库列表（`GET /api/webui/emoji/list`）；`total` 与分页无关，是符合全部筛选条件的数量。 */
@Serializable
public data class EmojiListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Long = 0,
    @SerialName("page") public val page: Int = 0,
    @SerialName("page_size") public val pageSize: Int = 0,
    @SerialName("data") public val data: List<EmojiResponseDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表情包库总览统计（`GET /api/webui/emoji/stats/summary`）。 */
@Serializable
public data class EmojiStatsSummaryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: EmojiStatsDto = EmojiStatsDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 总览统计的计数；`adopted` 与 `registered`、`discarded` 与 `banned` 是成对的同值别名。 */
@Serializable
public data class EmojiStatsDto(
    @SerialName("total") public val total: Long = 0,
    @SerialName("recent_count") public val recentCount: Long = 0,
    @SerialName("collecting_enabled") public val collectingEnabled: Boolean = false,
    @SerialName("registered") public val registered: Long = 0,
    @SerialName("banned") public val banned: Long = 0,
    @SerialName("unregistered") public val unregistered: Long = 0,
    @SerialName("known") public val known: Long = 0,
    @SerialName("unknown") public val unknown: Long = 0,
    @SerialName("adopted") public val adopted: Long = 0,
    @SerialName("discarded") public val discarded: Long = 0,
    @SerialName("formats") public val formats: Map<String, Long> = emptyMap(),
    @SerialName("top_used") public val topUsed: List<EmojiTopUsedDto> = emptyList(),
)

/** 总览统计里的高频使用条目（`data.top_used` 元素）；包含已封禁记录。 */
@Serializable
public data class EmojiTopUsedDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("emoji_hash") public val emojiHash: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("usage_count") public val usageCount: Long = 0,
)

/**
 * 孤立缩略图缓存清理与全量清空共用的结果
 * （`POST /api/webui/emoji/thumbnail-cache/cleanup`、`DELETE /api/webui/emoji/thumbnail-cache/clear`）。
 *
 * 缓存目录不存在时两项计数都为 0，不是错误。
 */
@Serializable
public data class ThumbnailCacheCleanupResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("cleaned_count") public val cleanedCount: Long = 0,
    @SerialName("kept_count") public val keptCount: Long = 0,
) : SuccessEnvelope

/** 缩略图预热结果（`POST /api/webui/emoji/thumbnail-cache/preheat`）；各项计数不受 `limit` 限制。 */
@Serializable
public data class ThumbnailCachePreheatResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("generated_count") public val generatedCount: Long = 0,
    @SerialName("skipped_count") public val skippedCount: Long = 0,
    @SerialName("failed_count") public val failedCount: Long = 0,
) : SuccessEnvelope

/** 缩略图缓存的占用与覆盖率（`GET /api/webui/emoji/thumbnail-cache/stats`）。 */
@Serializable
public data class ThumbnailCacheStatsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("cache_dir") public val cacheDir: String = "",
    @SerialName("total_count") public val totalCount: Long = 0,
    @SerialName("total_size_mb") public val totalSizeMb: Double = 0.0,
    @SerialName("emoji_count") public val emojiCount: Long = 0,
    @SerialName("coverage_percent") public val coveragePercent: Double = 0.0,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 缩略图尚未缓存时的 202 响应（`GET /api/webui/emoji/{emoji_id}/thumbnail`）。
 *
 * 202 是正常流程：响应头带 `Retry-After: 1`，稍后重试即可，装载器把它当作"正在生成"状态。
 */
@Serializable
public data class EmojiThumbnailPendingDto(
    @SerialName("status") public val status: String = "",
    @SerialName("message") public val message: String = "",
    @SerialName("emoji_id") public val emojiId: Long = 0,
)

/** 批量删除表情包的请求体（`POST /api/webui/emoji/batch/delete`）；空列表由服务端以 400 结束。 */
@Serializable
public data class EmojiBatchDeleteRequestDto(
    @SerialName("emoji_ids") public val emojiIds: List<Long>,
)

/** 批量删除表情包的结果；不存在的 ID 计入 `failed_ids`。 */
@Serializable
public data class EmojiBatchDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("deleted_count") public val deletedCount: Long = 0,
    @SerialName("failed_count") public val failedCount: Long = 0,
    @SerialName("failed_ids") public val failedIds: List<Long> = emptyList(),
) : SuccessEnvelope

/** 批量上传表情包的结果（`POST /api/webui/emoji/batch/upload`）；整批成功也可能带逐文件失败。 */
@Serializable
public data class EmojiBatchUploadResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Long = 0,
    @SerialName("uploaded") public val uploaded: Long = 0,
    @SerialName("failed") public val failed: Long = 0,
    @SerialName("message") override val message: String? = null,
    @SerialName("details") public val details: List<EmojiBatchUploadItemDto> = emptyList(),
) : SuccessEnvelope

/** 批量上传的逐文件结果：成功带 `id`，内容已存在时 `existed` 为 true，失败带 `error`。 */
@Serializable
public data class EmojiBatchUploadItemDto(
    @SerialName("filename") public val filename: String = "",
    @SerialName("success") public val success: Boolean = false,
    @SerialName("id") public val id: Long? = null,
    @SerialName("existed") public val existed: Boolean = false,
    @SerialName("error") public val error: String? = null,
)

/**
 * 表情包单条修改的响应
 * （`PATCH /api/webui/emoji/{emoji_id}`、`POST /api/webui/emoji/{emoji_id}/ban` 与 `register`）。
 *
 * 单文件上传的响应结构相同，也用它承载。
 */
@Serializable
public data class EmojiMutationResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: EmojiResponseDto? = null,
) : SuccessEnvelope

/** 单条表情包详情（`GET /api/webui/emoji/{emoji_id}`）。 */
@Serializable
public data class EmojiDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: EmojiResponseDto? = null,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 修改表情包的请求体（`PATCH /api/webui/emoji/{emoji_id}`）。
 *
 * 只传要改的键；`description` 与 `emotion` 同传时服务端优先 `description`，
 * 只传 `emotion` 时它的归一化结果覆盖写入 `description`。
 */
@Serializable
public data class EmojiUpdateRequestDto(
    @SerialName("description") public val description: String? = null,
    @SerialName("is_registered") public val isRegistered: Boolean? = null,
    @SerialName("is_banned") public val isBanned: Boolean? = null,
    @SerialName("emotion") public val emotion: String? = null,
)

/** 本地用户表情的一条记录（契约快照的 items 元素）；`created_at` 是文件 mtime 的 UTC epoch 秒。 */
@Serializable
public data class UserEmojiDto(
    @SerialName("id") public val id: String = "",
    @SerialName("content_type") public val contentType: String = "image/png",
    @SerialName("content_url") public val contentUrl: String = "",
    @SerialName("created_at") public val createdAt: Double = 0.0,
)

/** 本地用户表情列表（`GET /api/webui/user-emojis`）；响应没有 `success` 字段。 */
@Serializable
public data class UserEmojiListResponseDto(
    @SerialName("items") public val items: List<UserEmojiDto> = emptyList(),
    @SerialName("limit") public val limit: Int = 0,
)

/** 新增本地用户表情的响应（`POST /api/webui/user-emojis`）；响应没有 `success` 字段。 */
@Serializable
public data class UserEmojiCreateResponseDto(
    @SerialName("item") public val item: UserEmojiDto = UserEmojiDto(),
)

/** 删除本地用户表情的响应（`DELETE /api/webui/user-emojis/{emoji_id}`）；`id` 回显请求里的原文。 */
@Serializable
public data class UserEmojiDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("id") public val id: String = "",
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * WebUI 本地用户头像上传的响应（`PUT /api/webui/avatar/webui-user`）。
 *
 * `avatar_url` 的 `platform` 固定是 `internal`，`v` 是文件 `mtime_ns`，可用于击穿客户端缓存。
 */
@Serializable
public data class WebuiAvatarUploadResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("avatar_url") public val avatarUrl: String = "",
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope
