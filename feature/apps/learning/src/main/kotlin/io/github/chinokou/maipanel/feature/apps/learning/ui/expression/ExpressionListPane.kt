package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.core.ui.reorder.MaiSwipeRevealCard
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorBuildState
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningSelectionTopBar
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis

/**
 * 查看表达方式三级页：顶栏无常驻筛选条、无摘要条，顶部空间专供搜索抽屉与多选栏使用。
 */
@Composable
internal fun ExpressionListPane(
    state: ExpressionUiState,
    searchDrawerExpanded: Boolean,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleStar: (ExpressionItem) -> Unit,
    onEditItem: (ExpressionItem) -> Unit,
    onDeleteItem: (ExpressionItem) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAllPage: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchApprove: () -> Unit,
    onBatchDelete: () -> Unit,
    onGoToPage: (Int) -> Unit,
    onSelectPageSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var swipedItemId by remember { mutableStateOf<Long?>(null) }
    val allPageSelected =
        remember(state.items, state.selectedIds) {
            state.items.isNotEmpty() && state.items.all { it.id in state.selectedIds }
        }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶栏搜索图标触发的单行搜索抽屉
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            MaiInlineSearchField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = stringResource(R.string.learning_exp_search_hint),
            )
        }

        // 顶部多选上下文栏（仅多选态展开）
        LearningSelectionTopBar(
            visible = state.selectionMode,
            selectedCount = state.selectedIds.size,
            allPageSelected = allPageSelected,
            onToggleSelectAllPage = {
                if (allPageSelected) onClearSelection() else onSelectAllPage()
            },
            onExitSelection = onClearSelection,
        ) {
            MaiButton(
                text = "精选",
                onClick = onBatchApprove,
                enabled = !state.busyAction && state.selectedIds.isNotEmpty(),
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Small,
            )
            MaiButton(
                text = stringResource(R.string.learning_action_delete),
                onClick = onBatchDelete,
                enabled = !state.busyAction && state.selectedIds.isNotEmpty(),
                style = MaiButtonStyle.Danger,
                size = MaiButtonSize.Small,
            )
        }

        MaiPullToRefresh(
            isRefreshing = state.loading && state.items.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val vb = state.vectorBuildProgress
                if (vb.state == ExpressionVectorBuildState.Pending || vb.state == ExpressionVectorBuildState.Running) {
                    item(key = "vector_progress") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MaiInlineFeedbackStrip(
                                text = "表达向量索引正在补建：${vb.completed}/${vb.total}（${vb.percent.toInt()}%）",
                                status = MaiStatus.Info,
                                useStatusLed = true,
                            )
                            MaiProgress(progress = (vb.percent / 100.0).toFloat().coerceIn(0f, 1f))
                        }
                    }
                }

                when {
                    state.loading && state.items.isEmpty() -> {
                        item(key = "loading") {
                            MaiLoadingState(description = "正在加载表达方式…")
                        }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item(key = "error") {
                            MaiErrorState(
                                title = "表达列表加载失败",
                                description = state.errorMessage,
                                onRetry = onRefresh,
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        item(key = "empty") {
                            MaiEmptyState(
                                title = "暂无符合条件的表达方式",
                                description = "可点击右上角筛选条件，或添加新表达方式。",
                            )
                        }
                    }

                    else -> {
                        items(state.items, key = { item -> item.id }) { item ->
                            val isSelected = item.id in state.selectedIds
                            MaiSwipeRevealCard(
                                revealed = swipedItemId == item.id && !state.selectionMode,
                                onRevealChange = { open -> swipedItemId = if (open) item.id else null },
                                actionWidth = 56.dp,
                                enabled = !state.selectionMode,
                                actions = { canTrigger ->
                                    Box(
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MaiIconButton(
                                            icon = MaiIcons.Action.delete,
                                            contentDescription = stringResource(R.string.learning_action_delete),
                                            onClick = {
                                                if (canTrigger) {
                                                    swipedItemId = null
                                                    onDeleteItem(item)
                                                }
                                            },
                                            style = MaiButtonStyle.Danger,
                                            size = MaiButtonSize.Small,
                                        )
                                    }
                                },
                            ) { _, _, swipeModifier ->
                                ExpressionCompactCard(
                                    item = item,
                                    selectionMode = state.selectionMode,
                                    selected = isSelected,
                                    onClick = {
                                        if (state.selectionMode) {
                                            onToggleSelect(item.id)
                                        } else {
                                            onEditItem(item)
                                        }
                                    },
                                    onLongClick = { onToggleSelect(item.id) },
                                    onToggleCurate = { onToggleStar(item) },
                                    modifier = swipeModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.total > 0) {
            MaiPaginationBar(
                page = state.page,
                totalPages = state.totalPages,
                onGoToPage = onGoToPage,
                totalItems = state.total,
                pageSize = state.pageSize,
                pageSizeOptions = listOf(20, 50, 100),
                onSelectPageSize = onSelectPageSize,
            )
        }
    }
}

@Composable
private fun ExpressionCompactCard(
    item: ExpressionItem,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCurate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent =
        expressionBrowseAccentColor(
            selected = selected,
            isUserCurated = item.isUserCurated,
        )
    val scopeName =
        if (item.isGlobal) {
            stringResource(R.string.learning_scope_global)
        } else {
            item.chatName.ifBlank { item.chatId }
        }
    val timeText = formatShortEpochMillis(item.lastActiveEpochMillis ?: item.createdEpochMillis)

    ExpressionRecordCard(
        situation = item.situation,
        style = item.style,
        metaLeft = scopeName,
        metaRight = timeText,
        accentColor = accent,
        metaLeftTone = if (item.isGlobal) MaiTextTone.InfoText else MaiTextTone.Secondary,
        titleTone = if (selected) MaiTextTone.AccentText else MaiTextTone.Content,
        onClick = onClick,
        onLongClick = onLongClick,
        leading =
            if (selectionMode) {
                {
                    MaiCheckbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                        contentDescription = "选择表达 ${item.id}",
                        compactSize = true,
                    )
                }
            } else {
                null
            },
        statusBadge = {
            ExpressionCurateToggle(
                curated = item.isUserCurated,
                onToggle = onToggleCurate,
                enabled = !selectionMode,
            )
        },
        modifier = modifier,
    )
}
