package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.runtime.Immutable
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem

/** 顶部状态胶囊与阶段提示条展示模型（短词不超过四字，空闲终态停止秒表计数）。 */
@Immutable
internal data class ObserveStageDisplayUi(
    val shortLabel: String,
    val fullDetail: String,
    val isActive: Boolean,
    val isIdle: Boolean,
    val isError: Boolean,
    val isWarning: Boolean,
    val needsSecondTicker: Boolean,
)

/** 麦麦聊天观察流经回合聚合与常规噪声归拢后的展示条目。 */
@Immutable
internal sealed interface ObserveTimelineEntry {
    val stableKey: String

    @Immutable
    data class MessageEntry(
        val item: ChatObserveTimelineItem.Message,
    ) : ObserveTimelineEntry {
        override val stableKey: String get() = item.stableId
    }

    @Immutable
    data class TrimEntry(
        val item: ChatObserveTimelineItem.FlowTrimStep,
    ) : ObserveTimelineEntry {
        override val stableKey: String get() = item.stableId
    }

    @Immutable
    data class AgentLoopGroup(
        val groupKey: String,
        val runId: String,
        val cycles: List<ChatObserveTimelineItem.PlannerCycle>,
        val flowNotes: List<String>,
        val retries: List<ChatObserveTimelineItem.LlmRetry>,
        val errors: List<ChatObserveTimelineItem.LlmError>,
        val isRunning: Boolean,
        val hasError: Boolean,
        val isInterrupted: Boolean,
        val totalDurationMs: Double,
        val totalPromptTokens: Int,
        val totalCompletionTokens: Int,
        val primaryModelShortName: String,
        val primaryPromptHtmlUri: String?,
        val summaryHeadline: String,
        val latestContextCount: Int,
        val totalToolCount: Int = 0,
    ) : ObserveTimelineEntry {
        override val stableKey: String get() = groupKey
    }
}
