package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 推理过程域的 DTO（docs/ARCHITECTURE.md §7.1 的推理过程行；契约快照）。
 *
 * 10 个端点全部需要鉴权；除 `replay` 的 `success` 字段外没有响应信封。日志与 Context Item 快照随
 * 主程序演进：未知字段忽略，缺失字段按缺省处理，多态结构（Context Item、生成尝试）保持原始 JSON。
 * 时间单位混用：`modified_at`、`latest_modified_at` 是秒，`timestamp`、`replyer_timestamp` 是毫秒，
 * `duration_ms` 是毫秒；换算集中在 ReasoningParsers.kt。
 */

/** `GET /api/webui/reasoning-process/active-context` 的响应：某个运行中聊天流的实时上下文摘要。 */
@Serializable
public data class ReasoningActiveContextDto(
    /** 当前上下文压缩产生的滚动摘要文本。 */
    @SerialName("memory") public val memory: List<String> = emptyList(),
    /** 最近一次 Replyer 请求实际注入的表达习惯。 */
    @SerialName("expressions") public val expressions: List<String> = emptyList(),
    /** 当前历史里的黑话，同名去重。 */
    @SerialName("jargon") public val jargon: List<ReasoningJargonDto> = emptyList(),
    /** 该聊天流当前激活的工具名。 */
    @SerialName("tools") public val tools: List<String> = emptyList(),
    /** 该会话此刻是否在运行；false 时各数组为空且 [replyerTimestamp] 为 null。 */
    @SerialName("runtime_active") public val runtimeActive: Boolean = false,
    /** 表达习惯来源快照的毫秒时间戳。 */
    @SerialName("replyer_timestamp") public val replyerTimestamp: Long? = null,
)

/** 一条黑话。 */
@Serializable
public data class ReasoningJargonDto(
    @SerialName("name") public val name: String = "",
    @SerialName("meaning") public val meaning: String = "",
)

/** `GET /api/webui/reasoning-process/file` 的响应：单条推理日志内容与顶层元数据。 */
@Serializable
public data class ReasoningFileDto(
    /** 规范化后的相对路径（POSIX 分隔符）。 */
    @SerialName("path") public val path: String = "",
    /** 文件文本；`.json` 通常是磁盘原文，黑话学习日志返回规范化后的 JSON。 */
    @SerialName("content") public val content: String = "",
    /** 字节数。 */
    @SerialName("size") public val size: Long = 0,
    /** 文件修改时间（秒）。 */
    @SerialName("modified_at") public val modifiedAt: Double = 0.0,
    @SerialName("model_name") public val modelName: String? = null,
    /** 请求耗时（毫秒）。 */
    @SerialName("duration_ms") public val durationMs: Double? = null,
    @SerialName("prompt_tokens") public val promptTokens: Int? = null,
    @SerialName("completion_tokens") public val completionTokens: Int? = null,
    @SerialName("total_tokens") public val totalTokens: Int? = null,
    /** 仅 `.json` 且能提取到消息 id 时非空；key 是消息 id，查不到的消息不出现。 */
    @SerialName("message_avatars") public val messageAvatars: Map<String, ReasoningMessageAvatarDto> = emptyMap(),
)

/** 日志正文里一条消息的头像信息；`avatar_url` 是 WebUI 头像代理路径。 */
@Serializable
public data class ReasoningMessageAvatarDto(
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("display_name") public val displayName: String = "",
    @SerialName("avatar_url") public val avatarUrl: String? = null,
)

/** `GET /api/webui/reasoning-process/files` 的响应：分页列表与阶段、会话两级导航。 */
@Serializable
public data class ReasoningFileListDto(
    @SerialName("items") public val items: List<ReasoningFileItemDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("page") public val page: Int = 1,
    @SerialName("page_size") public val pageSize: Int = 50,
    /** 阶段目录名，字典序。 */
    @SerialName("stages") public val stages: List<String> = emptyList(),
    @SerialName("stage_infos") public val stageInfos: List<ReasoningStageInfoDto> = emptyList(),
    /** 所选阶段的会话目录名，按修改时间倒序。 */
    @SerialName("sessions") public val sessions: List<String> = emptyList(),
    @SerialName("session_infos") public val sessionInfos: List<ReasoningSessionInfoDto> = emptyList(),
    /** 实际选中的会话目录名；未知或无法解析时是空串。 */
    @SerialName("selected_session") public val selectedSession: String = "",
)

/**
 * 一个日志条目：同一 stem 的 `.txt`、`.html`、`.json` 三件套聚合成一条。
 *
 * `replyer` 阶段会做近似去重，`jargon_learning_update` 阶段会把一轮推断合并成一条，
 * 因此 [ReasoningFileListDto.total] 与磁盘文件数不对应。
 */
@Serializable
public data class ReasoningFileItemDto(
    @SerialName("stage") public val stage: String = "",
    /** 日志目录名，通常是 `<platform>_<chatType>_<targetId>`。 */
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("resolved_session_id") public val resolvedSessionId: String? = null,
    @SerialName("session_display_name") public val sessionDisplayName: String? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("chat_type") public val chatType: String? = null,
    @SerialName("target_id") public val targetId: String? = null,
    /** 毫秒时间戳字符串，同时是文件名主体。 */
    @SerialName("stem") public val stem: String = "",
    /** 毫秒时间戳；无法从 stem 解析时为 null。 */
    @SerialName("timestamp") public val timestamp: Long? = null,
    @SerialName("text_path") public val textPath: String? = null,
    @SerialName("html_path") public val htmlPath: String? = null,
    @SerialName("json_path") public val jsonPath: String? = null,
    /** 输出摘要，服务端截到 160 字符。 */
    @SerialName("output_preview") public val outputPreview: String? = null,
    /** 只有 `expression_selector` 阶段非 null。 */
    @SerialName("selected_expressions") public val selectedExpressions: List<ReasoningSelectedExpressionDto>? = null,
    /** 动作或工具名摘要；`jargon_learning_update` 是黑话名。 */
    @SerialName("action_preview") public val actionPreview: String? = null,
    /** 特殊记录标题（黑话名、LLM 错误摘要）。 */
    @SerialName("display_title") public val displayTitle: String? = null,
    /** 关联记录（黑话学习分组）的全部 json 路径。 */
    @SerialName("related_json_paths") public val relatedJsonPaths: List<String> = emptyList(),
    @SerialName("model_name") public val modelName: String? = null,
    /** 请求耗时（毫秒）。 */
    @SerialName("duration_ms") public val durationMs: Double? = null,
    @SerialName("prompt_tokens") public val promptTokens: Int? = null,
    @SerialName("completion_tokens") public val completionTokens: Int? = null,
    @SerialName("total_tokens") public val totalTokens: Int? = null,
    /** 三件套字节数合计。 */
    @SerialName("size") public val size: Long = 0,
    /** 最后修改时间（秒）。 */
    @SerialName("modified_at") public val modifiedAt: Double = 0.0,
)

/** 一条被选中的表达习惯（`expression_selector` 阶段）。 */
@Serializable
public data class ReasoningSelectedExpressionDto(
    @SerialName("situation") public val situation: String = "",
    @SerialName("style") public val style: String = "",
)

/** 一个阶段目录的概览。 */
@Serializable
public data class ReasoningStageInfoDto(
    @SerialName("name") public val name: String = "",
    /** 该阶段下安全命名的会话目录数。 */
    @SerialName("session_count") public val sessionCount: Int = 0,
    /** 会话目录修改时间的最大值（秒），没有会话时为 0。 */
    @SerialName("latest_modified_at") public val latestModifiedAt: Double = 0.0,
)

/** 一个阶段下会话目录的解析信息。 */
@Serializable
public data class ReasoningSessionInfoDto(
    @SerialName("name") public val name: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("chat_type") public val chatType: String = "",
    @SerialName("target_id") public val targetId: String = "",
    @SerialName("resolved_session_id") public val resolvedSessionId: String? = null,
    @SerialName("display_name") public val displayName: String = "",
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("matched_current_account") public val matchedCurrentAccount: Boolean = false,
)

/** `GET /api/webui/reasoning-process/stages` 的响应；日志根不存在时两个数组都为空。 */
@Serializable
public data class ReasoningStagesDto(
    @SerialName("stages") public val stages: List<String> = emptyList(),
    @SerialName("stage_infos") public val stageInfos: List<ReasoningStageInfoDto> = emptyList(),
)

/** `DELETE /api/webui/reasoning-process/stages/{stage}` 的响应；目录不存在时 `deleted_files` 为 0。 */
@Serializable
public data class ReasoningStageDeleteDto(
    /** 解析后的实际阶段名。 */
    @SerialName("stage") public val stage: String = "",
    @SerialName("deleted_files") public val deletedFiles: Int = 0,
)

/**
 * `POST /api/webui/reasoning-process/replay` 的请求体。
 *
 * [requestItems] 是 Context Item 快照数组，为空时服务端返回 400；[toolDefinitions] 为 null 且给了
 * [sourcePath] 时由服务端从该 JSON 继承。重放会真实调用 LLM：产生费用、受供应商限流，可能持续数十秒。
 */
@Serializable
public data class ReasoningReplayRequestDto(
    @SerialName("source_path") public val sourcePath: String? = null,
    @SerialName("stage") public val stage: String = "",
    @SerialName("model_name") public val modelName: String,
    /** 请求 items 的 schema 版本，由源日志给出；与服务端常量不一致时返回 400。 */
    @SerialName("item_schema_version") public val itemSchemaVersion: Int = ReasoningSchemaConstants.ITEM_SCHEMA_VERSION,
    @SerialName("request_items") public val requestItems: List<JsonObject> = emptyList(),
    @SerialName("tool_definitions") public val toolDefinitions: List<JsonObject>? = null,
    @SerialName("temperature") public val temperature: Double? = null,
    @SerialName("max_tokens") public val maxTokens: Int? = null,
)

/**
 * `POST /api/webui/reasoning-process/replay` 的响应。
 *
 * Items 反序列化失败不抛 HTTP 错误，走 200 加 `success:false` 与 `error` 文本，按业务失败处理；
 * [schemaVersion] 是响应信封版本，与请求的 item schema 版本相互独立。
 */
@Serializable
public data class ReasoningReplayResponseDto(
    @SerialName("success") public override val success: Boolean,
    /** Context Item 快照，多态结构，按 `item_type` 宽容解析。 */
    @SerialName("output_items") public val outputItems: List<JsonObject> = emptyList(),
    /** 响应信封版本。 */
    @SerialName("schema_version") public val schemaVersion: Int = 0,
    /** 每次生成尝试的诊断快照，含失败尝试。 */
    @SerialName("generation_attempts") public val generationAttempts: List<JsonObject> = emptyList(),
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("prompt_tokens") public val promptTokens: Int? = null,
    @SerialName("completion_tokens") public val completionTokens: Int? = null,
    @SerialName("total_tokens") public val totalTokens: Int? = null,
    @SerialName("prompt_cache_hit_tokens") public val promptCacheHitTokens: Int? = null,
    @SerialName("prompt_cache_miss_tokens") public val promptCacheMissTokens: Int? = null,
    /** 请求耗时（毫秒）。 */
    @SerialName("duration_ms") public val durationMs: Double? = null,
    @SerialName("error") public override val message: String? = null,
) : SuccessEnvelope

/** 一条工具调用记录：正查与反查共用。 */
@Serializable
public data class ReasoningToolCallRecordDto(
    @SerialName("call_id") public val callId: String = "",
    @SerialName("stage") public val stage: String = "",
    @SerialName("session") public val session: String = "",
    /** 毫秒时间戳字符串。 */
    @SerialName("stem") public val stem: String = "",
)

/** `GET /api/webui/reasoning-process/tool-call-records` 的响应。 */
@Serializable
public data class ReasoningToolCallRecordsDto(
    @SerialName("records") public val records: List<ReasoningToolCallRecordDto> = emptyList(),
)

/** `GET /api/webui/reasoning-process/tool-call-source` 的响应；找不到时 [record] 为 null。 */
@Serializable
public data class ReasoningToolCallSourceDto(
    @SerialName("record") public val record: ReasoningToolCallRecordDto? = null,
)
