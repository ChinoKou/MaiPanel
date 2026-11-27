package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument

/** 实时观察会话概要。 */
public data class ChatObserveSessionInfo(
    public val sessionId: String,
    public val sessionName: String,
    public val isGroupChat: Boolean = false,
    public val groupId: String? = null,
    public val userId: String? = null,
    public val platform: String = "",
    public val lastActivityMillis: Long = 0L,
    public val eventCount: Int = 0,
    public val hasMoreHistory: Boolean = true,
    public val loadingHistory: Boolean = false,
)

/** 会话运行阶段状态。 */
public data class ChatObserveStageStatus(
    public val sessionId: String,
    public val sessionName: String = "",
    public val stage: String = "",
    public val detail: String = "",
    public val roundText: String = "",
    public val agentState: String = "",
    public val waitUntilEpochMillis: Long? = null,
    public val stageStartedAtMillis: Long = 0L,
    public val updatedAtMillis: Long = 0L,
)

/** 实时观察会话最新消息预览（用于侧栏外部聊天流摘要）。 */
public data class ChatObserveLatestPreview(
    public val sessionId: String,
    public val speakerName: String,
    public val content: String,
    public val isBot: Boolean,
    public val timestampEpochMillis: Long,
)

/** 消息引用预览。 */
public data class ChatObserveReplyQuote(
    public val messageId: String,
    public val senderName: String,
    public val content: String,
)

/** 实时观察消息携带的媒体项（原图端点与识别文本）。 */
public data class ChatObserveMediaItem(
    public val kind: String,
    public val hash: String,
    public val text: String,
    public val url: String,
    public val defaultOriginal: Boolean,
)

/** Planner 内单条工具执行步骤。 */
public data class ChatObserveToolStep(
    public val toolCallId: String,
    public val toolName: String,
    public val argsPreview: String,
    public val source: String = "",
    public val sourceLabel: String = "",
    public val success: Boolean = false,
    public val running: Boolean = false,
    public val durationMs: Double = 0.0,
    public val summary: String = "",
    public val errorMessage: String? = null,
    public val promptHtmlUri: String? = null,
    public val imagePaths: List<String> = emptyList(),
    public val matchedTools: List<String> = emptyList(),
    public val newlyDiscoveredTools: List<String> = emptyList(),
    public val argsJsonDoc: StructuredJsonDocument? = null,
    public val promptTargetStage: String? = null,
    public val summaryLeadText: String = "",
    public val summaryJsonDoc: StructuredJsonDocument? = null,
)

/** 上下文裁剪中的单个学习器执行结果。 */
public data class ChatObserveLearnerResult(
    public val name: String,
    public val status: String,
    public val detail: String,
    public val contents: List<String>,
)

/** 上下文分段字符统计项。 */
public data class ChatObserveContextSectionStat(
    public val key: String,
    public val chars: Int,
    public val count: Int,
)

/** 聊天流实时观察时间线条目领域模型（不含网络或契约 DTO）。 */
public sealed interface ChatObserveTimelineItem {
    public val stableId: String
    public val sessionId: String
    public val serverEventId: Long?
    public val timestampMillis: Long
    public val badge: String

    public data class Message(
        override val stableId: String,
        override val sessionId: String,
        override val serverEventId: Long?,
        override val timestampMillis: Long,
        override val badge: String = "MESSAGE",
        public val isBot: Boolean,
        public val messageId: String,
        public val speakerName: String,
        public val content: String,
        public val replyTo: ChatObserveReplyQuote? = null,
        public val media: List<ChatObserveMediaItem> = emptyList(),
        public val sourceKind: String? = null,
        public val platform: String? = null,
        public val userId: String? = null,
    ) : ChatObserveTimelineItem

    public data class PlannerCycle(
        override val stableId: String,
        override val sessionId: String,
        override val serverEventId: Long?,
        override val timestampMillis: Long,
        override val badge: String = "PLANNER",
        public val runId: String,
        public val cycleId: Int,
        public val finalized: Boolean,
        public val interrupted: Boolean,
        public val startedAtMillis: Long?,
        public val endedAtMillis: Long?,
        public val modelName: String,
        public val reasoning: String,
        public val content: String,
        public val promptTokens: Int,
        public val completionTokens: Int,
        public val totalTokens: Int,
        public val cacheHitTokens: Int?,
        public val cacheMissTokens: Int?,
        public val durationMs: Double,
        public val selectedHistoryCount: Int,
        public val toolCount: Int,
        public val promptHtmlUri: String?,
        public val activeToolCallId: String?,
        public val endReason: String?,
        public val endDetail: String?,
        public val tools: List<ChatObserveToolStep>,
        public val contextSections: List<ChatObserveContextSectionStat>,
    ) : ChatObserveTimelineItem

    public data class FlowTrimStep(
        override val stableId: String,
        override val sessionId: String,
        override val serverEventId: Long?,
        override val timestampMillis: Long,
        override val badge: String = "FLOW",
        public val runId: String,
        public val cycleId: Int?,
        public val step: String,
        public val title: String,
        public val detail: String,
        public val removedCount: Int,
        public val remainingCount: Int,
        public val learningStatus: String,
        public val learners: List<ChatObserveLearnerResult>,
    ) : ChatObserveTimelineItem

    public data class LlmRetry(
        override val stableId: String,
        override val sessionId: String,
        override val serverEventId: Long?,
        override val timestampMillis: Long,
        override val badge: String = "RETRY",
        public val taskName: String,
        public val modelName: String,
        public val attempt: Int,
        public val maxAttempts: Int,
        public val retryIntervalSec: Double,
        public val reason: String,
    ) : ChatObserveTimelineItem

    public data class LlmError(
        override val stableId: String,
        override val sessionId: String,
        override val serverEventId: Long?,
        override val timestampMillis: Long,
        override val badge: String = "ERROR",
        public val taskName: String,
        public val modelName: String,
        public val message: String,
    ) : ChatObserveTimelineItem
}

/** 子代理单次工具调用与结果。 */
public data class ChatSubagentToolCallInfo(
    public val callId: String,
    public val toolName: String,
    public val argsPreview: String,
    public val success: Boolean? = null,
    public val summary: String = "",
    public val durationMs: Double = 0.0,
)

/** 子代理单轮模型输出。 */
public data class ChatSubagentRoundInfo(
    public val roundIndex: Int,
    public val content: String,
    public val timestampMillis: Long,
    public val toolCalls: List<ChatSubagentToolCallInfo>,
)

/** 子代理完整运行任务模型。 */
public data class ChatSubagentTaskInfo(
    public val key: String,
    public val taskId: String,
    public val sessionId: String,
    public val callId: String,
    public val description: String,
    public val grantedTools: List<String>,
    public val background: Boolean,
    public val maxRounds: Int,
    public val status: String,
    public val startedAtMillis: Long,
    public val finishedAtMillis: Long? = null,
    public val durationMs: Double? = null,
    public val rounds: List<ChatSubagentRoundInfo> = emptyList(),
    public val toolUsage: Map<String, Int> = emptyMap(),
    public val conclusion: String = "",
    public val errorMessage: String = "",
)

/** 单个会话的聚合统计视图（上下文构成与 Token 命中率）。 */
public data class ChatObserveSessionStats(
    public val messageCount: Int = 0,
    public val cycleCount: Int = 0,
    public val toolCallCount: Int = 0,
    public val totalPromptTokens: Long = 0L,
    public val totalCompletionTokens: Long = 0L,
    public val cacheHitRatioPercent: Double? = null,
    public val contextSections: List<ChatObserveContextSectionStat> = emptyList(),
)

/** 运行中聊天流当前上下文快照（对应 `active-context` 接口）。 */
public data class ChatActiveContextSnapshot(
    public val runtimeActive: Boolean = false,
    public val replyerTimestampMillis: Long? = null,
    public val memory: List<String> = emptyList(),
    public val expressions: List<String> = emptyList(),
    public val jargons: List<Pair<String, String>> = emptyList(),
    public val tools: List<String> = emptyList(),
)

/**
 * 互动聊天室与 `maisaka_monitor` 观察会话的三级匹配工具。
 *
 * 匹配优先级与 MaiBotCore 前端 `routes/chat/index.tsx` 保持一致：
 * 1. `serverSessionId` 精确相等；
 * 2. `groupId` 均非空且相等；
 * 3. `userId` 均非空且相等，且平台兼容（观察会话平台为空或忽略大小写相等）。
 */
public object ChatObserveSessionMatcher {
    public fun findMatchingSessionId(
        serverSessionId: String?,
        groupId: String?,
        userId: String?,
        platform: String?,
        sessions: Map<String, ChatObserveSessionInfo>,
        stageStatuses: Map<String, ChatObserveStageStatus>,
    ): String? {
        val normalizedSessionId: String = serverSessionId?.trim().orEmpty()
        if (normalizedSessionId.isNotEmpty() &&
            (normalizedSessionId in sessions || normalizedSessionId in stageStatuses)
        ) {
            return normalizedSessionId
        }
        val normalizedGroupId: String = groupId?.trim().orEmpty()
        if (normalizedGroupId.isNotEmpty()) {
            sessions.values
                .filter { s -> !s.groupId.isNullOrBlank() && s.groupId.trim() == normalizedGroupId }
                .maxByOrNull { it.lastActivityMillis }
                ?.let { return it.sessionId }
        }
        val normalizedUserId: String = userId?.trim().orEmpty()
        val normalizedPlatform: String = platform?.trim().orEmpty().ifBlank { "internal" }
        if (normalizedUserId.isNotEmpty()) {
            sessions.values
                .filter { s ->
                    !s.userId.isNullOrBlank() &&
                        s.userId.trim() == normalizedUserId &&
                        (s.platform.isBlank() || s.platform.equals(normalizedPlatform, ignoreCase = true))
                }.maxByOrNull { it.lastActivityMillis }
                ?.let { return it.sessionId }
        }
        return normalizedSessionId.takeIf(String::isNotEmpty)
    }
}
