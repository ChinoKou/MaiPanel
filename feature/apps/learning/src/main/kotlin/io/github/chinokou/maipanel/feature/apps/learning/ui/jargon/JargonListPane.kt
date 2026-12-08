package io.github.chinokou.maipanel.feature.apps.learning.ui.jargon

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCreatorKind
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningSelectionTopBar
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatServerTimeText

/** 黑话二级浏览页：筛选收敛至顶栏弹窗，顶部空间专供搜索抽屉与多选栏。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun JargonListPane(
    state: JargonUiState,
    searchDrawerExpanded: Boolean,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onEditItem: (JargonItem) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAllPage: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchMarkJargon: (Boolean) -> Unit,
    onBatchDelete: () -> Unit,
    onGoToPage: (Int) -> Unit,
    onSelectPageSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val allPageSelected =
        remember(state.items, state.selectedIds) {
            state.items.isNotEmpty() && state.items.all { it.id in state.selectedIds }
        }
    val selectedGroupSessionIdSet =
        remember(state.scopeMode, state.selectedGroup) {
            if (state.scopeMode == LearningScopeMode.Group) {
                state.selectedGroup
                    ?.sessionIds
                    ?.toSet()
                    .orEmpty()
            } else {
                emptySet()
            }
        }
    val selectedChatName = state.selectedChat?.chatName

    LaunchedEffect(
        state.page,
        state.scopeMode,
        state.globalOnly,
        state.selectedSessionId,
        state.selectedGroupIndex,
        state.statusFilter,
        state.completeFilter,
        state.sortBy,
        state.searchQuery,
    ) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            MaiInlineSearchField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = stringResource(R.string.learning_jargon_search_hint),
            )
        }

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
                text = "黑话",
                onClick = { onBatchMarkJargon(true) },
                enabled = !state.busyAction && state.selectedIds.isNotEmpty(),
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Small,
            )
            MaiButton(
                text = "非黑话",
                onClick = { onBatchMarkJargon(false) },
                enabled = !state.busyAction && state.selectedIds.isNotEmpty(),
                style = MaiButtonStyle.Secondary,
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
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.errorMessage != null && state.items.isNotEmpty()) {
                    item(key = "inline_error") {
                        MaiInlineFeedbackStrip(
                            text = state.errorMessage,
                            status = MaiStatus.Danger,
                            actionLabel = "重试",
                            onAction = onRefresh,
                        )
                    }
                }
                when {
                    state.loading && state.items.isEmpty() -> {
                        item(key = "loading") { MaiLoadingState(description = "正在加载黑话词条…") }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item(key = "error") {
                            MaiErrorState(
                                title = "黑话列表加载失败",
                                description = state.errorMessage,
                                onRetry = onRefresh,
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        item(key = "empty") {
                            MaiEmptyState(
                                title = "暂无符合条件的黑话",
                                description = "可切换分类或范围，或新增黑话词条。",
                            )
                        }
                    }

                    else -> {
                        items(state.items, key = { it.id }) { item ->
                            val selected = item.id in state.selectedIds
                            val chatLabel =
                                formatJargonChatScopeLabel(
                                    item = item,
                                    scopeMode = state.scopeMode,
                                    selectedSessionId = state.selectedSessionId,
                                    selectedChatName = selectedChatName,
                                    selectedGroupSessionIds = selectedGroupSessionIdSet,
                                )
                            JargonCompactCard(
                                item = item,
                                chatLabel = chatLabel,
                                selectionMode = state.selectionMode,
                                selected = selected,
                                onClick = {
                                    if (state.selectionMode) {
                                        onToggleSelect(item.id)
                                    } else {
                                        onEditItem(item)
                                    }
                                },
                                onLongClick = { onToggleSelect(item.id) },
                            )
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

/** 按当前浏览范围生成黑话卡片左下角的归属聊天文案，优先将命中筛选的聊天流置顶展示。 */
internal fun formatJargonChatScopeLabel(
    item: JargonItem,
    scopeMode: LearningScopeMode,
    selectedSessionId: String?,
    selectedChatName: String?,
    selectedGroupSessionIds: Set<String>,
): String {
    if (item.isGlobal) return "全局"
    val totalCount = maxOf(item.chatNames.size, item.sessionIds.size, if (item.chatName.isNotBlank()) 1 else 0)
    when (scopeMode) {
        LearningScopeMode.Chat -> {
            if (!selectedSessionId.isNullOrBlank()) {
                val matchedIdx = item.sessionIds.indexOf(selectedSessionId)
                val matchedName =
                    item.chatNames
                        .getOrNull(matchedIdx)
                        ?.takeIf(String::isNotBlank)
                        ?: selectedChatName?.takeIf(String::isNotBlank)
                if (matchedName != null) {
                    return if (totalCount > 1) {
                        "$matchedName 及另 ${totalCount - 1} 个聊天"
                    } else {
                        matchedName
                    }
                }
            }
        }

        LearningScopeMode.Group -> {
            if (selectedGroupSessionIds.isNotEmpty()) {
                val matchedIdx = item.sessionIds.indexOfFirst { it in selectedGroupSessionIds }
                val matchedName = item.chatNames.getOrNull(matchedIdx)?.takeIf(String::isNotBlank)
                if (matchedName != null) {
                    return if (totalCount > 1) {
                        "$matchedName 等 $totalCount 个"
                    } else {
                        matchedName
                    }
                }
            }
        }

        LearningScopeMode.All -> {}
    }
    return when {
        item.chatNames.size > 1 -> "${item.chatNames.first()} 等 ${item.chatNames.size} 个"
        item.chatNames.size == 1 -> item.chatNames.first()
        item.chatName.isNotBlank() -> item.chatName
        else -> "未归属"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JargonCompactCard(
    item: JargonItem,
    chatLabel: String,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val accent =
        when {
            selected -> MaiColor.accent
            item.isJargon -> MaiColor.success
            else -> MaiColor.border
        }

    val (statusText, statusTone) =
        if (item.isJargon) {
            "有效黑话" to MaiTagTone.Status(MaiStatus.Success)
        } else {
            "非黑话" to MaiTagTone.Neutral
        }

    MaiCard(
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        contentSpacing = 4.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selectionMode) {
                MaiCheckbox(
                    checked = selected,
                    onCheckedChange = { onClick() },
                    contentDescription = "选择黑话 ${item.content}",
                    compactSize = true,
                )
            }
            MaiText(
                text = item.content,
                role = MaiTextRole.Subtitle,
                tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MaiText(
                text = "×${item.count}",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            MaiTag(text = statusText, tone = statusTone)
        }

        if (item.meaning.isNotBlank()) {
            MaiText(
                text = item.meaning,
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val metaLeft =
            buildList {
                add(chatLabel)
                if (item.creator == JargonCreatorKind.Manual) add("手动")
                if (item.isComplete) add("已推断")
            }.joinToString(" · ")
        val ts = formatServerTimeText(item.updatedTimestamp.ifBlank { item.createdTimestamp })

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaiText(
                text = metaLeft,
                role = MaiTextRole.Caption,
                tone = if (item.isGlobal) MaiTextTone.InfoText else MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (ts.isNotBlank()) {
                MaiText(
                    text = ts,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
        }
    }
}
