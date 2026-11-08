package io.github.chinokou.maipanel.core.contract.files

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 文件列表的响应（`GET /api/webui/files`，契约快照 `files.md`）。
 *
 * 列表按 `created_at` 降序、`file_ref` 升序排列，只含 `state != "deleted"` 的条目。
 */
@Serializable
public data class FileListResponseDto(
    @SerialName("items") public val items: List<FileAssetDto> = emptyList(),
    @SerialName("usage") public val usage: FileUsageDto = FileUsageDto(),
)

/** 实例的文件存储用量与上限（列表响应的 `usage`）。 */
@Serializable
public data class FileUsageDto(
    @SerialName("used_bytes") public val usedBytes: Long = 0,
    @SerialName("reserved_bytes") public val reservedBytes: Long = 0,
    @SerialName("max_bytes") public val maxBytes: Long = 0,
    @SerialName("max_file_bytes") public val maxFileBytes: Long = 0,
)

/**
 * 附件对象（列表项、按聊天流上传、聊天附件上传与令牌上传通道共用的视图）。
 *
 * 公共字段在全部响应里都有；[sessionIds]、[chats]、[parseState] 与 [parseError] 只出现在列表项，
 * 其他端点省略这些字段，解码时取缺省值。[createdAt] 与 [accessedAt] 是秒级 Unix 时间戳，可能带小数，
 * 保留服务端原值。[origin]、[state] 与 [parseState] 保留服务端原始字符串，由 `FilesParsers.kt` 归一为枚举。
 */
@Serializable
public data class FileAssetDto(
    @SerialName("file_ref") public val fileRef: String,
    @SerialName("name") public val name: String,
    @SerialName("mime_type") public val mimeType: String,
    @SerialName("size") public val size: Long,
    @SerialName("sha256") public val sha256: String,
    @SerialName("origin") public val origin: String,
    @SerialName("state") public val state: String,
    @SerialName("error") public val error: String,
    @SerialName("created_at") public val createdAt: Double,
    @SerialName("accessed_at") public val accessedAt: Double,
    @SerialName("session_ids") public val sessionIds: List<String> = emptyList(),
    @SerialName("chats") public val chats: List<FileChatDto> = emptyList(),
    @SerialName("parse_state") public val parseState: String = "",
    @SerialName("parse_error") public val parseError: String = "",
)

/**
 * 聊天会话的展示项（附件列表项的 `chats` 数组元素，也是 `GET /api/webui/files/chats` 的数组元素）。
 *
 * 会话已被移除时 [name] 为服务端给出的「已移除的聊天」，没有名字时为「未命名聊天」。
 */
@Serializable
public data class FileChatDto(
    @SerialName("session_id") public val sessionId: String,
    @SerialName("name") public val name: String,
)

/** 下载准备的结果（`POST /api/webui/files/{file_ref}/download`）。 */
@Serializable
public data class FileDownloadTicketDto(
    @SerialName("url") public val url: String,
)

/** 把附件作为文件消息发送到聊天流的请求（`POST /api/webui/files/{file_ref}/send`）。 */
@Serializable
public data class FileSendRequestDto(
    @SerialName("session_id") public val sessionId: String,
)

/**
 * 发送附件的结果（`POST /api/webui/files/{file_ref}/send`）。
 *
 * [status] 保留服务端原始字符串，由 `FilesParsers.kt` 归一；`unknown` 表示发送超时或没有拿到回执，
 * 服务端要求此时不要自动重试，避免产生重复附件。
 */
@Serializable
public data class FileSendResultDto(
    @SerialName("file_ref") public val fileRef: String,
    @SerialName("status") public val status: String,
    @SerialName("message_id") public val messageId: String? = null,
    @SerialName("retry_automatically") public val retryAutomatically: Boolean,
)

/**
 * 文本附件的分页读取结果（`GET /api/webui/files/{file_ref}/text`）。
 *
 * [offset] 与 [nextOffset] 按字符偏移计，与字节偏移无关；[untrustedContent] 固定为 true，内容按不可信文本处理。
 */
@Serializable
public data class FileTextPageDto(
    @SerialName("file_ref") public val fileRef: String,
    @SerialName("text") public val text: String,
    @SerialName("offset") public val offset: Int,
    @SerialName("next_offset") public val nextOffset: Int,
    @SerialName("total_characters") public val totalCharacters: Int,
    @SerialName("untrusted_content") public val untrustedContent: Boolean,
)
