package io.github.chinokou.maipanel.feature.apps.memory.ui.governance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryGovernanceUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryChatStreamExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta

/**
 * 情景故事二级页：
 * 搜索收进顶栏搜索抽屉，按来源筛选收进顶栏筛选浮层，重建/回填维护操作收进顶栏工具浮层；
 * 首屏直接展示队列概况屏与情景故事卡片列表。
 */
@Composable
internal fun MemoryEpisodesScreen(
    state: MemoryGovernanceUiState,
    searchDrawerExpanded: Boolean,
    toolsSheetOpen: Boolean,
    onDismissToolsSheet: () -> Unit,
    onUpdate: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    onSearch: () -> Unit,
    onProcessPending: () -> Unit,
    onRebuildSource: (String) -> Unit,
    onRebuildAll: () -> Unit,
    onCheckBackfill: () -> Unit,
    onDiscardBackfill: (candidates: Int) -> Unit,
    onOpenDetail: (String) -> Unit,
    onDismissDetail: () -> Unit,
) {
    val isRefreshing = state.episodesContent is ContentState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiInlineSearchField(
                    value = state.episodeQuery,
                    onValueChange = { v -> onUpdate { it.copy(episodeQuery = v) } },
                    placeholder = "按标题或正文搜索情景故事…",
                    onSubmit = onSearch,
                    modifier = Modifier.weight(1f),
                )
                MaiButton(
                    text = "搜索",
                    onClick = onSearch,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
            }
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onSearch,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "episode_metrics") {
                    val st = state.episodeStatus
                    MaiScreenMetricRow(
                        metrics =
                            listOf(
                                MaiScreenMetric(label = "运行中", value = st.running.toString()),
                                MaiScreenMetric(
                                    label = "待整理",
                                    value = st.pending.toString(),
                                    valueTone = if (st.pending > 0) MaiTextTone.WarningText else MaiTextTone.Secondary,
                                ),
                                MaiScreenMetric(label = "已完成", value = st.done.toString(), valueTone = MaiTextTone.SuccessText),
                                MaiScreenMetric(
                                    label = "失败",
                                    value = st.failed.toString(),
                                    valueTone = if (st.failed > 0) MaiTextTone.DangerText else MaiTextTone.Secondary,
                                ),
                            ),
                    )
                }

                if (state.episodeStatus.pending > 0) {
                    item(key = "pending_shortcut") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = "当前有 ${state.episodeStatus.pending} 段群聊经历等待整理",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = if (state.episodeBusy) "整理中…" else "立即推进",
                                onClick = onProcessPending,
                                enabled = !state.episodeBusy,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }

                when (val content = state.episodesContent) {
                    is ContentState.Loading -> {
                        item(key = "loading") { MaiLoadingState(description = "正在加载情景故事…") }
                    }

                    is ContentState.Failed -> {
                        item(key = "failed") { MemoryErrorState(error = content.error, onRetry = onSearch) }
                    }

                    is ContentState.Empty -> {
                        item(key = "empty") { MaiEmptyState(title = "暂无情景故事", description = "当前尚未归纳出任何情景记录。") }
                    }

                    is ContentState.Content -> {
                        if (content.value.isEmpty()) {
                            item(key = "empty_list") {
                                MaiEmptyState(title = "无匹配情景故事", description = "点击右上角搜索或筛选调整查询条件。")
                            }
                        } else {
                            items(content.value, key = { it.episodeId }) { ep ->
                                MaiCard(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(ep.episodeId) },
                                    contentPadding = PaddingValues(14.dp),
                                    contentSpacing = 6.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MaiText(
                                            text = ep.title.ifBlank { formatCompactId(ep.episodeId) },
                                            role = MaiTextRole.Subtitle,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MaiTag(text = "${ep.paragraphCount} 段", tone = MaiTagTone.Muted)
                                    }
                                    if (ep.summary.isNotBlank()) {
                                        MaiText(
                                            text = ep.summary,
                                            role = MaiTextRole.Body,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    MaiText(
                                        text =
                                            "${formatMemoryTime(ep.eventStartMillis)} ~ ${formatMemoryTime(ep.eventEndMillis)}" +
                                                if (ep.source.isNotBlank()) " · ${ep.source}" else "",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (toolsSheetOpen) {
        MaiEditorSheet(
            visible = true,
            title = "情景故事维护",
            onDismiss = onDismissToolsSheet,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiCard(
                    title = "队列推进与重建",
                    contentPadding = PaddingValues(14.dp),
                    contentSpacing = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiButton(
                        text = "推进待办队列",
                        onClick = {
                            onDismissToolsSheet()
                            onProcessPending()
                        },
                        enabled = !state.episodeBusy,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.episodeSource.isNotBlank()) {
                        MaiButton(
                            text = "重建当前筛选来源",
                            onClick = {
                                onDismissToolsSheet()
                                onRebuildSource(state.episodeSource)
                            },
                            enabled = !state.episodeBusy,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MaiButton(
                        text = "检查遗留迁移回填",
                        onClick = onCheckBackfill,
                        enabled = !state.episodeBusy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.episodeBackfillInfo?.let { bf ->
                        MaiText(
                            text = "遗留回填候选 ${bf.candidates} 条（已丢弃 ${bf.discarded}，活跃跳过 ${bf.activeSkipped}）",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        if (bf.candidates > 0) {
                            MaiButton(
                                text = "丢弃遗留迁移回填 (${bf.candidates})",
                                onClick = {
                                    onDismissToolsSheet()
                                    onDiscardBackfill(bf.candidates)
                                },
                                style = MaiButtonStyle.Danger,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    MaiButton(
                        text = "全量重建所有情景故事",
                        onClick = {
                            onDismissToolsSheet()
                            onRebuildAll()
                        },
                        enabled = !state.episodeBusy,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    state.selectedEpisodeDetail?.let { detail ->
        MaiEditorSheet(
            visible = true,
            title = detail.item.title.ifBlank { formatCompactId(detail.item.episodeId) },
            onDismiss = onDismissDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiText(text = detail.item.summary, role = MaiTextRole.Body)
                MaiText(
                    text = "来源 ${detail.item.source.ifBlank { "未知" }} · 组成段落 ${detail.paragraphs.size} 条",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                detail.paragraphs.forEach { para ->
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(10.dp),
                        contentSpacing = 4.dp,
                    ) {
                        MaiText(
                            text = "第 ${para.position} 段 · ${formatMemoryTime(para.createdAtMillis)}",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiText(text = para.content, role = MaiTextRole.Body)
                    }
                }
            }
        }
    }
}

/** 情景故事来源筛选浮层（支持从聊天流列表搜索选择或手填来源标识）。 */
@Composable
internal fun MemoryEpisodesFilterSheet(
    visible: Boolean,
    sourceFilter: String,
    chatTargets: List<MemoryChatTargetOption>,
    onSourceChange: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiEditorSheet(
        visible = visible,
        title = "筛选情景故事",
        onDismiss = onDismiss,
    ) {
        MaiCard(
            title = "按来源筛选",
            accentColor = MaiColor.accent,
            headerTrailing = {
                if (sourceFilter.isNotBlank()) {
                    MaiButton(
                        text = "重置",
                        onClick = {
                            onSourceChange("")
                            onApply()
                        },
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            },
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryChatStreamExpandableSelector(
                chatTargets = chatTargets,
                selectedChatId = sourceFilter,
                onSelectChat = { next ->
                    onSourceChange(next)
                    onApply()
                },
                stateKey = "mem_ep_src_chat",
                emptyOptionLabel = "全部来源",
                emptyOptionDescription = "展示所有聊天与人物的情景故事",
            )
        }
    }
}

/**
 * 自动反馈纠错历史工作台：
 * 搜索收进顶栏搜索抽屉，任务状态与回退状态收进顶栏筛选浮层；首屏整洁展示自动纠错记录列表，点击查看详情与人工回退。
 */
@Composable
internal fun MemoryFeedbackScreen(
    state: MemoryGovernanceUiState,
    searchDrawerExpanded: Boolean,
    onUpdate: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    onSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onDismissDetail: () -> Unit,
    onRollback: (taskId: Long, reason: String) -> Unit,
) {
    var rollbackReason by remember { mutableStateOf("") }
    val isRefreshing = state.feedbacksContent is ContentState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiInlineSearchField(
                    value = state.feedbackQuery,
                    onValueChange = { v -> onUpdate { it.copy(feedbackQuery = v) } },
                    placeholder = "按查询正文搜索自动反馈纠错…",
                    onSubmit = onSearch,
                    modifier = Modifier.weight(1f),
                )
                MaiButton(
                    text = "搜索",
                    onClick = onSearch,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
            }
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onSearch,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (val content = state.feedbacksContent) {
                    is ContentState.Loading -> {
                        item(key = "loading") { MaiLoadingState(description = "正在加载自动反馈纠错记录…") }
                    }

                    is ContentState.Failed -> {
                        item(key = "failed") { MemoryErrorState(error = content.error, onRetry = onSearch) }
                    }

                    is ContentState.Empty -> {
                        item(key = "empty") {
                            MaiEmptyState(title = "暂无自动反馈纠错", description = "对话中触发自动记忆纠错后会在此记录审阅与回退历史。")
                        }
                    }

                    is ContentState.Content -> {
                        if (content.value.isEmpty()) {
                            item(key = "empty_list") {
                                MaiEmptyState(title = "无匹配纠错记录", description = "点击右上角搜索或筛选调整条件。")
                            }
                        } else {
                            items(content.value, key = { it.taskId }) { item ->
                                val (statusText, statusTone) = formatTaskStatusMeta(item.taskStatus)
                                MaiCard(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(item.taskId) },
                                    contentPadding = PaddingValues(14.dp),
                                    contentSpacing = 6.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MaiTag(text = formatFeedbackDecision(item.decision), tone = MaiTagTone.Accent)
                                            MaiTag(text = statusText, tone = MaiTagTone.Status(statusTone))
                                            if (item.rollbackStatus.isNotBlank() && item.rollbackStatus != "none") {
                                                MaiTag(
                                                    text = formatRollbackStatus(item.rollbackStatus),
                                                    tone = MaiTagTone.Status(MaiStatus.Warning),
                                                )
                                            }
                                        }
                                        MaiText(
                                            text = formatMemoryTime(item.createdAtMillis),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                    MaiText(
                                        text = item.queryText.ifBlank { "任务 #${item.taskId}" },
                                        role = MaiTextRole.Body,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MaiText(
                                        text =
                                            "判定置信度 ${"%.2f".format(item.decisionConfidence)} · 影响关系 ${item.affectedRelations} 条",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedFeedbackDetail?.let { detail ->
        MaiEditorSheet(
            visible = true,
            title = "自动纠错详情 #${detail.summary.taskId}",
            onDismiss = onDismissDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val (stLabel, stTone) = formatTaskStatusMeta(detail.summary.taskStatus)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaiTag(text = formatFeedbackDecision(detail.summary.decision), tone = MaiTagTone.Accent)
                    MaiTag(text = stLabel, tone = MaiTagTone.Status(stTone))
                    MaiTag(text = formatRollbackStatus(detail.summary.rollbackStatus), tone = MaiTagTone.Muted)
                }
                MaiText(text = detail.summary.queryText, role = MaiTextRole.Body)
                MaiText(
                    text =
                        "判定置信度 ${"%.2f".format(detail.summary.decisionConfidence)} · 影响关系 ${detail.summary.affectedRelations} 条 · " +
                            formatMemoryTime(detail.summary.createdAtMillis),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (detail.summary.rollbackStatus.lowercase() !in setOf("rolled_back", "running")) {
                    MaiTextField(
                        value = rollbackReason,
                        onValueChange = { rollbackReason = it },
                        label = "回退原因（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = if (state.feedbackBusy) "回退中…" else "回退本次纠错",
                        onClick = { onRollback(detail.summary.taskId, rollbackReason) },
                        enabled = !state.feedbackBusy,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (detail.actionLogs.isNotEmpty()) {
                    MaiText(text = "行为时间线（${detail.actionLogs.size}）", role = MaiTextRole.Subtitle)
                    detail.actionLogs.take(15).forEach { log ->
                        MaiCard(
                            contentPadding = PaddingValues(10.dp),
                            contentSpacing = 3.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MaiText(
                                text = "${log.actionType} · ${formatCompactId(log.targetHash)}",
                                role = MaiTextRole.Label,
                            )
                            if (log.reason.isNotBlank()) {
                                MaiText(text = log.reason, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                            }
                        }
                    }
                }
                detail.decisionPayloadDocument?.let { doc ->
                    MaiJsonView(document = doc, title = "判定明细")
                }
            }
        }
    }
}

/** 自动反馈纠错筛选浮层（任务状态与回退状态独立折叠选择，带一键重置）。 */
@Composable
internal fun MemoryFeedbackFilterSheet(
    visible: Boolean,
    statusFilter: String,
    rollbackFilter: String,
    onSelectStatus: (String) -> Unit,
    onSelectRollback: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasActive = statusFilter.isNotBlank() || rollbackFilter.isNotBlank()
    val statusOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部任务状态"),
                MaiChoiceOption("applied", "已应用"),
                MaiChoiceOption("completed", "已完成"),
                MaiChoiceOption("skipped", "已跳过"),
                MaiChoiceOption("running", "处理中"),
                MaiChoiceOption("failed", "失败"),
            )
        }
    val rollbackOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部回退状态"),
                MaiChoiceOption("none", "未回退"),
                MaiChoiceOption("rolled_back", "已回退"),
                MaiChoiceOption("failed", "回退失败"),
            )
        }
    MaiEditorSheet(
        visible = visible,
        title = "筛选自动反馈纠错",
        onDismiss = onDismiss,
    ) {
        MaiCard(
            title = "筛选条件",
            accentColor = MaiColor.accent,
            headerTrailing = {
                if (hasActive) {
                    MaiButton(
                        text = "重置",
                        onClick = {
                            onSelectStatus("")
                            onSelectRollback("")
                            onApply()
                        },
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            },
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "任务状态",
                options = statusOptions,
                selectedId = statusFilter,
                onSelect = { next ->
                    onSelectStatus(next)
                    onApply()
                },
                stateKey = "mem_fb_status_f",
                modified = statusFilter.isNotBlank(),
            )
            MemoryCollapsibleChoiceSelector(
                title = "回退状态",
                options = rollbackOptions,
                selectedId = rollbackFilter,
                onSelect = { next ->
                    onSelectRollback(next)
                    onApply()
                },
                stateKey = "mem_fb_rb_f",
                modified = rollbackFilter.isNotBlank(),
            )
        }
    }
}

private fun formatFeedbackDecision(raw: String): String =
    when (raw.lowercase()) {
        "correct", "correction" -> "触发纠正"
        "reject" -> "否定旧记忆"
        "confirm" -> "确认强化"
        "supplement" -> "补充信息"
        "weaken" -> "弱化关系"
        "reinforce" -> "强化关系"
        "ignore", "noop", "none" -> "无需调整"
        "deactivate" -> "停用关系"
        else -> raw.ifBlank { "未知判定" }
    }

private fun formatRollbackStatus(raw: String): String =
    when (raw.lowercase()) {
        "none", "" -> "未回退"
        "rolled_back" -> "已回退"
        "running" -> "回退中"
        "failed", "error" -> "回退失败"
        else -> raw
    }
