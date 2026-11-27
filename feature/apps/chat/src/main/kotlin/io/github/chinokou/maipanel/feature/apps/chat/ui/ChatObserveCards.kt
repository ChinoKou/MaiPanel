package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.common.json.StructuredJsonNode
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.conversation.MaiMessageBubble
import io.github.chinokou.maipanel.core.ui.conversation.MaiReplyQuoteBlock
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveLearnerResult
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveMediaItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveStageStatus
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveToolStep
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val OBSERVE_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private const val LEARNER_TERMS_COLLAPSE_THRESHOLD: Int = 10
private const val TOOL_RESULT_COLLAPSE_CHARS: Int = 140
private const val TOOL_RESULT_COLLAPSE_LINES: Int = 3
private const val CYCLE_CONTENT_COLLAPSE_CHARS: Int = 160
private const val CYCLE_CONTENT_COLLAPSE_LINES: Int = 4

/** 外部聊天流实时观察统一时间线条目视图（含消息气泡、裁剪轻胶囊与思考回合聚合卡片）。 */
@Composable
internal fun ObserveTimelineEntryRow(
    entry: ObserveTimelineEntry,
    defaultExpanded: Boolean,
    highlightedObserveMessageId: String?,
    callbacks: ChatScreenCallbacks,
    onLocateMessage: (String) -> Unit,
) {
    when (entry) {
        is ObserveTimelineEntry.MessageEntry -> {
            val highlighted: Boolean =
                !highlightedObserveMessageId.isNullOrBlank() &&
                    entry.item.messageId == highlightedObserveMessageId
            ObserveMessageCard(
                item = entry.item,
                highlighted = highlighted,
                callbacks = callbacks,
                onLocateMessage = onLocateMessage,
            )
        }

        is ObserveTimelineEntry.TrimEntry -> {
            ObserveFlowTrimCard(item = entry.item)
        }

        is ObserveTimelineEntry.AgentLoopGroup -> {
            AgentLoopGroupCard(
                group = entry,
                defaultExpanded = defaultExpanded,
                callbacks = callbacks,
            )
        }
    }
}

/** 互动聊天室专用的聚合反应轨迹项（运行中自动展开、完成后自动折叠，并复用 10 项高频词限流）。 */
@Composable
internal fun AgentInlineReactionEntry(
    entry: ObserveTimelineEntry,
    defaultExpanded: Boolean,
    callbacks: ChatScreenCallbacks,
) {
    when (entry) {
        is ObserveTimelineEntry.AgentLoopGroup -> {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 42.dp, end = 6.dp)) {
                AgentLoopGroupCard(
                    group = entry,
                    defaultExpanded = defaultExpanded,
                    callbacks = callbacks,
                )
            }
        }

        is ObserveTimelineEntry.TrimEntry -> {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 42.dp, end = 6.dp)) {
                ObserveFlowTrimCard(item = entry.item)
            }
        }

        is ObserveTimelineEntry.MessageEntry -> {}
    }
}

/** 互动聊天室当前处于思考或工具阶段时的轻量实时脉冲条（空闲态不显示）。 */
@Composable
internal fun AgentLiveStagePulseBar(
    stage: ChatObserveStageStatus,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    val display: ObserveStageDisplayUi =
        resolveObserveStageDisplay(
            stage = stage,
            connectionStatus = ChatConnectionUiStatus.Connected,
            receivingActive = true,
            nowMillis = nowMillis,
        )
    if (!display.isActive && !display.isError) return
    val accent: Color =
        when {
            display.isError -> MaiColor.danger
            display.isWarning -> MaiColor.warning
            else -> MaiColor.info
        }
    Row(
        modifier =
            modifier
                .padding(start = 42.dp)
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, accent.copy(alpha = 0.55f), MaiShape.pill)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiStatusLed(active = display.isActive, activeColor = accent)
        MaiText(
            text = display.shortLabel,
            role = MaiTextRole.Caption,
            tone = if (display.isError) MaiTextTone.DangerText else MaiTextTone.InfoText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 思考回合聚合卡片：
 * - 一级卡片标题只保留精炼结论与右对齐耗时，避免信息堆砌导致省略截断；
 * - 展开后呈现模型与 Token 明细，多轮思考按轮次各自折叠，工具入参与超长返回结果均默认折叠。
 */
@Composable
internal fun AgentLoopGroupCard(
    group: ObserveTimelineEntry.AgentLoopGroup,
    defaultExpanded: Boolean,
    callbacks: ChatScreenCallbacks,
) {
    var manualExpanded: Boolean? by rememberSaveable(group.groupKey, defaultExpanded) { mutableStateOf(null) }
    val expanded: Boolean = manualExpanded ?: (defaultExpanded || group.isRunning)
    var bulkCycleEpoch by remember { mutableIntStateOf(0) }
    var bulkCycleExpanded by remember { mutableStateOf<Boolean?>(null) }

    val highlightState: MaiHighlightState =
        when {
            group.isRunning -> MaiHighlightState.Running
            group.hasError -> MaiHighlightState.Error
            group.isInterrupted -> MaiHighlightState.Modified
            else -> MaiHighlightState.None
        }
    val accentColor: Color =
        when (highlightState) {
            MaiHighlightState.Running -> MaiColor.info
            MaiHighlightState.Error -> MaiColor.danger
            MaiHighlightState.Modified -> MaiColor.warning
            else -> MaiColor.success
        }

    val compactSubMeta: String =
        remember(group.totalToolCount, group.totalPromptTokens, group.totalCompletionTokens) {
            buildList {
                if (group.totalToolCount > 1) {
                    add("${group.totalToolCount} 次调用")
                }
                val totalTok: Long = (group.totalPromptTokens + group.totalCompletionTokens).toLong()
                if (totalTok > 0L) {
                    add("${formatCompactCount(totalTok)} tok")
                }
            }.joinToString(" · ")
        }

    val expandedDetailMeta: String =
        remember(group) {
            buildList {
                if (group.primaryModelShortName.isNotBlank()) add(group.primaryModelShortName)
                val tot: Int = group.totalPromptTokens + group.totalCompletionTokens
                if (tot > 0) {
                    add(
                        "${formatCompactCount(
                            group.totalPromptTokens.toLong(),
                        )}/${formatCompactCount(group.totalCompletionTokens.toLong())} tok",
                    )
                }
                if (group.latestContextCount > 0) {
                    add("上下文 ${group.latestContextCount} 条")
                }
            }.joinToString(" · ")
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .then(
                    if (highlightState != MaiHighlightState.None) {
                        Modifier.maiHighlightBorder(highlightState, shape = MaiShape.field)
                    } else {
                        Modifier.border(1.dp, MaiColor.border.copy(alpha = 0.55f), MaiShape.field)
                    },
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { manualExpanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (group.isRunning) {
                MaiStatusLed(active = true, activeColor = MaiColor.info)
            } else {
                MaiIcon(
                    ref =
                        when {
                            group.hasError -> MaiIcons.Status.error
                            group.isInterrupted -> MaiIcons.Status.warning
                            else -> MaiIcons.Domain.brain
                        },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MaiText(
                    text = group.summaryHeadline,
                    role = MaiTextRole.Label,
                    tone = if (group.isRunning) MaiTextTone.InfoText else MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (compactSubMeta.isNotBlank()) {
                    MaiText(
                        text = compactSubMeta,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (group.totalDurationMs > 0.0) {
                MaiText(
                    text = formatObserveDuration(group.totalDurationMs),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
            if (!expanded && group.cycles.size == 1 && !group.primaryPromptHtmlUri.isNullOrBlank()) {
                MaiCompactActionButton(
                    icon = MaiIcons.Action.openExternal,
                    contentDescription = stringResource(R.string.chat_observe_action_inspect_reasoning),
                    onClick = { callbacks.onInspectReasoningPromptUri(group.primaryPromptHtmlUri) },
                    tint = MaiColor.accentText,
                )
            }
            MaiIcon(
                ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaiDivider()
                if (expandedDetailMeta.isNotBlank() || group.cycles.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (expandedDetailMeta.isNotBlank()) {
                            MaiText(
                                text = expandedDetailMeta,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (group.cycles.size > 1) {
                            val nextExpandAll: Boolean = bulkCycleExpanded != true
                            MaiText(
                                text =
                                    stringResource(
                                        if (nextExpandAll) {
                                            R.string.chat_observe_cycles_expand_all
                                        } else {
                                            R.string.chat_observe_cycles_collapse_all
                                        },
                                    ),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.AccentText,
                                modifier =
                                    Modifier
                                        .clip(MaiShape.field)
                                        .clickable(role = Role.Button) {
                                            bulkCycleExpanded = nextExpandAll
                                            bulkCycleEpoch += 1
                                        }.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (group.flowNotes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        group.flowNotes.forEach { note ->
                            MaiText(
                                text = "• $note",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                group.cycles.forEach { cycle ->
                    val cycleHasError: Boolean =
                        cycle.tools.any { !it.success && !it.running && !it.errorMessage.isNullOrBlank() }
                    CycleRailBlock(
                        cycle = cycle,
                        defaultExpanded = group.cycles.size == 1 || !cycle.finalized || cycleHasError,
                        bulkExpandEpoch = bulkCycleEpoch,
                        bulkExpandValue = bulkCycleExpanded,
                        callbacks = callbacks,
                    )
                }
                group.retries.forEach { retry ->
                    ObserveLlmRetryCard(item = retry)
                }
                group.errors.forEach { err ->
                    ObserveLlmErrorCard(item = err)
                }
            }
        }
    }
}

@Composable
private fun CycleRailBlock(
    cycle: ChatObserveTimelineItem.PlannerCycle,
    defaultExpanded: Boolean,
    bulkExpandEpoch: Int,
    bulkExpandValue: Boolean?,
    callbacks: ChatScreenCallbacks,
) {
    val cycleAccent: Color =
        when {
            !cycle.finalized -> MaiColor.info
            cycle.interrupted -> MaiColor.warning
            cycle.tools.any { !it.success && !it.running && !it.errorMessage.isNullOrBlank() } -> MaiColor.danger
            else -> MaiColor.accent
        }
    val shortModel: String = shortenModelName(cycle.modelName)
    var cycleExpanded by rememberSaveable("cycle-${cycle.stableId}", defaultExpanded) { mutableStateOf(defaultExpanded) }
    var reasoningOpen by rememberSaveable("reason-${cycle.stableId}") { mutableStateOf(false) }
    var contentOpen by rememberSaveable("content-${cycle.stableId}") { mutableStateOf(false) }

    LaunchedEffect(bulkExpandEpoch) {
        if (bulkExpandEpoch > 0 && bulkExpandValue != null) {
            cycleExpanded = bulkExpandValue
        }
    }

    val toolSummary: String = remember(cycle.tools, cycle.finalized, cycle.endReason) { summarizeCycleTools(cycle) }
    val railColor: Color = cycleAccent.copy(alpha = 0.7f)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val x: Float = 2.dp.toPx()
                    drawLine(
                        color = railColor,
                        start = Offset(x, 4.dp.toPx()),
                        end = Offset(x, (size.height - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                        strokeWidth = 2.dp.toPx(),
                    )
                }.padding(start = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .clickable(role = Role.Button) { cycleExpanded = !cycleExpanded }
                    .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiText(text = "#${cycle.cycleId}", role = MaiTextRole.Number)
            if (toolSummary.isNotBlank()) {
                MaiText(
                    text = toolSummary,
                    role = MaiTextRole.Label,
                    tone = if (!cycle.finalized) MaiTextTone.InfoText else MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (cycle.durationMs > 0.0) {
                MaiText(
                    text = formatObserveDuration(cycle.durationMs),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
            MaiIcon(
                ref = if (cycleExpanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(14.dp),
            )
        }

        AnimatedVisibility(
            visible = cycleExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val metricSummary: String =
                    buildList {
                        if (shortModel.isNotBlank()) add(shortModel)
                        if (cycle.selectedHistoryCount > 0) add("上下文 ${cycle.selectedHistoryCount}")
                        if (cycle.toolCount > 0) add("工具 ${cycle.toolCount}")
                        if (cycle.totalTokens > 0) add("${cycle.promptTokens}/${cycle.completionTokens} tok")
                        if (cycle.interrupted) add(stringResource(R.string.chat_observe_planner_interrupted))
                        if (!cycle.finalized) add(stringResource(R.string.chat_observe_planner_running))
                    }.joinToString(" · ")
                if (metricSummary.isNotBlank() || !cycle.promptHtmlUri.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (metricSummary.isNotBlank()) {
                            MaiText(
                                text = metricSummary,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (!cycle.promptHtmlUri.isNullOrBlank()) {
                            MaiCompactActionButton(
                                icon = MaiIcons.Action.openExternal,
                                contentDescription = stringResource(R.string.chat_observe_action_planner_reasoning),
                                label = stringResource(R.string.chat_observe_action_planner_reasoning),
                                onClick = { callbacks.onInspectReasoningPromptUri(cycle.promptHtmlUri) },
                                tint = MaiColor.accentText,
                            )
                        }
                    }
                }

                if (cycle.reasoning.isNotBlank()) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(MaiShape.field)
                                .background(MaiColor.surface)
                                .border(1.dp, MaiColor.border.copy(alpha = 0.4f), MaiShape.field)
                                .clickable(role = Role.Button) { reasoningOpen = !reasoningOpen }
                                .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiText(
                            text = cycle.reasoning,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = if (reasoningOpen) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (cycle.reasoning.length > 120 || cycle.reasoning.count { it == '\n' } >= 3) {
                            MaiText(
                                text =
                                    stringResource(
                                        if (reasoningOpen) R.string.chat_observe_collapse_text else R.string.chat_observe_expand_reasoning,
                                    ),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.AccentText,
                            )
                        }
                    }
                }

                if (cycle.content.isNotBlank()) {
                    val isLongContent: Boolean =
                        cycle.content.length > CYCLE_CONTENT_COLLAPSE_CHARS ||
                            cycle.content.count { it == '\n' } >= CYCLE_CONTENT_COLLAPSE_LINES
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MaiText(
                            text = cycle.content,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Content,
                            maxLines = if (!isLongContent || contentOpen) Int.MAX_VALUE else CYCLE_CONTENT_COLLAPSE_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isLongContent) {
                            MaiText(
                                text =
                                    stringResource(
                                        if (contentOpen) R.string.chat_observe_collapse_text else R.string.chat_observe_expand_full_text,
                                    ),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.AccentText,
                                modifier =
                                    Modifier
                                        .clip(MaiShape.field)
                                        .clickable(role = Role.Button) { contentOpen = !contentOpen }
                                        .padding(vertical = 2.dp),
                            )
                        }
                    }
                }

                cycle.tools.forEach { step ->
                    ObserveToolStepRow(
                        step = step,
                        isActive = step.toolCallId == cycle.activeToolCallId && !cycle.finalized,
                        cyclePromptHtmlUri = cycle.promptHtmlUri,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObserveToolStepRow(
    step: ChatObserveToolStep,
    isActive: Boolean,
    cyclePromptHtmlUri: String?,
    callbacks: ChatScreenCallbacks,
) {
    var argsExpanded by rememberSaveable("args-${step.toolCallId}") { mutableStateOf(false) }
    var resultJsonExpanded by rememberSaveable("resjson-${step.toolCallId}") { mutableStateOf(false) }
    var resultTextExpanded by rememberSaveable("restxt-${step.toolCallId}") { mutableStateOf(false) }
    val hl: MaiHighlightState =
        when {
            isActive || step.running -> MaiHighlightState.Running
            step.success -> MaiHighlightState.None
            !step.errorMessage.isNullOrBlank() -> MaiHighlightState.Error
            else -> MaiHighlightState.None
        }
    val isSubagentDispatch: Boolean =
        step.toolName.contains("subagent", ignoreCase = true) || step.toolName.contains("delegate", ignoreCase = true)
    val showToolPromptLink: Boolean =
        !step.promptHtmlUri.isNullOrBlank() && step.promptHtmlUri != cyclePromptHtmlUri

    val hasArgs: Boolean = step.argsPreview.isNotBlank() && step.argsPreview != "{}"
    val resultJsonDoc: StructuredJsonDocument? = step.summaryJsonDoc?.takeIf { it.hasStructuredTree }
    val displayLead: String =
        if (resultJsonDoc != null) {
            step.summaryLeadText
        } else {
            step.summaryLeadText.ifBlank { step.summary }
        }
    val isLongLead: Boolean =
        remember(displayLead) {
            displayLead.length > TOOL_RESULT_COLLAPSE_CHARS || displayLead.count { it == '\n' } >= TOOL_RESULT_COLLAPSE_LINES
        }

    MaiRecessedCard(
        highlight = hl,
        surfaceColor = MaiColor.surface,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiIcon(ref = MaiIcons.Domain.tools, contentDescription = null, tint = MaiColor.accent, modifier = Modifier.size(14.dp))
                MaiText(
                    text = step.toolName,
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (step.durationMs > 0.0) {
                    MaiText(text = formatObserveDuration(step.durationMs), role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isSubagentDispatch && step.toolCallId.isNotBlank()) {
                    MaiCompactActionButton(
                        icon = MaiIcons.Domain.tools,
                        contentDescription = stringResource(R.string.chat_observe_action_open_subagent),
                        label = stringResource(R.string.chat_observe_action_open_subagent),
                        onClick = { callbacks.onOpenSubagentForCall(step.toolCallId) },
                        tint = MaiColor.infoText,
                    )
                }
                if (showToolPromptLink) {
                    val toolLinkLabel: String =
                        stringResource(
                            if (step.promptTargetStage.equals("replyer", ignoreCase = true)) {
                                R.string.chat_observe_action_replyer_reasoning
                            } else {
                                R.string.chat_observe_action_inspect_tool_reasoning
                            },
                        )
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.openExternal,
                        contentDescription = toolLinkLabel,
                        label = toolLinkLabel,
                        onClick = { callbacks.onInspectReasoningPromptUri(step.promptHtmlUri) },
                        tint = MaiColor.accentText,
                    )
                }
            }

            if (displayLead.isNotBlank()) {
                val renderedLead: String =
                    if (!isLongLead || resultTextExpanded) {
                        displayLead
                    } else {
                        clipObservePreview(displayLead, TOOL_RESULT_COLLAPSE_LINES, TOOL_RESULT_COLLAPSE_CHARS)
                    }
                MaiText(text = renderedLead, role = MaiTextRole.Caption, tone = MaiTextTone.Content)
                if (isLongLead) {
                    MaiText(
                        text =
                            if (resultTextExpanded) {
                                stringResource(R.string.chat_observe_tool_result_collapse)
                            } else {
                                stringResource(R.string.chat_observe_tool_result_expand, displayLead.length)
                            },
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.AccentText,
                        modifier =
                            Modifier
                                .clip(MaiShape.field)
                                .clickable(role = Role.Button) { resultTextExpanded = !resultTextExpanded }
                                .padding(vertical = 2.dp),
                    )
                }
            }

            if (!step.errorMessage.isNullOrBlank()) {
                MaiText(text = step.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
            }

            if (hasArgs || resultJsonDoc != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasArgs) {
                        val argsBadge: String = jsonRootBadge(step.argsJsonDoc)
                        ObserveDisclosureChip(
                            label = stringResource(R.string.chat_observe_tool_args_chip),
                            badge = argsBadge,
                            expanded = argsExpanded,
                            onClick = { argsExpanded = !argsExpanded },
                        )
                    }
                    if (resultJsonDoc != null) {
                        val resBadge: String = jsonRootBadge(resultJsonDoc)
                        ObserveDisclosureChip(
                            label = stringResource(R.string.chat_observe_tool_result_json_chip),
                            badge = resBadge,
                            expanded = resultJsonExpanded,
                            onClick = { resultJsonExpanded = !resultJsonExpanded },
                        )
                    }
                }
            }

            if (hasArgs) {
                AnimatedVisibility(
                    visible = argsExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    MaiJsonView(
                        jsonText = step.argsJsonDoc?.prettyText ?: step.argsPreview,
                        showToolbar = false,
                    )
                }
            }

            if (resultJsonDoc != null) {
                AnimatedVisibility(
                    visible = resultJsonExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    MaiJsonView(
                        document = resultJsonDoc,
                        showToolbar = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ObserveDisclosureChip(
    label: String,
    badge: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .clip(MaiShape.field)
                .background(if (expanded) MaiColor.accent.copy(alpha = 0.14f) else MaiColor.surfaceSunken)
                .border(
                    width = 1.dp,
                    color = if (expanded) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f),
                    shape = MaiShape.field,
                ).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (expanded) MaiTextTone.AccentText else MaiTextTone.Secondary,
            maxLines = 1,
        )
        if (badge.isNotBlank()) {
            MaiText(
                text = badge,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
            )
        }
        MaiIcon(
            ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
            contentDescription = null,
            tint = if (expanded) MaiColor.accentText else MaiColor.contentSecondary,
            modifier = Modifier.size(12.dp),
        )
    }
}

private fun summarizeCycleTools(cycle: ChatObserveTimelineItem.PlannerCycle): String {
    if (cycle.tools.isEmpty()) {
        return when {
            !cycle.finalized -> "思考中"
            !cycle.endReason.isNullOrBlank() -> cycle.endReason
            else -> "规划"
        }
    }
    val counts: LinkedHashMap<String, Int> = LinkedHashMap()
    cycle.tools.forEach { step ->
        val name: String = step.toolName.trim().ifBlank { "tool" }
        counts[name] = (counts[name] ?: 0) + 1
    }
    return counts.entries
        .take(2)
        .joinToString(" · ") { (name, count) -> if (count > 1) "$name ×$count" else name }
        .let { head -> if (counts.size > 2) "$head +${counts.size - 2}" else head }
}

private fun jsonRootBadge(doc: StructuredJsonDocument?): String =
    when (val root = doc?.root) {
        is StructuredJsonNode.ObjectNode -> "{${root.entries.size}}"
        is StructuredJsonNode.ArrayNode -> "[${root.items.size}]"
        else -> ""
    }

private fun clipObservePreview(
    text: String,
    maxLines: Int,
    maxChars: Int,
): String {
    val byLines: String = text.lineSequence().take(maxLines).joinToString("\n")
    val clipped: String = if (byLines.length > maxChars) byLines.take(maxChars) else byLines
    return if (clipped.length < text.length) "$clipped…" else text
}

/** 单行紧凑上下文裁剪条目，展开后支持高频词等超长列表的限流展示。 */
@Composable
private fun ObserveFlowTrimCard(item: ChatObserveTimelineItem.FlowTrimStep) {
    var expanded by rememberSaveable(item.stableId) { mutableStateOf(false) }
    val hasExpandableDetail: Boolean = item.learners.isNotEmpty()
    val trimSummary: String =
        if (item.removedCount > 0 || item.remainingCount > 0) {
            stringResource(R.string.chat_observe_trim_counts, item.removedCount, item.remainingCount)
        } else {
            item.detail
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, MaiColor.info.copy(alpha = 0.45f), MaiShape.field),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (hasExpandableDetail) {
                            Modifier.clickable(role = Role.Button) { expanded = !expanded }
                        } else {
                            Modifier
                        },
                    ).padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiIcon(
                ref = MaiIcons.Domain.memory,
                contentDescription = null,
                tint = MaiColor.info,
                modifier = Modifier.size(14.dp),
            )
            MaiText(
                text = trimSummary.ifBlank { item.title },
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.learningStatus.isNotBlank()) {
                val tone: MaiTagTone =
                    when (item.learningStatus.lowercase()) {
                        "running" -> MaiTagTone.Status(MaiStatus.Info)
                        "completed" -> MaiTagTone.Status(MaiStatus.Success)
                        else -> MaiTagTone.Neutral
                    }
                MaiTag(text = learnerStatusLabel(item.learningStatus), tone = tone)
            }
            if (hasExpandableDetail) {
                MaiIcon(
                    ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded && hasExpandableDetail,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiDivider()
                item.learners.forEach { learner ->
                    TrimLearnerSection(learner = learner, stablePrefix = item.stableId)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrimLearnerSection(
    learner: ChatObserveLearnerResult,
    stablePrefix: String,
) {
    var showAllTerms by rememberSaveable("$stablePrefix-${learner.name}") { mutableStateOf(false) }
    val visibleTerms: List<String> =
        if (showAllTerms || learner.contents.size <= LEARNER_TERMS_COLLAPSE_THRESHOLD) {
            learner.contents
        } else {
            learner.contents.take(LEARNER_TERMS_COLLAPSE_THRESHOLD)
        }
    val hiddenCount: Int = (learner.contents.size - LEARNER_TERMS_COLLAPSE_THRESHOLD).coerceAtLeast(0)

    MaiRecessedCard(surfaceColor = MaiColor.surface) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(text = learner.name, role = MaiTextRole.Label, modifier = Modifier.weight(1f))
                if (learner.detail.isNotBlank()) {
                    MaiText(text = learner.detail, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                MaiTag(text = learnerStatusLabel(learner.status), tone = MaiTagTone.Neutral)
            }
            if (visibleTerms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    visibleTerms.forEach { line ->
                        MaiTag(text = line, tone = MaiTagTone.Neutral)
                    }
                }
            }
            if (hiddenCount > 0) {
                MaiText(
                    text =
                        if (showAllTerms) {
                            stringResource(R.string.chat_observe_terms_collapse)
                        } else {
                            stringResource(R.string.chat_observe_terms_expand_more, hiddenCount)
                        },
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.AccentText,
                    modifier = Modifier.clickable(role = Role.Button) { showAllTerms = !showAllTerms },
                )
            }
        }
    }
}

private fun learnerStatusLabel(raw: String): String =
    when (raw.trim().lowercase()) {
        "pending" -> "等待中"
        "running" -> "学习中"
        "completed" -> "已完成"
        else -> raw
    }

@Composable
private fun ObserveLlmRetryCard(item: ChatObserveTimelineItem.LlmRetry) {
    MaiRecessedCard(highlight = MaiHighlightState.Modified, surfaceColor = MaiColor.surface) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MaiIcon(
                    ref = MaiIcons.Status.warning,
                    contentDescription = null,
                    tint = MaiColor.warning,
                    modifier = Modifier.size(16.dp),
                )
                MaiText(
                    text = stringResource(R.string.chat_observe_llm_retry_title, item.attempt, item.maxAttempts),
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.WarningText,
                )
                if (item.modelName.isNotBlank()) {
                    MaiTag(text = shortenModelName(item.modelName), tone = MaiTagTone.Neutral)
                }
            }
            if (item.reason.isNotBlank()) {
                MaiText(text = item.reason, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
    }
}

@Composable
private fun ObserveLlmErrorCard(item: ChatObserveTimelineItem.LlmError) {
    MaiRecessedCard(highlight = MaiHighlightState.Error, surfaceColor = MaiColor.surface) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MaiIcon(
                    ref = MaiIcons.Status.error,
                    contentDescription = null,
                    tint = MaiColor.danger,
                    modifier = Modifier.size(16.dp),
                )
                MaiText(
                    text = stringResource(R.string.chat_observe_llm_error_title),
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.DangerText,
                )
                if (item.modelName.isNotBlank()) {
                    MaiTag(text = shortenModelName(item.modelName), tone = MaiTagTone.Status(MaiStatus.Danger))
                }
            }
            MaiText(text = item.message, role = MaiTextRole.Caption, tone = MaiTextTone.Content)
        }
    }
}

@Composable
private fun ObserveMessageCard(
    item: ChatObserveTimelineItem.Message,
    highlighted: Boolean,
    callbacks: ChatScreenCallbacks,
    onLocateMessage: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (item.isBot) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            horizontalAlignment = if (item.isBot) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MaiText(
                    text = item.speakerName.ifBlank { if (item.isBot) "麦麦" else "用户" },
                    role = MaiTextRole.Caption,
                    tone = if (item.isBot) MaiTextTone.AccentText else MaiTextTone.Secondary,
                )
                MaiText(
                    text = formatObserveClockTime(item.timestampMillis),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                item.sourceKind?.takeIf(String::isNotBlank)?.let { kind ->
                    MaiText(
                        text = kind,
                        role = MaiTextRole.Code,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            MaiMessageBubble(
                isOutgoing = item.isBot,
                highlightBorderColor = if (highlighted) MaiColor.info else null,
                modifier =
                    if (highlighted) {
                        Modifier.maiHighlightBorder(MaiHighlightState.Running, shape = MaiShape.card)
                    } else {
                        Modifier
                    },
            ) {
                item.replyTo?.let { quote ->
                    MaiReplyQuoteBlock(
                        senderName = quote.senderName,
                        contentPreview = quote.content,
                        onClick = if (quote.messageId.isNotBlank()) ({ onLocateMessage(quote.messageId) }) else null,
                    )
                }
                if (item.content.isNotBlank()) {
                    MaiText(text = item.content, role = MaiTextRole.Body)
                }
                item.media.forEachIndexed { idx, media ->
                    ObserveMediaCard(media = media, index = idx, callbacks = callbacks)
                }
            }
        }
    }
}

@Composable
private fun ObserveMediaCard(
    media: ChatObserveMediaItem,
    index: Int,
    callbacks: ChatScreenCallbacks,
) {
    var showOriginal by rememberSaveable(media.hash, index) { mutableStateOf(media.defaultOriginal) }
    val hasRemoteHash: Boolean = media.hash.isNotBlank()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, MaiColor.border.copy(alpha = 0.6f), MaiShape.field)
                .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiTag(text = media.kind, tone = MaiTagTone.Neutral)
            if (hasRemoteHash) {
                MaiButton(
                    text =
                        stringResource(
                            if (showOriginal) R.string.chat_observe_media_show_text else R.string.chat_observe_media_show_original,
                        ),
                    onClick = { showOriginal = !showOriginal },
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }
        if (showOriginal && hasRemoteHash) {
            val source = remember(media.kind, media.hash) { callbacks.observeMediaSource(media.kind, media.hash) }
            MaiMediaThumbnail(
                source = source,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 220.dp)
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) {
                            callbacks.onOpenLightbox(
                                ChatLightboxTargetUi(
                                    source = source,
                                    title = "${media.kind}_${media.hash.take(8)}",
                                ),
                            )
                        },
            )
        } else {
            MaiText(
                text = media.text.ifBlank { stringResource(R.string.chat_observe_media_no_caption) },
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

internal fun formatObserveClockTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(OBSERVE_TIME_FMT)
}

internal fun formatObserveDuration(ms: Double): String = if (ms < 1_000.0) "${ms.toInt()} ms" else "${"%.2f".format(ms / 1_000.0)} s"
