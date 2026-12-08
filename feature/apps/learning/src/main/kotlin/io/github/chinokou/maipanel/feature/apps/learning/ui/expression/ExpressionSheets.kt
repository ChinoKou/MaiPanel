package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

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
import androidx.compose.ui.Alignment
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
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
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionEditorUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportDialogState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningExportPhase

/**
 * 表达方式筛选与范围弹窗（参照麦麦日志分组卡片 + 推理过程默认折叠聊天流选择器）。
 */
@Composable
internal fun ExpressionFilterSheet(
    visible: Boolean,
    state: ExpressionUiState,
    onDismiss: () -> Unit,
    onSelectScope: (LearningScopeMode, String?, Int?) -> Unit,
    onReviewFilterChange: (ExpressionReviewFilter) -> Unit,
    onSortChange: (ExpressionSortBy) -> Unit,
    onIncludeLegacyChange: (Boolean) -> Unit,
    onResetAllFilters: () -> Unit,
    onClearSelectedChat: () -> Unit,
) {
    val hasActiveFilters =
        state.scopeMode != LearningScopeMode.All ||
            state.reviewFilter != ExpressionReviewFilter.All ||
            state.sortBy != ExpressionSortBy.Time ||
            !state.includeLegacy

    val scopeSummary =
        remember(state.scopeMode, state.selectedChatId, state.selectedGroupIndex, state.chats, state.groups) {
            when (state.scopeMode) {
                LearningScopeMode.All -> "全部范围（共 ${state.stats.total} 条）"
                LearningScopeMode.Chat -> state.selectedChat?.chatName ?: state.selectedChatId.orEmpty().ifBlank { "指定聊天" }
                LearningScopeMode.Group -> state.selectedGroup?.name?.ifBlank { "共享组" } ?: "共享组"
            }
        }

    var scopeExpanded by rememberSaveable(visible) { mutableStateOf(false) }
    var scopeTab by remember(visible, state.scopeMode) {
        mutableStateOf(if (state.scopeMode == LearningScopeMode.Group) "group" else "chat")
    }
    var scopeQuery by remember(visible, scopeExpanded) { mutableStateOf("") }

    val reviewOptions =
        remember(state.reviewStats.unchecked) {
            listOf(
                MaiChoiceOption(id = ExpressionReviewFilter.All.name, label = "全部表达方式"),
                MaiChoiceOption(id = ExpressionReviewFilter.UserChecked.name, label = "仅人工精选"),
                MaiChoiceOption(
                    id = ExpressionReviewFilter.Unchecked.name,
                    label = "未人工精选（含 AI 通过）",
                    badge =
                        state.reviewStats.unchecked
                            .takeIf { it > 0 }
                            ?.toString(),
                ),
            )
        }
    val sortOptions =
        remember {
            listOf(
                MaiChoiceOption(id = ExpressionSortBy.Time.name, label = "最近活跃"),
                MaiChoiceOption(id = ExpressionSortBy.TimeAsc.name, label = "最早活跃"),
                MaiChoiceOption(id = ExpressionSortBy.Created.name, label = "最新创建"),
                MaiChoiceOption(id = ExpressionSortBy.CreatedAsc.name, label = "最早创建"),
            )
        }

    MaiEditorSheet(
        visible = visible,
        title = stringResource(R.string.learning_exp_filter_sheet_title),
        onDismiss = onDismiss,
        headerActions =
            if (hasActiveFilters) {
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
            // 分组卡 1：浏览范围（默认折叠，展开后支持搜索与限高滚动）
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
                    stateKey = "exp_filter_scope_panel",
                    leading = {
                        MaiIcon(
                            ref = MaiIcons.Domain.chat,
                            contentDescription = null,
                            tint = if (state.scopeMode != LearningScopeMode.All) MaiColor.accentText else MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingSummary = {
                        if (state.scopeMode != LearningScopeMode.All) {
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
                    MaiChoiceCard(
                        option =
                            MaiChoiceOption(
                                id = "all",
                                label = stringResource(R.string.learning_scope_all),
                                description = "全部可见聊天与全局记录",
                                badge = "${state.stats.total}",
                            ),
                        selected = state.scopeMode == LearningScopeMode.All,
                        onClick = {
                            onSelectScope(LearningScopeMode.All, null, null)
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
                                            it.chatId.contains(q, ignoreCase = true)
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
                                        .heightIn(max = 240.dp)
                                        .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                filteredChats.forEach { chat ->
                                    val statusHint =
                                        buildString {
                                            append(if (chat.enableLearning) "学习开" else "学习关")
                                            append(" · ")
                                            append(if (chat.useExpression) "使用开" else "使用关")
                                            if (chat.isLegacy) append(" · 旧格式")
                                        }
                                    MaiChoiceCard(
                                        option =
                                            MaiChoiceOption(
                                                id = chat.chatId,
                                                label = chat.chatName,
                                                description = statusHint,
                                                badge = chat.expressionCount?.toString(),
                                            ),
                                        selected = state.scopeMode == LearningScopeMode.Chat && state.selectedChatId == chat.chatId,
                                        onClick = {
                                            onSelectScope(LearningScopeMode.Chat, chat.chatId, null)
                                            scopeExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        if (state.groups.isEmpty()) {
                            MaiText(
                                text = "未配置表达共享组",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        } else {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                state.groups.forEach { group ->
                                    val desc =
                                        if (group.isGlobal) {
                                            "全局共享范围"
                                        } else {
                                            "包含 ${group.members.size} 个聊天成员"
                                        }
                                    MaiChoiceCard(
                                        option =
                                            MaiChoiceOption(
                                                id = "g-${group.index}",
                                                label = group.name.ifBlank { "共享组 #${group.index + 1}" },
                                                description = desc,
                                                badge = "${group.chatIds.size}",
                                            ),
                                        selected = state.scopeMode == LearningScopeMode.Group && state.selectedGroupIndex == group.index,
                                        onClick = {
                                            onSelectScope(LearningScopeMode.Group, null, group.index)
                                            scopeExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.scopeMode == LearningScopeMode.Chat && state.selectedChatId != null) {
                    MaiButton(
                        text = stringResource(R.string.learning_exp_clear_chat),
                        onClick = {
                            onDismiss()
                            onClearSelectedChat()
                        },
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                        icon = MaiIcons.Action.delete,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 分组卡 2：审核状态、排序与旧数据选项
            MaiCard(
                title = "筛选与排序",
                accentColor = MaiColor.accent,
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CollapsibleChoiceSelector(
                    title = "审核状态",
                    options = reviewOptions,
                    selectedId = state.reviewFilter.name,
                    onSelect = { id -> onReviewFilterChange(ExpressionReviewFilter.valueOf(id)) },
                    stateKey = "exp_filter_review",
                    modified = state.reviewFilter != ExpressionReviewFilter.All,
                )
                CollapsibleChoiceSelector(
                    title = "排序方式",
                    options = sortOptions,
                    selectedId = state.sortBy.name,
                    onSelect = { id -> onSortChange(ExpressionSortBy.valueOf(id)) },
                    stateKey = "exp_filter_sort",
                    modified = state.sortBy != ExpressionSortBy.Time,
                )
                MaiSettingSwitch(
                    title = stringResource(R.string.learning_exp_include_legacy),
                    checked = state.includeLegacy,
                    onCheckedChange = onIncludeLegacyChange,
                )
            }
        }
    }
}

/**
 * 弹窗式新建 / 编辑表达方式表单（聊天流选择默认折叠，避免长列表占满界面）。
 */
@Composable
internal fun ExpressionEditorSheet(
    visible: Boolean,
    state: ExpressionEditorUiState,
    chatTargets: List<ExpressionChatInfo>,
    onDismiss: () -> Unit,
    onUpdateDraft: (isGlobal: Boolean, chatId: String, situation: String, style: String, checked: Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val chatOptions =
        remember(chatTargets) {
            chatTargets.map { target ->
                MaiChoiceOption(
                    id = target.chatId,
                    label = target.chatName,
                    description =
                        listOfNotNull(
                            target.platform.takeIf(String::isNotBlank),
                            if (target.isGroup) "群聊" else "私聊",
                        ).joinToString(" · "),
                )
            }
        }

    MaiEditorSheet(
        visible = visible,
        title =
            if (state.isEditMode) {
                stringResource(R.string.learning_exp_editor_edit)
            } else {
                stringResource(R.string.learning_exp_editor_new)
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
                MaiLoadingState(description = "正在加载表达详情…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }

            MaiCard(
                title = "归属范围",
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!state.isEditMode) {
                    MaiSettingSwitch(
                        title = "全局表达方式（所有聊天可见）",
                        checked = state.isGlobal,
                        onCheckedChange = { global ->
                            onUpdateDraft(global, state.chatId, state.situation, state.style, state.checked)
                        },
                    )
                } else if (state.isGlobal) {
                    MaiInlineFeedbackStrip(
                        text = "当前为全局表达方式",
                        status = MaiStatus.Info,
                    )
                }

                if (!state.isGlobal) {
                    CollapsibleChoiceSelector(
                        title = "归属聊天流",
                        options = chatOptions,
                        selectedId = state.chatId,
                        onSelect = { chatId ->
                            onUpdateDraft(false, chatId, state.situation, state.style, state.checked)
                        },
                        stateKey = "exp_editor_chat_target",
                        searchable = true,
                        emptyText = "暂无可选聊天目标，可开启全局表达",
                        modified = state.chatId.isNotBlank(),
                        showChatIcon = true,
                    )
                }
            }

            MaiCard(
                title = "表达内容",
                contentSpacing = MaiSpacing.field,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiTextField(
                    value = state.situation,
                    onValueChange = { onUpdateDraft(state.isGlobal, state.chatId, it, state.style, state.checked) },
                    label = "使用情境",
                    placeholder = "例如：朋友发来好消息或聊起趣事时…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    minLines = 2,
                    maxLines = 4,
                )

                MaiTextField(
                    value = state.style,
                    onValueChange = { onUpdateDraft(state.isGlobal, state.chatId, state.situation, it, state.checked) },
                    label = "表达风格",
                    placeholder = "例如：语气轻快简洁，带一点调侃…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    minLines = 2,
                    maxLines = 5,
                )

                if (state.isEditMode) {
                    MaiSettingSwitch(
                        title = "设为人工精选",
                        subtitle = "开启标记为人工通过；关闭仅取消精选，不删除该表达",
                        checked = state.checked,
                        onCheckedChange = { checked ->
                            onUpdateDraft(state.isGlobal, state.chatId, state.situation, state.style, checked)
                        },
                    )
                }
            }
        }
    }
}

/**
 * 表达方式 JSON 导出对话框：配置、等待服务端打包（支持取消）、唤起保存与错误重试全程可视化可控。
 */
@Composable
internal fun ExpressionExportDialog(
    dialogState: LearningExportDialogState,
    state: ExpressionUiState,
    onDismiss: () -> Unit,
    onCancelExport: () -> Unit,
    onExport: (mode: String, chatId: String?, groupIndex: Int?) -> Unit,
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
    var chosenChatId by remember(dialogState.visible) {
        mutableStateOf(
            state.selectedChatId ?: state.chats
                .firstOrNull()
                ?.chatId
                .orEmpty(),
        )
    }
    var chosenGroupIndex by remember(dialogState.visible) {
        mutableStateOf(state.selectedGroupIndex ?: state.groups.firstOrNull()?.index ?: 0)
    }

    val chatOptions =
        remember(state.chats) {
            state.chats.map { chat ->
                MaiChoiceOption(
                    id = chat.chatId,
                    label = chat.chatName,
                    badge = chat.expressionCount?.toString(),
                )
            }
        }
    val groupOptions =
        remember(state.groups) {
            state.groups.map { group ->
                MaiChoiceOption(
                    id = group.index.toString(),
                    label = group.name.ifBlank { "共享组 #${group.index + 1}" },
                    badge = "${group.chatIds.size}",
                )
            }
        }
    val canStartExport = !dialogState.busy && (mode != "chat" || chosenChatId.isNotBlank())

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
                        MaiLoadingState(description = "正在从服务端拉取并打包表达方式 JSON…")
                        MaiText(
                            text = "数据较多时可能需要数秒，完成后会自动唤起系统保存位置选择。",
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
                        MaiChoiceCard(
                            option =
                                MaiChoiceOption(
                                    id = "all",
                                    label = "导出全部表达方式",
                                    description = "包含全部可见聊天与全局记录",
                                ),
                            selected = mode == "all",
                            onClick = { mode = "all" },
                        )
                        if (state.selectedIds.isNotEmpty()) {
                            MaiChoiceCard(
                                option =
                                    MaiChoiceOption(
                                        id = "selected",
                                        label = "导出当前已勾选（${state.selectedIds.size} 条）",
                                        description = "仅导出多选中的表达条目",
                                    ),
                                selected = mode == "selected",
                                onClick = { mode = "selected" },
                            )
                        }
                        if (state.chats.isNotEmpty()) {
                            MaiChoiceCard(
                                option =
                                    MaiChoiceOption(
                                        id = "chat",
                                        label = "按指定聊天导出",
                                        description = "仅导出所选聊天名下的表达记录",
                                    ),
                                selected = mode == "chat",
                                onClick = { mode = "chat" },
                            )
                            if (mode == "chat") {
                                CollapsibleChoiceSelector(
                                    title = "选择导出聊天",
                                    options = chatOptions,
                                    selectedId = chosenChatId,
                                    onSelect = { chosenChatId = it },
                                    stateKey = "exp_export_chat",
                                    searchable = true,
                                    modified = chosenChatId.isNotBlank(),
                                    showChatIcon = true,
                                )
                            }
                        }
                        if (state.groups.isNotEmpty()) {
                            MaiChoiceCard(
                                option =
                                    MaiChoiceOption(
                                        id = "group",
                                        label = "按共享组导出",
                                        description = "导出所选共享组内全部聊天的表达记录",
                                    ),
                                selected = mode == "group",
                                onClick = { mode = "group" },
                            )
                            if (mode == "group") {
                                CollapsibleChoiceSelector(
                                    title = "选择导出共享组",
                                    options = groupOptions,
                                    selectedId = chosenGroupIndex.toString(),
                                    onSelect = { id -> id.toIntOrNull()?.let { chosenGroupIndex = it } },
                                    stateKey = "exp_export_group",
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
                            chosenChatId.takeIf(String::isNotBlank),
                            if (mode == "group") chosenGroupIndex else null,
                        )
                    },
                    enabled = canStartExport,
                    style = MaiButtonStyle.Primary,
                )
            }
        },
    )
}
