package io.github.chinokou.maipanel.feature.apps.learning.ui.jargon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCompleteFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonEditorUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleMultiChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportDialogState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportPhase
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatServerTimeText

/** 黑话筛选与范围弹窗：支持浏览范围（全部 / 仅全局 / 按聊天 / 按共享组）、黑话判定、推断进度与排序方式的独立组合筛选。 */
@Composable
internal fun JargonFilterSheet(
    visible: Boolean,
    state: JargonUiState,
    onDismiss: () -> Unit,
    onSelectScope: (LearningScopeMode, String?, Int?, Boolean) -> Unit,
    onSelectStatus: (JargonStatusFilter) -> Unit,
    onSelectComplete: (JargonCompleteFilter) -> Unit,
    onSelectSort: (JargonSortBy) -> Unit,
    onResetAllFilters: () -> Unit,
) {
    val hasScopeFilter = state.scopeMode != LearningScopeMode.All || state.globalOnly
    val scopeSummary =
        remember(
            state.scopeMode,
            state.globalOnly,
            state.selectedSessionId,
            state.selectedGroupIndex,
            state.chats,
            state.groups,
            state.stats.total,
            state.stats.globalCount,
        ) {
            when {
                state.globalOnly -> {
                    "仅全局黑话（共 ${state.stats.globalCount} 条）"
                }

                state.scopeMode == LearningScopeMode.All -> {
                    "全部范围（共 ${state.stats.total} 条）"
                }

                state.scopeMode == LearningScopeMode.Chat -> {
                    state.selectedChat?.chatName ?: state.selectedSessionId.orEmpty().ifBlank { "指定聊天" }
                }

                else -> {
                    state.selectedGroup?.name?.ifBlank { "共享组" } ?: "共享组"
                }
            }
        }
    var scopeExpanded by rememberSaveable(visible) { mutableStateOf(false) }
    var scopeTab by remember(visible, state.scopeMode) {
        mutableStateOf(if (state.scopeMode == LearningScopeMode.Group) "group" else "chat")
    }
    var scopeQuery by remember(visible, scopeExpanded) { mutableStateOf("") }

    val statusOptions =
        remember {
            listOf(
                MaiChoiceOption(id = JargonStatusFilter.All.name, label = "全部词条"),
                MaiChoiceOption(
                    id = JargonStatusFilter.ConfirmedJargon.name,
                    label = "有效黑话",
                    description = "已确认且包含释义的黑话",
                ),
                MaiChoiceOption(
                    id = JargonStatusFilter.ConfirmedNotJargon.name,
                    label = "非黑话",
                    description = "已排除或暂无有效释义的词条",
                ),
                MaiChoiceOption(
                    id = JargonStatusFilter.ManualJargon.name,
                    label = "手动创建",
                    description = "人工手动新增的黑话词条",
                ),
            )
        }
    val completeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = JargonCompleteFilter.All.name, label = "全部进度"),
                MaiChoiceOption(id = JargonCompleteFilter.Complete.name, label = "已推断"),
                MaiChoiceOption(id = JargonCompleteFilter.Incomplete.name, label = "推断中"),
            )
        }
    val sortOptions =
        remember {
            listOf(
                MaiChoiceOption(id = JargonSortBy.Time.name, label = "最近更新"),
                MaiChoiceOption(id = JargonSortBy.TimeAsc.name, label = "最早更新"),
                MaiChoiceOption(id = JargonSortBy.Created.name, label = "最新创建"),
                MaiChoiceOption(id = JargonSortBy.CreatedAsc.name, label = "最早创建"),
            )
        }

    MaiEditorSheet(
        visible = visible,
        title = "黑话筛选与范围",
        onDismiss = onDismiss,
        headerActions =
            if (state.hasActiveFilters) {
                {
                    MaiButton(
                        text = "重置",
                        onClick = onResetAllFilters,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            } else {
                null
            },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiCard(
                title = "浏览范围",
                accentColor = MaiColor.accent,
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiExpandablePanel(
                    title = "当前范围",
                    subtitle = scopeSummary,
                    expanded = scopeExpanded,
                    onToggleExpanded = { scopeExpanded = !scopeExpanded },
                    stateKey = "jargon_filter_scope_panel",
                    leading = {
                        MaiIcon(
                            ref = MaiIcons.Domain.chat,
                            contentDescription = null,
                            tint = if (hasScopeFilter) MaiColor.accentText else MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingSummary = {
                        if (hasScopeFilter) {
                            MaiTag(text = "已筛选", tone = MaiTagTone.Accent)
                        } else if (state.chats.isNotEmpty()) {
                            MaiText(
                                text = "${state.chats.size} 聊天",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    },
                    contentPaddingTop = 4.dp,
                    contentSpacing = 6.dp,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiChoiceCard(
                            option =
                                MaiChoiceOption(
                                    id = "all",
                                    label = stringResource(R.string.learning_scope_all),
                                    description = "展示全部聊天与全局黑话（共 ${state.stats.total} 条）",
                                    badge = "${state.stats.total}",
                                ),
                            selected = state.scopeMode == LearningScopeMode.All && !state.globalOnly,
                            onClick = {
                                onSelectScope(LearningScopeMode.All, null, null, false)
                                scopeExpanded = false
                            },
                        )
                        MaiChoiceCard(
                            option =
                                MaiChoiceOption(
                                    id = "global_only",
                                    label = "仅全局黑话",
                                    description = "仅查看在所有聊天生效的全局黑话",
                                    badge = "${state.stats.globalCount}",
                                ),
                            selected = state.scopeMode == LearningScopeMode.All && state.globalOnly,
                            onClick = {
                                onSelectScope(LearningScopeMode.All, null, null, true)
                                scopeExpanded = false
                            },
                        )
                        MaiSegmentedBar(
                            options =
                                listOf(
                                    MaiSegmentedOption(id = "chat", label = stringResource(R.string.learning_scope_by_chat)),
                                    MaiSegmentedOption(id = "group", label = stringResource(R.string.learning_scope_by_group)),
                                ),
                            selectedId = scopeTab,
                            onSelect = { scopeTab = it },
                            compact = true,
                        )
                        if (scopeTab == "chat") {
                            if (state.chats.isEmpty()) {
                                MaiEmptyState(title = "暂无有黑话记录的聊天流", description = "聊天学习产生黑话后将在此显示。")
                            } else {
                                if (state.chats.size > 5) {
                                    MaiInlineSearchField(
                                        value = scopeQuery,
                                        onValueChange = { scopeQuery = it },
                                        placeholder = "搜索聊天名称或 ID…",
                                    )
                                }
                                val filteredChats =
                                    remember(state.chats, scopeQuery) {
                                        val q = scopeQuery.trim()
                                        if (q.isEmpty()) {
                                            state.chats
                                        } else {
                                            state.chats.filter {
                                                it.chatName.contains(q, ignoreCase = true) ||
                                                    it.sessionId.contains(q, ignoreCase = true)
                                            }
                                        }
                                    }
                                if (filteredChats.isEmpty()) {
                                    MaiText(
                                        text = "无匹配的聊天流",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                } else {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        filteredChats.forEach { chat ->
                                            MaiChoiceCard(
                                                option =
                                                    MaiChoiceOption(
                                                        id = chat.sessionId,
                                                        label = chat.chatName,
                                                        description =
                                                            listOfNotNull(
                                                                chat.platform.takeIf(String::isNotBlank),
                                                                if (chat.isGroup) "群聊" else "私聊",
                                                            ).joinToString(" · "),
                                                        badge = "${chat.jargonCount}",
                                                    ),
                                                selected =
                                                    state.scopeMode == LearningScopeMode.Chat &&
                                                        state.selectedSessionId == chat.sessionId,
                                                onClick = {
                                                    onSelectScope(LearningScopeMode.Chat, chat.sessionId, null, false)
                                                    scopeExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            if (state.groups.isEmpty()) {
                                MaiEmptyState(title = "未配置黑话共享组", description = "可在麦麦设置中配置共享分组。")
                            } else {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 220.dp)
                                            .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    state.groups.forEach { group ->
                                        MaiChoiceCard(
                                            option =
                                                MaiChoiceOption(
                                                    id = "jg-${group.index}",
                                                    label = group.name.ifBlank { "共享组 #${group.index + 1}" },
                                                    description =
                                                        if (group.isGlobal) {
                                                            "全局共享范围"
                                                        } else {
                                                            "包含 ${group.members.size} 个成员"
                                                        },
                                                    badge = "${group.sessionIds.size}",
                                                ),
                                            selected =
                                                state.scopeMode == LearningScopeMode.Group &&
                                                    state.selectedGroupIndex == group.index,
                                            onClick = {
                                                onSelectScope(LearningScopeMode.Group, null, group.index, false)
                                                scopeExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            MaiCard(
                title = "筛选与排序",
                accentColor = MaiColor.accent,
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CollapsibleChoiceSelector(
                    title = "黑话判定",
                    options = statusOptions,
                    selectedId = state.statusFilter.name,
                    onSelect = { id -> onSelectStatus(JargonStatusFilter.valueOf(id)) },
                    stateKey = "jargon_filter_status",
                    modified = state.statusFilter != JargonStatusFilter.All,
                )
                CollapsibleChoiceSelector(
                    title = "推断进度",
                    options = completeOptions,
                    selectedId = state.completeFilter.name,
                    onSelect = { id -> onSelectComplete(JargonCompleteFilter.valueOf(id)) },
                    stateKey = "jargon_filter_complete",
                    modified = state.completeFilter != JargonCompleteFilter.All,
                )
                CollapsibleChoiceSelector(
                    title = "排序方式",
                    options = sortOptions,
                    selectedId = state.sortBy.name,
                    onSelect = { id -> onSelectSort(JargonSortBy.valueOf(id)) },
                    stateKey = "jargon_filter_sort",
                    modified = state.sortBy != JargonSortBy.Time,
                )
            }
        }
    }
}

/** 弹窗式新建 / 编辑黑话表单：采用分组卡片与默认折叠的多选聊天流选择器。 */
@Composable
internal fun JargonEditorSheet(
    visible: Boolean,
    state: JargonEditorUiState,
    chatTargets: List<JargonChatInfo>,
    onDismiss: () -> Unit,
    onUpdateDraft: (content: String, meaning: String, isGlobal: Boolean, sessionIds: List<String>, isJargon: Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val chatOptions =
        remember(chatTargets) {
            chatTargets.map { target ->
                MaiChoiceOption(
                    id = target.sessionId,
                    label = target.chatName,
                    description =
                        listOfNotNull(
                            target.platform.takeIf(String::isNotBlank),
                            if (target.isGroup) "群聊" else "私聊",
                        ).joinToString(" · "),
                )
            }
        }
    val createdLabel = remember(state.createdTimestamp) { formatServerTimeText(state.createdTimestamp) }
    val updatedLabel = remember(state.updatedTimestamp) { formatServerTimeText(state.updatedTimestamp) }

    MaiEditorSheet(
        visible = visible,
        title =
            if (state.isEditMode) {
                stringResource(R.string.learning_jargon_editor_edit)
            } else {
                stringResource(R.string.learning_jargon_editor_new)
            },
        onDismiss = onDismiss,
        confirmLabel = if (state.saving) "保存中…" else stringResource(R.string.learning_action_save),
        confirmEnabled = !state.saving && !state.loadingDetail,
        dismissOnConfirm = false,
        onConfirm = onSave,
        headerActions =
            if (state.isEditMode && onDelete != null) {
                {
                    MaiButton(
                        text = stringResource(R.string.learning_action_delete),
                        onClick = onDelete,
                        enabled = !state.saving,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            } else {
                null
            },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (state.loadingDetail) {
                MaiLoadingState(description = "正在加载黑话详情…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }

            if (state.isEditMode) {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = "出现次数", value = state.count.toString()),
                            MaiScreenMetric(label = "推断状态", value = if (state.isComplete) "已完成" else "进行中"),
                        ),
                )
                val timeLine =
                    buildList {
                        if (createdLabel.isNotBlank()) add("创建 $createdLabel")
                        if (updatedLabel.isNotBlank()) add("更新 $updatedLabel")
                    }.joinToString(" · ")
                if (timeLine.isNotBlank()) {
                    MaiText(
                        text = timeLine,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }

            MaiCard(
                title = "归属范围",
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiSettingSwitch(
                    title = "全局黑话（所有聊天生效）",
                    checked = state.isGlobal,
                    onCheckedChange = { global ->
                        onUpdateDraft(state.content, state.meaning, global, state.selectedSessionIds, state.isJargon)
                    },
                )
                if (!state.isGlobal) {
                    CollapsibleMultiChoiceSelector(
                        title = "归属聊天流（可多选）",
                        options = chatOptions,
                        selectedIds = state.selectedSessionIds,
                        onSelectedIdsChange = { nextIds ->
                            onUpdateDraft(state.content, state.meaning, false, nextIds, state.isJargon)
                        },
                        stateKey = "jargon_editor_chat_targets",
                        searchable = true,
                        emptyText = "暂无可选聊天目标，可开启全局黑话",
                        showChatIcon = true,
                    )
                }
            }

            MaiCard(
                title = "黑话内容",
                contentSpacing = MaiSpacing.field,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiTextField(
                    value = state.content,
                    onValueChange = { onUpdateDraft(it, state.meaning, state.isGlobal, state.selectedSessionIds, state.isJargon) },
                    label = stringResource(R.string.learning_jargon_content_label),
                    placeholder = "输入黑话或缩写词条…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )

                MaiTextField(
                    value = state.meaning,
                    onValueChange = { onUpdateDraft(state.content, it, state.isGlobal, state.selectedSessionIds, state.isJargon) },
                    label = stringResource(R.string.learning_jargon_meaning_label),
                    placeholder = "解释这个黑话的具体含义与语境…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    minLines = 3,
                    maxLines = 8,
                )

                if (state.isEditMode) {
                    MaiSettingSwitch(
                        title = "标记为有效黑话",
                        subtitle = "开启后作为有效黑话参与对话理解",
                        checked = state.isJargon,
                        onCheckedChange = { checked ->
                            onUpdateDraft(state.content, state.meaning, state.isGlobal, state.selectedSessionIds, checked)
                        },
                    )
                }
            }
        }
    }
}

/** 黑话 JSON 导出对话框：配置、等待服务端打包（支持取消）、保存与报错重试全程可控。 */
@Composable
internal fun JargonExportDialog(
    dialogState: LearningExportDialogState,
    state: JargonUiState,
    onDismiss: () -> Unit,
    onCancelExport: () -> Unit,
    onExport: (mode: String, sessionId: String?, groupIndex: Int?, includeChatInfo: Boolean) -> Unit,
) {
    if (!dialogState.visible) return

    var mode by remember(dialogState.visible) {
        mutableStateOf(
            when {
                state.selectedIds.isNotEmpty() -> "selected"
                state.scopeMode == LearningScopeMode.Chat -> "chat"
                state.scopeMode == LearningScopeMode.Group -> "group"
                else -> "all"
            },
        )
    }
    var chosenSessionId by remember(dialogState.visible) {
        mutableStateOf(
            state.selectedSessionId ?: state.chats
                .firstOrNull()
                ?.sessionId
                .orEmpty(),
        )
    }
    var chosenGroupIndex by remember(dialogState.visible) {
        mutableStateOf(state.selectedGroupIndex ?: state.groups.firstOrNull()?.index ?: 0)
    }
    var includeChatInfo by remember(dialogState.visible) { mutableStateOf(true) }
    val canStartExport = !dialogState.busy && (mode != "chat" || chosenSessionId.isNotBlank())

    MaiDialogContent(
        title = stringResource(R.string.learning_action_export),
        onDismiss = {
            if (!dialogState.busy) {
                onDismiss()
            }
        },
        body = {
            when (dialogState.phase) {
                LearningExportPhase.Fetching -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiLoadingState(description = "正在从服务端拉取并打包黑话 JSON…")
                        MaiText(
                            text = "完成后会自动唤起系统保存位置选择。",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }

                LearningExportPhase.Saving -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiLoadingState(description = "正在写入本地 JSON 文件…")
                    }
                }

                LearningExportPhase.Configuring,
                LearningExportPhase.Error,
                -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        if (dialogState.phase == LearningExportPhase.Error && !dialogState.errorMessage.isNullOrBlank()) {
                            MaiInlineFeedbackStrip(
                                text = dialogState.errorMessage,
                                status = MaiStatus.Danger,
                            )
                        }
                        MaiSettingSwitch(
                            title = "导出时附带归属聊天信息",
                            checked = includeChatInfo,
                            onCheckedChange = { includeChatInfo = it },
                        )
                        MaiChoiceCard(
                            option = MaiChoiceOption(id = "all", label = "导出全部黑话", description = "全局与各聊天记录一起导出"),
                            selected = mode == "all",
                            onClick = { mode = "all" },
                        )
                        if (state.selectedIds.isNotEmpty()) {
                            MaiChoiceCard(
                                option = MaiChoiceOption(id = "selected", label = "导出已勾选（${state.selectedIds.size} 条）"),
                                selected = mode == "selected",
                                onClick = { mode = "selected" },
                            )
                        }
                        if (state.chats.isNotEmpty()) {
                            MaiChoiceCard(
                                option = MaiChoiceOption(id = "chat", label = "按指定聊天导出"),
                                selected = mode == "chat",
                                onClick = { mode = "chat" },
                            )
                            if (mode == "chat") {
                                val chatOptions =
                                    remember(state.chats) {
                                        state.chats.map { chat ->
                                            MaiChoiceOption(
                                                id = chat.sessionId,
                                                label = chat.chatName,
                                                badge = "${chat.jargonCount}",
                                            )
                                        }
                                    }
                                CollapsibleChoiceSelector(
                                    title = "选择导出聊天",
                                    options = chatOptions,
                                    selectedId = chosenSessionId,
                                    onSelect = { chosenSessionId = it },
                                    stateKey = "jargon_export_chat",
                                    searchable = true,
                                    modified = chosenSessionId.isNotBlank(),
                                    showChatIcon = true,
                                )
                            }
                        }
                        if (state.groups.isNotEmpty()) {
                            MaiChoiceCard(
                                option = MaiChoiceOption(id = "group", label = "按共享组导出"),
                                selected = mode == "group",
                                onClick = { mode = "group" },
                            )
                            if (mode == "group") {
                                val groupOptions =
                                    remember(state.groups) {
                                        state.groups.map { group ->
                                            MaiChoiceOption(
                                                id = group.index.toString(),
                                                label = group.name.ifBlank { "共享组 #${group.index + 1}" },
                                            )
                                        }
                                    }
                                CollapsibleChoiceSelector(
                                    title = "选择导出共享组",
                                    options = groupOptions,
                                    selectedId = chosenGroupIndex.toString(),
                                    onSelect = { id -> id.toIntOrNull()?.let { chosenGroupIndex = it } },
                                    stateKey = "jargon_export_group",
                                    modified = true,
                                )
                            }
                        }
                    }
                }
            }
        },
        buttons = {
            if (dialogState.phase == LearningExportPhase.Fetching) {
                MaiButton(
                    text = "取消导出",
                    onClick = onCancelExport,
                    style = MaiButtonStyle.Secondary,
                )
            } else if (dialogState.phase != LearningExportPhase.Saving) {
                MaiButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = MaiButtonStyle.Text,
                )
                MaiButton(
                    text = if (dialogState.phase == LearningExportPhase.Error) "重试导出" else "导出 JSON",
                    onClick = {
                        onExport(
                            mode,
                            chosenSessionId.takeIf(String::isNotBlank),
                            if (mode == "group") chosenGroupIndex else null,
                            includeChatInfo,
                        )
                    },
                    enabled = canStartExport,
                    style = MaiButtonStyle.Primary,
                )
            }
        },
    )
}
