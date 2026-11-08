package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 记忆域第三组的 DTO（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `memory.md` 第 12、13、14、15 节）。
 *
 * 本组端点全部需要鉴权，业务失败以 HTTP 200 加 `success:false` 加 `error` 呈现；响应 DTO 实现
 * `SuccessEnvelope`，把服务端的 `error` 接到信封的 `message` 上。个别成功响应也带 `message`
 * （图片状态块、记忆包卸载回执），这些字段按原名保留为 `serverMessage`。
 * 时间字段一律是 UTC epoch 秒（浮点），由 MemoryImportParsers.kt 归一为 Instant；记忆包清单的
 * `created_at` 是 ISO-8601 文本，单独解析。任务状态、来源等枚举保留服务端原文，解析函数把未知取值
 * 归为 Unknown 且不抛出异常。
 */

// ---------------------------------------------------------------------------------------------------
// 第 12 节：记忆导入
// ---------------------------------------------------------------------------------------------------

/** 可作为导入目标的一个聊天流（`GET /api/webui/memory/import/chat-targets` 的 `data` 元素）。 */
@Serializable
public data class MemoryImportChatTargetDto(
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("scope") public val scope: String? = null,
    @SerialName("is_group") public val isGroup: Boolean = false,
    @SerialName("last_active_at") public val lastActiveAt: Double? = null,
)

/** 导入目标聊天流列表；字段受服务端 `response_model` 过滤，额外字段不会出现。 */
@Serializable
public data class MemoryImportChatTargetsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: List<MemoryImportChatTargetDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 导入路径别名到绝对目录的映射；四个键的服务端含义见契约快照第 12 节。 */
@Serializable
public data class MemoryImportPathAliasesDto(
    @SerialName("raw") public val raw: String = "",
    @SerialName("lpmm") public val lpmm: String = "",
    @SerialName("maibot") public val maibot: String = "",
    @SerialName("converted") public val converted: String = "",
)

/**
 * 导入运行时的限制与默认值（`GET /api/webui/memory/import/settings` 的 `settings`）。
 *
 * `llm_retry` 与 `timeout` 是嵌套配置块，字段集由服务端决定，按 JSON 对象保留。
 */
@Serializable
public data class MemoryImportSettingsDto(
    @SerialName("max_queue_size") public val maxQueueSize: Int = 0,
    @SerialName("max_files_per_task") public val maxFilesPerTask: Int = 0,
    @SerialName("max_file_size_mb") public val maxFileSizeMb: Int = 0,
    @SerialName("max_paste_chars") public val maxPasteChars: Int = 0,
    @SerialName("default_file_concurrency") public val defaultFileConcurrency: Int = 0,
    @SerialName("default_chunk_concurrency") public val defaultChunkConcurrency: Int = 0,
    @SerialName("default_narrative_window_size") public val defaultNarrativeWindowSize: Int = 0,
    @SerialName("default_narrative_overlap") public val defaultNarrativeOverlap: Int = 0,
    @SerialName("default_factual_target_size") public val defaultFactualTargetSize: Int = 0,
    @SerialName("max_chunk_chars") public val maxChunkChars: Int = 0,
    @SerialName("max_file_concurrency") public val maxFileConcurrency: Int = 0,
    @SerialName("max_chunk_concurrency") public val maxChunkConcurrency: Int = 0,
    @SerialName("poll_interval_ms") public val pollIntervalMs: Int = 0,
    @SerialName("maibot_source_db_default") public val maibotSourceDbDefault: String = "",
    @SerialName("maibot_target_data_dir") public val maibotTargetDataDir: String = "",
    @SerialName("path_aliases") public val pathAliases: MemoryImportPathAliasesDto = MemoryImportPathAliasesDto(),
    @SerialName("llm_retry") public val llmRetry: JsonObject = JsonObject(emptyMap()),
    @SerialName("timeout") public val timeout: JsonObject = JsonObject(emptyMap()),
)

/** 导入说明文档与当时的导入设置（`GET /api/webui/memory/import/guide`）。 */
@Serializable
public data class MemoryImportGuideResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("source") public val source: String = "",
    @SerialName("path") public val path: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("settings") public val settings: MemoryImportSettingsDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 导入任务摘要（任务列表的 `items` 元素，也是各创建端点返回的 `task`）。 */
@Serializable
public data class MemoryImportTaskDto(
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("current_step") public val currentStep: String = "",
    @SerialName("total_chunks") public val totalChunks: Int = 0,
    @SerialName("done_chunks") public val doneChunks: Int = 0,
    @SerialName("failed_chunks") public val failedChunks: Int = 0,
    @SerialName("cancelled_chunks") public val cancelledChunks: Int = 0,
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("error") public val taskError: String = "",
    @SerialName("file_count") public val fileCount: Int = 0,
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("finished_at") public val finishedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("task_kind") public val taskKind: String = "",
    @SerialName("schema_detected") public val schemaDetected: String = "",
    @SerialName("artifact_paths") public val artifactPaths: Map<String, String> = emptyMap(),
    @SerialName("rollback_info") public val rollbackInfo: JsonObject = JsonObject(emptyMap()),
    @SerialName("retry_parent_task_id") public val retryParentTaskId: String = "",
    @SerialName("retry_summary") public val retrySummary: JsonObject = JsonObject(emptyMap()),
    @SerialName("cancel_requested_at") public val cancelRequestedAt: Double? = null,
    @SerialName("cancel_origin") public val cancelOrigin: String = "",
)

/** 导入任务里的一个文件；[chunks] 只在 `include_chunks=true` 时出现。 */
@Serializable
public data class MemoryImportTaskFileDto(
    @SerialName("file_id") public val fileId: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("source_kind") public val sourceKind: String = "",
    @SerialName("input_mode") public val inputMode: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("current_step") public val currentStep: String = "",
    @SerialName("detected_strategy_type") public val detectedStrategyType: String = "",
    @SerialName("total_chunks") public val totalChunks: Int = 0,
    @SerialName("done_chunks") public val doneChunks: Int = 0,
    @SerialName("failed_chunks") public val failedChunks: Int = 0,
    @SerialName("cancelled_chunks") public val cancelledChunks: Int = 0,
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("error") public val fileError: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("source_path") public val sourcePath: String = "",
    @SerialName("content_hash") public val contentHash: String = "",
    @SerialName("imported_sources") public val importedSources: List<String> = emptyList(),
    @SerialName("retry_chunk_indexes") public val retryChunkIndexes: List<Int> = emptyList(),
    @SerialName("retry_mode") public val retryMode: String = "",
    @SerialName("warning_count") public val warningCount: Int = 0,
    @SerialName("warnings") public val warnings: List<String> = emptyList(),
    @SerialName("chunks") public val chunks: List<MemoryImportChunkDto> = emptyList(),
)

/** 导入任务里的一个分块；`failed_at` 是服务端给出的文本，按原文保留。 */
@Serializable
public data class MemoryImportChunkDto(
    @SerialName("chunk_id") public val chunkId: String = "",
    @SerialName("index") public val index: Int = 0,
    @SerialName("chunk_type") public val chunkType: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("step") public val step: String = "",
    @SerialName("failed_at") public val failedAt: String = "",
    @SerialName("retryable") public val retryable: Boolean = false,
    @SerialName("error") public val chunkError: String = "",
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("content_preview") public val contentPreview: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/**
 * 导入任务详情（`GET /api/webui/memory/import/tasks/{task_id}` 的 `task`）。
 *
 * 服务端把任务摘要的字段与 `params`、`files` 平铺在同一个对象里；未知结构（`params`）按 JSON 对象保留。
 */
@Serializable
public data class MemoryImportTaskDetailDto(
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("current_step") public val currentStep: String = "",
    @SerialName("total_chunks") public val totalChunks: Int = 0,
    @SerialName("done_chunks") public val doneChunks: Int = 0,
    @SerialName("failed_chunks") public val failedChunks: Int = 0,
    @SerialName("cancelled_chunks") public val cancelledChunks: Int = 0,
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("error") public val taskError: String = "",
    @SerialName("file_count") public val fileCount: Int = 0,
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("finished_at") public val finishedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("task_kind") public val taskKind: String = "",
    @SerialName("schema_detected") public val schemaDetected: String = "",
    @SerialName("artifact_paths") public val artifactPaths: Map<String, String> = emptyMap(),
    @SerialName("rollback_info") public val rollbackInfo: JsonObject = JsonObject(emptyMap()),
    @SerialName("retry_parent_task_id") public val retryParentTaskId: String = "",
    @SerialName("retry_summary") public val retrySummary: JsonObject = JsonObject(emptyMap()),
    @SerialName("cancel_requested_at") public val cancelRequestedAt: Double? = null,
    @SerialName("cancel_origin") public val cancelOrigin: String = "",
    @SerialName("params") public val params: JsonObject = JsonObject(emptyMap()),
    @SerialName("files") public val files: List<MemoryImportTaskFileDto> = emptyList(),
)

/** 导入任务列表与当前导入设置（`GET /api/webui/memory/import/tasks`）。 */
@Serializable
public data class MemoryImportTaskListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryImportTaskDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("settings") public val settings: MemoryImportSettingsDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 导入任务详情响应；任务不存在时是 200 加业务失败与 `task:null`。 */
@Serializable
public data class MemoryImportTaskDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task") public val task: MemoryImportTaskDetailDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 「创建任务」「取消任务」「重试任务」共用的响应（`{ "success": <bool>, "task": <摘要>, "error": <string> }`）。
 *
 * 取消已结束的任务仍然 `success:true`，任务状态以返回的 `task.status` 为准。
 */
@Serializable
public data class MemoryImportTaskSummaryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task") public val task: MemoryImportTaskDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 导入设置响应（`GET /api/webui/memory/import/settings`）。 */
@Serializable
public data class MemoryImportSettingsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("settings") public val settings: MemoryImportSettingsDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 导入路径别名响应（`GET /api/webui/memory/import/path-aliases`）。 */
@Serializable
public data class MemoryImportPathAliasesResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("path_aliases") public val pathAliases: MemoryImportPathAliasesDto = MemoryImportPathAliasesDto(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 分页读取某个导入文件的分块（`GET .../tasks/{task_id}/chunks/{file_id}`）。 */
@Serializable
public data class MemoryImportChunksResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("file_id") public val fileId: String = "",
    @SerialName("offset") public val offset: Int = 0,
    @SerialName("limit") public val limit: Int = 0,
    @SerialName("total") public val total: Int = 0,
    @SerialName("file") public val file: MemoryImportTaskFileDto? = null,
    @SerialName("items") public val items: List<MemoryImportChunkDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 解析「别名 + 相对路径」的请求（`POST /api/webui/memory/import/resolve-path`）。
 *
 * `alias` 只接受 `raw`、`lpmm`、`maibot`、`converted`；`relative_path` 不允许绝对路径与盘符。
 */
@Serializable
public data class MemoryImportResolvePathRequestDto(
    @SerialName("alias") public val alias: String,
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("must_exist") public val mustExist: Boolean = true,
)

/**
 * 路径解析结果（`POST /api/webui/memory/import/resolve-path`）。
 *
 * 成功响应没有 `success` 字段；失败时服务端返回 `{"success": false, "error": <string>}`，
 * 因此 `success` 缺省为 true。
 */
@Serializable
public data class MemoryImportResolvePathResponseDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("alias") public val alias: String = "",
    @SerialName("relative_path") public val relativePath: String = "",
    @SerialName("resolved_path") public val resolvedPath: String = "",
    @SerialName("exists") public val exists: Boolean = false,
    @SerialName("is_file") public val isFile: Boolean = false,
    @SerialName("is_dir") public val isDir: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 创建 LPMM 转换任务（`POST /api/webui/memory/import/lpmm-convert`）。
 *
 * 全部键留空表示使用服务端默认值：`alias=lpmm`、`target_alias=converted`、`dimension` 取服务的
 * `embedding.dimension`、`batch_size=1024`。
 */
@Serializable
public data class MemoryImportLpmmConvertRequestDto(
    @SerialName("alias") public val alias: String? = null,
    @SerialName("relative_path") public val relativePath: String? = null,
    @SerialName("target_alias") public val targetAlias: String? = null,
    @SerialName("target_relative_path") public val targetRelativePath: String? = null,
    @SerialName("dimension") public val dimension: Int? = null,
    @SerialName("batch_size") public val batchSize: Int? = null,
)

/**
 * 创建 LPMM OpenIE 导入任务（`POST /api/webui/memory/import/lpmm-openie`）。
 *
 * `scope_type` 与 `chat_id` 必须自洽；`input_mode` 在本端点固定按 json 处理。
 */
@Serializable
public data class MemoryImportLpmmOpenieRequestDto(
    @SerialName("alias") public val alias: String? = null,
    @SerialName("relative_path") public val relativePath: String? = null,
    @SerialName("include_all_json") public val includeAllJson: Boolean? = null,
    @SerialName("input_mode") public val inputMode: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("dedupe_policy") public val dedupePolicy: String? = null,
    @SerialName("llm_enabled") public val llmEnabled: Boolean? = null,
    @SerialName("file_concurrency") public val fileConcurrency: Int? = null,
    @SerialName("chunk_concurrency") public val chunkConcurrency: Int? = null,
    @SerialName("force") public val force: Boolean? = null,
    @SerialName("clear_manifest") public val clearManifest: Boolean? = null,
)

/**
 * 创建 MaiBot 迁移任务（`POST /api/webui/memory/import/maibot-migration`）。
 *
 * `time_from` 与 `time_to` 是字符串形式的服务端时间，原样透传；`start_id` 与 `end_id` 都是消息 id 界。
 */
@Serializable
public data class MemoryImportMaiBotMigrationRequestDto(
    @SerialName("source_db") public val sourceDb: String? = null,
    @SerialName("time_from") public val timeFrom: String? = null,
    @SerialName("time_to") public val timeTo: String? = null,
    @SerialName("stream_ids") public val streamIds: List<String>? = null,
    @SerialName("group_ids") public val groupIds: List<String>? = null,
    @SerialName("user_ids") public val userIds: List<String>? = null,
    @SerialName("start_id") public val startId: Int? = null,
    @SerialName("end_id") public val endId: Int? = null,
    @SerialName("read_batch_size") public val readBatchSize: Int? = null,
    @SerialName("commit_window_rows") public val commitWindowRows: Int? = null,
    @SerialName("embed_batch_size") public val embedBatchSize: Int? = null,
    @SerialName("entity_embed_batch_size") public val entityEmbedBatchSize: Int? = null,
    @SerialName("embed_workers") public val embedWorkers: Int? = null,
    @SerialName("max_errors") public val maxErrors: Int? = null,
    @SerialName("log_every") public val logEvery: Int? = null,
    @SerialName("preview_limit") public val previewLimit: Int? = null,
    @SerialName("no_resume") public val noResume: Boolean? = null,
    @SerialName("reset_state") public val resetState: Boolean? = null,
    @SerialName("dry_run") public val dryRun: Boolean? = null,
    @SerialName("verify_only") public val verifyOnly: Boolean? = null,
)

/**
 * 创建粘贴导入任务（`POST /api/webui/memory/import/paste`）。
 *
 * `content` 必填，长度受服务端 `max_paste_chars` 限制；`input_mode` 取 `text` 或 `json`。
 */
@Serializable
public data class MemoryImportPasteRequestDto(
    @SerialName("content") public val content: String,
    @SerialName("name") public val name: String? = null,
    @SerialName("input_mode") public val inputMode: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("chat_log") public val chatLog: Boolean? = null,
    @SerialName("chat_reference_time") public val chatReferenceTime: String? = null,
    @SerialName("strategy_override") public val strategyOverride: String? = null,
    @SerialName("llm_enabled") public val llmEnabled: Boolean? = null,
    @SerialName("dedupe_policy") public val dedupePolicy: String? = null,
    @SerialName("narrative_window_size") public val narrativeWindowSize: Int? = null,
    @SerialName("narrative_overlap") public val narrativeOverlap: Int? = null,
    @SerialName("factual_target_size") public val factualTargetSize: Int? = null,
    @SerialName("file_concurrency") public val fileConcurrency: Int? = null,
    @SerialName("chunk_concurrency") public val chunkConcurrency: Int? = null,
    @SerialName("force") public val force: Boolean? = null,
    @SerialName("clear_manifest") public val clearManifest: Boolean? = null,
)

/**
 * 上传导入的参数（`POST /api/webui/memory/import/upload` 的 `payload_json` 文本字段）。
 *
 * 键与 [MemoryImportPasteRequestDto] 相同，去掉 `content`；序列化后作为 multipart 文本字段发送。
 */
@Serializable
public data class MemoryImportUploadPayloadDto(
    @SerialName("name") public val name: String? = null,
    @SerialName("input_mode") public val inputMode: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("chat_log") public val chatLog: Boolean? = null,
    @SerialName("chat_reference_time") public val chatReferenceTime: String? = null,
    @SerialName("strategy_override") public val strategyOverride: String? = null,
    @SerialName("llm_enabled") public val llmEnabled: Boolean? = null,
    @SerialName("dedupe_policy") public val dedupePolicy: String? = null,
    @SerialName("narrative_window_size") public val narrativeWindowSize: Int? = null,
    @SerialName("narrative_overlap") public val narrativeOverlap: Int? = null,
    @SerialName("factual_target_size") public val factualTargetSize: Int? = null,
    @SerialName("file_concurrency") public val fileConcurrency: Int? = null,
    @SerialName("chunk_concurrency") public val chunkConcurrency: Int? = null,
    @SerialName("force") public val force: Boolean? = null,
    @SerialName("clear_manifest") public val clearManifest: Boolean? = null,
)

/** 创建扫描目录导入任务（`POST /api/webui/memory/import/raw-scan`）；`relative_path` 不允许含 `..`。 */
@Serializable
public data class MemoryImportRawScanRequestDto(
    @SerialName("alias") public val alias: String? = null,
    @SerialName("relative_path") public val relativePath: String? = null,
    @SerialName("glob") public val glob: String? = null,
    @SerialName("recursive") public val recursive: Boolean? = null,
    @SerialName("input_mode") public val inputMode: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("dedupe_policy") public val dedupePolicy: String? = null,
    @SerialName("llm_enabled") public val llmEnabled: Boolean? = null,
    @SerialName("force") public val force: Boolean? = null,
    @SerialName("clear_manifest") public val clearManifest: Boolean? = null,
)

/** 创建时序回填任务（`POST /api/webui/memory/import/temporal-backfill`）；`limit` 必须大于 0。 */
@Serializable
public data class MemoryImportTemporalBackfillRequestDto(
    @SerialName("dry_run") public val dryRun: Boolean? = null,
    @SerialName("no_created_fallback") public val noCreatedFallback: Boolean? = null,
    @SerialName("limit") public val limit: Int? = null,
)

/**
 * 重试导入任务（`POST /api/webui/memory/import/tasks/{task_id}/retry`）。
 *
 * 重试参数覆盖的键与创建任务时相同；服务端也接受把覆盖键平铺在请求体顶层，本 DTO 统一走
 * `overrides` 对象，未知结构按 JSON 对象保留。
 */
@Serializable
public data class MemoryImportTaskRetryRequestDto(
    @SerialName("overrides") public val overrides: JsonObject = JsonObject(emptyMap()),
)

// ---------------------------------------------------------------------------------------------------
// 第 13 节：记忆包
// ---------------------------------------------------------------------------------------------------

/** 记忆包里图片资产的统计（记忆包列表项的 `images`）。 */
@Serializable
public data class MemoryBundleImageStatsDto(
    @SerialName("assets") public val assets: Int = 0,
    @SerialName("occurrences") public val occurrences: Int = 0,
    @SerialName("ready") public val ready: Int = 0,
    @SerialName("content_status") public val contentStatus: String = "",
    @SerialName("retrieval_status") public val retrievalStatus: String = "",
)

/** 已安装记忆包的一条安装记录（`GET /api/webui/memory/bundles` 的 `items` 元素）。 */
@Serializable
public data class MemoryBundleListItemDto(
    @SerialName("installation_id") public val installationId: String = "",
    @SerialName("package_id") public val packageId: String = "",
    @SerialName("version") public val version: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("content_level") public val contentLevel: String = "",
    @SerialName("content_digest") public val contentDigest: String = "",
    @SerialName("scope_type") public val scopeType: String = "",
    @SerialName("scope_key") public val scopeKey: String = "",
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("status") public val status: String = "",
    @SerialName("installed_at") public val installedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("paragraph_count") public val paragraphCount: Int = 0,
    @SerialName("images") public val images: MemoryBundleImageStatsDto = MemoryBundleImageStatsDto(),
)

/** 已安装记忆包列表（`GET /api/webui/memory/bundles`）；响应里不含包的清单。 */
@Serializable
public data class MemoryBundleListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryBundleListItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 记忆包的元信息（导出请求的 `package` 与清单里的 `package`）。 */
@Serializable
public data class MemoryBundlePackageDto(
    @SerialName("id") public val id: String = "",
    @SerialName("version") public val version: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("author") public val author: String = "",
)

/**
 * 记忆包导出选择器（`POST /api/webui/memory/bundles/export` 的 `selector`）。
 *
 * `type` 决定使用哪些键；留空按 `all` 处理。`values`、`sources`、`value`、`source` 是来源列表的
 * 四种写法，服务端择一读取。
 */
@Serializable
public data class MemoryBundleSelectorDto(
    @SerialName("type") public val type: String? = null,
    @SerialName("values") public val values: List<String>? = null,
    @SerialName("sources") public val sources: List<String>? = null,
    @SerialName("value") public val value: String? = null,
    @SerialName("source") public val source: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("installation_id") public val installationId: String? = null,
    @SerialName("package_id") public val packageId: String? = null,
    @SerialName("task_id") public val taskId: String? = null,
    @SerialName("occurrence_ids") public val occurrenceIds: List<String>? = null,
    @SerialName("content_hashes") public val contentHashes: List<String>? = null,
)

/** 记忆包清单（导出与导入响应的 `manifest`）；[createdAt] 是 ISO-8601 文本。 */
@Serializable
public data class MemoryBundleManifestDto(
    @SerialName("format") public val format: String = "",
    @SerialName("format_version") public val formatVersion: Int = 0,
    @SerialName("created_at") public val createdAt: String = "",
    @SerialName("content_level") public val contentLevel: String = "",
    @SerialName("content_digest") public val contentDigest: String = "",
    @SerialName("package") public val packageInfo: MemoryBundlePackageDto = MemoryBundlePackageDto(),
    @SerialName("selector") public val selector: MemoryBundleSelectorDto? = null,
    @SerialName("counts") public val counts: Map<String, Int> = emptyMap(),
    @SerialName("components") public val components: List<String> = emptyList(),
    @SerialName("embedding_fingerprint") public val embeddingFingerprint: JsonObject? = null,
    @SerialName("image_embedding_fingerprint") public val imageEmbeddingFingerprint: JsonObject? = null,
    @SerialName("compatibility") public val compatibility: JsonObject = JsonObject(emptyMap()),
)

/**
 * 导出记忆包的请求（`POST /api/webui/memory/bundles/export`）。
 *
 * 顶层键原样发送；`preview=true` 只返回清单与体积。`content_level=full` 才能以 `restore` 安装。
 */
@Serializable
public data class MemoryBundleExportRequestDto(
    @SerialName("content_level") public val contentLevel: String? = null,
    @SerialName("selector") public val selector: MemoryBundleSelectorDto? = null,
    @SerialName("package") public val packageInfo: MemoryBundlePackageDto? = null,
    @SerialName("include_vectors") public val includeVectors: Boolean? = null,
    @SerialName("include_images") public val includeImages: Boolean? = null,
    @SerialName("include_image_related") public val includeImageRelated: Boolean? = null,
    @SerialName("preview") public val preview: Boolean? = null,
)

/**
 * 导出记忆包的响应（`POST /api/webui/memory/bundles/export`）。
 *
 * 导出成功带 `file_name`/`path`/`size`，预览带 `preview`/`uncompressed_size`，业务失败只有
 * `success:false` 与 `error`；三种形态共用一个 DTO，按出现的字段取用。
 */
@Serializable
public data class MemoryBundleExportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("preview") public val preview: Boolean = false,
    @SerialName("file_name") public val fileName: String = "",
    @SerialName("path") public val path: String = "",
    @SerialName("manifest") public val manifest: MemoryBundleManifestDto? = null,
    @SerialName("counts") public val counts: Map<String, Int> = emptyMap(),
    @SerialName("size") public val size: Long? = null,
    @SerialName("uncompressed_size") public val uncompressedSize: Long? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 安装记忆包的参数（`POST /api/webui/memory/bundles/import` 的 `payload_json` 文本字段）。
 *
 * `mode=restore` 要求包 `content_level=full` 且目标库为空；`scope_type=chat` 时必须给 `chat_id`。
 */
@Serializable
public data class MemoryBundleImportPayloadDto(
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("mode") public val mode: String? = null,
)

/**
 * 上传并安装记忆包的响应（`POST /api/webui/memory/bundles/import`）。
 *
 * 三种形态共用：仅检查（`preview`）、安装成功、同版本已安装（`already_installed=true` 的短响应）。
 * `images`、`vectors`、`graph` 的结构按形态变化，按 JSON 对象保留。
 */
@Serializable
public data class MemoryBundleImportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("already_installed") public val alreadyInstalled: Boolean = false,
    @SerialName("installation_id") public val installationId: String = "",
    @SerialName("manifest") public val manifest: MemoryBundleManifestDto? = null,
    @SerialName("package") public val packageInfo: MemoryBundlePackageDto? = null,
    @SerialName("content_level") public val contentLevel: String = "",
    @SerialName("mode") public val mode: String? = null,
    @SerialName("scope_type") public val scopeType: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("counts") public val counts: Map<String, Int> = emptyMap(),
    @SerialName("file_name") public val fileName: String = "",
    @SerialName("size") public val size: Long? = null,
    @SerialName("images") public val images: JsonObject? = null,
    @SerialName("inserted") public val inserted: Map<String, Int> = emptyMap(),
    @SerialName("mapped_paragraphs") public val mappedParagraphs: Int? = null,
    @SerialName("vectors") public val vectors: JsonObject? = null,
    @SerialName("graph") public val graph: JsonObject? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 卸载记忆包时按向量池统计的删除条数。 */
@Serializable
public data class MemoryBundleRemovedVectorsDto(
    @SerialName("paragraphs") public val paragraphs: Int = 0,
    @SerialName("graph") public val graph: Int = 0,
)

/**
 * 卸载记忆包的响应（`DELETE /api/webui/memory/bundles/{installation_id}`）。
 *
 * 成功响应带 `message` 文本；业务失败用 `error`。信封的 `message` 承接 `error`，服务端的
 * `message` 保留在 [serverMessage]。
 */
@Serializable
public data class MemoryBundleUninstallResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("installation_id") public val installationId: String = "",
    @SerialName("removed_memories") public val removedMemories: Boolean = false,
    @SerialName("removed") public val removed: Map<String, Int> = emptyMap(),
    @SerialName("retained_shared") public val retainedShared: Map<String, Int> = emptyMap(),
    @SerialName("removed_vectors") public val removedVectors: MemoryBundleRemovedVectorsDto? = null,
    @SerialName("removed_images") public val removedImages: Int = 0,
    @SerialName("graph") public val graph: JsonObject? = null,
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

// ---------------------------------------------------------------------------------------------------
// 第 14 节：图片记忆与图片任务
// ---------------------------------------------------------------------------------------------------

/** 图片索引空间的计数（图片状态块的 `stats`）。 */
@Serializable
public data class MemoryImageStatsDto(
    @SerialName("storage_bytes") public val storageBytes: Long = 0,
    @SerialName("asset_count") public val assetCount: Int = 0,
    @SerialName("occurrence_count") public val occurrenceCount: Int = 0,
    @SerialName("observation_count") public val observationCount: Int = 0,
    @SerialName("link_count") public val linkCount: Int = 0,
    @SerialName("ready_vector_count") public val readyVectorCount: Int = 0,
    @SerialName("pending_job_count") public val pendingJobCount: Int = 0,
    @SerialName("failed_job_count") public val failedJobCount: Int = 0,
    @SerialName("pending_description_count") public val pendingDescriptionCount: Int = 0,
    @SerialName("failed_description_count") public val failedDescriptionCount: Int = 0,
    @SerialName("pending_unbound_description_count") public val pendingUnboundDescriptionCount: Int = 0,
)

/** 图片存储检查发现的一个问题。 */
@Serializable
public data class MemoryImageRecoveryIssueDto(
    @SerialName("storage_key") public val storageKey: String = "",
    @SerialName("error") public val issueError: String = "",
)

/** 图片存储的修复结果（图片状态块的 `recovery`）。 */
@Serializable
public data class MemoryImageRecoveryDto(
    @SerialName("removed_files") public val removedFiles: Int = 0,
    @SerialName("issues") public val issues: List<MemoryImageRecoveryIssueDto> = emptyList(),
)

/** 当前指纹下的图片索引进度（图片状态块的 `index_progress`）。 */
@Serializable
public data class MemoryImageIndexProgressDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("ready") public val ready: Int = 0,
    @SerialName("remaining") public val remaining: Int = 0,
)

/**
 * 图片索引状态（`GET /api/webui/memory/images/status`）。
 *
 * 状态块的字段与 `success` 同层平铺；`message` 是状态说明，业务失败的 `error` 交给信封的 `message`。
 * 内核未启用、启动中、内核异常三种失败形态的 `enabled`/`disabled`/`reason`/`message` 一并保留。
 */
@Serializable
public data class MemoryImageStatusResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("status") public val status: String = "",
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("fingerprint") public val fingerprint: JsonObject = JsonObject(emptyMap()),
    @SerialName("dimension") public val dimension: Int = 0,
    @SerialName("generation") public val generation: Int = 0,
    @SerialName("stats") public val stats: MemoryImageStatsDto = MemoryImageStatsDto(),
    @SerialName("recovery") public val recovery: MemoryImageRecoveryDto = MemoryImageRecoveryDto(),
    @SerialName("index_progress") public val indexProgress: MemoryImageIndexProgressDto = MemoryImageIndexProgressDto(),
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("hits") public val hits: List<JsonObject>? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 一张图片资产（`images` 列表的 `items` 元素与资产详情的 `asset`）。
 *
 * `occurrence_count` 与 `latest_occurrence_at` 只在列表里出现，详情按缺省处理。
 */
@Serializable
public data class MemoryImageAssetDto(
    @SerialName("asset_id") public val assetId: String = "",
    @SerialName("content_hash") public val contentHash: String = "",
    @SerialName("storage_key") public val storageKey: String = "",
    @SerialName("mime_type") public val mimeType: String = "",
    @SerialName("byte_size") public val byteSize: Long = 0,
    @SerialName("width") public val width: Int = 0,
    @SerialName("height") public val height: Int = 0,
    @SerialName("status") public val status: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("occurrence_count") public val occurrenceCount: Int? = null,
    @SerialName("latest_occurrence_at") public val latestOccurrenceAt: Double? = null,
)

/** 一条图片出现记录；`chat_name` 是 WebUI 补的真实聊天流名。 */
@Serializable
public data class MemoryImageOccurrenceDto(
    @SerialName("occurrence_id") public val occurrenceId: String = "",
    @SerialName("asset_id") public val assetId: String = "",
    @SerialName("external_ref") public val externalRef: String = "",
    @SerialName("source_kind") public val sourceKind: String = "",
    @SerialName("scope_type") public val scopeType: String = "",
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("component_path") public val componentPath: String = "",
    @SerialName("occurred_at") public val occurredAt: Double? = null,
    @SerialName("installation_id") public val installationId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("chat_name") public val chatName: String = "",
)

/** 一条图片认知；`evidence_json` 是 JSON 字符串，列表只返回未被修正覆盖的当前有效认知。 */
@Serializable
public data class MemoryImageObservationDto(
    @SerialName("observation_id") public val observationId: String = "",
    @SerialName("occurrence_id") public val occurrenceId: String = "",
    @SerialName("text") public val text: String = "",
    @SerialName("source_kind") public val sourceKind: String = "",
    @SerialName("confirm_status") public val confirmStatus: String = "",
    @SerialName("evidence_json") public val evidenceJson: String = "",
    @SerialName("version") public val version: Int = 0,
    @SerialName("supersedes_id") public val supersedesId: String = "",
    @SerialName("superseded_by") public val supersededBy: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
)

/** 图片关联指向的记忆内容；目标已删时为 null。 */
@Serializable
public data class MemoryImageLinkMemoryDto(
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("target_id") public val targetId: String = "",
    @SerialName("content") public val content: String = "",
)

/** 图片与文本记忆的一条关联；`evidence_json` 是 JSON 字符串。 */
@Serializable
public data class MemoryImageLinkDto(
    @SerialName("link_id") public val linkId: String = "",
    @SerialName("occurrence_id") public val occurrenceId: String = "",
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("target_id") public val targetId: String = "",
    @SerialName("link_kind") public val linkKind: String = "",
    @SerialName("evidence_json") public val evidenceJson: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("memory") public val memory: MemoryImageLinkMemoryDto? = null,
)

/**
 * 图片资产列表（`GET /api/webui/memory/images`）。
 *
 * 状态块与 `items` 同层平铺；业务失败时没有 `items`，只有 `success:false` 与失败原因。
 */
@Serializable
public data class MemoryImageListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryImageAssetDto> = emptyList(),
    @SerialName("status") public val status: String = "",
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("fingerprint") public val fingerprint: JsonObject = JsonObject(emptyMap()),
    @SerialName("dimension") public val dimension: Int = 0,
    @SerialName("generation") public val generation: Int = 0,
    @SerialName("stats") public val stats: MemoryImageStatsDto = MemoryImageStatsDto(),
    @SerialName("recovery") public val recovery: MemoryImageRecoveryDto = MemoryImageRecoveryDto(),
    @SerialName("index_progress") public val indexProgress: MemoryImageIndexProgressDto = MemoryImageIndexProgressDto(),
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 单张图片资产详情（`GET /api/webui/memory/images/{asset_id}`）；`memory` 为 null 表示关联目标已删。 */
@Serializable
public data class MemoryImageAssetDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("asset") public val asset: MemoryImageAssetDto? = null,
    @SerialName("occurrences") public val occurrences: List<MemoryImageOccurrenceDto> = emptyList(),
    @SerialName("observations") public val observations: List<MemoryImageObservationDto> = emptyList(),
    @SerialName("links") public val links: List<MemoryImageLinkDto> = emptyList(),
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 图片后台任务的一行（嵌入任务与描述补偿任务的并集）。 */
@Serializable
public data class MemoryImageJobDto(
    @SerialName("kind") public val kind: String = "",
    @SerialName("id") public val id: String = "",
    @SerialName("asset_id") public val assetId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("attempt_count") public val attemptCount: Int = 0,
    @SerialName("last_error") public val lastError: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("lease_until") public val leaseUntil: Double? = null,
)

/** 图片后台任务列表（`GET /api/webui/memory/image-jobs`）；`total` 是满足过滤的任务总数。 */
@Serializable
public data class MemoryImageJobListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryImageJobDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 图片任务重排队分别重置的条数。 */
@Serializable
public data class MemoryImageJobRetryCountsDto(
    @SerialName("embedding") public val embedding: Int = 0,
    @SerialName("description") public val description: Int = 0,
)

/** 图片任务一键重排队的响应（`POST /api/webui/memory/image-jobs/retry`）。 */
@Serializable
public data class MemoryImageJobRetryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("counts") public val counts: MemoryImageJobRetryCountsDto = MemoryImageJobRetryCountsDto(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 图片接收侧写回任务的一行；`chat_name` 解析不到时为固定提示文本。 */
@Serializable
public data class MemoryImageWritebackJobDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("attempts") public val attempts: Int = 0,
    @SerialName("retry_at") public val retryAt: Double? = null,
    @SerialName("last_error") public val lastError: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("chat_name") public val chatName: String = "",
)

/** 图片写回队列列表（`GET /api/webui/memory/image-writeback-jobs`）；journal 不存在时返回空列表。 */
@Serializable
public data class MemoryImageWritebackJobListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryImageWritebackJobDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 写回失败任务一键重排队的响应（`POST /api/webui/memory/image-writeback-jobs/retry`）。 */
@Serializable
public data class MemoryImageWritebackRetryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 历史消息回填的一条结果；`category` 取值见契约快照第 14 节。 */
@Serializable
public data class MemoryImageBackfillItemDto(
    @SerialName("record_id") public val recordId: Long = 0,
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("component_path") public val componentPath: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("category") public val category: String = "",
    @SerialName("error") public val itemError: String = "",
)

/**
 * 历史消息回填的一轮结果（`POST /api/webui/memory/images/backfill`）。
 *
 * `success` 表示本轮没有任何失败项；存在失败项时它是 false，响应仍带 `items` 与计数，
 * 信封按业务失败呈现。翻页直到 `next_before_id` 为 null。
 */
@Serializable
public data class MemoryImageBackfillResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("preview") public val preview: Boolean = false,
    @SerialName("scanned_messages") public val scannedMessages: Int = 0,
    @SerialName("processed_messages") public val processedMessages: Int = 0,
    @SerialName("failed_messages") public val failedMessages: Int = 0,
    @SerialName("items") public val items: List<MemoryImageBackfillItemDto> = emptyList(),
    @SerialName("counts") public val counts: Map<String, Int> = emptyMap(),
    @SerialName("upper_id") public val upperId: Int? = null,
    @SerialName("next_before_id") public val nextBeforeId: Int? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 按聊天聚合的图片数量（`GET /api/webui/memory/images/chats` 的 `items` 元素）。 */
@Serializable
public data class MemoryImageChatDto(
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("asset_count") public val assetCount: Int = 0,
)

/** 按聊天聚合的图片数量列表；全局记忆（`chat_id` 为空串）不出现在结果里。 */
@Serializable
public data class MemoryImageChatsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryImageChatDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 使一条图片关联失效的响应（`DELETE /api/webui/memory/images/links/{link_id}`）；未命中是业务失败。 */
@Serializable
public data class MemoryImageLinkInvalidateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("invalidated") public val invalidated: Int = 0,
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 新增或修正图片认知的请求（`POST /api/webui/memory/images/observations`）。 */
@Serializable
public data class MemoryImageObservationRequestDto(
    @SerialName("occurrence_id") public val occurrenceId: String,
    @SerialName("text") public val text: String,
    @SerialName("confirm_status") public val confirmStatus: String? = null,
    @SerialName("supersedes_id") public val supersedesId: String? = null,
)

/** 新增或修正图片认知的响应；`source_kind` 由服务端固定为 manual。 */
@Serializable
public data class MemoryImageObservationResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("observation") public val observation: MemoryImageObservationDto? = null,
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 软删一条图片出现记录的响应；`asset_released=true` 表示底层资产被连带清理。 */
@Serializable
public data class MemoryImageOccurrenceDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("asset_released") public val assetReleased: Boolean = false,
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 手动跑一轮图片嵌入任务的响应（`POST /api/webui/memory/images/reindex`）。
 *
 * 成功与空间不可用两种 200 响应都没有 `success` 字段，`success` 缺省为 true；内核异常时服务端
 * 返回 `{"success": false, "error": <string>}`。判可用性看 `status`、判产出看 `processed`。
 */
@Serializable
public data class MemoryImageReindexResponseDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("claimed") public val claimed: Int = 0,
    @SerialName("processed") public val processed: Int = 0,
    @SerialName("status") public val status: String = "",
    @SerialName("message") public val serverMessage: String? = null,
    @SerialName("fingerprint") public val fingerprint: JsonObject = JsonObject(emptyMap()),
    @SerialName("dimension") public val dimension: Int = 0,
    @SerialName("generation") public val generation: Int = 0,
    @SerialName("stats") public val stats: MemoryImageStatsDto = MemoryImageStatsDto(),
    @SerialName("recovery") public val recovery: MemoryImageRecoveryDto = MemoryImageRecoveryDto(),
    @SerialName("index_progress") public val indexProgress: MemoryImageIndexProgressDto = MemoryImageIndexProgressDto(),
    @SerialName("enabled") public val enabled: Boolean? = null,
    @SerialName("disabled") public val disabled: Boolean? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 相似图检索命中里关联的一条文本记忆。 */
@Serializable
public data class MemoryImageRelatedMemoryDto(
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("target_id") public val targetId: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("link_kind") public val linkKind: String = "",
)

/** 相似图检索的一条命中；`exact_hash` 命中的 `similarity` 恒为 1.0。 */
@Serializable
public data class MemoryImageSearchHitDto(
    @SerialName("asset_id") public val assetId: String = "",
    @SerialName("match_kind") public val matchKind: String = "",
    @SerialName("similarity") public val similarity: Double = 0.0,
    @SerialName("content_hash") public val contentHash: String = "",
    @SerialName("width") public val width: Int = 0,
    @SerialName("height") public val height: Int = 0,
    @SerialName("occurrences") public val occurrences: List<MemoryImageOccurrenceDto> = emptyList(),
    @SerialName("observations") public val observations: List<MemoryImageObservationDto> = emptyList(),
    @SerialName("related_memories") public val relatedMemories: List<MemoryImageRelatedMemoryDto> = emptyList(),
)

/** 相似图检索各阶段耗时（毫秒）。 */
@Serializable
public data class MemoryImageSearchTimingsDto(
    @SerialName("scope") public val scope: Double = 0.0,
    @SerialName("embedding") public val embedding: Double = 0.0,
    @SerialName("vector_search") public val vectorSearch: Double = 0.0,
    @SerialName("expansion") public val expansion: Double = 0.0,
    @SerialName("total") public val total: Double = 0.0,
)

/**
 * 以一张图检索同图与相似图（`POST /api/webui/memory/images/{asset_id}/search`）。
 *
 * 200 响应恒为 `success:true`；400 与 502 的错误按 HTTP 错误处理。成功响应里的 `error` 是空间
 * 未就绪时的提示文本，正常为空串。
 */
@Serializable
public data class MemoryImageSearchResponseDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("status") public val status: String = "",
    @SerialName("error") override val message: String? = null,
    @SerialName("query_asset_id") public val queryAssetId: String = "",
    @SerialName("hits") public val hits: List<MemoryImageSearchHitDto> = emptyList(),
    @SerialName("timings_ms") public val timingsMs: MemoryImageSearchTimingsDto = MemoryImageSearchTimingsDto(),
    @SerialName("related_memory_count") public val relatedMemoryCount: Int = 0,
) : SuccessEnvelope

// ---------------------------------------------------------------------------------------------------
// 第 15 节：检索调优
// ---------------------------------------------------------------------------------------------------

/** 检索参数里的 smart_fallback 开关。 */
@Serializable
public data class MemoryTuningSmartFallbackDto(
    @SerialName("enabled") public val enabled: Boolean = false,
)

/** 检索参数里的 search 段。 */
@Serializable
public data class MemoryTuningSearchDto(
    @SerialName("smart_fallback") public val smartFallback: MemoryTuningSmartFallbackDto = MemoryTuningSmartFallbackDto(),
)

/** 检索参数里的稀疏检索段；`mode` 取 `auto`、`hybrid` 或 `fallback_only`。 */
@Serializable
public data class MemoryTuningSparseDto(
    @SerialName("enabled") public val enabled: Boolean = false,
    @SerialName("mode") public val mode: String = "",
    @SerialName("candidate_k") public val candidateK: Int = 0,
    @SerialName("relation_candidate_k") public val relationCandidateK: Int = 0,
)

/** 检索参数里的融合段；`method` 取 `weighted_rrf` 或 `alpha_legacy`。 */
@Serializable
public data class MemoryTuningFusionDto(
    @SerialName("method") public val method: String = "",
    @SerialName("rrf_k") public val rrfK: Int = 0,
    @SerialName("vector_weight") public val vectorWeight: Double = 0.0,
    @SerialName("bm25_weight") public val bm25Weight: Double = 0.0,
)

/** 关系意图查询的检索参数；三个权重归一化后和恒为 1。 */
@Serializable
public data class MemoryTuningRelationIntentDto(
    @SerialName("graph_top_k") public val graphTopK: Int = 0,
    @SerialName("semantic_weight") public val semanticWeight: Double = 0.0,
    @SerialName("sparse_weight") public val sparseWeight: Double = 0.0,
    @SerialName("graph_weight") public val graphWeight: Double = 0.0,
)

/** 检索参数里的向量池段；`mode` 取 `single` 或 `dual`，三个权重归一化后和恒为 1。 */
@Serializable
public data class MemoryTuningVectorPoolsDto(
    @SerialName("mode") public val mode: String = "",
    @SerialName("paragraph_top_k") public val paragraphTopK: Int = 0,
    @SerialName("graph_top_k") public val graphTopK: Int = 0,
    @SerialName("graph_expand_paragraph_k") public val graphExpandParagraphK: Int = 0,
    @SerialName("relation_expand_per_hit") public val relationExpandPerHit: Int = 0,
    @SerialName("entity_expand_per_hit") public val entityExpandPerHit: Int = 0,
    @SerialName("relation_evidence_weight") public val relationEvidenceWeight: Double = 0.0,
    @SerialName("entity_evidence_weight") public val entityEvidenceWeight: Double = 0.0,
    @SerialName("semantic_weight") public val semanticWeight: Double = 0.0,
    @SerialName("sparse_weight") public val sparseWeight: Double = 0.0,
    @SerialName("graph_weight") public val graphWeight: Double = 0.0,
    @SerialName("relation_intent") public val relationIntent: MemoryTuningRelationIntentDto =
        MemoryTuningRelationIntentDto(),
)

/** 检索参数里的 retrieval 段。 */
@Serializable
public data class MemoryTuningRetrievalDto(
    @SerialName("top_k_paragraphs") public val topKParagraphs: Int = 0,
    @SerialName("top_k_relations") public val topKRelations: Int = 0,
    @SerialName("top_k_final") public val topKFinal: Int = 0,
    @SerialName("alpha") public val alpha: Double = 0.0,
    @SerialName("enable_ppr") public val enablePpr: Boolean = false,
    @SerialName("ppr_alpha") public val pprAlpha: Double = 0.0,
    @SerialName("ppr_timeout_seconds") public val pprTimeoutSeconds: Double = 0.0,
    @SerialName("search") public val search: MemoryTuningSearchDto = MemoryTuningSearchDto(),
    @SerialName("sparse") public val sparse: MemoryTuningSparseDto = MemoryTuningSparseDto(),
    @SerialName("fusion") public val fusion: MemoryTuningFusionDto = MemoryTuningFusionDto(),
    @SerialName("vector_pools") public val vectorPools: MemoryTuningVectorPoolsDto = MemoryTuningVectorPoolsDto(),
)

/** 检索参数里的 threshold 段。 */
@Serializable
public data class MemoryTuningThresholdDto(
    @SerialName("min_threshold") public val minThreshold: Double = 0.0,
    @SerialName("max_threshold") public val maxThreshold: Double = 0.0,
    @SerialName("percentile") public val percentile: Double = 0.0,
    @SerialName("min_results") public val minResults: Int = 0,
)

/** 检索参数 profile（已由服务端规范化：枚举回退默认、数值夹取、权重归一化）。 */
@Serializable
public data class MemoryTuningProfileDto(
    @SerialName("retrieval") public val retrieval: MemoryTuningRetrievalDto = MemoryTuningRetrievalDto(),
    @SerialName("threshold") public val threshold: MemoryTuningThresholdDto = MemoryTuningThresholdDto(),
)

/** 调优中心 LLM 重试策略（`settings.llm_retry`）。 */
@Serializable
public data class MemoryTuningLlmRetryDto(
    @SerialName("max_attempts") public val maxAttempts: Int = 0,
    @SerialName("min_wait_seconds") public val minWaitSeconds: Double = 0.0,
    @SerialName("max_wait_seconds") public val maxWaitSeconds: Double = 0.0,
    @SerialName("backoff_multiplier") public val backoffMultiplier: Double = 0.0,
)

/** 调优中心的运行设置（`GET /api/webui/memory/retrieval_tuning/settings` 的 `settings`）。 */
@Serializable
public data class MemoryTuningSettingsDto(
    @SerialName("enabled") public val enabled: Boolean = false,
    @SerialName("poll_interval_ms") public val pollIntervalMs: Int = 0,
    @SerialName("max_queue_size") public val maxQueueSize: Int = 0,
    @SerialName("default_objective") public val defaultObjective: String = "",
    @SerialName("default_intensity") public val defaultIntensity: String = "",
    @SerialName("default_rounds") public val defaultRounds: Int = 0,
    @SerialName("default_top_k_eval") public val defaultTopKEval: Int = 0,
    @SerialName("default_sample_size") public val defaultSampleSize: Int = 0,
    @SerialName("eval_query_timeout_seconds") public val evalQueryTimeoutSeconds: Double = 0.0,
    @SerialName("llm_retry") public val llmRetry: MemoryTuningLlmRetryDto = MemoryTuningLlmRetryDto(),
)

/** 当前生效参数视图（`GET profile` 与 `GET profile/export` 共用）；`settings` 由 WebUI 层补齐。 */
@Serializable
public data class MemoryTuningProfileResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("profile") public val profile: MemoryTuningProfileDto? = null,
    @SerialName("runtime_profile") public val runtimeProfile: MemoryTuningProfileDto? = null,
    @SerialName("persistable_profile") public val persistableProfile: MemoryTuningProfileDto? = null,
    @SerialName("toml") public val toml: String = "",
    @SerialName("settings") public val settings: MemoryTuningSettingsDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 调优运行设置响应（`GET /api/webui/memory/retrieval_tuning/settings`）。 */
@Serializable
public data class MemoryTuningSettingsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("settings") public val settings: MemoryTuningSettingsDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 调优任务摘要（任务列表的 `items` 元素，也是创建与取消返回的 `task`）。 */
@Serializable
public data class MemoryTuningTaskSummaryDto(
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("objective") public val objective: String = "",
    @SerialName("intensity") public val intensity: String = "",
    @SerialName("rounds_total") public val roundsTotal: Int = 0,
    @SerialName("rounds_done") public val roundsDone: Int = 0,
    @SerialName("best_score") public val bestScore: Double = -1.0,
    @SerialName("recommended") public val recommended: Boolean = false,
    @SerialName("validation_summary") public val validationSummary: JsonObject = JsonObject(emptyMap()),
    @SerialName("error") public val taskError: String = "",
    @SerialName("query_set_stats") public val querySetStats: JsonObject = JsonObject(emptyMap()),
    @SerialName("artifact_paths") public val artifactPaths: Map<String, String> = emptyMap(),
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("finished_at") public val finishedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 调优任务的创建时采样与评估参数。 */
@Serializable
public data class MemoryTuningTaskParamsDto(
    @SerialName("sample_size") public val sampleSize: Int = 0,
    @SerialName("top_k_eval") public val topKEval: Int = 0,
    @SerialName("eval_query_timeout_seconds") public val evalQueryTimeoutSeconds: Double = 0.0,
    @SerialName("llm_enabled") public val llmEnabled: Boolean = false,
    @SerialName("seed") public val seed: Int = 0,
)

/** 调优任务的一次应用记录；`applied_at` 是秒。 */
@Serializable
public data class MemoryTuningApplyLogDto(
    @SerialName("applied_at") public val appliedAt: Double? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("profile") public val profile: MemoryTuningProfileDto? = null,
    @SerialName("validate") public val validate: Boolean = false,
)

/** 一轮调优的候选参数与评估结果。 */
@Serializable
public data class MemoryTuningRoundDto(
    @SerialName("round_index") public val roundIndex: Int = 0,
    @SerialName("candidate_profile") public val candidateProfile: MemoryTuningProfileDto? = null,
    @SerialName("metrics") public val metrics: JsonObject = JsonObject(emptyMap()),
    @SerialName("score") public val score: Double = 0.0,
    @SerialName("latency_ms") public val latencyMs: Double = 0.0,
    @SerialName("failure_summary") public val failureSummary: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at") public val createdAt: Double? = null,
)

/**
 * 调优任务详情（`GET .../tasks/{task_id}` 的 `task`）。
 *
 * 服务端把任务摘要的字段与 `params`、基线/最优参数、应用日志、轮次平铺在同一个对象里；
 * `rounds` 只在 `include_rounds=true` 时出现。
 */
@Serializable
public data class MemoryTuningTaskDetailDto(
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("progress") public val progress: Double = 0.0,
    @SerialName("objective") public val objective: String = "",
    @SerialName("intensity") public val intensity: String = "",
    @SerialName("rounds_total") public val roundsTotal: Int = 0,
    @SerialName("rounds_done") public val roundsDone: Int = 0,
    @SerialName("best_score") public val bestScore: Double = -1.0,
    @SerialName("recommended") public val recommended: Boolean = false,
    @SerialName("validation_summary") public val validationSummary: JsonObject = JsonObject(emptyMap()),
    @SerialName("error") public val taskError: String = "",
    @SerialName("query_set_stats") public val querySetStats: JsonObject = JsonObject(emptyMap()),
    @SerialName("artifact_paths") public val artifactPaths: Map<String, String> = emptyMap(),
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("finished_at") public val finishedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("params") public val params: MemoryTuningTaskParamsDto? = null,
    @SerialName("best_profile") public val bestProfile: MemoryTuningProfileDto? = null,
    @SerialName("best_metrics") public val bestMetrics: JsonObject = JsonObject(emptyMap()),
    @SerialName("baseline_profile") public val baselineProfile: MemoryTuningProfileDto? = null,
    @SerialName("baseline_metrics") public val baselineMetrics: JsonObject = JsonObject(emptyMap()),
    @SerialName("apply_log") public val applyLog: List<MemoryTuningApplyLogDto> = emptyList(),
    @SerialName("rounds") public val rounds: List<MemoryTuningRoundDto> = emptyList(),
)

/** 调优任务列表（`GET /api/webui/memory/retrieval_tuning/tasks`）；`count` 等于 `items` 长度。 */
@Serializable
public data class MemoryTuningTaskListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryTuningTaskSummaryDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 创建调优任务的请求（`POST /api/webui/memory/retrieval_tuning/tasks`）。
 *
 * 全部键留空表示使用服务端配置的默认值；未知字段被服务端忽略。也接受外层包 `payload` 的形式，
 * 客户端统一发送平铺的键。
 */
@Serializable
public data class MemoryTuningTaskCreateRequestDto(
    @SerialName("objective") public val objective: String? = null,
    @SerialName("intensity") public val intensity: String? = null,
    @SerialName("rounds") public val rounds: Int? = null,
    @SerialName("sample_size") public val sampleSize: Int? = null,
    @SerialName("top_k_eval") public val topKEval: Int? = null,
    @SerialName("eval_query_timeout_seconds") public val evalQueryTimeoutSeconds: Double? = null,
    @SerialName("llm_enabled") public val llmEnabled: Boolean? = null,
    @SerialName("seed") public val seed: Int? = null,
)

/**
 * 「创建任务」「取消任务」共用的响应（`{ "success": <bool>, "task": <摘要>, "error": <string> }`）。
 *
 * 取消已终态的任务是幂等 no-op，仍返回摘要；真正停下要等当前轮评估结束。
 */
@Serializable
public data class MemoryTuningTaskResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task") public val task: MemoryTuningTaskSummaryDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 调优任务详情响应；任务不存在时是 200 加业务失败与 `task:null`。 */
@Serializable
public data class MemoryTuningTaskDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task") public val task: MemoryTuningTaskDetailDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 手工应用一份检索参数的请求（`POST /api/webui/memory/retrieval_tuning/profile/apply`）。
 *
 * `profile` 可以只含部分键，缺省键沿用当前值；服务端也接受扁平 key，未知结构按 JSON 对象保留。
 */
@Serializable
public data class MemoryTuningProfileApplyRequestDto(
    @SerialName("profile") public val profile: JsonObject = JsonObject(emptyMap()),
    @SerialName("reason") public val reason: String? = null,
    @SerialName("validate") public val validate: Boolean? = null,
)

/**
 * 应用最优参数的请求（`POST .../tasks/{task_id}/apply-best`）。
 *
 * `persist=true` 会把当前运行时配置整体写回配置文件，不只是调优字段；`validate=true` 时未通过
 * holdout 验证的任务会被拒。
 */
@Serializable
public data class MemoryTuningApplyBestRequestDto(
    @SerialName("persist") public val persist: Boolean? = null,
    @SerialName("validate") public val validate: Boolean? = null,
)

/**
 * 「应用参数」与「应用最优参数」共用的响应（`profile/apply` 与 `tasks/{task_id}/apply-best`）。
 *
 * 热应用不写盘，`persisted` 为 false；`persist=true` 时才有 `persist_error`/`persist_result`。
 */
@Serializable
public data class MemoryTuningApplyResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("applied") public val applied: MemoryTuningProfileDto? = null,
    @SerialName("rollback_snapshot") public val rollbackSnapshot: MemoryTuningProfileDto? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("applied_at") public val appliedAt: Double? = null,
    @SerialName("persisted") public val persisted: Boolean = false,
    @SerialName("runtime_rebuilt") public val runtimeRebuilt: Boolean = false,
    @SerialName("validation_passed") public val validationPassed: Boolean = false,
    @SerialName("apply_error") public val applyError: String = "",
    @SerialName("persist_error") public val persistError: String? = null,
    @SerialName("persist_result") public val persistResult: JsonObject? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 回滚到最近一次应用前快照的响应（`POST .../profile/rollback`）；快照只存内存，重启即丢失。 */
@Serializable
public data class MemoryTuningRollbackResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("rolled_back_to") public val rolledBackTo: MemoryTuningProfileDto? = null,
    @SerialName("rolled_back_at") public val rolledBackAt: Double? = null,
    @SerialName("runtime_rebuilt") public val runtimeRebuilt: Boolean = false,
    @SerialName("validation_passed") public val validationPassed: Boolean = false,
    @SerialName("apply_error") public val applyError: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 调优任务轮次分页（`GET .../tasks/{task_id}/rounds`）；任务运行时 `total` 会继续变大。 */
@Serializable
public data class MemoryTuningRoundsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("offset") public val offset: Int = 0,
    @SerialName("limit") public val limit: Int = 0,
    @SerialName("items") public val items: List<MemoryTuningRoundDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 调优对比报告（`GET .../tasks/{task_id}/report`）。
 *
 * 报告在任务完成时才写盘；任务存在但报告未生成时 `success:true` 且 `content` 为空串。
 * `path` 是服务端本机路径，第三方客户端读不到文件。
 */
@Serializable
public data class MemoryTuningReportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("format") public val format: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("path") public val path: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope
