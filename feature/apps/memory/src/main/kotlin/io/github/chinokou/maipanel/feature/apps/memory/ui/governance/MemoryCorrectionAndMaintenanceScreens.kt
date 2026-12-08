package io.github.chinokou.maipanel.feature.apps.memory.ui.governance

import androidx.compose.foundation.clickable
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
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
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryCorrectionPlanDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryLifecycleItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileSummary
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryGovernanceUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryChatStreamExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryPersonExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCorrectionScopeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRiskLevelMeta
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta

/**
 * 自然语言纠错工作台：
 * 1. 清晰说明「描述修改 → 预览影响 → 确认执行 / 随时回滚」三步闭环；
 * 2. 完整接入聊天流折叠选择器与人物选择器（支持称呼关键词与精确人物点选）；
 * 3. 生成预览或点选历史记录后以完整审阅浮层展示失败原因、联动关系三元组、待执行操作与定位候选。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryCorrectionScreen(
    state: MemoryGovernanceUiState,
    searchDrawerExpanded: Boolean,
    chatTargets: List<MemoryChatTargetOption>,
    profiles: List<MemoryProfileSummary>,
    persons: List<BasicPersonItem>,
    onUpdate: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    onPreviewPlan: () -> Unit,
    onSelectPlan: (String) -> Unit,
    onDismissDetailSheet: () -> Unit,
    onExecutePlan: (String) -> Unit,
    onRollbackPlan: (planId: String, reason: String) -> Unit,
    onRetryPlans: () -> Unit,
) {
    var advancedExpanded by rememberSaveable("mem_corr_adv") { mutableStateOf(false) }
    val chatNameMap =
        remember(chatTargets) {
            chatTargets.associate { it.chatId to it.chatName.ifBlank { it.chatId } }
        }
    val personNameMap =
        remember(profiles, persons) {
            buildMap {
                persons.forEach { p ->
                    put(p.personId, p.personName.ifBlank { p.nickname.ifBlank { p.userId } })
                }
                profiles.forEach { p ->
                    put(p.personId, p.personName.ifBlank { p.userNickname.ifBlank { formatCompactId(p.personId) } })
                }
            }
        }
    val isRefreshing = state.correctionPlansContent is ContentState.Loading
    val personRequired = state.correctionScope == "person_profile"

    Column(modifier = Modifier.fillMaxSize()) {
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            MaiInlineSearchField(
                value = state.correctionPlanQuery,
                onValueChange = { q -> onUpdate { it.copy(correctionPlanQuery = q) } },
                placeholder = "搜索历史计划指令、单号、人物或聊天…",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRetryPlans,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "create_plan") {
                    MaiCard(
                        title = "发起纠错",
                        subtitle = "输入口语修正说明 → 系统先定位记忆并生成预览 → 核对后再确认生效，可随时回滚",
                        accentColor = MaiColor.accent,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        MaiSegmentedBar(
                            options =
                                listOf(
                                    MaiSegmentedOption("memory", "记忆内容（段落 / 关系）"),
                                    MaiSegmentedOption("person_profile", "人物画像"),
                                ),
                            selectedId = state.correctionScope,
                            onSelect = { scope -> onUpdate { it.copy(correctionScope = scope) } },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        MaiTextField(
                            value = state.correctionRequestText,
                            onValueChange = { v -> onUpdate { it.copy(correctionRequestText = v) } },
                            label = "你想怎么修正？（必填）",
                            placeholder = "例如：把张三的常驻城市改为杭州，删除之前记错的旧描述",
                            modifier = Modifier.fillMaxWidth(),
                        )

                        MemoryChatStreamExpandableSelector(
                            chatTargets = chatTargets,
                            selectedChatId = state.correctionChatId,
                            onSelectChat = { chatId -> onUpdate { it.copy(correctionChatId = chatId) } },
                            stateKey = "mem_corr_chat",
                            emptyOptionLabel = "不限聊天流（全库检索）",
                            emptyOptionDescription = "若错误记忆来自特定群聊或私聊，选中它可大幅提升定位准确度",
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiText(
                                    text = if (personRequired) "目标人物（人物画像必填）" else "限定人物（可选）",
                                    role = MaiTextRole.Label,
                                    tone = if (personRequired) MaiTextTone.Content else MaiTextTone.Secondary,
                                )
                                MaiButton(
                                    text =
                                        if (state.correctionPersonLookupMode == "id") {
                                            "切到关键词输入"
                                        } else {
                                            "从人物列表点选"
                                        },
                                    onClick = {
                                        val nextMode = if (state.correctionPersonLookupMode == "id") "keyword" else "id"
                                        onUpdate { it.copy(correctionPersonLookupMode = nextMode) }
                                    },
                                    style = MaiButtonStyle.Text,
                                    size = MaiButtonSize.Small,
                                )
                            }
                            if (state.correctionPersonLookupMode == "id") {
                                MemoryPersonExpandableSelector(
                                    profiles = profiles,
                                    persons = persons,
                                    selectedPersonId = state.correctionPersonId,
                                    onSelectPerson = { id, _ -> onUpdate { it.copy(correctionPersonId = id) } },
                                    stateKey = "mem_corr_person",
                                    titlePrefix = if (personRequired) "请选择目标人物" else "不限人物",
                                    emptyOptionLabel = if (personRequired) null else "不限人物",
                                )
                            } else {
                                MaiTextField(
                                    value = state.correctionPersonKeyword,
                                    onValueChange = { v -> onUpdate { it.copy(correctionPersonKeyword = v) } },
                                    label = "人物关键词",
                                    showLabel = false,
                                    placeholder = if (personRequired) "输入人物昵称、称呼或备注（必填）" else "输入人物昵称或备注（可选）",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (state.correctionTargetId.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiText(
                                    text =
                                        "已锁定目标：${formatRecordTypeLabel(
                                            state.correctionTargetType,
                                        )} ${formatCompactId(state.correctionTargetId)}",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                    modifier = Modifier.weight(1f),
                                )
                                MaiButton(
                                    text = "清除锁定",
                                    onClick = { onUpdate { it.copy(correctionTargetType = "", correctionTargetId = "") } },
                                    style = MaiButtonStyle.Text,
                                    size = MaiButtonSize.Small,
                                )
                            }
                        }

                        MaiExpandablePanel(
                            title = "高级参数（可选）",
                            subtitle = "候选上限 ${state.correctionCandidateLimit.ifBlank { "20" }} · 操作原因",
                            expanded = advancedExpanded,
                            onToggleExpanded = { advancedExpanded = !advancedExpanded },
                            stateKey = "mem_corr_adv_panel",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MaiTextField(
                                value = state.correctionCandidateLimit,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.all(Char::isDigit)) {
                                        onUpdate { it.copy(correctionCandidateLimit = input) }
                                    }
                                },
                                label = "候选召回上限（默认 20）",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            MaiTextField(
                                value = state.correctionReason,
                                onValueChange = { v -> onUpdate { it.copy(correctionReason = v) } },
                                label = "操作原因（写入计划与回滚日志）",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        val personSatisfied =
                            !personRequired ||
                                (state.correctionPersonLookupMode == "id" && state.correctionPersonId.isNotBlank()) ||
                                (state.correctionPersonLookupMode != "id" && state.correctionPersonKeyword.isNotBlank())
                        MaiButton(
                            text = if (state.correctionBusy) "正在分析并生成预览…" else "生成修改预览",
                            onClick = onPreviewPlan,
                            enabled = !state.correctionBusy && state.correctionRequestText.isNotBlank() && personSatisfied,
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item(key = "history_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(text = "修正计划记录", role = MaiTextRole.Label, tone = MaiTextTone.Secondary)
                        MaiText(
                            text = "轻触任意计划查看详情、执行或回滚",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }

                when (val content = state.correctionPlansContent) {
                    is ContentState.Loading -> {
                        item(key = "loading") { MaiLoadingState(description = "正在加载修正计划…") }
                    }

                    is ContentState.Failed -> {
                        item(key = "failed") { MemoryErrorState(error = content.error, onRetry = onRetryPlans) }
                    }

                    is ContentState.Empty -> {
                        item(key = "empty") { MaiEmptyState(title = "暂无修正计划", description = "在上方输入修正指令即可生成首个计划预览。") }
                    }

                    is ContentState.Content -> {
                        val q = state.correctionPlanQuery.trim().lowercase()
                        val filtered =
                            content.value.filter { item ->
                                val statusOk =
                                    state.correctionPlanStatusFilter.isBlank() ||
                                        item.status.equals(state.correctionPlanStatusFilter, ignoreCase = true)
                                val scopeOk =
                                    state.correctionPlanScopeFilter.isBlank() ||
                                        item.scope.equals(state.correctionPlanScopeFilter, ignoreCase = true)
                                val chatLabel = chatNameMap[item.targetChatId].orEmpty()
                                val personLabel = personNameMap[item.targetPersonId].orEmpty()
                                val queryOk =
                                    q.isEmpty() ||
                                        item.requestText.lowercase().contains(q) ||
                                        item.planId.lowercase().contains(q) ||
                                        chatLabel.lowercase().contains(q) ||
                                        personLabel.lowercase().contains(q) ||
                                        item.reason.lowercase().contains(q)
                                statusOk && scopeOk && queryOk
                            }

                        if (filtered.isEmpty()) {
                            item(key = "empty_list") {
                                MaiEmptyState(
                                    title = if (content.value.isEmpty()) "暂无修正计划" else "无匹配修正计划",
                                    description =
                                        if (content.value.isEmpty()) {
                                            "可在上方输入口语修正说明生成计划。"
                                        } else {
                                            "点击右上角搜索或筛选调整条件。"
                                        },
                                )
                            }
                        } else {
                            items(filtered, key = { it.planId }) { item ->
                                val (stText, stTone) = formatTaskStatusMeta(item.status)
                                val chatLabel = chatNameMap[item.targetChatId]
                                val personLabel = personNameMap[item.targetPersonId]
                                val metaParts =
                                    buildList {
                                        if (!personLabel.isNullOrBlank()) add("人物：$personLabel")
                                        if (!chatLabel.isNullOrBlank()) add("聊天：$chatLabel")
                                        add(formatMemoryTime(item.createdAtMillis))
                                    }
                                MaiCard(
                                    modifier = Modifier.fillMaxWidth().clickable { onSelectPlan(item.planId) },
                                    contentPadding = PaddingValues(14.dp),
                                    contentSpacing = 6.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MaiTag(text = stText, tone = MaiTagTone.Status(stTone))
                                            MaiTag(text = formatCorrectionScopeLabel(item.scope), tone = MaiTagTone.Muted)
                                        }
                                        MaiText(
                                            text = formatCompactId(item.planId),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                    MaiText(
                                        text = item.requestText,
                                        role = MaiTextRole.Body,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MaiText(
                                        text = metaParts.joinToString(" · "),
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

    val activePlan = state.activeCorrectionPlan
    if (state.correctionDetailSheetOpen && activePlan != null) {
        MemoryCorrectionPlanDetailSheet(
            plan = activePlan,
            busy = state.correctionBusy,
            chatName = chatNameMap[activePlan.summary.targetChatId],
            personName = personNameMap[activePlan.summary.targetPersonId],
            onDismiss = onDismissDetailSheet,
            onExecute = { onExecutePlan(activePlan.summary.planId) },
            onRollback = { reason -> onRollbackPlan(activePlan.summary.planId, reason) },
        )
    }
}

/** 修正计划完整审阅浮层（展示执行错误、联动关系三元组、待执行操作、定位候选与确认执行/回滚）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryCorrectionPlanDetailSheet(
    plan: MemoryCorrectionPlanDetail,
    busy: Boolean,
    chatName: String?,
    personName: String?,
    onDismiss: () -> Unit,
    onExecute: () -> Unit,
    onRollback: (reason: String) -> Unit,
) {
    var candidatesExpanded by remember(plan.summary.planId) { mutableStateOf(false) }
    var rollbackReason by remember(plan.summary.planId) { mutableStateOf("") }
    var confirmExecuteMode by remember(plan.summary.planId) { mutableStateOf(false) }

    val (statusText, statusTone) = formatTaskStatusMeta(plan.summary.status)
    val statusLower = plan.summary.status.lowercase()
    val canExecute = statusLower in setOf("awaiting_confirmation", "failed", "executing")
    val canRollback = statusLower == "executed"

    MaiEditorSheet(
        visible = true,
        title = "修正计划详情",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiTag(text = statusText, tone = MaiTagTone.Status(statusTone))
                MaiTag(text = formatCorrectionScopeLabel(plan.summary.scope), tone = MaiTagTone.Muted)
                if (plan.summary.confidence > 0.0) {
                    MaiTag(text = "置信度 ${"%.2f".format(plan.summary.confidence)}", tone = MaiTagTone.Neutral)
                }
                if (plan.riskLevel.isNotBlank()) {
                    val (riskLabel, riskTone) = formatRiskLevelMeta(plan.riskLevel)
                    MaiTag(text = riskLabel, tone = MaiTagTone.Status(riskTone))
                }
            }

            if (plan.executionError.isNotBlank()) {
                MaiBanner(
                    title = "执行失败",
                    message = plan.executionError,
                    status = MaiStatus.Danger,
                )
            }

            MaiCard(
                title = "修正说明",
                contentPadding = PaddingValues(12.dp),
                contentSpacing = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiText(text = plan.summary.requestText, role = MaiTextRole.Body)
                val metaLines =
                    buildList {
                        add("单号：${formatCompactId(plan.summary.planId)}")
                        if (!personName.isNullOrBlank()) {
                            add("人物：$personName")
                        } else if (plan.summary.targetPersonId.isNotBlank()) {
                            add("人物：${formatCompactId(plan.summary.targetPersonId)}")
                        }
                        if (!chatName.isNullOrBlank()) {
                            add("聊天流：$chatName")
                        } else if (plan.summary.targetChatId.isNotBlank()) {
                            add("聊天流：${formatCompactId(plan.summary.targetChatId)}")
                        }
                        add("创建于：${formatMemoryTime(plan.summary.createdAtMillis)}")
                    }
                MaiText(
                    text = metaLines.joinToString(" · "),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                val analysisReason = plan.previewReason.ifBlank { plan.summary.reason }
                if (analysisReason.isNotBlank()) {
                    MaiText(
                        text = "分析说明：$analysisReason",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }

            MaiCard(
                title = "联动影响预览",
                contentPadding = PaddingValues(12.dp),
                contentSpacing = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiTag(text = "关系影响 ${plan.cascade.relationsTotal}", tone = MaiTagTone.Muted)
                    MaiTag(text = "标记失效 ${plan.cascade.markInactive}", tone = MaiTagTone.Status(MaiStatus.Warning))
                    MaiTag(text = "旧证据 ${plan.cascade.markStaleEvidence}", tone = MaiTagTone.Neutral)
                    MaiTag(text = "受保护跳过 ${plan.cascade.skippedProtected}", tone = MaiTagTone.Neutral)
                    MaiTag(text = "涉及实体 ${plan.cascade.entitiesTotal}", tone = MaiTagTone.Neutral)
                }
                if (plan.cascade.relations.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        plan.cascade.relations.take(6).forEach { rel ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiTag(
                                    text = formatCascadeActionLabel(rel.action),
                                    tone = MaiTagTone.Status(MaiStatus.Warning),
                                )
                                MaiText(
                                    text = "${rel.subject} / ${rel.predicate} / ${rel.objectName}",
                                    role = MaiTextRole.Caption,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                if (plan.cascade.entityNames.isNotEmpty()) {
                    MaiText(
                        text = "受影响实体：${plan.cascade.entityNames.take(8).joinToString("、")}",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }

            if (plan.operations.isNotEmpty()) {
                MaiCard(
                    title = "待执行操作（${plan.operations.size}）",
                    contentPadding = PaddingValues(12.dp),
                    contentSpacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    plan.operations.take(10).forEach { op ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            MaiTag(text = formatCorrectionAction(op.action), tone = MaiTagTone.Accent)
                            if (op.reason.isNotBlank()) {
                                MaiText(text = op.reason, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                            }
                            val targetDesc =
                                op.text.ifBlank {
                                    listOfNotNull(
                                        op.targetType.takeIf { it.isNotBlank() }?.let(::formatRecordTypeLabel),
                                        op.hash.takeIf { it.isNotBlank() }?.let(::formatCompactId),
                                        op.personId.takeIf { it.isNotBlank() }?.let(::formatCompactId),
                                    ).joinToString(" · ")
                                }
                            if (targetDesc.isNotBlank()) {
                                MaiText(text = targetDesc, role = MaiTextRole.Body)
                            }
                        }
                    }
                }
            }

            if (plan.candidates.isNotEmpty()) {
                MaiExpandablePanel(
                    title = "定位候选记忆（${plan.candidates.size}）",
                    subtitle = "核对系统找到的原始记忆片段与相关度分数",
                    expanded = candidatesExpanded,
                    onToggleExpanded = { candidatesExpanded = !candidatesExpanded },
                    stateKey = "mem_corr_candidates_${plan.summary.planId}",
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    plan.candidates.take(8).forEach { c ->
                        MaiCard(
                            contentPadding = PaddingValues(10.dp),
                            contentSpacing = 4.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiTag(text = formatRecordTypeLabel(c.targetType), tone = MaiTagTone.Muted)
                                c.score?.let { sc ->
                                    MaiText(
                                        text = "相关度 ${"%.3f".format(sc)}",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                            }
                            MaiText(
                                text = c.content.ifBlank { formatCompactId(c.hash) },
                                role = MaiTextRole.Body,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (c.source.isNotBlank()) {
                                MaiText(
                                    text = "来源：${c.source}",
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

            if (canExecute) {
                if (confirmExecuteMode) {
                    MaiBanner(
                        title = "请确认执行",
                        message = "将按上述 ${plan.operations.size} 项操作更新记忆并联动 ${plan.cascade.relationsTotal} 条关系，执行后支持回滚。",
                        status = MaiStatus.Warning,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MaiButton(
                            text = "再看看",
                            onClick = { confirmExecuteMode = false },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        MaiButton(
                            text = if (busy) "执行中…" else "确认生效",
                            onClick = {
                                confirmExecuteMode = false
                                onExecute()
                            },
                            enabled = !busy,
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    MaiButton(
                        text =
                            if (busy) {
                                "执行中…"
                            } else if (statusLower == "failed") {
                                "重新执行此计划"
                            } else {
                                "确认执行此计划"
                            },
                        onClick = { confirmExecuteMode = true },
                        enabled = !busy,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (canRollback) {
                MaiTextField(
                    value = rollbackReason,
                    onValueChange = { rollbackReason = it },
                    label = "回滚原因（可选）",
                    modifier = Modifier.fillMaxWidth(),
                )
                MaiButton(
                    text = if (busy) "回滚中…" else "回滚此修正计划",
                    onClick = { onRollback(rollbackReason) },
                    enabled = !busy,
                    style = MaiButtonStyle.Danger,
                    size = MaiButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/** 修正计划历史筛选浮层（状态 + 范围，带重置）。 */
@Composable
internal fun MemoryCorrectionFilterSheet(
    visible: Boolean,
    statusFilter: String,
    scopeFilter: String,
    onSelectStatus: (String) -> Unit,
    onSelectScope: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasActive = statusFilter.isNotBlank() || scopeFilter.isNotBlank()
    val statusOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部状态"),
                MaiChoiceOption("awaiting_confirmation", "待确认"),
                MaiChoiceOption("executed", "已执行"),
                MaiChoiceOption("failed", "失败"),
                MaiChoiceOption("rolled_back", "已回滚"),
            )
        }
    val scopeOptions =
        remember {
            listOf(
                MaiChoiceOption("", "全部范围"),
                MaiChoiceOption("memory", "记忆内容"),
                MaiChoiceOption("person_profile", "人物画像"),
            )
        }
    MaiEditorSheet(
        visible = visible,
        title = "筛选修正计划",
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
                            onSelectScope("")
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
                title = "计划状态",
                options = statusOptions,
                selectedId = statusFilter,
                onSelect = onSelectStatus,
                stateKey = "mem_corr_status_f",
                modified = statusFilter.isNotBlank(),
            )
            MemoryCollapsibleChoiceSelector(
                title = "修正范围",
                options = scopeOptions,
                selectedId = scopeFilter,
                onSelect = onSelectScope,
                stateKey = "mem_corr_scope_f",
                modified = scopeFilter.isNotBlank(),
            )
        }
    }
}

/**
 * 状态维护工作台：
 * 顶部分段切换「关系维护」与「回收站」，顶部搜索抽屉按关键词查关系；
 * 点选任意关系打开清晰的单目标维护浮层（强化 / 限时保护 / 永久记住 / 冻结 / 遗忘），彻底移除平铺 9 按钮与手输哈希表单。
 */
@Composable
internal fun MemoryMaintenanceScreen(
    state: MemoryGovernanceUiState,
    searchDrawerExpanded: Boolean,
    onUpdate: ((MemoryGovernanceUiState) -> MemoryGovernanceUiState) -> Unit,
    onQueryStatus: () -> Unit,
    onRunAction: (action: String, explicitTarget: String?) -> Unit,
    onToggleRecycleV5: (Boolean) -> Unit,
) {
    var editingRelation by remember { mutableStateOf<MemoryLifecycleItem?>(null) }
    val isRefreshing = state.lifecycleContent is ContentState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("0", "关系维护"),
                    MaiSegmentedOption("1", "回收站（${state.recycleItems.size}）"),
                ),
            selectedId = state.maintenanceTab.toString(),
            onSelect = { id -> onUpdate { it.copy(maintenanceTab = id.toIntOrNull() ?: 0) } },
            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = 6.dp),
        )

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
                    value = state.maintenanceTarget,
                    onValueChange = { v -> onUpdate { it.copy(maintenanceTarget = v) } },
                    placeholder = "输入关系关键词或编号查找…",
                    onSubmit = onQueryStatus,
                    modifier = Modifier.weight(1f),
                )
                MaiButton(
                    text = "查找",
                    onClick = onQueryStatus,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
            }
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onQueryStatus,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            if (state.maintenanceTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val content = state.lifecycleContent) {
                        is ContentState.Loading -> {
                            item(key = "lc_loading") { MaiLoadingState(description = "正在加载关系生命周期状态…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "lc_failed") { MemoryErrorState(error = content.error, onRetry = onQueryStatus) }
                        }

                        is ContentState.Empty -> {
                            item(key = "lc_empty") {
                                MaiEmptyState(title = "暂无生命周期数据", description = "请稍后刷新重试。")
                            }
                        }

                        is ContentState.Content -> {
                            val ov = content.value
                            item(key = "lc_metrics") {
                                MaiScreenMetricRow(
                                    metrics =
                                        listOf(
                                            MaiScreenMetric("活跃", ov.activeCount.toString(), MaiTextTone.SuccessText),
                                            MaiScreenMetric("失活", ov.inactiveCount.toString(), MaiTextTone.WarningText),
                                            MaiScreenMetric("受保护", (ov.pinnedCount + ov.tempProtectedCount).toString()),
                                            MaiScreenMetric("回收站", ov.deletedCount.toString(), MaiTextTone.Secondary),
                                        ),
                                )
                            }
                            item(key = "lc_policy_hint") {
                                MaiText(
                                    text =
                                        "遗忘半衰期 ${ov.halfLifeHours} 小时 · 清理阈值 ${ov.pruneThreshold} · 轻触下方关系执行维护操作",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (ov.items.isEmpty()) {
                                item(key = "lc_no_items") {
                                    MaiEmptyState(
                                        title = if (state.maintenanceTarget.isBlank()) "未指定查找关键词" else "未找到匹配关系",
                                        description = "点击右上角搜索图标输入人物、主题或关系词，即可定位对应关系并执行强化、保护或冻结。",
                                    )
                                }
                            } else {
                                items(ov.items, key = { it.hash }) { item ->
                                    val score = item.retentionScore ?: item.retentionStrength ?: 0.0
                                    MaiCard(
                                        modifier = Modifier.fillMaxWidth().clickable { editingRelation = item },
                                        contentPadding = PaddingValues(14.dp),
                                        contentSpacing = 6.dp,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(
                                                text = "${item.subject} —[${item.predicate}]→ ${item.objectName}",
                                                role = MaiTextRole.Subtitle,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            MaiTag(text = formatRecordStatusLabel(item.state), tone = MaiTagTone.Accent)
                                        }
                                        val tags =
                                            buildList {
                                                add("保留分 ${"%.2f".format(score)}")
                                                if (item.isPinned) add("永久记住")
                                                if (item.tempProtected) add("限时保护")
                                                add("强化 ${item.reinforcementCount} 次")
                                            }
                                        MaiText(
                                            text = tags.joinToString(" · "),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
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
                    item(key = "recycle_mode") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = if (state.recycleUseV5) "当前查看：V5 生命周期回收站" else "当前查看：常规回收站",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = if (state.recycleUseV5) "切到常规回收站" else "切到 V5 回收站",
                                onClick = { onToggleRecycleV5(!state.recycleUseV5) },
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                    val q = state.maintenanceTarget.trim().lowercase()
                    val filteredRecycle =
                        state.recycleItems.filter { item ->
                            q.isEmpty() ||
                                item.subject.lowercase().contains(q) ||
                                item.predicate.lowercase().contains(q) ||
                                item.objectName.lowercase().contains(q) ||
                                item.hash.lowercase().contains(q)
                        }
                    if (filteredRecycle.isEmpty()) {
                        item(key = "recycle_empty") {
                            MaiEmptyState(title = "回收站为空", description = "当前没有可恢复的已删除或冻结关系。")
                        }
                    } else {
                        items(filteredRecycle, key = { "recycle_${it.hash}" }) { item ->
                            MaiCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        MaiText(
                                            text = "${item.subject} —[${item.predicate}]→ ${item.objectName}",
                                            role = MaiTextRole.Body,
                                        )
                                        MaiText(
                                            text = "移入于 ${formatMemoryTime(
                                                item.deletedAtMillis,
                                            )} · 强度 ${"%.2f".format(item.retentionStrength)}",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                    MaiButton(
                                        text = "恢复",
                                        onClick = { onRunAction(if (state.recycleUseV5) "v5_restore" else "restore", item.hash) },
                                        enabled = !state.maintenanceBusy,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRelation?.let { target ->
        var selectedAction by remember(target.hash) { mutableStateOf("v5_reinforce") }
        val actionOptions =
            remember {
                listOf(
                    Triple("v5_reinforce", "强化记忆", "提高保留强度，延长自然遗忘周期"),
                    Triple("remember_forever", "永久记住", "置顶保护，不会被遗忘机制自动衰减或清理"),
                    Triple("protect", "限时保护", "在指定小时数内免受衰减与清理"),
                    Triple("weaken", "弱化记忆", "降低保留强度，让该关系逐步淡化"),
                    Triple("freeze", "冻结并移出活跃图谱", "移入回收站暂停召回，可随时从回收站恢复"),
                    Triple("forget", "遗忘删除", "按 V5 生命周期移入遗忘回收站"),
                )
            }
        MaiEditorSheet(
            visible = true,
            title = "维护关系状态",
            onDismiss = { editingRelation = null },
            confirmLabel = if (state.maintenanceBusy) "执行中…" else "执行维护",
            confirmEnabled = !state.maintenanceBusy,
            onConfirm = {
                onRunAction(selectedAction, target.hash)
                editingRelation = null
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiCard(
                    contentPadding = PaddingValues(12.dp),
                    contentSpacing = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiText(
                        text = "${target.subject} —[${target.predicate}]→ ${target.objectName}",
                        role = MaiTextRole.Subtitle,
                    )
                    MaiText(
                        text = "当前状态：${formatRecordStatusLabel(target.state)} · 编号 ${formatCompactId(target.hash)}",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    actionOptions.forEach { (key, title, desc) ->
                        MaiChoiceCard(
                            option = MaiChoiceOption(id = key, label = title, description = desc),
                            selected = selectedAction == key,
                            onClick = { selectedAction = key },
                        )
                    }
                }

                if (selectedAction == "protect") {
                    MaiTextField(
                        value = state.maintenanceProtectHours,
                        onValueChange = { v -> onUpdate { it.copy(maintenanceProtectHours = v) } },
                        label = "保护小时数（留空表示永久保护）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (selectedAction == "v5_reinforce" || selectedAction == "weaken") {
                    MaiTextField(
                        value = state.maintenanceStrength,
                        onValueChange = { v -> onUpdate { it.copy(maintenanceStrength = v) } },
                        label = "强度系数（默认 1.0）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                MaiTextField(
                    value = state.maintenanceReason,
                    onValueChange = { v -> onUpdate { it.copy(maintenanceReason = v) } },
                    label = "操作原因（可选，写入审计日志）",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun formatCorrectionAction(raw: String): String =
    when (raw.lowercase()) {
        "supersede", "mark_superseded" -> "标记失效"
        "ingest", "ingest_text", "store" -> "写入新记忆"
        "refresh_profile", "refresh_person_profile" -> "刷新人物画像"
        "delete" -> "删除"
        "update" -> "更新"
        else -> raw.ifBlank { "执行操作" }
    }

private fun formatCascadeActionLabel(raw: String): String =
    when (raw.lowercase()) {
        "mark_inactive" -> "关系失效"
        "mark_stale_evidence" -> "旧证据"
        "skipped_protected" -> "受保护跳过"
        else -> raw.ifBlank { "联动影响" }
    }
