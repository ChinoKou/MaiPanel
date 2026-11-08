package io.github.chinokou.maipanel.core.contract.dataTransfer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 数据迁移任务（`DataTransferJobResponse`，契约快照 `data-transfer.md` 第 0 节）。
 *
 * 导入导出任务状态大部分只存在服务端进程内存，进程重启会丢掉进行中的任务。字段恒全量返回，
 * 缺省时取 null 或 0。[kind] 与 [status] 保留服务端原始字符串，由 `DataTransferParsers.kt` 归一；
 * [completedAt] 与 [expiresAt] 是秒级 Unix 时间戳，可能带小数，保留原值。
 */
@Serializable
public data class DataTransferJobDto(
    @SerialName("job_id") public val jobId: String = "",
    @SerialName("kind") public val kind: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("progress") public val progress: Int = 0,
    @SerialName("message") public val message: String = "",
    @SerialName("total_files") public val totalFiles: Long = 0,
    @SerialName("processed_files") public val processedFiles: Long = 0,
    @SerialName("total_bytes") public val totalBytes: Long = 0,
    @SerialName("processed_bytes") public val processedBytes: Long = 0,
    @SerialName("filename") public val filename: String? = null,
    @SerialName("download_url") public val downloadUrl: String? = null,
    @SerialName("manifest") public val manifest: DataTransferManifestDto? = null,
    @SerialName("error") public val error: String? = null,
    @SerialName("completed_at") public val completedAt: Double? = null,
    @SerialName("expires_at") public val expiresAt: Double? = null,
    @SerialName("archive_bytes") public val archiveBytes: Long = 0,
)

/**
 * 导出包里的 `manifest.json`（zip 的第一个条目）。
 *
 * 导出完成或导入解析成功后任务才有这个字段。[included] 是本次包含的顶层目录名，
 * [parts] 是各顶层目录的统计，键与 [included] 的取值相同。
 */
@Serializable
public data class DataTransferManifestDto(
    @SerialName("format") public val format: String = "",
    @SerialName("format_version") public val formatVersion: Int = 0,
    @SerialName("created_at") public val createdAt: String = "",
    @SerialName("maibot_version") public val maibotVersion: String = "",
    @SerialName("included") public val included: List<String> = emptyList(),
    @SerialName("parts") public val parts: Map<String, DataTransferManifestPartDto> = emptyMap(),
)

/** 导出包中一个顶层目录的统计（`manifest.parts` 的取值）。 */
@Serializable
public data class DataTransferManifestPartDto(
    @SerialName("file_count") public val fileCount: Long = 0,
    @SerialName("total_bytes") public val totalBytes: Long = 0,
)

/** 创建导出任务的请求（`POST /api/webui/data-transfer/export`）；`config` 与 `data` 恒导出。 */
@Serializable
public data class DataTransferExportRequestDto(
    @SerialName("include_plugins") public val includePlugins: Boolean = false,
    @SerialName("include_logs") public val includeLogs: Boolean = false,
)

/**
 * 创建导入任务的结果（`POST /api/webui/data-transfer/import`）。
 *
 * 上传本体同步完成，导入执行与包校验在服务端后台；响应只有 [jobId] 与 [status]，进度要再查
 * `GET /api/webui/data-transfer/jobs/{job_id}`。
 */
@Serializable
public data class DataTransferImportCreatedDto(
    @SerialName("job_id") public val jobId: String = "",
    @SerialName("status") public val status: String = "",
)
