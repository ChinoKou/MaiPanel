package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatSubagentTaskInfo
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CONTEXT_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

/** 统计、当前上下文与子代理底部面板宿主（紧凑屏为原生底部拖拽浮层，宽屏为右侧面板）。 */
@Composable
internal fun ChatObserveAuxModalDialog(
    state: ChatObservePanelState,
    nowMillis: Long,
    callbacks: ChatScreenCallbacks,
) {
    val panel: ChatObserveAuxPanel = state.activeAuxPanel
    val titleRes: Int =
        when (panel) {
            ChatObserveAuxPanel.Stats -> R.string.chat_observe_toolbar_stats
            ChatObserveAuxPanel.ActiveContext -> R.string.chat_observe_toolbar_context
            ChatObserveAuxPanel.Subagents -> R.string.chat_observe_panel_subagents
            ChatObserveAuxPanel.None -> return
        }

    MaiEditorSheet(
        visible = true,
        title = stringResource(titleRes),
        onDismiss = { callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.None) },
        confirmLabel = stringResource(R.string.chat_action_close),
        onConfirm = { callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.None) },
    ) {
        ChatObserveAuxPanelContent(
            state = state,
            nowMillis = nowMillis,
            callbacks = callbacks,
            showTabSelector = true,
            scrollInsideSheet = false,
        )
    }
}

@Composable
internal fun ChatObserveAuxPanelContent(
    state: ChatObservePanelState,
    nowMillis: Long,
    callbacks: ChatScreenCallbacks,
    showTabSelector: Boolean = false,
    scrollInsideSheet: Boolean = true,
) {
    val containerModifier: Modifier =
        if (scrollInsideSheet) {
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MaiSpacing.field)
        } else {
            Modifier.fillMaxWidth()
        }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        if (showTabSelector) {
            val subLabel: String =
                if (state.runningSubagentCount > 0) {
                    "子代理 (${state.runningSubagentCount})"
                } else {
                    "子代理 (${state.subagents.size})"
                }
            MaiSegmentedBar(
                options =
                    listOf(
                        MaiSegmentedOption("stats", stringResource(R.string.chat_observe_toolbar_stats)),
                        MaiSegmentedOption("context", stringResource(R.string.chat_observe_toolbar_context)),
                        MaiSegmentedOption("subagents", subLabel),
                    ),
                selectedId =
                    when (state.activeAuxPanel) {
                        ChatObserveAuxPanel.Stats -> "stats"
                        ChatObserveAuxPanel.ActiveContext -> "context"
                        ChatObserveAuxPanel.Subagents -> "subagents"
                        ChatObserveAuxPanel.None -> "stats"
                    },
                onSelect = { id ->
                    callbacks.onOpenObserveAuxPanel(
                        when (id) {
                            "context" -> ChatObserveAuxPanel.ActiveContext
                            "subagents" -> ChatObserveAuxPanel.Subagents
                            else -> ChatObserveAuxPanel.Stats
                        },
                    )
                },
                compact = true,
            )
        }

        when (state.activeAuxPanel) {
            ChatObserveAuxPanel.Stats -> {
                StatsPanelBody(state = state)
            }

            ChatObserveAuxPanel.ActiveContext -> {
                ActiveContextPanelBody(state = state)
            }

            ChatObserveAuxPanel.Subagents -> {
                ChatSubagentsPanelContent(
                    tasks = state.subagents,
                    selectedKey = state.selectedSubagentKey,
                    nowMillis = nowMillis,
                    onSelect = callbacks.onSelectSubagentTask,
                )
            }

            ChatObserveAuxPanel.None -> {}
        }
    }
}

@Composable
private fun StatsPanelBody(state: ChatObservePanelState) {
    val stats = state.stats
    val ratioPercent: Double? = stats.cacheHitRatioPercent
    val cacheColor: Color? =
        ratioPercent?.let { r ->
            when {
                r >= 60.0 -> MaiColor.success
                r >= 30.0 -> MaiColor.warning
                else -> MaiColor.danger
            }
        }
    val cacheLabelText: String = ratioPercent?.let { "${"%.1f".format(it)}%" } ?: "--"

    MaiScopePanel(title = stringResource(R.string.chat_observe_stats_scope_title)) {
        MaiScopeMetricRow(
            metrics =
                listOf(
                    MaiScopeMetric(
                        label = stringResource(R.string.chat_observe_stat_prompt_short),
                        value = formatCompactCount(stats.totalPromptTokens),
                    ),
                    MaiScopeMetric(
                        label = stringResource(R.string.chat_observe_stat_completion_short),
                        value = formatCompactCount(stats.totalCompletionTokens),
                    ),
                    MaiScopeMetric(
                        label = stringResource(R.string.chat_observe_stat_cache_short),
                        value = cacheLabelText,
                        valueColor = cacheColor,
                    ),
                ),
        )
        if (ratioPercent != null) {
            Spacer(modifier = Modifier.height(MaiSpacing.inline))
            MaiMeter(
                fraction = (ratioPercent / 100.0).toFloat(),
                label = stringResource(R.string.chat_observe_stat_cache_hit),
                valueText = cacheLabelText,
                accentColor = cacheColor,
            )
        }
    }

    MaiCompactMetricStrip(
        items =
            listOf(
                MaiCompactMetricItem(
                    label = stringResource(R.string.chat_observe_stat_messages),
                    value = stats.messageCount.toString(),
                ),
                MaiCompactMetricItem(
                    label = stringResource(R.string.chat_observe_stat_cycles),
                    value = stats.cycleCount.toString(),
                ),
                MaiCompactMetricItem(
                    label = stringResource(R.string.chat_observe_stat_tools),
                    value = stats.toolCallCount.toString(),
                ),
            ),
    )

    if (stats.contextSections.isNotEmpty()) {
        val totalChars: Int = stats.contextSections.sumOf { it.chars }.coerceAtLeast(1)
        val palette: List<Color> = listOf(MaiColor.accent, MaiColor.info, MaiColor.success, MaiColor.warning, MaiColor.danger)

        MaiCard(contentSpacing = MaiSpacing.inline) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(text = stringResource(R.string.chat_observe_stat_ctx_composition), role = MaiTextRole.Label)
                MaiText(
                    text = "${formatCompactCount(totalChars.toLong())} 字符",
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Secondary,
                )
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(MaiShape.field)
                        .border(1.dp, MaiColor.border.copy(alpha = 0.7f), MaiShape.field),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                stats.contextSections.forEachIndexed { idx, sec ->
                    val weight: Float = (sec.chars.toFloat() / totalChars.toFloat()).coerceAtLeast(0.02f)
                    Box(
                        modifier =
                            Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .background(palette[idx % palette.size]),
                    )
                }
            }

            val indexedSections = stats.contextSections.mapIndexed { idx, sec -> idx to sec }
            val rows = chunkSummaryGridRows(indexedSections, columns = 2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        rowItems.forEach { (idx, sec) ->
                            val pct: Int = ((sec.chars * 100.0) / totalChars).toInt()
                            val dotColor: Color = palette[idx % palette.size]
                            Row(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(MaiShape.field)
                                        .background(MaiColor.surfaceSunken)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(8.dp)
                                            .clip(MaiShape.pill)
                                            .background(dotColor),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    MaiText(
                                        text = observeContextSectionLabel(sec.key),
                                        role = MaiTextRole.Caption,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MaiText(
                                        text = "$pct% · ${formatCompactCount(sec.chars.toLong())}",
                                        role = MaiTextRole.Code,
                                        tone = MaiTextTone.Secondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveContextPanelBody(state: ChatObservePanelState) {
    val ctx = state.activeContext
    var selectedJargon by rememberSaveable { mutableStateOf<String?>(null) }

    if (state.activeContextError != null) {
        MaiText(text = state.activeContextError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
    }

    if (ctx == null) {
        MaiText(
            text =
                stringResource(
                    if (state.activeContextLoading) {
                        R.string.chat_observe_loading_context
                    } else {
                        R.string.chat_observe_context_unavailable
                    },
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        return
    }

    if (ctx.memory.isEmpty() && ctx.expressions.isEmpty() && ctx.jargons.isEmpty() && ctx.tools.isEmpty()) {
        MaiText(
            text = stringResource(R.string.chat_observe_context_empty_sections),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        return
    }

    ctx.replyerTimestampMillis?.takeIf { it > 0L }?.let { ts ->
        val formatted: String =
            remember(ts) {
                Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(CONTEXT_TIME_FMT)
            }
        MaiText(
            text = stringResource(R.string.chat_observe_context_replyer_ts, formatted),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }

    if (ctx.memory.isNotEmpty()) {
        MaiText(
            text = "${stringResource(R.string.chat_observe_context_memory)} (${ctx.memory.size})",
            role = MaiTextRole.Label,
        )
        ctx.memory.forEachIndexed { idx, memoryText ->
            var expanded by rememberSaveable("ctx-mem-$idx") { mutableStateOf(false) }
            val needsCollapse: Boolean = memoryText.length > 240
            MaiRecessedCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (expanded || !needsCollapse) {
                        MaiMarkdown(content = memoryText, onLinkResult = {})
                    } else {
                        MaiText(
                            text = memoryText,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (needsCollapse) {
                        MaiText(
                            text =
                                stringResource(
                                    if (expanded) R.string.chat_observe_terms_collapse else R.string.chat_observe_expand_full_text,
                                ),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.AccentText,
                            modifier = Modifier.clickable(role = Role.Button) { expanded = !expanded },
                        )
                    }
                }
            }
        }
    }

    if (ctx.expressions.isNotEmpty()) {
        MaiText(
            text = "${stringResource(R.string.chat_observe_context_expressions)} (${ctx.expressions.size})",
            role = MaiTextRole.Label,
        )
        MaiRecessedCard {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ctx.expressions.forEach { exp ->
                    MaiText(text = "• $exp", role = MaiTextRole.Caption, tone = MaiTextTone.Content)
                }
            }
        }
    }

    if (ctx.jargons.isNotEmpty()) {
        MaiText(
            text = "${stringResource(R.string.chat_observe_context_jargons)} (${ctx.jargons.size})",
            role = MaiTextRole.Label,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ctx.jargons.forEach { (name, _) ->
                MaiTag(
                    text = name,
                    tone = if (selectedJargon == name) MaiTagTone.Accent else MaiTagTone.Neutral,
                    modifier =
                        Modifier.clickable(role = Role.Button) {
                            selectedJargon = if (selectedJargon == name) null else name
                        },
                )
            }
        }
        ctx.jargons.firstOrNull { it.first == selectedJargon }?.let { (name, meaning) ->
            MaiRecessedCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaiText(text = name, role = MaiTextRole.Label, tone = MaiTextTone.AccentText)
                    MaiMarkdown(content = meaning, onLinkResult = {})
                }
            }
        }
    }

    if (ctx.tools.isNotEmpty()) {
        MaiText(
            text = "${stringResource(R.string.chat_observe_context_tools)} (${ctx.tools.size})",
            role = MaiTextRole.Label,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ctx.tools.forEach { t -> MaiTag(text = t, tone = MaiTagTone.Neutral) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatSubagentsPanelContent(
    tasks: List<ChatSubagentTaskInfo>,
    selectedKey: String?,
    nowMillis: Long,
    onSelect: (String) -> Unit,
) {
    if (tasks.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page), contentAlignment = Alignment.Center) {
            MaiText(text = stringResource(R.string.chat_observe_subagents_empty), role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }
        return
    }
    val selectedTask: ChatSubagentTaskInfo = tasks.firstOrNull { it.key == selectedKey } ?: tasks.first()

    if (tasks.size > 1) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tasks.forEach { task ->
                val isRunning: Boolean = task.status == "running"
                val selected: Boolean = task.key == selectedTask.key
                val label: String = task.description.ifBlank { task.taskId }
                MaiTag(
                    text = label.take(18),
                    tone =
                        when {
                            selected -> MaiTagTone.Accent
                            isRunning -> MaiTagTone.Status(MaiStatus.Info)
                            else -> MaiTagTone.Neutral
                        },
                    modifier = Modifier.clickable(role = Role.Button) { onSelect(task.key) },
                )
            }
        }
    }

    val isRunning: Boolean = selectedTask.status == "running"
    val elapsedSec: Long =
        if (isRunning) {
            ((nowMillis - selectedTask.startedAtMillis).coerceAtLeast(0L)) / 1_000L
        } else {
            ((selectedTask.durationMs ?: 0.0) / 1_000.0).toLong()
        }

    MaiCompactMetricStrip(
        items =
            listOf(
                MaiCompactMetricItem(
                    label = "状态",
                    value = selectedTask.status,
                    accentColor = if (isRunning) MaiColor.infoText else null,
                ),
                MaiCompactMetricItem(
                    label = "轮次",
                    value = "${selectedTask.rounds.size}/${selectedTask.maxRounds}",
                ),
                MaiCompactMetricItem(
                    label = "耗时",
                    value = "${elapsedSec}s",
                ),
            ),
    )

    MaiText(text = selectedTask.description.ifBlank { selectedTask.taskId }, role = MaiTextRole.Subtitle)

    if (selectedTask.grantedTools.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            selectedTask.grantedTools.forEach { t -> MaiTag(text = t, tone = MaiTagTone.Neutral) }
        }
    }

    selectedTask.rounds.forEach { round ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .width(2.dp)
                        .height(36.dp)
                        .background(MaiColor.info.copy(alpha = 0.65f)),
            )
            MaiRecessedCard(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MaiText(text = "Round #${round.roundIndex}", role = MaiTextRole.Label)
                    if (round.content.isNotBlank()) {
                        MaiText(text = round.content, role = MaiTextRole.Caption)
                    }
                    round.toolCalls.forEach { tc ->
                        MaiText(
                            text = "→ ${tc.toolName}${tc.summary.takeIf(String::isNotBlank)?.let { ": $it" }.orEmpty()}",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }
        }
    }

    if (selectedTask.conclusion.isNotBlank()) {
        MaiRecessedCard(surfaceColor = MaiColor.surface) {
            MaiText(text = selectedTask.conclusion, role = MaiTextRole.Caption)
        }
    }
    if (selectedTask.errorMessage.isNotBlank()) {
        MaiRecessedCard {
            MaiText(text = selectedTask.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
        }
    }
}
