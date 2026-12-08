package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionReviewLogsUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis

/**
 * AI 审核记录三级页：默认展示全部记录，收起态仅展示唯一状态徽标与统一三层卡片，
 * 点击卡片展开查看 AI 审核理由并在未通过记录中提供明确的「改为人工通过」标准按钮。
 */
@Composable
internal fun ExpressionReviewLogsScreen(
    state: ExpressionReviewLogsUiState,
    chatTargets: List<ExpressionChatInfo>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onFilterChange: (passed: Boolean?, chatId: String?) -> Unit,
    onRescue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterSheetOpen by remember { mutableStateOf(false) }
    var expandedRecordIds by remember { mutableStateOf(emptySet<String>()) }

    val hasActiveFilter = state.passedFilter != null || !state.chatIdFilter.isNullOrBlank()

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_exp_review_logs),
                onBack = onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.filter,
                        contentDescription = stringResource(R.string.learning_exp_logs_filter_title),
                        tint = if (hasActiveFilter) MaiColor.accent else null,
                        onClick = { filterSheetOpen = true },
                    )
                    MaiRefreshIconButton(
                        refreshing = state.loading,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.learning_action_refresh),
                    )
                },
            )
        },
    ) { innerPadding ->
        MaiPullToRefresh(
            isRefreshing = state.loading && state.items.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            when {
                state.loading && state.items.isEmpty() -> {
                    MaiLoadingState(description = "正在加载 AI 审核记录…")
                }

                state.errorMessage != null && state.items.isEmpty() -> {
                    MaiErrorState(
                        title = "审核记录加载失败",
                        description = state.errorMessage,
                        onRetry = onRefresh,
                    )
                }

                state.items.isEmpty() -> {
                    MaiEmptyState(
                        title = "暂无 AI 审核记录",
                        description = "可点击右上角筛选切换状态或聊天范围。",
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(state.items, key = { it.id }) { record ->
                            val processing = record.id in state.rescuingIds
                            val canManualApprove = !record.passed && !record.rescued
                            val hasDetails =
                                record.reason.isNotBlank() ||
                                    !record.error.isNullOrBlank() ||
                                    canManualApprove ||
                                    (record.rescued && record.rescuedExpressionId != null)
                            val isExpanded = record.id in expandedRecordIds
                            val cardAccent =
                                when {
                                    record.rescued -> MaiColor.success
                                    record.passed -> MaiColor.info
                                    else -> MaiColor.danger
                                }

                            ExpressionRecordCard(
                                situation = record.situation,
                                style = record.style,
                                metaLeft = record.chatName.ifBlank { record.sessionId },
                                metaRight = formatShortEpochMillis(record.createdEpochMillis),
                                accentColor = cardAccent,
                                expandable = hasDetails,
                                expanded = isExpanded && hasDetails,
                                onClick =
                                    if (hasDetails) {
                                        {
                                            expandedRecordIds =
                                                if (isExpanded) {
                                                    expandedRecordIds - record.id
                                                } else {
                                                    expandedRecordIds + record.id
                                                }
                                        }
                                    } else {
                                        null
                                    },
                                statusBadge = {
                                    when {
                                        record.rescued -> {
                                            MaiTag(
                                                text = stringResource(R.string.learning_exp_logs_rescued),
                                                tone = MaiTagTone.Status(MaiStatus.Success),
                                            )
                                        }

                                        record.passed -> {
                                            MaiTag(
                                                text = "AI 通过",
                                                tone = MaiTagTone.Status(MaiStatus.Info),
                                            )
                                        }

                                        else -> {
                                            MaiTag(
                                                text = "未通过",
                                                tone = MaiTagTone.Status(MaiStatus.Danger),
                                            )
                                        }
                                    }
                                },
                                expandableContent =
                                    if (hasDetails) {
                                        {
                                            if (record.reason.isNotBlank()) {
                                                MaiText(
                                                    text = "审核理由：${record.reason}",
                                                    role = MaiTextRole.Caption,
                                                    tone = MaiTextTone.Secondary,
                                                )
                                            }
                                            if (!record.error.isNullOrBlank()) {
                                                MaiText(
                                                    text = "异常说明：${record.error}",
                                                    role = MaiTextRole.Caption,
                                                    tone = MaiTextTone.DangerText,
                                                )
                                            }
                                            if (record.rescued && record.rescuedExpressionId != null) {
                                                MaiText(
                                                    text = "已加入表达库并设为人工精选（#${record.rescuedExpressionId}）",
                                                    role = MaiTextRole.Caption,
                                                    tone = MaiTextTone.SuccessText,
                                                )
                                            }
                                            if (canManualApprove) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    MaiText(
                                                        text = "被拦截内容未入库，可手动加入并精选",
                                                        role = MaiTextRole.Caption,
                                                        tone = MaiTextTone.Secondary,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    MaiButton(
                                                        text =
                                                            if (processing) {
                                                                "处理中…"
                                                            } else {
                                                                stringResource(R.string.learning_exp_logs_rescue)
                                                            },
                                                        onClick = { onRescue(record.id) },
                                                        enabled = !processing,
                                                        style = MaiButtonStyle.Primary,
                                                        size = MaiButtonSize.Small,
                                                        icon = MaiIcons.Status.success,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                            )
                        }
                    }
                }
            }
        }
    }

    ExpressionReviewLogsFilterSheet(
        visible = filterSheetOpen,
        passedFilter = state.passedFilter,
        chatIdFilter = state.chatIdFilter,
        chatTargets = chatTargets,
        onDismiss = { filterSheetOpen = false },
        onFilterChange = onFilterChange,
    )
}

/** AI 审核记录筛选弹窗（审核结果 + 默认折叠聊天流筛选）。 */
@Composable
private fun ExpressionReviewLogsFilterSheet(
    visible: Boolean,
    passedFilter: Boolean?,
    chatIdFilter: String?,
    chatTargets: List<ExpressionChatInfo>,
    onDismiss: () -> Unit,
    onFilterChange: (passed: Boolean?, chatId: String?) -> Unit,
) {
    val hasActiveFilter = passedFilter != null || !chatIdFilter.isNullOrBlank()
    val chatFilterOptions =
        remember(chatTargets) {
            listOf(MaiChoiceOption(id = "", label = "全部聊天")) +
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
        title = stringResource(R.string.learning_exp_logs_filter_title),
        onDismiss = onDismiss,
        headerActions =
            if (hasActiveFilter) {
                {
                    MaiButton(
                        text = "重置",
                        onClick = { onFilterChange(null, null) },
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
                title = "审核结果",
                accentColor = MaiColor.accent,
                contentSpacing = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiChoiceCard(
                    option = MaiChoiceOption(id = "all", label = "全部", description = "展示全部 AI 审核记录"),
                    selected = passedFilter == null,
                    onClick = { onFilterChange(null, chatIdFilter) },
                )
                MaiChoiceCard(
                    option = MaiChoiceOption(id = "rejected", label = "未通过", description = "被 AI 拦截未入库，展开后可改为人工通过"),
                    selected = passedFilter == false,
                    onClick = { onFilterChange(false, chatIdFilter) },
                )
                MaiChoiceCard(
                    option = MaiChoiceOption(id = "passed", label = "已通过", description = "通过 AI 审核并写入表达库的记录"),
                    selected = passedFilter == true,
                    onClick = { onFilterChange(true, chatIdFilter) },
                )
            }

            if (chatTargets.isNotEmpty()) {
                MaiCard(
                    title = "聊天范围",
                    accentColor = MaiColor.accent,
                    contentSpacing = MaiSpacing.inline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CollapsibleChoiceSelector(
                        title = "按聊天筛选",
                        options = chatFilterOptions,
                        selectedId = chatIdFilter.orEmpty(),
                        onSelect = { id -> onFilterChange(passedFilter, id.takeIf(String::isNotBlank)) },
                        stateKey = "exp_review_logs_sheet_chat_filter",
                        searchable = true,
                        modified = !chatIdFilter.isNullOrBlank(),
                        showChatIcon = true,
                    )
                }
            }
        }
    }
}
