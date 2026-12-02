package io.github.chinokou.maipanel.core.contract.reasoning

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * 推理日志结构化 JSON（v6 及 v1-v5 迁移后）的协议层快照模型。
 *
 * 宽容解析集中在 `ReasoningStructuredPromptParser.kt`；业务模块只读取这些模型并映射为界面状态。
 */

/** Context Item 中引用的图片元数据。 */
public data class ContextImageRefDto(
    public val path: String,
    public val mimeType: String,
    public val sizeBytes: Long? = null,
)

/** `FunctionCallItem` 中的工具调用协议快照。 */
public data class ContextToolCallDto(
    public val callId: String,
    public val funcName: String,
    public val arguments: JsonElement,
    public val source: String = "",
    public val sourceLabel: String = "",
)

/** `FunctionCallOutputItem` 中的工具输出协议快照。 */
public data class ContextToolOutputDto(
    public val callId: String,
    public val toolName: String,
    public val output: String,
    public val success: Boolean = true,
)

/** 规范化后的单条 Context Item 协议快照。 */
public data class ContextItemSnapshotDto(
    public val itemId: String,
    public val itemType: String,
    public val role: String,
    public val logicalTurnId: String? = null,
    public val timestamp: String = "",
    public val text: String = "",
    public val images: List<ContextImageRefDto> = emptyList(),
    public val toolCall: ContextToolCallDto? = null,
    public val toolOutput: ContextToolOutputDto? = null,
    public val providerType: String = "",
    public val rawObject: JsonObject,
)

/** 工具定义中的单个参数协议快照。 */
public data class ToolParameterSnapshotDto(
    public val name: String,
    public val type: String,
    public val required: Boolean,
    public val description: String = "",
)

/** 工具定义的协议快照。 */
public data class ToolDefinitionSnapshotDto(
    public val name: String,
    public val description: String,
    public val parameters: List<ToolParameterSnapshotDto> = emptyList(),
    public val rawObject: JsonObject,
)

/** 单次 Provider 生成尝试的协议快照。 */
public data class GenerationAttemptSnapshotDto(
    public val attemptId: String,
    public val workflowPurpose: String,
    public val workflowAttempt: Int,
    public val providerAttempt: Int,
    public val modelAttempt: Int,
    public val status: String,
    public val startedAt: String,
    public val durationMs: Double,
    public val provider: String,
    public val endpoint: String,
    public val model: String,
    public val clientType: String,
    public val operation: String,
    public val wireProtocol: String,
    public val promptTokens: Int,
    public val completionTokens: Int,
    public val totalTokens: Int,
    public val cacheHitTokens: Int,
    public val cacheMissTokens: Int,
    public val errorMessage: String? = null,
    public val errorType: String? = null,
    public val errorStatusCode: Int? = null,
    public val retryIntervalSec: Double? = null,
    public val requestItemCount: Int? = null,
    public val requestParameters: JsonObject? = null,
    public val wireRequest: JsonElement? = null,
    public val wireResponse: JsonElement? = null,
)

/** 黑话学习多阶段合并中的单个子调用协议快照。 */
public data class JargonLearningCallDto(
    public val inferenceStage: String,
    public val modelName: String,
    public val durationMs: Double? = null,
    public val requestItems: List<ContextItemSnapshotDto> = emptyList(),
    public val outputItems: List<ContextItemSnapshotDto> = emptyList(),
    public val attempts: List<GenerationAttemptSnapshotDto> = emptyList(),
)

/** 解析并规范化为 v6 结构的完整推理日志协议文档。 */
public data class StructuredPromptDocumentDto(
    public val schemaVersion: Int,
    public val requestKind: String,
    public val taskName: String,
    public val selectionReason: String,
    public val modelName: String,
    public val providerName: String,
    public val status: String,
    public val durationMs: Double? = null,
    public val outputTitle: String,
    public val headerCallId: String? = null,
    public val promptTokens: Int? = null,
    public val completionTokens: Int? = null,
    public val totalTokens: Int? = null,
    public val cacheHitTokens: Int? = null,
    public val cacheMissTokens: Int? = null,
    public val cacheReported: Boolean = false,
    public val requestSource: String = "",
    public val clientType: String = "",
    public val requestId: String = "",
    public val createdAt: String = "",
    public val requestParameters: JsonObject? = null,
    public val modelInfo: JsonObject? = null,
    public val toolChoice: String = "",
    public val requestItems: List<ContextItemSnapshotDto> = emptyList(),
    public val outputItems: List<ContextItemSnapshotDto> = emptyList(),
    public val toolDefinitions: List<ToolDefinitionSnapshotDto> = emptyList(),
    public val generationAttempts: List<GenerationAttemptSnapshotDto> = emptyList(),
    public val jargonLearningCalls: List<JargonLearningCallDto> = emptyList(),
    public val normalizedRoot: JsonObject,
)
