package io.github.chinokou.maipanel.feature.apps.memory.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterChip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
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
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryAggregateHit
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordKind
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemorySearchUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.extractProfilePreviewText
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatScopeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.isNormalActiveStatus

/**
 * 二级专页：记忆检索（统一记录检索、语义聚合检索与对象事实账本）。
 * 搜索框收进顶栏搜索抽屉，模式切换与类型过滤统一收进筛选浮层，首屏直接展示记忆结果列表。
 */
@Composable
internal fun MemoryRecordsScreen(
    state: MemorySearchUiState,
    searchDrawerExpanded: Boolean,
    onQueryChange: (String) -> Unit,
    onSearchRecords: () -> Unit,
    onOpenRecordDetail: (recordType: String, recordId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing =
        if (state.aggregateMode) {
            state.aggregateContent is ContentState.Loading
        } else {
            state.recordsContent is ContentState.Loading
        }

    Column(modifier = modifier.fillMaxSize()) {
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
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = if (state.aggregateMode) "输入语义查询问题…" else "搜索文本段、实体、关系、事实或情景…",
                    onSubmit = onSearchRecords,
                    modifier = Modifier.weight(1f),
                )
                MaiButton(
                    text = "检索",
                    onClick = onSearchRecords,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
            }
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onSearchRecords,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.aggregateMode) {
                    when (val agg = state.aggregateContent) {
                        null -> {
                            item(key = "agg_idle") {
                                MaiEmptyState(
                                    title = "语义聚合检索已开启",
                                    description = "点击右上角搜索图标输入问题，将综合多路召回结果并生成摘要。",
                                )
                            }
                        }

                        is ContentState.Loading -> {
                            item(key = "agg_loading") { MaiLoadingState(description = "正在执行语义聚合检索…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "agg_failed") { MemoryErrorState(error = agg.error, onRetry = onSearchRecords) }
                        }

                        is ContentState.Empty -> {
                            item(key = "agg_empty") { MaiEmptyState(title = "未命中记忆", description = "请调整查询词或筛选条件后重试。") }
                        }

                        is ContentState.Content -> {
                            if (agg.value.summary.isNotBlank()) {
                                item(key = "agg_summary") {
                                    MaiCard(
                                        title = "聚合摘要",
                                        accentColor = MaiColor.accent,
                                        contentPadding = PaddingValues(14.dp),
                                        contentSpacing = 6.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        MaiText(text = agg.value.summary, role = MaiTextRole.Body)
                                    }
                                }
                            }
                            if (agg.value.hits.isEmpty()) {
                                item(key = "agg_no_hits") {
                                    MaiEmptyState(title = "无命中记录", description = "当前查询条件下没有匹配条目。")
                                }
                            } else {
                                items(
                                    agg.value.hits,
                                    key = { "${it.type}_${it.hash}_${it.episodeId}_${it.content.hashCode()}" },
                                ) { hit ->
                                    AggregateHitCard(
                                        hit = hit,
                                        onClick = {
                                            val id = hit.hash.ifBlank { hit.episodeId }
                                            val type = hit.type.ifBlank { "paragraph" }
                                            if (id.isNotBlank()) onOpenRecordDetail(type, id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (state.factLedgerItems.isNotEmpty()) {
                        item(key = "fact_ledger_header") {
                            MaiText(
                                text = "对象事实账本（${state.factLedgerItems.size}）",
                                role = MaiTextRole.Label,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                        items(state.factLedgerItems, key = { "ledger_${it.claimId}" }) { claim ->
                            MaiCard(
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 6.dp,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenRecordDetail("fact", claim.claimId) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiText(
                                        text = claim.factKey,
                                        role = MaiTextRole.Subtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!isNormalActiveStatus(claim.status)) {
                                        MaiTag(
                                            text = formatRecordStatusLabel(claim.status),
                                            tone = MaiTagTone.Status(MaiStatus.Warning),
                                        )
                                    }
                                }
                                MaiText(text = claim.valueText, role = MaiTextRole.Body, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                MaiText(
                                    text = "${formatScopeLabel(
                                        claim.scopeType,
                                        claim.scopeId,
                                    )} · 置信度 ${"%.0f%%".format(claim.confidence * 100)}",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                        }
                    }

                    when (val content = state.recordsContent) {
                        is ContentState.Loading -> {
                            item(key = "rec_loading") { MaiLoadingState(description = "正在检索记忆记录…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "rec_failed") { MemoryErrorState(error = content.error, onRetry = onSearchRecords) }
                        }

                        is ContentState.Empty -> {
                            item(key = "rec_empty") {
                                MaiEmptyState(title = "暂无记忆记录", description = "点击右上角筛选或搜索调整查询条件。")
                            }
                        }

                        is ContentState.Content -> {
                            if (content.value.items.isEmpty()) {
                                item(key = "rec_no_match") {
                                    MaiEmptyState(title = "未找到匹配记录", description = "尝试缩短关键词或调整筛选类型。")
                                }
                            } else {
                                items(content.value.items, key = { "${it.rawType}:${it.id}" }) { record ->
                                    MemoryRecordCard(
                                        item = record,
                                        onClick = { onOpenRecordDetail(record.rawType, record.id) },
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

/** 记忆检索筛选浮层（分组卡片 + 折叠下拉，与麦麦日志和麦麦学习浮层一致）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryRecordsFilterSheet(
    visible: Boolean,
    state: MemorySearchUiState,
    chatTargets: List<MemoryChatTargetOption>,
    onDismiss: () -> Unit,
    onSetAggregateMode: (Boolean) -> Unit,
    onToggleRecordType: (MemoryRecordKind) -> Unit,
    onIncludeInactiveChange: (Boolean) -> Unit,
    onAggregateFilterChange: (chatId: String, personId: String) -> Unit,
    onUpdateFactLedgerScope: (scopeId: String, scopeType: String) -> Unit,
    onLoadFactLedger: (scopeId: String, scopeType: String) -> Unit,
    onApplySearch: () -> Unit,
) {
    val modeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "records", label = "统一记录检索", description = "按关键词与类型筛选文本段、实体、关系、事实与情景"),
                MaiChoiceOption(id = "aggregate", label = "语义聚合检索", description = "多路语义召回并生成问题摘要"),
            )
        }
    val ledgerScopeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "person", label = "按人物查询"),
                MaiChoiceOption(id = "chat", label = "按聊天查询"),
            )
        }
    val chatSelectOptions =
        remember(chatTargets) {
            listOf(MaiChoiceOption(id = "", label = "全部聊天")) +
                chatTargets.map { chat ->
                    MaiChoiceOption(
                        id = chat.chatId,
                        label = chat.chatName.ifBlank { chat.chatId },
                    )
                }
        }
    val counts = (state.recordsContent as? ContentState.Content)?.value?.counts

    MaiEditorSheet(
        visible = visible,
        title = "检索模式与筛选",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MaiCard(
                title = "检索模式与条件",
                accentColor = MaiColor.accent,
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MemoryCollapsibleChoiceSelector(
                    title = "检索模式",
                    options = modeOptions,
                    selectedId = if (state.aggregateMode) "aggregate" else "records",
                    onSelect = { id ->
                        onSetAggregateMode(id == "aggregate")
                        onApplySearch()
                    },
                    stateKey = "mem_records_mode",
                    modified = state.aggregateMode,
                )

                if (state.aggregateMode) {
                    if (chatTargets.isNotEmpty()) {
                        MemoryCollapsibleChoiceSelector(
                            title = "限定聊天",
                            options = chatSelectOptions,
                            selectedId = state.aggregateChatId,
                            onSelect = { chatId ->
                                onAggregateFilterChange(chatId, state.aggregatePersonId)
                                onApplySearch()
                            },
                            stateKey = "mem_agg_chat_selector",
                            modified = state.aggregateChatId.isNotBlank(),
                        )
                    } else {
                        MaiTextField(
                            value = state.aggregateChatId,
                            onValueChange = { onAggregateFilterChange(it, state.aggregatePersonId) },
                            label = "限定聊天标识（可选）",
                            placeholder = "留空检索全部聊天",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MaiTextField(
                        value = state.aggregatePersonId,
                        onValueChange = { onAggregateFilterChange(state.aggregateChatId, it) },
                        label = "限定人物标识（可选）",
                        placeholder = "留空检索全部人物",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiButton(
                        text = "按当前条件聚合检索",
                        onClick = {
                            onApplySearch()
                            onDismiss()
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    MaiText(text = "记录类型（多选，留空为全部）", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val types =
                            listOf(
                                MemoryRecordKind.Paragraph to ("文本段" to (counts?.paragraph ?: 0)),
                                MemoryRecordKind.Entity to ("实体" to (counts?.entity ?: 0)),
                                MemoryRecordKind.Relation to ("关系" to (counts?.relation ?: 0)),
                                MemoryRecordKind.Fact to ("事实" to (counts?.fact ?: 0)),
                                MemoryRecordKind.Episode to ("情景" to (counts?.episode ?: 0)),
                            )
                        types.forEach { (kind, meta) ->
                            val (label, count) = meta
                            MaiFilterChip(
                                label = if (count > 0) "$label ($count)" else label,
                                selected = kind in state.selectedTypes,
                                onClick = {
                                    onToggleRecordType(kind)
                                    onApplySearch()
                                },
                            )
                        }
                    }
                    MaiSettingSwitch(
                        title = "包含已停用记录",
                        subtitle = "同时检索已撤回、已失效或被替代的历史条目",
                        checked = state.includeInactive,
                        onCheckedChange = { checked ->
                            onIncludeInactiveChange(checked)
                            onApplySearch()
                        },
                    )
                }
            }

            if (!state.aggregateMode) {
                MaiCard(
                    title = "对象事实账本",
                    accentColor = MaiColor.info,
                    contentPadding = PaddingValues(14.dp),
                    contentSpacing = 10.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MemoryCollapsibleChoiceSelector(
                        title = "查询维度",
                        options = ledgerScopeOptions,
                        selectedId = state.factLedgerScopeType,
                        onSelect = { type -> onUpdateFactLedgerScope("", type) },
                        stateKey = "mem_fact_ledger_scope",
                    )
                    if (state.factLedgerScopeType == "chat" && chatTargets.isNotEmpty()) {
                        MemoryCollapsibleChoiceSelector(
                            title = "选择聊天",
                            options = chatSelectOptions,
                            selectedId = state.factLedgerScopeId,
                            onSelect = { chatId -> onUpdateFactLedgerScope(chatId, "chat") },
                            stateKey = "mem_fact_ledger_chat_pick",
                            modified = state.factLedgerScopeId.isNotBlank(),
                        )
                    } else {
                        MaiTextField(
                            value = state.factLedgerScopeId,
                            onValueChange = { onUpdateFactLedgerScope(it, state.factLedgerScopeType) },
                            label = if (state.factLedgerScopeType == "chat") "聊天标识" else "人物标识",
                            placeholder = "输入后点击下方查询事实账本",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.factLedgerScopeId.isNotBlank() || state.factLedgerItems.isNotEmpty()) {
                            MaiButton(
                                text = "清空",
                                onClick = { onLoadFactLedger("", state.factLedgerScopeType) },
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        MaiButton(
                            text = if (state.factLedgerLoading) "查询中…" else "查询账本",
                            onClick = { onLoadFactLedger(state.factLedgerScopeId, state.factLedgerScopeType) },
                            enabled = state.factLedgerScopeId.isNotBlank() && !state.factLedgerLoading,
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * 二级专页：人物印象（合并 AI 人物画像与全部联系人名册）。
 * 顶部两段切换：「AI 画像」（默认）与「全部联系人」，统一查看麦麦对每个人的认知与基础身份资料。
 */
@Composable
internal fun MemoryProfilesScreen(
    state: MemorySearchUiState,
    searchDrawerExpanded: Boolean,
    personSearchDrawerExpanded: Boolean,
    onSelectMode: (Int) -> Unit,
    onUpdateProfileSearch: (keyword: String?, exactMode: Boolean?, platform: String?, userId: String?) -> Unit,
    onSearchProfiles: () -> Unit,
    onOpenProfileDetail: (personId: String) -> Unit,
    onPersonSearchChange: (String) -> Unit,
    onPersonPageChange: (Int) -> Unit,
    onToggleSelectPerson: (String) -> Unit,
    onClearSelectedPersons: () -> Unit,
    onBatchDeletePersons: () -> Unit,
    onOpenEditBasicPerson: (BasicPersonItem) -> Unit,
    onDismissEditBasicPerson: () -> Unit,
    onSaveBasicPerson: (
        personId: String,
        name: String,
        reason: String,
        nickname: String,
        memoryPoints: String,
        isKnown: Boolean,
    ) -> Unit,
    onDeleteBasicPerson: (BasicPersonItem) -> Unit,
    onRetryPersonDirectory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing = state.profilesContent is ContentState.Loading
    val directoryLabel =
        if (state.personStats.total > 0) {
            "全部联系人（${state.personStats.total}）"
        } else {
            "全部联系人"
        }

    Column(modifier = modifier.fillMaxSize()) {
        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("0", "AI 画像"),
                    MaiSegmentedOption("1", directoryLabel),
                ),
            selectedId = state.profilesMode.toString(),
            onSelect = { id -> onSelectMode(id.toIntOrNull() ?: 0) },
            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = 6.dp),
        )

        if (state.profilesMode == 1) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                PersonDirectoryScreen(
                    search = state.personSearch,
                    searchDrawerExpanded = personSearchDrawerExpanded,
                    listContent = state.personListContent,
                    selectedPersonIds = state.selectedPersonIds,
                    editingPerson = state.editingPerson,
                    saving = state.personSaving,
                    onSearchChange = onPersonSearchChange,
                    onGoToPage = onPersonPageChange,
                    onToggleSelect = onToggleSelectPerson,
                    onClearSelection = onClearSelectedPersons,
                    onBatchDelete = onBatchDeletePersons,
                    onOpenEdit = onOpenEditBasicPerson,
                    onDismissEdit = onDismissEditBasicPerson,
                    onSavePerson = onSaveBasicPerson,
                    onDeletePerson = onDeleteBasicPerson,
                    onOpenProfileDetail = onOpenProfileDetail,
                    onRetry = onRetryPersonDirectory,
                )
            }
        } else {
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
                        value = state.profileSearchKeyword,
                        onValueChange = { onUpdateProfileSearch(it, false, null, null) },
                        placeholder = "按人物名称、昵称或标识搜索…",
                        onSubmit = onSearchProfiles,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "搜索",
                        onClick = onSearchProfiles,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                    )
                }
            }

            MaiPullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = onSearchProfiles,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val content = state.profilesContent) {
                        is ContentState.Loading -> {
                            item(key = "prof_loading") { MaiLoadingState(description = "正在加载人物画像…") }
                        }

                        is ContentState.Failed -> {
                            item(key = "prof_failed") { MemoryErrorState(error = content.error, onRetry = onSearchProfiles) }
                        }

                        is ContentState.Empty -> {
                            item(key = "prof_empty") {
                                MaiEmptyState(title = "暂无人物画像", description = "当前尚未生成人物画像快照。")
                            }
                        }

                        is ContentState.Content -> {
                            if (content.value.isEmpty()) {
                                item(key = "prof_no_match") {
                                    MaiEmptyState(title = "未找到匹配人物画像", description = "请调整搜索词或切换到「全部联系人」查找。")
                                }
                            } else {
                                items(content.value, key = { it.personId }) { profile ->
                                    ProfileSummaryCard(
                                        profile = profile,
                                        onClick = { onOpenProfileDetail(profile.personId) },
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

/** 人物画像查询模式筛选浮层（支持精确平台 + 用户号查询）。 */
@Composable
internal fun MemoryProfilesFilterSheet(
    visible: Boolean,
    state: MemorySearchUiState,
    onDismiss: () -> Unit,
    onUpdateProfileSearch: (keyword: String?, exactMode: Boolean?, platform: String?, userId: String?) -> Unit,
    onSearchProfiles: () -> Unit,
) {
    val modeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "fuzzy", label = "模糊关键词", description = "按人物名称、昵称或群名片搜索"),
                MaiChoiceOption(id = "exact", label = "精确账号定位", description = "按平台名称与用户账号精准查找"),
            )
        }
    MaiEditorSheet(
        visible = visible,
        title = "人物画像筛选",
        onDismiss = onDismiss,
    ) {
        MaiCard(
            title = "查询方式",
            accentColor = MaiColor.accent,
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "查找模式",
                options = modeOptions,
                selectedId = if (state.profileSearchExactMode) "exact" else "fuzzy",
                onSelect = { id ->
                    val exact = id == "exact"
                    onUpdateProfileSearch(null, exact, null, null)
                    if (!exact) onSearchProfiles()
                },
                stateKey = "mem_profile_search_mode",
                modified = state.profileSearchExactMode,
            )
            if (state.profileSearchExactMode) {
                MaiTextField(
                    value = state.profileSearchPlatform,
                    onValueChange = { onUpdateProfileSearch(null, true, it, null) },
                    label = "平台（如 qq）",
                    modifier = Modifier.fillMaxWidth(),
                )
                MaiTextField(
                    value = state.profileSearchUserId,
                    onValueChange = { onUpdateProfileSearch(null, true, null, it) },
                    label = "用户账号",
                    modifier = Modifier.fillMaxWidth(),
                )
                MaiButton(
                    text = "定位该账号画像",
                    onClick = {
                        onSearchProfiles()
                        onDismiss()
                    },
                    enabled = state.profileSearchPlatform.isNotBlank() && state.profileSearchUserId.isNotBlank(),
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                MaiTextField(
                    value = state.profileSearchKeyword,
                    onValueChange = {
                        onUpdateProfileSearch(it, false, null, null)
                        onSearchProfiles()
                    },
                    label = "关键词",
                    placeholder = "人物名称、昵称或群名片",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun AggregateHitCard(
    hit: MemoryAggregateHit,
    onClick: () -> Unit,
) {
    MaiCard(
        contentPadding = PaddingValues(14.dp),
        contentSpacing = 6.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiTag(text = formatRecordTypeLabel(hit.type), tone = MaiTagTone.Accent)
            MaiText(
                text = "相关度 ${"%.0f%%".format((hit.score * 100.0).coerceIn(0.0, 100.0))}",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        if (hit.title.isNotBlank()) {
            MaiText(text = hit.title, role = MaiTextRole.Subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        MaiText(text = hit.content, role = MaiTextRole.Body, maxLines = 4, overflow = TextOverflow.Ellipsis)
        if (hit.source.isNotBlank()) {
            MaiText(
                text = hit.source,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun MemoryRecordCard(
    item: MemoryRecordItem,
    onClick: () -> Unit,
) {
    val typeTone =
        when (item.type) {
            MemoryRecordKind.Paragraph -> MaiTagTone.Neutral
            MemoryRecordKind.Entity -> MaiTagTone.Accent
            MemoryRecordKind.Relation -> MaiTagTone.Status(MaiStatus.Info)
            MemoryRecordKind.Fact -> MaiTagTone.Status(MaiStatus.Success)
            MemoryRecordKind.Episode -> MaiTagTone.Status(MaiStatus.Warning)
            MemoryRecordKind.Unknown -> MaiTagTone.Muted
        }
    MaiCard(
        contentPadding = PaddingValues(14.dp),
        contentSpacing = 6.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MaiTag(text = formatRecordTypeLabel(item.rawType.ifBlank { item.type.wireValue }), tone = typeTone)
                if (!isNormalActiveStatus(item.status)) {
                    MaiTag(
                        text = formatRecordStatusLabel(item.status),
                        tone = MaiTagTone.Status(MaiStatus.Warning),
                    )
                }
            }
            MaiText(
                text = formatMemoryTime(item.updatedAtMillis ?: item.createdAtMillis),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        val cleanTitle = item.title.trim()
        val cleanSummary = item.summary.trim()
        val summaryDuplicatesTitle = cleanTitle.isNotEmpty() && cleanSummary == cleanTitle
        if (cleanTitle.isNotBlank()) {
            MaiText(
                text = cleanTitle,
                role = if (summaryDuplicatesTitle) MaiTextRole.Body else MaiTextRole.Subtitle,
                maxLines = if (summaryDuplicatesTitle) 4 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (cleanSummary.isNotBlank() && !summaryDuplicatesTitle) {
            MaiText(text = cleanSummary, role = MaiTextRole.Body, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (item.sourceLabel.isNotBlank()) {
            MaiText(
                text = "来源：${item.sourceLabel}",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProfileSummaryCard(
    profile: MemoryProfileSummary,
    onClick: () -> Unit,
) {
    val displayTitle = profile.personName.ifBlank { profile.userNickname.ifBlank { "未命名人物" } }
    val distinctAliases =
        remember(displayTitle, profile.userNickname, profile.groupCardNames) {
            (listOf(profile.userNickname) + profile.groupCardNames)
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(displayTitle.trim(), ignoreCase = true) }
                .distinct()
                .joinToString(" · ")
        }
    val cleanPreview =
        remember(profile.profileText) {
            extractProfilePreviewText(profile.profileText)
        }

    MaiCard(
        contentPadding = PaddingValues(14.dp),
        contentSpacing = 6.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = displayTitle,
                role = MaiTextRole.Subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (profile.hasManualOverride) {
                    MaiTag(text = "人工覆写", tone = MaiTagTone.Status(MaiStatus.Info))
                }
                MaiTag(text = "v${profile.profileVersion}", tone = MaiTagTone.Muted)
            }
        }
        if (distinctAliases.isNotBlank()) {
            MaiText(
                text = "别名：$distinctAliases",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MaiText(
            text = cleanPreview.ifBlank { "暂无画像描述" },
            role = MaiTextRole.Body,
            tone = if (cleanPreview.isBlank()) MaiTextTone.Secondary else MaiTextTone.Content,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        MaiText(
            text = "更新于 ${formatMemoryTime(profile.updatedAtMillis)}",
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}
