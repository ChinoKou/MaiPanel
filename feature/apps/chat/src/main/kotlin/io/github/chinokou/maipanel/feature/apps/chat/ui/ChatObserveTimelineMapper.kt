package io.github.chinokou.maipanel.feature.apps.chat.ui

import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveStageStatus
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import java.util.Locale

private val HIDDEN_FLOW_STEPS: Set<String> =
    setOf(
        "planner.requested",
        "wait.completed",
        "cycle.finishing",
        "messages.merged",
        "cycle.started",
    )

private val IDLE_STAGE_NAMES: Set<String> =
    setOf(
        "idle",
        "空闲",
        "等待消息",
        "本轮处理结束",
    )

private val IDLE_AGENT_STATES: Set<String> =
    setOf(
        "idle",
        "stop",
    )

/**
 * 将实时阶段与通道连接状态映射为紧凑的移动端短状态文案（终态固定显示 `空闲` 且停止计时）。
 */
internal fun resolveObserveStageDisplay(
    stage: ChatObserveStageStatus?,
    connectionStatus: ChatConnectionUiStatus,
    receivingActive: Boolean,
    nowMillis: Long,
): ObserveStageDisplayUi {
    when (connectionStatus) {
        ChatConnectionUiStatus.Disconnected -> {
            return ObserveStageDisplayUi(
                shortLabel = "离线",
                fullDetail = "",
                isActive = false,
                isIdle = false,
                isError = true,
                isWarning = false,
                needsSecondTicker = false,
            )
        }

        ChatConnectionUiStatus.Connecting -> {
            return ObserveStageDisplayUi(
                shortLabel = "连接中",
                fullDetail = "",
                isActive = false,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = false,
            )
        }

        ChatConnectionUiStatus.Reconnecting -> {
            return ObserveStageDisplayUi(
                shortLabel = "重连中",
                fullDetail = "",
                isActive = false,
                isIdle = false,
                isError = false,
                isWarning = true,
                needsSecondTicker = false,
            )
        }

        ChatConnectionUiStatus.Suspended -> {
            return ObserveStageDisplayUi(
                shortLabel = "挂起",
                fullDetail = "",
                isActive = false,
                isIdle = false,
                isError = false,
                isWarning = true,
                needsSecondTicker = false,
            )
        }

        ChatConnectionUiStatus.Connected -> {
            if (!receivingActive) {
                return ObserveStageDisplayUi(
                    shortLabel = "已暂停",
                    fullDetail = "",
                    isActive = false,
                    isIdle = false,
                    isError = false,
                    isWarning = false,
                    needsSecondTicker = false,
                )
            }
        }
    }

    if (stage == null) {
        return inactiveStageDisplay()
    }

    val rawStage: String = stage.stage.trim()
    val stageLower: String = rawStage.lowercase(Locale.ROOT)
    val detail: String = stage.detail.trim()
    val agentLower: String = stage.agentState.trim().lowercase(Locale.ROOT)
    val countdownUntil: Long? =
        stage.waitUntilEpochMillis?.takeIf { target ->
            (agentLower == "wait" || stageLower == "waiting" || stageLower == "等待") &&
                target > nowMillis
        }
    val hasActiveWaitCountdown: Boolean = countdownUntil != null

    if (countdownUntil != null) {
        val remainSec: Long = ((countdownUntil - nowMillis) + 999L) / 1_000L
        return ObserveStageDisplayUi(
            shortLabel = "等待 ${remainSec}s",
            fullDetail = detail.ifBlank { rawStage },
            isActive = true,
            isIdle = false,
            isError = false,
            isWarning = true,
            needsSecondTicker = true,
        )
    }

    val isExplicitIdle: Boolean =
        rawStage.isEmpty() ||
            stageLower in IDLE_STAGE_NAMES ||
            detail.contains("处理结束") ||
            (agentLower in IDLE_AGENT_STATES && !hasActiveWaitCountdown)

    if (isExplicitIdle) {
        return idleStageDisplay(fullDetail = detail)
    }

    val elapsedSec: Long =
        if (stage.stageStartedAtMillis > 0L) {
            ((nowMillis - stage.stageStartedAtMillis).coerceAtLeast(0L)) / 1_000L
        } else {
            0L
        }

    return when {
        stageLower == "planner" || stageLower == "planning" || stageLower == "thinking" || stageLower == "思考" -> {
            ObserveStageDisplayUi(
                shortLabel = "Planner ${elapsedSec}s",
                fullDetail = detail.ifBlank { rawStage },
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = true,
            )
        }

        rawStage == "Planner 已打断" -> {
            ObserveStageDisplayUi(
                shortLabel = "Planner 已打断",
                fullDetail = detail.ifBlank { rawStage },
                isActive = false,
                isIdle = false,
                isError = false,
                isWarning = true,
                needsSecondTicker = false,
            )
        }

        stageLower == "replyer" || stageLower == "replying" || stageLower == "responding" || stageLower == "回复" -> {
            ObserveStageDisplayUi(
                shortLabel = "Replyer ${elapsedSec}s",
                fullDetail = detail.ifBlank { rawStage },
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = true,
            )
        }

        rawStage.startsWith("工具执行") ||
            stageLower == "tool" ||
            stageLower == "tool_calling" ||
            stageLower == "executing_tool" ||
            stageLower == "工具" -> {
            ObserveStageDisplayUi(
                shortLabel = "工具执行 ${elapsedSec}s",
                fullDetail = if (detail.isNotBlank()) "$rawStage · $detail" else rawStage,
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = true,
            )
        }

        rawStage.startsWith("工具结果整理") -> {
            ObserveStageDisplayUi(
                shortLabel = "工具结果整理",
                fullDetail = if (detail.isNotBlank()) "$rawStage · $detail" else rawStage,
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = false,
            )
        }

        rawStage == "组织上下文" || rawStage == "启动循环" || rawStage == "消息整理" -> {
            val suffix: String = if (rawStage == "启动循环" && stage.roundText.isNotBlank()) " ${stage.roundText}" else ""
            ObserveStageDisplayUi(
                shortLabel = "$rawStage$suffix",
                fullDetail = detail.ifBlank { rawStage },
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = false,
            )
        }

        stageLower == "retrying" || rawStage == "重试" -> {
            val label: String =
                if (stage.roundText.isNotBlank()) "重试 ${stage.roundText}" else "重试中"
            ObserveStageDisplayUi(
                shortLabel = label,
                fullDetail = detail.ifBlank { rawStage },
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = true,
                needsSecondTicker = false,
            )
        }

        stageLower == "error" || rawStage == "错误" || stageLower == "failed" || rawStage == "失败" -> {
            ObserveStageDisplayUi(
                shortLabel = if (rawStage == "失败" || stageLower == "failed") "失败" else "错误",
                fullDetail = detail.ifBlank { rawStage },
                isActive = false,
                isIdle = false,
                isError = true,
                isWarning = false,
                needsSecondTicker = false,
            )
        }

        stageLower == "waiting" || rawStage == "等待" || rawStage == "等待已打断" -> {
            ObserveStageDisplayUi(
                shortLabel = if (rawStage == "等待已打断") "等待已打断" else "等待 ${elapsedSec}s",
                fullDetail = detail.ifBlank { rawStage },
                isActive = rawStage != "等待已打断",
                isIdle = false,
                isError = false,
                isWarning = true,
                needsSecondTicker = rawStage != "等待已打断",
            )
        }

        else -> {
            ObserveStageDisplayUi(
                shortLabel = "$rawStage ${elapsedSec}s",
                fullDetail = detail.ifBlank { rawStage },
                isActive = true,
                isIdle = false,
                isError = false,
                isWarning = false,
                needsSecondTicker = true,
            )
        }
    }
}

private fun inactiveStageDisplay(): ObserveStageDisplayUi =
    ObserveStageDisplayUi(
        shortLabel = "未运行",
        fullDetail = "暂无运行状态",
        isActive = false,
        isIdle = false,
        isError = false,
        isWarning = false,
        needsSecondTicker = false,
    )

private fun idleStageDisplay(fullDetail: String = ""): ObserveStageDisplayUi =
    ObserveStageDisplayUi(
        shortLabel = "空闲",
        fullDetail = fullDetail,
        isActive = false,
        isIdle = true,
        isError = false,
        isWarning = false,
        needsSecondTicker = false,
    )

/** 判断阶段是否为活跃执行态，用于列表卡片角标与计时启停判断。 */
internal fun isObserveStageRunning(stage: ChatObserveStageStatus?): Boolean {
    if (stage == null) return false
    val rawStage: String = stage.stage.trim()
    val stageLower: String = rawStage.lowercase(Locale.ROOT)
    val agentLower: String = stage.agentState.trim().lowercase(Locale.ROOT)
    val detail: String = stage.detail.trim()
    if (agentLower == "wait") return true
    if (rawStage.isEmpty() || stageLower in IDLE_STAGE_NAMES || detail.contains("处理结束")) return false
    if (agentLower in IDLE_AGENT_STATES) return false
    return true
}

/**
 * 将实时阶段提取为会话列表紧凑状态徽标（包含灰色未运行、绿色空闲、上游原始活跃阶段与异常状态）。
 */
internal fun resolveRuntimeStageBadge(
    stage: ChatObserveStageStatus?,
    nowMillis: Long,
): Pair<String, ObservedStageBadgeTone>? {
    if (stage == null) return "未运行" to ObservedStageBadgeTone.Inactive
    val display: ObserveStageDisplayUi =
        resolveObserveStageDisplay(
            stage = stage,
            connectionStatus = ChatConnectionUiStatus.Connected,
            receivingActive = true,
            nowMillis = nowMillis,
        )
    val tone: ObservedStageBadgeTone =
        when {
            display.isError -> ObservedStageBadgeTone.Error
            display.isWarning -> ObservedStageBadgeTone.Warning
            display.isActive -> ObservedStageBadgeTone.Active
            display.isIdle -> ObservedStageBadgeTone.Idle
            else -> ObservedStageBadgeTone.Inactive
        }
    val rawShort: String = display.shortLabel.trim()
    val concise: String =
        when {
            rawShort == "Planner 已打断" || rawShort == "等待已打断" -> rawShort
            rawShort.startsWith("等待") -> "等待"
            rawShort.startsWith("Planner") -> "Planner"
            rawShort.startsWith("Replyer") -> "Replyer"
            rawShort.startsWith("工具执行") -> "工具执行"
            rawShort.startsWith("工具结果整理") -> "结果整理"
            rawShort.startsWith("启动循环") -> "启动循环"
            rawShort.startsWith("组织上下文") -> "组织上下文"
            rawShort.startsWith("消息整理") -> "消息整理"
            rawShort.startsWith("重试") -> "重试"
            else -> rawShort.substringBefore(' ').ifBlank { rawShort }
        }
    return concise.takeIf(String::isNotBlank)?.let { it to tone }
}

/**
 * 将原始时间线条目投影为移动端界面模型：
 * - 隐藏常规过渡步骤 `HIDDEN_FLOW_STEPS` 并收敛为所属思考回合的过程注解；
 * - 按 `runId`（或相邻聊天消息之间的连续片段）聚类为 [ObserveTimelineEntry.AgentLoopGroup]；
 * - 保留 `context.trimmed` 或含裁剪/学习结果记录为紧凑单行条目 [ObserveTimelineEntry.TrimEntry]。
 */
internal fun buildObserveTimelineEntries(items: List<ChatObserveTimelineItem>): List<ObserveTimelineEntry> {
    if (items.isEmpty()) return emptyList()
    val result: MutableList<ObserveTimelineEntry> = ArrayList(items.size)
    val pendingLoopItems: MutableList<ChatObserveTimelineItem> = ArrayList()
    var pendingRunId: String? = null
    var anonGroupSeq = 0

    fun flushPendingGroup() {
        if (pendingLoopItems.isEmpty()) return
        val groupItems: List<ChatObserveTimelineItem> = pendingLoopItems.toList()
        pendingLoopItems.clear()
        val resolvedRunId: String = pendingRunId.orEmpty()
        pendingRunId = null
        val groupKey: String =
            if (resolvedRunId.isNotBlank()) {
                "loop:$resolvedRunId:${groupItems.first().stableId}"
            } else {
                anonGroupSeq += 1
                "loop:anon-$anonGroupSeq:${groupItems.first().stableId}"
            }
        buildAgentLoopGroupOrNull(groupKey = groupKey, runId = resolvedRunId, items = groupItems)?.let { group ->
            result += group
        }
    }

    items.forEach { item ->
        when (item) {
            is ChatObserveTimelineItem.Message -> {
                flushPendingGroup()
                result += ObserveTimelineEntry.MessageEntry(item)
            }

            is ChatObserveTimelineItem.FlowTrimStep -> {
                val isMeaningfulTrim: Boolean =
                    item.step == "context.trimmed" ||
                        item.removedCount > 0 ||
                        item.remainingCount > 0 ||
                        item.learners.isNotEmpty()
                if (isMeaningfulTrim) {
                    flushPendingGroup()
                    result += ObserveTimelineEntry.TrimEntry(item)
                } else {
                    val runId: String = item.runId.trim()
                    if (pendingLoopItems.isNotEmpty() && runId.isNotBlank() && !pendingRunId.isNullOrBlank() && pendingRunId != runId) {
                        flushPendingGroup()
                    }
                    if (pendingRunId.isNullOrBlank() && runId.isNotBlank()) {
                        pendingRunId = runId
                    }
                    pendingLoopItems += item
                }
            }

            is ChatObserveTimelineItem.PlannerCycle -> {
                val runId: String = item.runId.trim()
                if (pendingLoopItems.isNotEmpty() && runId.isNotBlank() && !pendingRunId.isNullOrBlank() && pendingRunId != runId) {
                    flushPendingGroup()
                }
                if (pendingRunId.isNullOrBlank() && runId.isNotBlank()) {
                    pendingRunId = runId
                }
                pendingLoopItems += item
            }

            is ChatObserveTimelineItem.LlmRetry,
            is ChatObserveTimelineItem.LlmError,
            -> {
                pendingLoopItems += item
            }
        }
    }
    flushPendingGroup()
    return result
}

private fun buildAgentLoopGroupOrNull(
    groupKey: String,
    runId: String,
    items: List<ChatObserveTimelineItem>,
): ObserveTimelineEntry.AgentLoopGroup? {
    val cycles: MutableList<ChatObserveTimelineItem.PlannerCycle> = ArrayList()
    val retries: MutableList<ChatObserveTimelineItem.LlmRetry> = ArrayList()
    val errors: MutableList<ChatObserveTimelineItem.LlmError> = ArrayList()
    val flowNotes: MutableList<String> = ArrayList()
    val seenNotes: MutableSet<String> = LinkedHashSet()

    items.forEach { entry ->
        when (entry) {
            is ChatObserveTimelineItem.PlannerCycle -> {
                cycles += entry
            }

            is ChatObserveTimelineItem.LlmRetry -> {
                retries += entry
            }

            is ChatObserveTimelineItem.LlmError -> {
                errors += entry
            }

            is ChatObserveTimelineItem.FlowTrimStep -> {
                if (entry.step !in HIDDEN_FLOW_STEPS) {
                    val note: String =
                        if (entry.detail.isNotBlank() && entry.detail != entry.title) {
                            "${entry.title} · ${entry.detail}"
                        } else {
                            entry.title
                        }
                    if (note.isNotBlank() && seenNotes.add(note)) {
                        flowNotes += note
                    }
                }
            }

            is ChatObserveTimelineItem.Message -> {}
        }
    }

    if (cycles.isEmpty() && retries.isEmpty() && errors.isEmpty()) {
        return null
    }

    val isRunning: Boolean = cycles.any { !it.finalized }
    val isInterrupted: Boolean = cycles.any { it.interrupted }
    val hasToolError: Boolean =
        cycles.any { cycle -> cycle.tools.any { !it.success && !it.running && !it.errorMessage.isNullOrBlank() } }
    val hasError: Boolean = errors.isNotEmpty() || hasToolError
    val totalDurationMs: Double = cycles.sumOf { it.durationMs.coerceAtLeast(0.0) }
    val totalPromptTokens: Int = cycles.sumOf { it.promptTokens.coerceAtLeast(0) }
    val totalCompletionTokens: Int = cycles.sumOf { it.completionTokens.coerceAtLeast(0) }
    val rawModel: String =
        cycles.lastOrNull { it.modelName.isNotBlank() }?.modelName
            ?: errors.lastOrNull { it.modelName.isNotBlank() }?.modelName
            ?: retries.lastOrNull { it.modelName.isNotBlank() }?.modelName
            ?: ""
    val primaryPromptHtmlUri: String? = cycles.lastOrNull { !it.promptHtmlUri.isNullOrBlank() }?.promptHtmlUri
    val latestContextCount: Int = cycles.lastOrNull { it.selectedHistoryCount > 0 }?.selectedHistoryCount ?: 0
    val totalToolCount: Int = cycles.sumOf { it.tools.size }

    val headline: String =
        buildLoopHeadline(
            cycles = cycles,
            errors = errors,
            retries = retries,
            isRunning = isRunning,
            isInterrupted = isInterrupted,
        )

    return ObserveTimelineEntry.AgentLoopGroup(
        groupKey = groupKey,
        runId = runId,
        cycles = cycles,
        flowNotes = flowNotes,
        retries = retries,
        errors = errors,
        isRunning = isRunning,
        hasError = hasError,
        isInterrupted = isInterrupted,
        totalDurationMs = totalDurationMs,
        totalPromptTokens = totalPromptTokens,
        totalCompletionTokens = totalCompletionTokens,
        primaryModelShortName = shortenModelName(rawModel),
        primaryPromptHtmlUri = primaryPromptHtmlUri,
        summaryHeadline = headline,
        latestContextCount = latestContextCount,
        totalToolCount = totalToolCount,
    )
}

private fun buildLoopHeadline(
    cycles: List<ChatObserveTimelineItem.PlannerCycle>,
    errors: List<ChatObserveTimelineItem.LlmError>,
    retries: List<ChatObserveTimelineItem.LlmRetry>,
    isRunning: Boolean,
    isInterrupted: Boolean,
): String {
    if (cycles.isEmpty()) {
        return when {
            errors.isNotEmpty() -> "模型异常"
            retries.isNotEmpty() -> "重试 ${retries.last().attempt}/${retries.last().maxAttempts}"
            else -> "流程步骤"
        }
    }
    if (isRunning) {
        val active: ChatObserveTimelineItem.PlannerCycle = cycles.lastOrNull { !it.finalized } ?: cycles.last()
        val runningTool: String? = active.tools.lastOrNull { it.running }?.toolName
        return if (!runningTool.isNullOrBlank()) {
            "思考中 · 第 ${cycles.size} 轮 · $runningTool"
        } else {
            "思考中 · 第 ${cycles.size} 轮"
        }
    }
    val finalAction: String =
        cycles
            .flatMap { it.tools }
            .map { it.toolName.trim() }
            .lastOrNull(String::isNotBlank)
            ?: cycles.last().endReason?.takeIf(String::isNotBlank)
            ?: ""
    return buildString {
        append("思考 ${cycles.size} 轮")
        if (finalAction.isNotBlank()) {
            append(" · ").append(finalAction)
        }
        if (isInterrupted) {
            append(" · 已打断")
        }
    }
}

/** 从带提供商前缀的模型名中提取紧凑可读短名。 */
internal fun shortenModelName(raw: String): String = MaiFormatters.formatShortModelName(raw)

/** 紧凑格式化整数计数（千以 `k` 表示，百万以 `M` 表示）。 */
internal fun formatCompactCount(value: Long): String = MaiFormatters.formatCompactCount(value)

/** 将上下文分段键名映射为可读中文名称。 */
internal fun observeContextSectionLabel(key: String): String =
    when (key.trim().lowercase(Locale.ROOT)) {
        "system_prompt" -> "系统提示"
        "messages" -> "历史消息"
        "instant_notice" -> "即时提醒"
        "other_tools" -> "工具上下文"
        "memory" -> "记忆摘要"
        "expressions" -> "表达习惯"
        else -> key
    }
