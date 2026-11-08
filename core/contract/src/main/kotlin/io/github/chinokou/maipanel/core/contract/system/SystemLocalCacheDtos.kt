package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 本地缓存清理的请求体（`POST /api/webui/system/local-cache/cleanup`）。
 *
 * [target] 取 `images`、`emoji`、`log_files` 或 `database_logs`；[tables] 只在 `database_logs` 时使用，
 * 取 `/local-cache/database` 里 `cleanup_supported=true` 的表名；[databaseMode] 取 `all` 或
 * `older_than_days`，后者必须给 [olderThanDays]。
 */
@Serializable
public data class LocalCacheCleanupRequestDto(
    @SerialName("target") public val target: String,
    @SerialName("tables") public val tables: List<String> = emptyList(),
    @SerialName("database_mode") public val databaseMode: String = "all",
    @SerialName("older_than_days") public val olderThanDays: Int? = null,
    @SerialName("vacuum_after_cleanup") public val vacuumAfterCleanup: Boolean = true,
)

/**
 * 清理与删除的结果（契约快照 `system.md` 的 LocalCacheCleanupResponse），五个删除与清理端点共用。
 *
 * 未涉及的字段保持缺省：例如删除 data 条目时 [target] 固定 `data`、[vacuumed] 为 false、
 * [databaseSizeBefore] 与 [databaseSizeAfter] 为 null。
 */
@Serializable
public data class LocalCacheCleanupResultDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("target") public val target: String = "",
    @SerialName("removed_files") public val removedFiles: Long = 0,
    @SerialName("removed_bytes") public val removedBytes: Long = 0,
    @SerialName("removed_records") public val removedRecords: Long = 0,
    @SerialName("vacuumed") public val vacuumed: Boolean = false,
    @SerialName("database_size_before") public val databaseSizeBefore: Long? = null,
    @SerialName("database_size_after") public val databaseSizeAfter: Long? = null,
    @SerialName("reclaimed_bytes") public val reclaimedBytes: Long = 0,
) : SuccessEnvelope

/** data 目录单层浏览的结果（`GET /api/webui/system/local-cache/data-entries`）。 */
@Serializable
public data class DataEntriesDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("root_path") public val rootPath: String = "",
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("current_path") public val currentPath: String = "",
    @SerialName("parent_path") public val parentPath: String? = null,
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("total") public val total: Long = 0,
    @SerialName("data") public val data: List<DataEntryDto> = emptyList(),
) : SuccessEnvelope

/**
 * data 目录中的一个条目（契约快照的 data 元素）。
 *
 * [kind] 取 `file` 或 `directory`；[protectedEntry] 为 true 时删除端点会拒绝，[protectionReason]
 * 是受保护原因的中文说明。
 */
@Serializable
public data class DataEntryDto(
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("full_path") public val fullPath: String = "",
    @SerialName("kind") public val kind: String = "",
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("modified_time") public val modifiedTimeSeconds: Double = 0.0,
    @SerialName("protected") public val protectedEntry: Boolean = false,
    @SerialName("protection_reason") public val protectionReason: String? = null,
)

/** 删除一个 data 条目的请求体（`DELETE /api/webui/system/local-cache/data-entries`）。 */
@Serializable
public data class DeleteDataEntryRequestDto(
    @SerialName("relative_path") public val relativePath: String,
)

/** 数据库存储明细（`GET /api/webui/system/local-cache/database`）。 */
@Serializable
public data class DatabaseStorageDto(
    @SerialName("files") public val files: List<LocalCacheDatabaseFileDto> = emptyList(),
    @SerialName("tables") public val tables: List<DatabaseTableDto> = emptyList(),
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("page_size") public val pageSize: Long = 0,
    @SerialName("page_count") public val pageCount: Long = 0,
    @SerialName("freelist_count") public val freelistCount: Long = 0,
    @SerialName("free_size") public val freeSize: Long = 0,
)

/**
 * 一张表的存储明细（契约快照的 tables 元素）。
 *
 * [sizeSource] 取 `dbstat` 或 `estimated`，后者是按最多 200 行采样外推的近似值；[cleanupSupported]
 * 为 true 的表才能进清理请求的 [LocalCacheCleanupRequestDto.tables]。
 */
@Serializable
public data class DatabaseTableDto(
    @SerialName("name") public val name: String = "",
    @SerialName("rows") public val rows: Long = 0,
    @SerialName("size") public val size: Long = 0,
    @SerialName("size_source") public val sizeSource: String = "estimated",
    @SerialName("label") public val label: String = "",
    @SerialName("category") public val category: String = "其他",
    @SerialName("description") public val description: String = "",
    @SerialName("cleanup_supported") public val cleanupSupported: Boolean = false,
    @SerialName("cleanup_date_column") public val cleanupDateColumn: String? = null,
)

/** 数据库 VACUUM 的结果（`POST /api/webui/system/local-cache/database/vacuum`）。 */
@Serializable
public data class DatabaseVacuumDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("database_size_before") public val databaseSizeBefore: Long = 0,
    @SerialName("database_size_after") public val databaseSizeAfter: Long = 0,
    @SerialName("reclaimed_bytes") public val reclaimedBytes: Long = 0,
    @SerialName("checkpoint_busy") public val checkpointBusy: Long = 0,
    @SerialName("checkpoint_log") public val checkpointLog: Long = 0,
    @SerialName("checkpointed") public val checkpointed: Long = 0,
) : SuccessEnvelope

/**
 * 缓存图片列表（`GET /api/webui/system/local-cache/images`）。
 *
 * [total] 与 [totalSize] 是过滤后的口径，[dateGroups] 始终按过滤前的全部条目汇总；[page] 超出范围时
 * [data] 为空数组而不是报错。
 */
@Serializable
public data class CacheImageListDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("target") public val target: String = "",
    @SerialName("total") public val total: Long = 0,
    @SerialName("page") public val page: Int = 1,
    @SerialName("page_size") public val pageSize: Int = 40,
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("data") public val data: List<CacheImageDto> = emptyList(),
    @SerialName("date_groups") public val dateGroups: List<CacheImageDateGroupDto> = emptyList(),
) : SuccessEnvelope

/**
 * 一个缓存图片文件（契约快照的 data 元素）。
 *
 * [dbId]、[imageHash]、[isRegistered]、[isBanned] 与 [noFileFlag] 在数据库没有对应登记时为 null。
 */
@Serializable
public data class CacheImageDto(
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("file_name") public val fileName: String = "",
    @SerialName("full_path") public val fullPath: String = "",
    @SerialName("size") public val size: Long = 0,
    @SerialName("modified_time") public val modifiedTimeSeconds: Double = 0.0,
    @SerialName("format") public val format: String = "",
    @SerialName("db_id") public val dbId: Long? = null,
    @SerialName("image_hash") public val imageHash: String? = null,
    @SerialName("description") public val description: String = "",
    @SerialName("is_registered") public val isRegistered: Boolean? = null,
    @SerialName("is_banned") public val isBanned: Boolean? = null,
    @SerialName("no_file_flag") public val noFileFlag: Boolean? = null,
)

/** 按本地日期汇总的缓存条目数（契约快照的 date_groups 元素）。 */
@Serializable
public data class CacheImageDateGroupDto(
    @SerialName("date") public val date: String = "",
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_size") public val totalSize: Long = 0,
)

/** 删除单张缓存图片或表情的请求体（`DELETE /api/webui/system/local-cache/images`）。 */
@Serializable
public data class DeleteCacheImageRequestDto(
    @SerialName("target") public val target: String,
    @SerialName("relative_path") public val relativePath: String,
)

/**
 * 批量删除缓存图片的请求体（`DELETE /api/webui/system/local-cache/images/bulk`）。
 *
 * [mode] 取 `date_range` 或 `older_than_recent_days`；前者用 [startDate] 与 [endDate]（至少给一个），
 * 后者用 [keepRecentDays]（1、7 或 30）。
 */
@Serializable
public data class BulkDeleteCacheImagesRequestDto(
    @SerialName("target") public val target: String,
    @SerialName("mode") public val mode: String,
    @SerialName("start_date") public val startDate: String? = null,
    @SerialName("end_date") public val endDate: String? = null,
    @SerialName("keep_recent_days") public val keepRecentDays: Int? = null,
)

/** 日志目录列表（`GET /api/webui/system/local-cache/log-directories`）。 */
@Serializable
public data class LogDirectoryListDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("total") public val total: Long = 0,
    @SerialName("data") public val data: List<LogDirectoryDto> = emptyList(),
) : SuccessEnvelope

/**
 * 一个可清理的日志目录（契约快照的 data 元素）。
 *
 * [rootFilesOnly] 为 true 表示“logs 根下的散文件”虚拟条目，此时 [relativePath] 为空串、
 * [name] 为“根目录文件”、[depth] 为 0。
 */
@Serializable
public data class LogDirectoryDto(
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("full_path") public val fullPath: String = "",
    @SerialName("depth") public val depth: Int = 0,
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_size") public val totalSize: Long = 0,
    @SerialName("modified_time") public val modifiedTimeSeconds: Double = 0.0,
    @SerialName("root_files_only") public val rootFilesOnly: Boolean = false,
)

/** 清理一个日志目录的请求体（`DELETE /api/webui/system/local-cache/log-directories`）。 */
@Serializable
public data class CleanupLogDirectoryRequestDto(
    @SerialName("relative_path") public val relativePath: String,
)
