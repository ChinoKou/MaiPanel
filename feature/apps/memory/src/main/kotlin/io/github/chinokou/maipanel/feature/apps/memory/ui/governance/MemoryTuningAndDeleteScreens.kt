package io.github.chinokou.maipanel.feature.apps.memory.ui.governance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chart.MaiChartData
import io.github.chinokou.maipanel.core.ui.chart.MaiChartKind
import io.github.chinokou.maipanel.core.ui.chart.MaiChartSeries
import io.github.chinokou.maipanel.core.ui.chart.MaiTimeSeriesChart
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryGovernanceUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta

/**
 * 检索调优工作台：
 * 首屏直接呈现当前调优结果与效果对比，检索参数表默认收进可折叠面板，低频运维动作收进顶栏高级浮层。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryTuningScreen(
    state: MemoryGovernanceUiState,
    advancedSheetOpen: Boolean,
    onDismissAdvancedSheet: () -> Unit,
    onToggleRawToml: (Boolean) -> Unit,
    onExportToml: () -> Unit,
    onApplyProfileJson: (rawJson: String, reason: String) -> Unit,
    onRollbackProfile: () -> Unit,
    onCreateTask: (objective: String, intensity: String, rounds: Int?, sampleSize: Int?, topKEval: Int?, llmEnabled: Boolean) -> Unit,
    onSelectTask: (String) -> Unit,
    onCancelTask: (String) -> Unit,
    onLoadReport: (taskId: String, format: String) -> Unit,
    onApplyBest: (taskId: String, persist: Boolean, validate: Boolean) -> Unit,
    onDismissReport: () -> Unit,
    onRetry: () -> Unit,
) {
    var showCreateTaskSheet by remember { mutableStateOf(false) }
    var showApplyProfileSheet by remember { mutableStateOf(false) }
    var paramsExpanded by rememberSaveable("mem_tuning_params_exp") { mutableStateOf(false) }
    val isRefreshing = state.tuningTasksContent is ContentState.Loading

    MaiPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRetry,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.selectedTuningTaskDetail?.let { detail ->
                item(key = "tuning_detail_${detail.summary.taskId}") {
                    val rounds = state.selectedTuningRounds?.items.orEmpty()
                    val (statusText, statusTone) = formatTaskStatusMeta(detail.summary.status)
                    MaiCard(
                        title = "当前调优结果",
                        subtitle = "${formatTuningObjective(
                            detail.summary.objective,
                        )} · ${formatTuningIntensity(detail.summary.intensity)}",
                        accentColor = MaiColor.accent,
                        headerTrailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (detail.summary.recommended) {
                                    MaiTag(text = "建议应用", tone = MaiTagTone.Status(MaiStatus.Success))
                                }
                                MaiTag(text = statusText, tone = MaiTagTone.Status(statusTone))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        if (detail.summary.isActive) {
                            MaiMeter(
                                fraction =
                                    detail.summary.progress
                                        .toFloat()
                                        .coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        MaiText(
                            text =
                                "已评估 ${detail.summary.roundsDone}/${detail.summary.roundsTotal} 轮 · " +
                                    "最佳得分 ${"%.4f".format(detail.summary.bestScore)}",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        if (detail.summary.taskError.isNotBlank()) {
                            MaiBanner(
                                title = "任务异常",
                                message = detail.summary.taskError,
                                status = MaiStatus.Danger,
                            )
                        }
                        if (detail.baselineMetrics.isNotEmpty() || detail.bestMetrics.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val metricKeys = (detail.baselineMetrics.keys + detail.bestMetrics.keys).distinct().take(6)
                                metricKeys.forEach { k ->
                                    MaiKeyValueRow(
                                        label = formatTuningMetricLabel(k),
                                        value = "${detail.baselineMetrics[k] ?: "—"} → ${detail.bestMetrics[k] ?: "—"}",
                                    )
                                }
                            }
                        }
                        if (rounds.size >= 2) {
                            MaiTimeSeriesChart(
                                data =
                                    MaiChartData(
                                        labels = rounds.map { "R${it.roundIndex}" },
                                        series = listOf(MaiChartSeries(values = rounds.map { it.score }, name = "得分")),
                                    ),
                                kind = MaiChartKind.Line,
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (detail.summary.isActive) {
                                MaiButton(
                                    text = "取消任务",
                                    onClick = { onCancelTask(detail.summary.taskId) },
                                    style = MaiButtonStyle.Danger,
                                    size = MaiButtonSize.Small,
                                )
                            } else {
                                MaiButton(
                                    text = "应用并保存为默认",
                                    onClick = { onApplyBest(detail.summary.taskId, true, true) },
                                    enabled = !state.tuningBusy,
                                    style = MaiButtonStyle.Primary,
                                    size = MaiButtonSize.Small,
                                )
                                MaiButton(
                                    text = "仅热应用",
                                    onClick = { onApplyBest(detail.summary.taskId, false, true) },
                                    enabled = !state.tuningBusy,
                                    style = MaiButtonStyle.Secondary,
                                    size = MaiButtonSize.Small,
                                )
                                MaiButton(
                                    text = "查看报告",
                                    onClick = { onLoadReport(detail.summary.taskId, "md") },
                                    style = MaiButtonStyle.Secondary,
                                    size = MaiButtonSize.Small,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tuning_profile_panel") {
                val profile = state.tuningProfile
                val totalParams = profile?.comparisons?.size ?: 0
                val diffCount = profile?.comparisons?.count { it.differs } ?: 0
                val subtitle =
                    when {
                        profile == null -> "尚未读取到参数快照"
                        diffCount > 0 -> "共 $totalParams 项核心参数 · 有 $diffCount 项热生效未落盘"
                        else -> "共 $totalParams 项核心参数 · 运行中与已保存配置一致"
                    }
                MaiExpandablePanel(
                    title = "当前检索参数详情",
                    subtitle = subtitle,
                    expanded = paramsExpanded,
                    onToggleExpanded = { paramsExpanded = !paramsExpanded },
                    stateKey = "mem_tuning_params_panel",
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiSegmentedBar(
                        options =
                            listOf(
                                MaiSegmentedOption("table", "参数对照"),
                                MaiSegmentedOption("toml", "TOML 配置"),
                            ),
                        selectedId = if (state.showTuningRawToml) "toml" else "table",
                        onSelect = { id -> onToggleRawToml(id == "toml") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (profile != null) {
                        if (state.showTuningRawToml) {
                            MaiText(text = profile.toml.ifBlank { "# 暂无 TOML 片段" }, role = MaiTextRole.Code)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                profile.comparisons.forEach { row ->
                                    MaiKeyValueRow(
                                        label = formatTuningParamLabel(row.key) + if (row.differs) " *" else "",
                                        value =
                                            if (row.differs) {
                                                "${row.runtimeValue}（磁盘 ${row.persistableValue}）"
                                            } else {
                                                row.runtimeValue
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "tuning_list_header") {
                val listSize = (state.tuningTasksContent as? ContentState.Content)?.value?.size ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = if (listSize > 0) "最近调优记录（$listSize）" else "调优记录",
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiButton(
                        text = "新建调优",
                        icon = MaiIcons.Action.add,
                        onClick = { showCreateTaskSheet = true },
                        enabled = !state.tuningBusy,
                        style = if (listSize == 0) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }

            when (val content = state.tuningTasksContent) {
                is ContentState.Loading -> {
                    item(key = "loading") { MaiLoadingState(description = "正在加载调优任务…") }
                }

                is ContentState.Failed -> {
                    item(key = "failed") { MemoryErrorState(error = content.error, onRetry = onRetry) }
                }

                is ContentState.Empty -> {
                    item(key = "empty") {
                        MaiEmptyState(
                            title = "暂无调优记录",
                            description = "系统可基于真实历史检索自动寻找更优权重与阈值组合。",
                            actionLabel = "开始首次调优",
                            onAction = { showCreateTaskSheet = true },
                        )
                    }
                }

                is ContentState.Content -> {
                    if (content.value.isEmpty()) {
                        item(key = "empty_list") {
                            MaiEmptyState(
                                title = "尚未发起过自动调优",
                                description = "点击上方「新建调优」启动一轮参数评估；调优记录保存在运行时内存中，服务重启后清空。",
                            )
                        }
                    } else {
                        items(content.value, key = { it.taskId }) { task ->
                            val (stText, stTone) = formatTaskStatusMeta(task.status)
                            val selected = state.selectedTuningTaskDetail?.summary?.taskId == task.taskId
                            MaiCard(
                                accentColor = if (selected) MaiColor.accent else null,
                                modifier = Modifier.fillMaxWidth().clickable { onSelectTask(task.taskId) },
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 4.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiText(
                                        text = "${formatTuningObjective(task.objective)} · ${formatTuningIntensity(task.intensity)}",
                                        role = MaiTextRole.Subtitle,
                                    )
                                    MaiTag(
                                        text = if (task.recommended) "推荐 · $stText" else stText,
                                        tone = MaiTagTone.Status(stTone),
                                    )
                                }
                                MaiText(
                                    text =
                                        "轮次 ${task.roundsDone}/${task.roundsTotal} · " +
                                            "最佳 ${"%.4f".format(task.bestScore)} · ${formatMemoryTime(task.createdAtMillis)}",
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

    if (advancedSheetOpen) {
        MaiEditorSheet(
            visible = true,
            title = "检索参数高级操作",
            onDismiss = onDismissAdvancedSheet,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiCard(
                    title = "参数备份与手工覆写",
                    contentPadding = PaddingValues(14.dp),
                    contentSpacing = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiButton(
                        text = "手工编辑参数 JSON 并热应用",
                        onClick = {
                            onDismissAdvancedSheet()
                            showApplyProfileSheet = true
                        },
                        enabled = !state.tuningBusy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = "导出当前 TOML 配置",
                        onClick = {
                            onDismissAdvancedSheet()
                            onExportToml()
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = "回滚至上次参数快照",
                        onClick = {
                            onDismissAdvancedSheet()
                            onRollbackProfile()
                        },
                        enabled = !state.tuningBusy,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showCreateTaskSheet) {
        var objective by remember { mutableStateOf(state.tuningSettings.defaultObjective.ifBlank { "precision_priority" }) }
        var intensity by remember { mutableStateOf(state.tuningSettings.defaultIntensity.ifBlank { "standard" }) }
        var roundsText by remember {
            mutableStateOf(
                state.tuningSettings.defaultRounds
                    .takeIf { it > 0 }
                    ?.toString() ?: "8",
            )
        }
        var sampleText by remember {
            mutableStateOf(
                state.tuningSettings.defaultSampleSize
                    .takeIf { it > 0 }
                    ?.toString() ?: "24",
            )
        }
        var topKText by remember {
            mutableStateOf(
                state.tuningSettings.defaultTopKEval
                    .takeIf { it > 0 }
                    ?.toString() ?: "20",
            )
        }
        var llmEnabled by remember { mutableStateOf(false) }

        val objectiveOptions =
            remember {
                listOf(
                    MaiChoiceOption("precision_priority", "优先准确率", "减少无关记忆混入，让首条命中更稳"),
                    MaiChoiceOption("balanced", "准确率与召回平衡", "兼顾命中质量与信息覆盖范围"),
                    MaiChoiceOption("recall_priority", "优先召回率", "尽量多找回相关历史片段，降低漏检"),
                )
            }
        val intensityOptions =
            remember {
                listOf(
                    MaiChoiceOption("quick", "快速", "较少探索轮次，耗时最短"),
                    MaiChoiceOption("standard", "标准", "推荐默认强度，平衡耗时与效果"),
                    MaiChoiceOption("deep", "深入", "更充分的参数搜索，耗时更长"),
                )
            }

        MaiEditorSheet(
            visible = true,
            title = "新建检索调优任务",
            onDismiss = { showCreateTaskSheet = false },
            confirmLabel = "启动调优",
            onConfirm = {
                onCreateTask(
                    objective,
                    intensity,
                    roundsText.trim().toIntOrNull(),
                    sampleText.trim().toIntOrNull(),
                    topKText.trim().toIntOrNull(),
                    llmEnabled,
                )
                showCreateTaskSheet = false
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemoryCollapsibleChoiceSelector(
                    title = "优化目标",
                    options = objectiveOptions,
                    selectedId = objective,
                    onSelect = { objective = it },
                    stateKey = "mem_tune_obj",
                )
                MemoryCollapsibleChoiceSelector(
                    title = "评估强度",
                    options = intensityOptions,
                    selectedId = intensity,
                    onSelect = { intensity = it },
                    stateKey = "mem_tune_int",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaiTextField(value = roundsText, onValueChange = { roundsText = it }, label = "最大轮数", modifier = Modifier.weight(1f))
                    MaiTextField(value = sampleText, onValueChange = { sampleText = it }, label = "样本量", modifier = Modifier.weight(1f))
                    MaiTextField(value = topKText, onValueChange = { topKText = it }, label = "评估数", modifier = Modifier.weight(1f))
                }
                MaiSettingSwitch(title = "启用大模型辅助评分", checked = llmEnabled, onCheckedChange = { llmEnabled = it })
            }
        }
    }

    if (showApplyProfileSheet) {
        var jsonDraft by remember(state.tuningProfile) { mutableStateOf(state.tuningProfile?.rawProfileJson ?: "{}") }
        var reason by remember { mutableStateOf("") }
        MaiEditorSheet(
            visible = true,
            title = "手工应用检索参数（JSON）",
            onDismiss = { showApplyProfileSheet = false },
            confirmLabel = "热应用参数",
            onConfirm = {
                onApplyProfileJson(jsonDraft, reason)
                showApplyProfileSheet = false
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiTextField(
                    value = jsonDraft,
                    onValueChange = { jsonDraft = it },
                    label = "参数 JSON 对象",
                    modifier = Modifier.fillMaxWidth(),
                )
                MaiTextField(value = reason, onValueChange = { reason = it }, label = "调整原因（可选）", modifier = Modifier.fillMaxWidth())
            }
        }
    }

    state.selectedTuningReport?.let { reportText ->
        MaiEditorSheet(
            visible = true,
            title = "调优对比报告",
            onDismiss = onDismissReport,
        ) {
            if (reportText.isBlank()) {
                MaiEmptyState(title = "报告尚未生成", description = "任务完成后服务端才会生成对比报告。")
            } else if (state.tuningReportFormat == "json") {
                MaiJsonView(jsonText = reportText, showToolbar = false)
            } else {
                MaiMarkdown(content = reportText, onLinkResult = {}, framed = true, title = "Markdown · 调优对比报告")
            }
        }
    }
}

/**
 * 记忆抹除与删除历史回溯工作台：
 * 顶部分段切换「按来源抹除」/「删除历史」，搜索收进顶栏搜索抽屉，来源分类与历史状态收进顶栏筛选浮层；
 * 常规态卡片干净展示来源与段落数，轻触直接预览抹除影响，长按或点击「多选」平滑切入批量多选模式。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MemoryDeleteScreen(
    state: MemoryGovernanceUiState,
    searchDrawerExpanded: Boolean,
    purgeSheetOpen: Boolean,
    onDismissPurgeSheet: () -> Unit,
    onUpdate: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    onToggleSelectSource: (String) -> Unit,
    onSelectAllSources: (List<String>) -> Unit,
    onClearSelectedSources: () -> Unit,
    onPreviewDeleteSources: (List<String>) -> Unit,
    onOpenDeleteOpDetail: (String) -> Unit,
    onDismissDeleteOpDetail: () -> Unit,
    onRestoreDeleteOp: (String) -> Unit,
    onPurgeDeleted: () -> Unit,
    onRetry: () -> Unit,
) {
    var manualMultiSelect by rememberSaveable("mem_del_multi_select") { mutableStateOf(false) }
    val selectionMode = manualMultiSelect || state.selectedSources.isNotEmpty()
    val isRefreshing =
        if (state.deleteTab == 0) {
            state.sourcesContent is ContentState.Loading
        } else {
            state.deleteOpsContent is ContentState.Loading
        }

    Column(modifier = Modifier.fillMaxSize()) {
        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("0", "按来源抹除"),
                    MaiSegmentedOption("1", "删除历史"),
                ),
            selectedId = state.deleteTab.toString(),
            onSelect = { tabId ->
                val next = tabId.toIntOrNull() ?: 0
                if (next != 0) {
                    manualMultiSelect = false
                    onClearSelectedSources()
                }
                onUpdate { it.copy(deleteTab = next) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = 6.dp),
        )

        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            if (state.deleteTab == 0) {
                MaiInlineSearchField(
                    value = state.sourceQuery,
                    onValueChange = { q -> onUpdate { it.copy(sourceQuery = q) } },
                    placeholder = "按聊天名、人物名或来源标识搜索…",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                MaiInlineSearchField(
                    value = state.deleteOpsQuery,
                    onValueChange = { q -> onUpdate { it.copy(deleteOpsQuery = q) } },
                    placeholder = "按操作原因、单号或发起人搜索…",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRetry,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            if (state.deleteTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val content = state.sourcesContent) {
                        is ContentState.Loading -> {
                            item(key = "loading") { MaiLoadingState(description = "正在加载记忆来源列表…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "failed") { MemoryErrorState(error = content.error, onRetry = onRetry) }
                        }

                        is ContentState.Empty -> {
                            item(key = "empty") { MaiEmptyState(title = "暂无记忆来源", description = "当前记忆库中没有任何来源分组。") }
                        }

                        is ContentState.Content -> {
                            val filtered =
                                content.value.filter { item ->
                                    val kindOk =
                                        state.sourceKindFilter == "all" ||
                                            item.sourceKind.equals(state.sourceKindFilter, ignoreCase = true)
                                    val q = state.sourceQuery.trim().lowercase()
                                    val queryOk =
                                        q.isEmpty() ||
                                            item.source.lowercase().contains(q) ||
                                            item.chatName.lowercase().contains(q) ||
                                            item.personName.lowercase().contains(q)
                                    kindOk && queryOk
                                }

                            item(key = "source_toolbar") {
                                if (selectionMode) {
                                    MaiCard(
                                        accentColor = MaiColor.danger,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        contentSpacing = 8.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(text = "已选 ${state.selectedSources.size} 个来源", role = MaiTextRole.Subtitle)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MaiButton(
                                                    text = "全选",
                                                    onClick = { onSelectAllSources(filtered.map { it.source }) },
                                                    style = MaiButtonStyle.Text,
                                                    size = MaiButtonSize.Small,
                                                )
                                                MaiButton(
                                                    text = "取消",
                                                    onClick = {
                                                        manualMultiSelect = false
                                                        onClearSelectedSources()
                                                    },
                                                    style = MaiButtonStyle.Secondary,
                                                    size = MaiButtonSize.Small,
                                                )
                                                MaiButton(
                                                    text = "预览抹除",
                                                    onClick = { onPreviewDeleteSources(state.selectedSources.toList()) },
                                                    enabled = state.selectedSources.isNotEmpty(),
                                                    style = MaiButtonStyle.Danger,
                                                    size = MaiButtonSize.Small,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MaiText(
                                            text = "共 ${filtered.size} 个来源 · 轻触预览抹除，长按多选",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                        if (filtered.isNotEmpty()) {
                                            MaiButton(
                                                text = "多选",
                                                onClick = { manualMultiSelect = true },
                                                style = MaiButtonStyle.Text,
                                                size = MaiButtonSize.Small,
                                            )
                                        }
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "empty_filtered") {
                                    MaiEmptyState(title = "无匹配来源", description = "点击右上角搜索或筛选调整条件。")
                                }
                            } else {
                                items(filtered, key = { it.source }) { item ->
                                    val selected = item.source in state.selectedSources
                                    val readableTitle = item.chatName.ifBlank { item.personName.ifBlank { item.source } }
                                    MaiCard(
                                        accentColor = if (selected) MaiColor.danger else null,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = {
                                                        if (selectionMode) {
                                                            onToggleSelectSource(item.source)
                                                        } else {
                                                            onPreviewDeleteSources(listOf(item.source))
                                                        }
                                                    },
                                                    onLongClick = {
                                                        manualMultiSelect = true
                                                        if (!selected) onToggleSelectSource(item.source)
                                                    },
                                                ),
                                        contentPadding = PaddingValues(14.dp),
                                        contentSpacing = 0.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            AnimatedVisibility(visible = selectionMode) {
                                                MaiCheckbox(
                                                    checked = selected,
                                                    onCheckedChange = { onToggleSelectSource(item.source) },
                                                    contentDescription = readableTitle,
                                                    compactSize = true,
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    MaiText(
                                                        text = readableTitle,
                                                        role = MaiTextRole.Subtitle,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    MaiTag(text = "${item.paragraphCount} 段", tone = MaiTagTone.Muted)
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    MaiTag(text = formatSourceKindLabel(item.sourceKind), tone = MaiTagTone.Neutral)
                                                    MaiText(
                                                        text = "更新于 ${formatMemoryTime(item.lastUpdatedMillis)}",
                                                        role = MaiTextRole.Caption,
                                                        tone = MaiTextTone.Secondary,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val content = state.deleteOpsContent) {
                        is ContentState.Loading -> {
                            item(key = "ops_loading") { MaiLoadingState(description = "正在加载删除审计历史…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "ops_failed") { MemoryErrorState(error = content.error, onRetry = onRetry) }
                        }

                        is ContentState.Empty -> {
                            item(key = "ops_empty") { MaiEmptyState(title = "暂无删除记录", description = "尚未执行过可回溯的删除操作。") }
                        }

                        is ContentState.Content -> {
                            val q = state.deleteOpsQuery.trim().lowercase()
                            val filteredOps =
                                content.value.filter { op ->
                                    val modeOk =
                                        state.deleteOpsModeFilter.isBlank() ||
                                            op.mode.equals(state.deleteOpsModeFilter, ignoreCase = true)
                                    val statusOk =
                                        when (state.deleteOpsStatusFilter) {
                                            "executed" -> op.status.lowercase() in setOf("executed", "completed", "pending_cleanup")
                                            "restored" -> op.status.equals("restored", ignoreCase = true)
                                            else -> true
                                        }
                                    val queryOk =
                                        q.isEmpty() ||
                                            op.operationId.lowercase().contains(q) ||
                                            op.reason.lowercase().contains(q) ||
                                            op.requestedBy.lowercase().contains(q)
                                    modeOk && statusOk && queryOk
                                }

                            if (filteredOps.isEmpty()) {
                                item(key = "ops_empty_list") {
                                    MaiEmptyState(
                                        title = if (content.value.isEmpty()) "删除审计历史为空" else "无匹配删除记录",
                                        description = "执行记忆抹除后会在此保留可恢复记录。",
                                    )
                                }
                            } else {
                                items(filteredOps, key = { it.operationId }) { op ->
                                    val (stText, stTone) = formatTaskStatusMeta(op.status)
                                    MaiCard(
                                        modifier = Modifier.fillMaxWidth().clickable { onOpenDeleteOpDetail(op.operationId) },
                                        contentPadding = PaddingValues(14.dp),
                                        contentSpacing = 5.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(
                                                text = "${formatDeleteMode(op.mode)} · ${formatCompactId(op.operationId)}",
                                                role = MaiTextRole.Subtitle,
                                                modifier = Modifier.weight(1f),
                                            )
                                            MaiTag(text = stText, tone = MaiTagTone.Status(stTone))
                                        }
                                        if (op.reason.isNotBlank()) {
                                            MaiText(
                                                text = op.reason,
                                                role = MaiTextRole.Body,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        MaiText(
                                            text = "执行于 ${formatMemoryTime(op.createdAtMillis)} · 发起人 ${op.requestedBy.ifBlank { "—" }}",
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
    }

    if (purgeSheetOpen) {
        MaiEditorSheet(
            visible = true,
            title = "彻底物理清理",
            onDismiss = onDismissPurgeSheet,
            confirmLabel = if (state.deleteBusy) "清理中…" else "确认永久清理",
            confirmEnabled = !state.deleteBusy,
            onConfirm = {
                onDismissPurgeSheet()
                onPurgeDeleted()
            },
        ) {
            MaiBanner(
                title = "高危操作提示",
                message = "彻底物理清理会永久擦除已软删除的历史记录并释放磁盘空间，执行后这些记录将无法再从删除历史中恢复。",
                status = MaiStatus.Danger,
            )
        }
    }

    state.selectedDeleteOpDetail?.let { op ->
        val (stText, stTone) = formatTaskStatusMeta(op.status)
        MaiEditorSheet(
            visible = true,
            title = "删除操作详情",
            onDismiss = onDismissDeleteOpDetail,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MaiTag(text = formatDeleteMode(op.mode), tone = MaiTagTone.Muted)
                    MaiTag(text = stText, tone = MaiTagTone.Status(stTone))
                    MaiText(
                        text = "单号 ${formatCompactId(op.operationId)}",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
                if (op.reason.isNotBlank()) {
                    MaiText(text = "原因：${op.reason}", role = MaiTextRole.Body)
                }
                MaiText(
                    text = "执行于 ${formatMemoryTime(op.createdAtMillis)} · 影响明细 ${op.items.size} 项",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (op.status.lowercase() in setOf("completed", "executed", "pending_cleanup")) {
                    MaiButton(
                        text = if (state.deleteBusy) "恢复中…" else "恢复这次删除",
                        onClick = { onRestoreDeleteOp(op.operationId) },
                        enabled = !state.deleteBusy,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (op.summaryPretty.isNotBlank()) {
                    MaiJsonView(jsonText = op.summaryPretty, title = "操作摘要")
                }
                if (op.items.isNotEmpty()) {
                    MaiText(text = "受影响对象（前 ${op.items.size.coerceAtMost(15)} 项）", role = MaiTextRole.Subtitle)
                    op.items.take(15).forEach { item ->
                        MaiCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(10.dp),
                            contentSpacing = 0.dp,
                        ) {
                            MaiText(
                                text = "${formatRecordTypeLabel(
                                    item.itemType,
                                )} · ${item.itemKey.ifBlank { formatCompactId(item.itemHash) }}",
                                role = MaiTextRole.Caption,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 记忆抹除筛选浮层：随当前页签切换为「来源类型」或「删除模式 + 状态」，带一键重置。 */
@Composable
internal fun MemoryDeleteFilterSheet(
    visible: Boolean,
    deleteTab: Int,
    sourceKindFilter: String,
    deleteOpsModeFilter: String,
    deleteOpsStatusFilter: String,
    onSelectSourceKind: (String) -> Unit,
    onSelectOpsMode: (String) -> Unit,
    onSelectOpsStatus: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sourceKindOptions =
        remember {
            listOf(
                MaiChoiceOption("all", "全部来源"),
                MaiChoiceOption("chat_summary", "聊天摘要"),
                MaiChoiceOption("person_fact", "人物事实"),
                MaiChoiceOption("chat_stream", "聊天流"),
                MaiChoiceOption("chat_history", "聊天历史"),
            )
        }
    val opsModeOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部模式"),
                MaiChoiceOption("source", "按来源删除"),
                MaiChoiceOption("paragraph", "删除文本段"),
                MaiChoiceOption("entity", "删除实体"),
                MaiChoiceOption("relation", "删除关系"),
            )
        }
    val opsStatusOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部状态"),
                MaiChoiceOption("executed", "已执行"),
                MaiChoiceOption("restored", "已恢复"),
            )
        }
    val hasActive =
        if (deleteTab == 0) {
            sourceKindFilter != "all"
        } else {
            deleteOpsModeFilter.isNotBlank() || deleteOpsStatusFilter.isNotBlank()
        }

    MaiEditorSheet(
        visible = visible,
        title = if (deleteTab == 0) "筛选记忆来源" else "筛选删除历史",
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
                            if (deleteTab == 0) {
                                onSelectSourceKind("all")
                            } else {
                                onSelectOpsMode("")
                                onSelectOpsStatus("")
                            }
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
            if (deleteTab == 0) {
                MemoryCollapsibleChoiceSelector(
                    title = "来源类型",
                    options = sourceKindOptions,
                    selectedId = sourceKindFilter,
                    onSelect = onSelectSourceKind,
                    stateKey = "mem_del_src_kind",
                    modified = sourceKindFilter != "all",
                )
            } else {
                MemoryCollapsibleChoiceSelector(
                    title = "删除模式",
                    options = opsModeOptions,
                    selectedId = deleteOpsModeFilter,
                    onSelect = onSelectOpsMode,
                    stateKey = "mem_del_ops_mode",
                    modified = deleteOpsModeFilter.isNotBlank(),
                )
                MemoryCollapsibleChoiceSelector(
                    title = "记录状态",
                    options = opsStatusOptions,
                    selectedId = deleteOpsStatusFilter,
                    onSelect = onSelectOpsStatus,
                    stateKey = "mem_del_ops_status",
                    modified = deleteOpsStatusFilter.isNotBlank(),
                )
            }
        }
    }
}

private fun formatTuningObjective(raw: String): String =
    when (raw.lowercase()) {
        "precision_priority" -> "优先准确率"
        "balanced" -> "平衡模式"
        "recall_priority" -> "优先召回率"
        else -> raw
    }

private fun formatTuningIntensity(raw: String): String =
    when (raw.lowercase()) {
        "quick" -> "快速"
        "standard" -> "标准"
        "deep" -> "深入"
        else -> raw
    }

private fun formatTuningMetricLabel(key: String): String =
    when (key.lowercase()) {
        "precision_at_1", "p@1" -> "首条命中率"
        "recall_at_k", "recall" -> "目标找回率"
        "empty_rate" -> "无结果比例"
        "avg_elapsed_ms", "elapsed_ms" -> "平均响应耗时"
        "score", "overall_score" -> "综合得分"
        else -> key
    }

private fun formatTuningParamLabel(key: String): String =
    when (key) {
        "retrieval.top_k_paragraphs" -> "文本段召回数"
        "retrieval.top_k_relations" -> "关系召回数"
        "retrieval.top_k_final" -> "最终返回条数"
        "retrieval.alpha" -> "混合权重系数"
        "retrieval.enable_ppr" -> "启用图传播重排"
        "retrieval.sparse.mode" -> "稀疏检索模式"
        "retrieval.fusion.method" -> "多路融合方式"
        "retrieval.fusion.rrf_k" -> "RRF 平滑系数"
        "retrieval.vector_pools.mode" -> "双向量池模式"
        "threshold.min_threshold" -> "最低相关阈值"
        "threshold.max_threshold" -> "最高相关阈值"
        "threshold.min_results" -> "保底返回条数"
        else -> key
    }

private fun formatSourceKindLabel(raw: String): String =
    when (raw.lowercase()) {
        "chat_summary" -> "聊天摘要"
        "person_fact" -> "人物事实"
        "chat_stream" -> "聊天流"
        "chat_history" -> "聊天历史"
        else -> raw.ifBlank { "记忆来源" }
    }

private fun formatDeleteMode(raw: String): String =
    when (raw.lowercase()) {
        "source", "sources" -> "按来源抹除"
        "paragraph" -> "删除文本段"
        "entity" -> "删除实体"
        "relation" -> "删除关系"
        "purge" -> "物理清理"
        else -> raw
    }
