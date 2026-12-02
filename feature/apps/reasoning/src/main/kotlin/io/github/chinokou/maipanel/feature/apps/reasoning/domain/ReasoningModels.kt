package io.github.chinokou.maipanel.feature.apps.reasoning.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument

/** 推理阶段分组目录。 */
public data class ReasoningStageGroup(
    public val key: String,
    public val label: String,
    public val collapsedByDefault: Boolean,
    public val stages: List<ReasoningStageCard>,
)

/** 单个推理阶段统计卡片。 */
public data class ReasoningStageCard(
    public val name: String,
    public val displayLabel: String,
    public val sessionCount: Int,
    public val latestModifiedEpochMillis: Long,
)

/** 单个推理会话筛选项。 */
public data class ReasoningSessionOption(
    public val id: String,
    public val displayName: String,
    public val subtitle: String,
    public val platform: String = "",
    public val chatType: String = "",
)

/** `expression_selector` 阶段选中的表达习惯摘要。 */
public data class ReasoningSelectedExpression(
    public val situation: String,
    public val style: String,
)

/** 分页列表中的单条推理日志记录。 */
public data class ReasoningRecordSummary(
    public val stage: String,
    public val sessionId: String,
    public val sessionDisplayName: String,
    public val stem: String,
    public val timestampMillis: Long,
    public val displayTitle: String,
    public val actionPreview: String,
    public val outputPreview: String,
    public val modelName: String,
    public val durationMs: Double?,
    public val promptTokens: Int?,
    public val completionTokens: Int?,
    public val totalTokens: Int?,
    public val textPath: String?,
    public val htmlPath: String?,
    public val jsonPath: String?,
    public val relatedJsonPaths: List<String>,
    public val selectedExpressions: List<ReasoningSelectedExpression> = emptyList(),
)

/** 推理记录内一条消息的头像信息。 */
public data class ReasoningAvatarInfo(
    public val messageId: String,
    public val platform: String,
    public val userId: String,
    public val displayName: String,
    public val avatarUrl: String?,
    public val avatarPath: String? = null,
    public val avatarQuery: List<Pair<String, String>> = emptyList(),
)

/** 自然语言正文解析出的 `<message>` 块或普通文本块。 */
public sealed interface ParsedNaturalBlock {
    public data class PlainText(
        public val text: String,
    ) : ParsedNaturalBlock

    public data class MessageBlock(
        public val user: String,
        public val time: String,
        public val msgId: String,
        public val chatId: String,
        public val body: String,
        public val attributes: Map<String, String>,
    ) : ParsedNaturalBlock
}

/** `ContextItem` 中引用的推理图片。 */
public data class ContextImageRef(
    public val path: String,
    public val mimeType: String,
    public val sizeBytes: Long? = null,
)

/** 工具调用展示模型。 */
public data class ReasoningToolCallView(
    public val callId: String,
    public val name: String,
    public val argumentsFormatted: String,
    public val source: String,
    public val sourceLabel: String,
    public val argumentsDoc: StructuredJsonDocument = StructuredJsonDocument(root = null, prettyText = argumentsFormatted),
)

/** 结构化 Context Item 领域模型（对应 v6 schema）。 */
public data class ReasoningContextItem(
    public val itemId: String,
    public val itemType: String,
    public val role: String,
    public val logicalTurnId: String?,
    public val timestamp: String,
    public val readableText: String,
    public val images: List<ContextImageRef> = emptyList(),
    public val toolCall: ReasoningToolCallView? = null,
    public val toolOutputCallId: String = "",
    public val toolOutputName: String = "",
    public val toolOutputSuccess: Boolean = true,
    public val providerType: String = "",
    public val rawJson: String,
    public val outputJsonDoc: StructuredJsonDocument? = null,
)

/** 工具参数结构化摘要。 */
public data class ReasoningToolParamView(
    public val name: String,
    public val type: String,
    public val required: Boolean,
    public val description: String,
)

/** 工具定义展示模型。 */
public data class ReasoningToolDefinitionView(
    public val name: String,
    public val description: String,
    public val rawJson: String,
    public val parameters: List<ReasoningToolParamView> = emptyList(),
    public val schemaDoc: StructuredJsonDocument = StructuredJsonDocument(root = null, prettyText = rawJson),
)

/** 单次 Provider 生成尝试诊断记录。 */
public data class ReasoningGenerationAttempt(
    public val attemptId: String,
    public val workflowPurpose: String,
    public val providerAttempt: Int,
    public val modelAttempt: Int,
    public val status: String,
    public val startedAt: String,
    public val durationMs: Double,
    public val provider: String,
    public val endpoint: String,
    public val model: String,
    public val promptTokens: Int,
    public val completionTokens: Int,
    public val totalTokens: Int,
    public val cacheHitTokens: Int,
    public val cacheMissTokens: Int,
    public val errorMessage: String?,
    public val requestItemDiffSummary: String?,
    public val wireRequestPreview: String?,
    public val wireResponsePreview: String?,
    public val workflowAttempt: Int = 1,
    public val clientType: String = "",
    public val operation: String = "",
    public val wireProtocol: String = "",
    public val errorType: String? = null,
    public val errorStatusCode: Int? = null,
    public val retryIntervalSec: Double? = null,
    public val requestParametersSummary: String? = null,
    public val wireRequestDoc: StructuredJsonDocument? = null,
    public val wireResponseDoc: StructuredJsonDocument? = null,
)

/** 黑话学习多阶段合并中的单个子调用。 */
public data class JargonLearningSubCall(
    public val inferenceStage: String,
    public val modelName: String,
    public val durationMs: Double?,
    public val requestItems: List<ReasoningContextItem>,
    public val outputItems: List<ReasoningContextItem>,
    public val attempts: List<ReasoningGenerationAttempt>,
)

/** 解析完成并升级到 v6 结构的单条推理记录。 */
public data class ParsedStructuredPrompt(
    public val schemaVersion: Int,
    public val requestKind: String,
    public val taskName: String,
    public val selectionReason: String,
    public val modelName: String,
    public val providerName: String,
    public val status: String,
    public val durationMs: Double?,
    public val outputTitle: String,
    public val headerCallId: String?,
    public val requestItems: List<ReasoningContextItem>,
    public val outputItems: List<ReasoningContextItem>,
    public val toolDefinitions: List<ReasoningToolDefinitionView>,
    public val generationAttempts: List<ReasoningGenerationAttempt>,
    public val jargonLearningCalls: List<JargonLearningSubCall>,
    public val normalizedJson: String,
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
    public val requestParameters: Map<String, String> = emptyMap(),
    public val modelInfoSummary: String? = null,
    public val toolChoice: String = "",
)

/** 概览规格网格中的单个键值条目。 */
public data class ReasoningOverviewSpec(
    public val label: String,
    public val value: String,
)

/** 经阶段格式规整后的 `selection_reason` 摘要结果。 */
public data class ParsedSelectionSummary(
    public val specs: List<ReasoningOverviewSpec>,
    public val notes: List<String>,
)

/** 可编辑的重放 Context Item 草稿。 */
public data class EditableReplayItem(
    public val id: String,
    public val itemType: String,
    public val roleLabel: String,
    public val textContent: String,
    public val rawJson: String,
    public val jsonMode: Boolean = false,
    public val jsonError: String? = null,
    public val images: List<ContextImageRef> = emptyList(),
    public val enabled: Boolean = true,
    public val toolCallId: String = "",
    public val toolName: String = "",
    public val toolArgsJson: String = "{}",
    public val toolOutputSuccess: Boolean = true,
)

/** 重放工作台工具定义传参策略。 */
public enum class ReplayToolMode {
    InheritSource,
    Custom,
    Disabled,
}

/** 可编辑的重放工具定义草稿。 */
public data class EditableReplayToolDef(
    public val id: String,
    public val name: String,
    public val description: String,
    public val rawJson: String,
    public val enabled: Boolean = true,
    public val parameters: List<ReasoningToolParamView> = emptyList(),
)

/** 单次重放执行结果。 */
public data class ReplayRunOutcome(
    public val runIndex: Int,
    public val success: Boolean,
    public val modelName: String,
    public val durationMs: Double?,
    public val promptTokens: Int?,
    public val completionTokens: Int?,
    public val totalTokens: Int?,
    public val cacheHitTokens: Int?,
    public val errorMessage: String?,
    public val outputItems: List<ReasoningContextItem>,
    public val attempts: List<ReasoningGenerationAttempt>,
)

/** 单条推理记录的跨记录跳转定位目标。 */
public data class PromptRecordTarget(
    public val stage: String,
    public val session: String,
    public val stem: String,
)
