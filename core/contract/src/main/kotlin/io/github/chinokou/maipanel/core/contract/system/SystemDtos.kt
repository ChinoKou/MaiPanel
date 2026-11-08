package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 实例状态的响应（`GET /api/webui/system/status`）。 */
@Serializable
public data class SystemStatusDto(
    @SerialName("running") public val running: Boolean,
    @SerialName("uptime") public val uptime: Double,
    @SerialName("version") public val version: String,
    @SerialName("start_time") public val startTime: String,
)

/** 公告列表的响应（`GET /api/webui/news`）。 */
@Serializable
public data class NewsDto(
    @SerialName("items") public val items: List<NewsItemDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("updated_at") public val updatedAt: String = "",
)

/** 一条公告；字段全部可缺省，服务端会丢弃没有标题的条目。 */
@Serializable
public data class NewsItemDto(
    @SerialName("id") public val id: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("url") public val url: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("published_at") public val publishedAt: String = "",
    @SerialName("pinned") public val pinned: Boolean = false,
)

/** 更新提示的响应（`GET /api/webui/system/update-notice`）。 */
@Serializable
public data class UpdateNoticeDto(
    @SerialName("pending") public val pending: Boolean,
    @SerialName("current_version") public val currentVersion: String = "",
    @SerialName("from_version") public val fromVersion: String? = null,
    @SerialName("versions") public val versions: List<String> = emptyList(),
    @SerialName("content") public val content: String = "",
    @SerialName("incompatible_plugins") public val incompatiblePlugins: List<IncompatiblePluginDto> = emptyList(),
)

/** 因主程序升级而不再兼容的已安装插件。 */
@Serializable
public data class IncompatiblePluginDto(
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("installed_version") public val installedVersion: String = "",
    @SerialName("host_min_version") public val hostMinVersion: String = "",
    @SerialName("host_max_version") public val hostMaxVersion: String = "",
    @SerialName("update_status") public val updateStatus: String = "",
    @SerialName("update_version") public val updateVersion: String? = null,
)

/** 确认更新提示的结果（`POST /api/webui/system/update-notice/ack`）。 */
@Serializable
public data class UpdateNoticeAckDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("version") public val version: String = "",
) : SuccessEnvelope

/**
 * 本地存储概览（`GET /api/webui/system/local-cache` 的响应）。
 *
 * 概览的 `database.tables` 恒为空数组，这里不建模表级明细。缺失字段按缺省处理。
 */
@Serializable
public data class LocalCacheStatsDto(
    @SerialName("directories") public val directories: List<LocalCacheDirectoryDto> = emptyList(),
    @SerialName("database") public val database: LocalCacheDatabaseDto = LocalCacheDatabaseDto(),
)

/** 一个缓存目录的统计（固定为 images、emoji、logs 三项）。 */
@Serializable
public data class LocalCacheDirectoryDto(
    @SerialName("key") public val key: String = "",
    @SerialName("label") public val label: String = "",
    @SerialName("path") public val path: String = "",
    @SerialName("exists") public val exists: Boolean = false,
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("db_records") public val dbRecords: Long = 0,
)

/** 数据库文件级统计；`free_size` 是空闲页字节数，不是磁盘剩余容量。 */
@Serializable
public data class LocalCacheDatabaseDto(
    @SerialName("files") public val files: List<LocalCacheDatabaseFileDto> = emptyList(),
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("page_size") public val pageSize: Long = 0,
    @SerialName("page_count") public val pageCount: Long = 0,
    @SerialName("freelist_count") public val freelistCount: Long = 0,
    @SerialName("free_size") public val freeSize: Long = 0,
)

/** 数据库目录下的一个文件（主库文件、WAL 与 SHM）。 */
@Serializable
public data class LocalCacheDatabaseFileDto(
    @SerialName("path") public val path: String = "",
    @SerialName("exists") public val exists: Boolean = false,
    @SerialName("size") public val size: Long = 0,
)

/** 历史版本更新记录的分页结果（`GET /api/webui/system/update-history`）。 */
@Serializable
public data class UpdateHistoryDto(
    @SerialName("entries") public val entries: List<UpdateHistoryEntryDto> = emptyList(),
    @SerialName("next_offset") public val nextOffset: Int = 0,
    @SerialName("has_more") public val hasMore: Boolean = false,
)

/** 一个版本的更新记录；[content] 含标题行的完整 Markdown 原文。 */
@Serializable
public data class UpdateHistoryEntryDto(
    @SerialName("version") public val version: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("content") public val content: String = "",
)
