package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

// ---------------------------------------------------------------------------------------------
// maisaka_monitor 全量事件与数据结构（docs/ARCHITECTURE.md §7.2）
// ---------------------------------------------------------------------------------------------

/** 监控事件中的对话消息摘要。 */
@Serializable
public data class MonitorMessageDto(
    @SerialName("role") public val role: String = "",
    @SerialName("content") public val content: String? = null,
    @SerialName("tool_call_id") public val toolCallId: String? = null,
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
)

/** 监控事件中的工具调用描述。 */
@Serializable
public data class MonitorToolCallDto(
    @SerialName("id") public val id: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("arguments") public val arguments: JsonObject? = null,
    @SerialName("arguments_raw") public val argumentsRaw: String? = null,
    @SerialName("source") public val source: String? = null,
    @SerialName("source_label") public val sourceLabel: String? = null,
)

/** 监控事件中的引用回复预览。 */
@Serializable
public data class MonitorReplyPreviewDto(
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("sender_name") public val senderName: String = "",
    @SerialName("content") public val content: String = "",
)

/** 监控事件中的消息媒体项（图片或表情）。 */
@Serializable
public data class MonitorMessageMediaDto(
    @SerialName("kind") public val kind: String = "image",
    @SerialName("hash") public val hash: String = "",
    @SerialName("text") public val text: String = "",
    @SerialName("url") public val url: String = "",
    @SerialName("data_url") public val dataUrl: String? = null,
    @SerialName("default_original") public val defaultOriginal: Boolean = false,
    @SerialName("index") public val index: Int? = null,
)

/** `session.start`：聊天流监控会话启动事件。 */
@Serializable
public data class MonitorSessionStartEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("session_name") public val sessionName: String = "",
    @SerialName("is_group_chat") public val isGroupChat: Boolean = false,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("platform") public val platform: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `stage.status`：聊天流运行阶段状态更新。 */
@Serializable
public data class MonitorStageStatusEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("session_name") public val sessionName: String? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("stage") public val stage: String = "",
    @SerialName("detail") public val detail: String = "",
    @SerialName("round_text") public val roundText: String = "",
    @SerialName("agent_state") public val agentState: String = "",
    @SerialName("wait_until") public val waitUntil: Double? = null,
    @SerialName("stage_started_at") public val stageStartedAt: Double = 0.0,
    @SerialName("updated_at") public val updatedAt: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `stage.removed`：聊天流退出活跃阶段状态板。 */
@Serializable
public data class MonitorStageRemovedEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("session_name") public val sessionName: String? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** 上下文裁剪中单个学习器的执行状态与结果。 */
@Serializable
public data class MonitorLearnerItemDto(
    @SerialName("name") public val name: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("detail") public val detail: String = "",
    @SerialName("contents") public val contents: List<String> = emptyList(),
)

/** 上下文裁剪后的学习任务总体状态。 */
@Serializable
public data class MonitorTrimLearningDto(
    @SerialName("status") public val status: String = "",
    @SerialName("detail") public val detail: String = "",
    @SerialName("learners") public val learners: List<MonitorLearnerItemDto> = emptyList(),
)

/** 上下文裁剪详情。 */
@Serializable
public data class MonitorTrimInfoDto(
    @SerialName("removed_count") public val removedCount: Int = 0,
    @SerialName("remaining_count") public val remainingCount: Int = 0,
    @SerialName("learning") public val learning: MonitorTrimLearningDto? = null,
)

/** `flow.step`：流程步骤与上下文裁剪事件。 */
@Serializable
public data class MonitorFlowStepEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("run_id") public val runId: String = "",
    @SerialName("cycle_id") public val cycleId: Int? = null,
    @SerialName("step") public val step: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("detail") public val detail: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("trim") public val trim: MonitorTrimInfoDto? = null,
) : MonitorEventDto

/** `llm.retry`：模型请求重试通知。 */
@Serializable
public data class MonitorLlmRetryEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("task_name") public val taskName: String = "",
    @SerialName("request_type") public val requestType: String = "",
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("attempt") public val attempt: Int = 0,
    @SerialName("max_attempts") public val maxAttempts: Int = 0,
    @SerialName("reason") public val reason: String = "",
    @SerialName("retry_interval") public val retryInterval: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `llm.error`：模型请求失败事件。 */
@Serializable
public data class MonitorLlmErrorEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("task_name") public val taskName: String = "",
    @SerialName("request_type") public val requestType: String = "",
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("message") public val message: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `message.ingested`：聊天流收到一条外部消息。 */
@Serializable
public data class MonitorMessageIngestedEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("speaker_name") public val speakerName: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("reply_to") public val replyTo: MonitorReplyPreviewDto? = null,
    @SerialName("media") public val media: List<MonitorMessageMediaDto> = emptyList(),
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `message.sent`：麦麦向聊天流发出一条消息。 */
@Serializable
public data class MonitorMessageSentEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("speaker_name") public val speakerName: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("reply_to") public val replyTo: MonitorReplyPreviewDto? = null,
    @SerialName("media") public val media: List<MonitorMessageMediaDto> = emptyList(),
    @SerialName("source_kind") public val sourceKind: String? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `message.updated`：已有消息内容或媒体识图结果异步更新。 */
@Serializable
public data class MonitorMessageUpdatedEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("speaker_name") public val speakerName: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("reply_to") public val replyTo: MonitorReplyPreviewDto? = null,
    @SerialName("media") public val media: List<MonitorMessageMediaDto> = emptyList(),
    @SerialName("source_kind") public val sourceKind: String? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `timing_gate.result`：旧式或独立时机门控判定结果。 */
@Serializable
public data class MonitorTimingGateResultEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("cycle_id") public val cycleId: Int = 0,
    @SerialName("action") public val action: String = "",
    @SerialName("content") public val content: String? = null,
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
    @SerialName("messages") public val messages: List<MonitorMessageDto> = emptyList(),
    @SerialName("prompt_tokens") public val promptTokens: Int = 0,
    @SerialName("selected_history_count") public val selectedHistoryCount: Int = 0,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `planner.request`：规划器请求事件。 */
@Serializable
public data class MonitorPlannerRequestEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("cycle_id") public val cycleId: Int = 0,
    @SerialName("messages") public val messages: List<MonitorMessageDto> = emptyList(),
    @SerialName("tool_count") public val toolCount: Int = 0,
    @SerialName("selected_history_count") public val selectedHistoryCount: Int = 0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `planner.response`：规划器响应事件。 */
@Serializable
public data class MonitorPlannerResponseEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("cycle_id") public val cycleId: Int = 0,
    @SerialName("content") public val content: String? = null,
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
    @SerialName("prompt_tokens") public val promptTokens: Int = 0,
    @SerialName("completion_tokens") public val completionTokens: Int = 0,
    @SerialName("total_tokens") public val totalTokens: Int = 0,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `tool.execution`：独立工具执行事件。 */
@Serializable
public data class MonitorToolExecutionEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("cycle_id") public val cycleId: Int = 0,
    @SerialName("tool_name") public val toolName: String = "",
    @SerialName("tool_args") public val toolArgs: JsonObject = JsonObject(emptyMap()),
    @SerialName("result_summary") public val resultSummary: String = "",
    @SerialName("success") public val success: Boolean = false,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `replier.request`：回复器请求事件。 */
@Serializable
public data class MonitorReplierRequestEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("messages") public val messages: List<MonitorMessageDto> = emptyList(),
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `replier.response`：回复器响应事件。 */
@Serializable
public data class MonitorReplierResponseEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("content") public val content: String? = null,
    @SerialName("reasoning") public val reasoning: String = "",
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("prompt_tokens") public val promptTokens: Int = 0,
    @SerialName("completion_tokens") public val completionTokens: Int = 0,
    @SerialName("total_tokens") public val totalTokens: Int = 0,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("success") public val success: Boolean = false,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `subagent.started`：子代理任务开始。 */
@Serializable
public data class MonitorSubagentStartedEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("call_id") public val callId: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("granted_tools") public val grantedTools: List<String> = emptyList(),
    @SerialName("background") public val background: Boolean = false,
    @SerialName("max_rounds") public val maxRounds: Int = 0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `subagent.round`：子代理单轮模型输出。 */
@Serializable
public data class MonitorSubagentRoundEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("round_index") public val roundIndex: Int = 0,
    @SerialName("content") public val content: String = "",
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `subagent.tool_result`：子代理内部一次工具调用结果。 */
@Serializable
public data class MonitorSubagentToolResultEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("round_index") public val roundIndex: Int = 0,
    @SerialName("call_id") public val callId: String = "",
    @SerialName("tool_name") public val toolName: String = "",
    @SerialName("success") public val success: Boolean = false,
    @SerialName("summary") public val summary: String = "",
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

/** `subagent.finished`：子代理任务结束。 */
@Serializable
public data class MonitorSubagentFinishedEventDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("task_id") public val taskId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("conclusion") public val conclusion: String = "",
    @SerialName("error_message") public val errorMessage: String = "",
    @SerialName("tool_usage") public val toolUsage: Map<String, Int> = emptyMap(),
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : MonitorEventDto

// ---------------------------------------------------------------------------------------------
// Planner 快照与会话概要强类型结构
// ---------------------------------------------------------------------------------------------

/** 提示词上下文分段用量。 */
@Serializable
public data class MonitorContextSectionDto(
    @SerialName("key") public val key: String = "",
    @SerialName("chars") public val chars: Int = 0,
    @SerialName("count") public val count: Int = 0,
)

/** Planner 请求概要块。 */
@Serializable
public data class MonitorRequestBlockDto(
    @SerialName("messages") public val messages: List<MonitorMessageDto>? = null,
    @SerialName("selected_history_count") public val selectedHistoryCount: Int = 0,
    @SerialName("tool_count") public val toolCount: Int = 0,
    @SerialName("context_sections") public val contextSections: List<MonitorContextSectionDto>? = null,
)

/** 模型内置原生工具调用记录。 */
@Serializable
public data class MonitorNativeToolCallDto(
    @SerialName("tool_type") public val toolType: String = "",
    @SerialName("call_id") public val callId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("action_type") public val actionType: String = "",
    @SerialName("details") public val details: List<String> = emptyList(),
    @SerialName("source_count") public val sourceCount: Int = 0,
)

/** Planner 响应块。 */
@Serializable
public data class MonitorPlannerBlockDto(
    @SerialName("content") public val content: String? = null,
    @SerialName("reasoning") public val reasoning: String? = null,
    @SerialName("model_name") public val modelName: String? = null,
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
    @SerialName("native_tool_calls") public val nativeToolCalls: List<MonitorNativeToolCallDto> = emptyList(),
    @SerialName("prompt_tokens") public val promptTokens: Int = 0,
    @SerialName("completion_tokens") public val completionTokens: Int = 0,
    @SerialName("total_tokens") public val totalTokens: Int = 0,
    @SerialName("prompt_cache_hit_tokens") public val promptCacheHitTokens: Int? = null,
    @SerialName("prompt_cache_miss_tokens") public val promptCacheMissTokens: Int? = null,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("prompt_html_uri") public val promptHtmlUri: String? = null,
)

/** 时机门控结果块。 */
@Serializable
public data class MonitorTimingGateResultBlockDto(
    @SerialName("action") public val action: String? = null,
    @SerialName("content") public val content: String? = null,
    @SerialName("tool_calls") public val toolCalls: List<MonitorToolCallDto> = emptyList(),
    @SerialName("tool_results") public val toolResults: List<JsonElement> = emptyList(),
    @SerialName("prompt_tokens") public val promptTokens: Int = 0,
    @SerialName("completion_tokens") public val completionTokens: Int = 0,
    @SerialName("total_tokens") public val totalTokens: Int = 0,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
)

/** 时机门控组合块。 */
@Serializable
public data class MonitorTimingGateBlockDto(
    @SerialName("request") public val request: MonitorRequestBlockDto? = null,
    @SerialName("result") public val result: MonitorTimingGateResultBlockDto? = null,
)

/** 工具执行结果附带的图片缩略图。 */
@Serializable
public data class MonitorToolImageDto(
    @SerialName("thumbnail_url") public val thumbnailUrl: String = "",
    @SerialName("label") public val label: String = "",
    @SerialName("error") public val error: String? = null,
)

/** Planner 轮次内单条工具执行结果。 */
@Serializable
public data class MonitorFinalizedToolResultDto(
    @SerialName("session_id") public val sessionId: String? = null,
    @SerialName("session_name") public val sessionName: String? = null,
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("ended_at") public val endedAt: Double? = null,
    @SerialName("tool_call_id") public val toolCallId: String = "",
    @SerialName("tool_name") public val toolName: String = "",
    @SerialName("model_name") public val modelName: String? = null,
    @SerialName("images") public val images: List<MonitorToolImageDto> = emptyList(),
    @SerialName("tool_args") public val toolArgs: JsonObject = JsonObject(emptyMap()),
    @SerialName("tool_call_source") public val toolCallSource: String? = null,
    @SerialName("tool_call_source_label") public val toolCallSourceLabel: String? = null,
    @SerialName("success") public val success: Boolean = false,
    @SerialName("error_message") public val errorMessage: String? = null,
    @SerialName("stop_after_execution") public val stopAfterExecution: Boolean = false,
    @SerialName("duration_ms") public val durationMs: Double = 0.0,
    @SerialName("summary") public val summary: String = "",
    @SerialName("prompt_html_uri") public val promptHtmlUri: String? = null,
    @SerialName("detail") public val detail: JsonElement? = null,
    @SerialName("matched_tool_names") public val matchedToolNames: List<String> = emptyList(),
    @SerialName("newly_discovered_tool_names") public val newlyDiscoveredToolNames: List<String> = emptyList(),
)

/** Planner 轮次结束态元数据。 */
@Serializable
public data class MonitorFinalStateDto(
    @SerialName("time_records") public val timeRecords: Map<String, Double> = emptyMap(),
    @SerialName("agent_state") public val agentState: String = "",
    @SerialName("end_reason") public val endReason: String? = null,
    @SerialName("end_detail") public val endDetail: String? = null,
)

/** 还原后的 `planner.progress` / `planner.finalized` 强类型载荷。 */
@Serializable
public data class MonitorPlannerPayloadDto(
    @SerialName("event_id") public val eventId: Long = 0L,
    @SerialName("focus_scope_id") public val focusScopeId: String? = null,
    @SerialName("focus_session_ids") public val focusSessionIds: List<String> = emptyList(),
    @SerialName("planner_started_at") public val plannerStartedAt: Double? = null,
    @SerialName("planner_ended_at") public val plannerEndedAt: Double? = null,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("cycle_id") public val cycleId: Int = 0,
    @SerialName("run_id") public val runId: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("timing_gate") public val timingGate: MonitorTimingGateBlockDto? = null,
    @SerialName("request") public val request: MonitorRequestBlockDto? = null,
    @SerialName("planner") public val planner: MonitorPlannerBlockDto? = null,
    @SerialName("tools") public val tools: List<MonitorFinalizedToolResultDto> = emptyList(),
    @SerialName("active_tool_call_id") public val activeToolCallId: String? = null,
    @SerialName("interrupted") public val interrupted: Boolean = false,
    @SerialName("final_state") public val finalState: MonitorFinalStateDto = MonitorFinalStateDto(),
)

/** `sessions.snapshot` 中最新消息预览。 */
@Serializable
public data class MonitorLatestMessageDto(
    @SerialName("event") public val event: String = "",
    @SerialName("data") public val data: JsonObject = JsonObject(emptyMap()),
)

/** `sessions.snapshot` 中单条会话概要。 */
@Serializable
public data class MonitorSessionSummaryDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("event_count") public val eventCount: Int = 0,
    @SerialName("last_event_id") public val lastEventId: Long = 0L,
    @SerialName("last_activity") public val lastActivity: Double = 0.0,
    @SerialName("session_start") public val sessionStart: MonitorSessionStartEventDto? = null,
    @SerialName("latest_message") public val latestMessage: MonitorLatestMessageDto? = null,
)

/** `subagent.history` 中的单条回放事件。 */
@Serializable
public data class MonitorSubagentHistoryItemDto(
    @SerialName("event") public val event: String = "",
    @SerialName("data") public val data: JsonObject = JsonObject(emptyMap()),
)

/** `subagent.history` 的强类型载荷。 */
@Serializable
public data class MonitorSubagentHistoryPayloadDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("events") public val events: List<MonitorSubagentHistoryItemDto> = emptyList(),
)

/** 把 [MonitorPlannerSnapshotDto.state] 解析为强类型 [MonitorPlannerPayloadDto]；结构不符时返回 null。 */
public fun MonitorPlannerSnapshotDto.parsedPayload(): MonitorPlannerPayloadDto? =
    try {
        ContractJson.decodeFromJsonElement<MonitorPlannerPayloadDto>(state)
    } catch (_: SerializationException) {
        null
    }

/** 把 [MonitorSessionsSnapshotEventDto.sessions] 解析为强类型列表，跳过无法识别的元素。 */
public fun MonitorSessionsSnapshotEventDto.parsedSessions(): List<MonitorSessionSummaryDto> =
    sessions.mapNotNull { element ->
        try {
            ContractJson.decodeFromJsonElement<MonitorSessionSummaryDto>(element)
        } catch (_: SerializationException) {
            null
        }
    }

/** 把 [MonitorStageSnapshotEventDto.entries] 解析为强类型列表，跳过无法识别的元素。 */
public fun MonitorStageSnapshotEventDto.parsedEntries(): List<MonitorStageStatusEventDto> =
    entries.mapNotNull { element ->
        try {
            ContractJson.decodeFromJsonElement<MonitorStageStatusEventDto>(element)
        } catch (_: SerializationException) {
            null
        }
    }

/** 把 [MonitorSubagentHistoryDto.payload] 解析为强类型 [MonitorSubagentHistoryPayloadDto]。 */
public fun MonitorSubagentHistoryDto.parsedHistory(): MonitorSubagentHistoryPayloadDto? =
    try {
        ContractJson.decodeFromJsonElement<MonitorSubagentHistoryPayloadDto>(payload)
    } catch (_: SerializationException) {
        null
    }
