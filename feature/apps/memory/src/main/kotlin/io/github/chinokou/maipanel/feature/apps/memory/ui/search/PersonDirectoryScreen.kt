package io.github.chinokou.maipanel.feature.apps.memory.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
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
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonPage
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonStats
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime

/**
 * 人物基础档案管理视图（全部联系人）。
 * 搜索收进顶栏搜索抽屉，认识状态与所属平台收进筛选弹窗，支持长按多选批量删除与直达人物画像。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PersonDirectoryScreen(
    search: String,
    searchDrawerExpanded: Boolean,
    listContent: ContentState<BasicPersonPage>,
    selectedPersonIds: Set<String>,
    editingPerson: BasicPersonItem?,
    saving: Boolean,
    onSearchChange: (String) -> Unit,
    onGoToPage: (Int) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onBatchDelete: () -> Unit,
    onOpenEdit: (BasicPersonItem) -> Unit,
    onDismissEdit: () -> Unit,
    onSavePerson: (personId: String, name: String, reason: String, nickname: String, memoryPoints: String, isKnown: Boolean) -> Unit,
    onDeletePerson: (BasicPersonItem) -> Unit,
    onOpenProfileDetail: (personId: String) -> Unit,
    onRetry: () -> Unit,
) {
    val selectionMode = selectedPersonIds.isNotEmpty()
    val isRefreshing = listContent is ContentState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        MaiUtilityDrawer(
            expanded = searchDrawerExpanded,
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
            contentSpacing = 6.dp,
        ) {
            MaiInlineSearchField(
                value = search,
                onValueChange = onSearchChange,
                placeholder = "搜索姓名、昵称或账号…",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRetry,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (selectionMode) {
                    item(key = "batch_bar") {
                        MaiCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            contentSpacing = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiText(text = "已选 ${selectedPersonIds.size} 人", role = MaiTextRole.Subtitle)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MaiButton(
                                        text = "取消",
                                        onClick = onClearSelection,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                    MaiButton(
                                        text = "批量删除",
                                        onClick = onBatchDelete,
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }

                when (listContent) {
                    is ContentState.Loading -> {
                        item(key = "loading") { MaiLoadingState(description = "正在加载全部联系人…") }
                    }

                    is ContentState.Failed -> {
                        item(key = "failed") { MemoryErrorState(error = listContent.error, onRetry = onRetry) }
                    }

                    is ContentState.Empty -> {
                        item(key = "empty") { MaiEmptyState(title = "暂无联系人档案", description = "基础人物表中暂无记录。") }
                    }

                    is ContentState.Content -> {
                        val pageData = listContent.value
                        if (pageData.items.isEmpty()) {
                            item(key = "empty_filtered") {
                                MaiEmptyState(title = "无匹配联系人", description = "点击右上角搜索或筛选调整查询条件。")
                            }
                        } else {
                            items(pageData.items, key = { it.personId }) { person ->
                                val checked = person.personId in selectedPersonIds
                                val displayName = person.personName.ifBlank { person.nickname.ifBlank { person.userId } }
                                MaiCard(
                                    accentColor = if (checked) MaiColor.danger else null,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    if (selectionMode) {
                                                        onToggleSelect(person.personId)
                                                    } else {
                                                        onOpenEdit(person)
                                                    }
                                                },
                                                onLongClick = { onToggleSelect(person.personId) },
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
                                                checked = checked,
                                                onCheckedChange = { onToggleSelect(person.personId) },
                                                contentDescription = "选择人物 $displayName",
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
                                                    text = displayName,
                                                    role = MaiTextRole.Subtitle,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (person.platform.isNotBlank()) {
                                                        MaiTag(text = person.platform, tone = MaiTagTone.Muted)
                                                    }
                                                    MaiTag(
                                                        text = if (person.isKnown) "已认识" else "未认识",
                                                        tone =
                                                            if (person.isKnown) {
                                                                MaiTagTone.Status(MaiStatus.Success)
                                                            } else {
                                                                MaiTagTone.Neutral
                                                            },
                                                    )
                                                }
                                            }
                                            MaiText(
                                                text =
                                                    "账号 ${person.userId} · 接触 ${person.knowTimes} 次 · 最近 ${formatMemoryTime(
                                                        person.lastKnowMillis,
                                                    )}",
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (!selectionMode) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    MaiText(
                                                        text = "轻触编辑档案 · 长按多选",
                                                        role = MaiTextRole.Caption,
                                                        tone = MaiTextTone.Secondary,
                                                    )
                                                    MaiButton(
                                                        text = "查看画像",
                                                        onClick = { onOpenProfileDetail(person.personId) },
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
                }
            }
        }

        val pageData = (listContent as? ContentState.Content)?.value
        if (pageData != null && pageData.total > pageData.pageSize) {
            val totalPages =
                ((pageData.total + pageData.pageSize - 1) / pageData.pageSize.coerceAtLeast(1)).coerceAtLeast(1)
            MaiPaginationBar(
                page = pageData.page.coerceAtLeast(1),
                totalPages = totalPages,
                onGoToPage = onGoToPage,
            )
        }
    }

    if (editingPerson != null) {
        var name by remember(editingPerson.personId) { mutableStateOf(editingPerson.personName) }
        var reason by remember(editingPerson.personId) { mutableStateOf(editingPerson.nameReason) }
        var nickname by remember(editingPerson.personId) { mutableStateOf(editingPerson.nickname) }
        var memoryPoints by remember(editingPerson.personId) { mutableStateOf(editingPerson.memoryPoints) }
        var isKnown by remember(editingPerson.personId) { mutableStateOf(editingPerson.isKnown) }
        MaiEditorSheet(
            visible = true,
            title = "编辑联系人档案",
            onDismiss = onDismissEdit,
            confirmLabel = if (saving) "保存中…" else "保存",
            onConfirm = { onSavePerson(editingPerson.personId, name, reason, nickname, memoryPoints, isKnown) },
            confirmEnabled = !saving,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MaiText(
                    text = "编号 ${formatCompactId(editingPerson.personId)} · ${editingPerson.platform} / ${editingPerson.userId}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiTextField(value = name, onValueChange = { name = it }, label = "人物称呼", modifier = Modifier.fillMaxWidth())
                MaiTextField(value = reason, onValueChange = { reason = it }, label = "命名依据", modifier = Modifier.fillMaxWidth())
                MaiTextField(value = nickname, onValueChange = { nickname = it }, label = "平台昵称", modifier = Modifier.fillMaxWidth())
                MaiTextField(
                    value = memoryPoints,
                    onValueChange = { memoryPoints = it },
                    label = "旧记忆要点",
                    modifier = Modifier.fillMaxWidth(),
                )
                MaiSettingSwitch(title = "已认识", checked = isKnown, onCheckedChange = { isKnown = it })
                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiButton(
                        text = "查看人物画像",
                        onClick = {
                            onDismissEdit()
                            onOpenProfileDetail(editingPerson.personId)
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "删除档案",
                        onClick = { onDeletePerson(editingPerson) },
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                    )
                }
            }
        }
    }
}

/** 全部联系人筛选浮层：将「认识状态」与「所属平台」分列为独立折叠下拉项。 */
@Composable
internal fun PersonDirectoryFilterSheet(
    visible: Boolean,
    stats: BasicPersonStats,
    knownFilter: Boolean?,
    platformFilter: String,
    onKnownFilterChange: (Boolean?) -> Unit,
    onPlatformFilterChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasActiveFilters = knownFilter != null || platformFilter.isNotBlank()
    val knownOptions =
        remember(stats.total, stats.known, stats.unknown) {
            listOf(
                MaiChoiceOption(id = "all", label = "全部状态", description = "共 ${stats.total} 位联系人"),
                MaiChoiceOption(id = "known", label = "已认识", description = "共 ${stats.known} 位"),
                MaiChoiceOption(id = "unknown", label = "未认识", description = "共 ${stats.unknown} 位"),
            )
        }
    val platformOptions =
        remember(stats.platforms) {
            listOf(MaiChoiceOption(id = "", label = "全部平台", description = "不限定消息平台")) +
                stats.platforms.entries
                    .sortedByDescending { it.value }
                    .map { (platform, count) ->
                        MaiChoiceOption(id = platform, label = platform, description = "$count 位联系人")
                    }
        }

    MaiEditorSheet(
        visible = visible,
        title = "筛选联系人",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MaiCard(
                title = "筛选条件",
                accentColor = MaiColor.accent,
                headerTrailing = {
                    if (hasActiveFilters) {
                        MaiButton(
                            text = "重置",
                            onClick = {
                                onKnownFilterChange(null)
                                onPlatformFilterChange("")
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
                    title = "认识状态",
                    options = knownOptions,
                    selectedId =
                        when (knownFilter) {
                            true -> "known"
                            false -> "unknown"
                            null -> "all"
                        },
                    onSelect = { id ->
                        onKnownFilterChange(
                            when (id) {
                                "known" -> true
                                "unknown" -> false
                                else -> null
                            },
                        )
                    },
                    stateKey = "mem_person_known_filter",
                    modified = knownFilter != null,
                )
                if (platformOptions.size > 1) {
                    MemoryCollapsibleChoiceSelector(
                        title = "所属平台",
                        options = platformOptions,
                        selectedId = platformFilter,
                        onSelect = onPlatformFilterChange,
                        stateKey = "mem_person_platform_filter",
                        modified = platformFilter.isNotBlank(),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
