package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MaiImageGalleryLightbox
import io.github.chinokou.maipanel.core.ui.media.MaiLightboxItem
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningSelectionTopBar
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis

/** 解析列表与网格中表情包的图片源：开启列表动图播放时对 GIF 与 WebP 直接拉取原图以保留动画帧。 */
internal fun resolveEmojiPreviewSource(
    item: EmojiItem,
    autoPlayAnimated: Boolean,
): MediaSource.SessionPath {
    val isAnimatedFormat = item.format.equals("gif", ignoreCase = true) || item.format.equals("webp", ignoreCase = true)
    val query = if (autoPlayAnimated && isAnimatedFormat) item.originalQuery else item.thumbnailQuery
    return MediaSource.SessionPath(path = item.thumbnailPath, query = query)
}

/** 三级查看表情包页：排版与筛选均收进顶栏筛选浮层，支持三列网格与详情列表以及 GIF / WebP 动图直接播放。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmojiLibraryPane(
    state: EmojiUiState,
    searchDrawerExpanded: Boolean,
    onColumnsChanged: (Int) -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenGalleryAt: (Int) -> Unit,
    onGalleryPageChanged: (Int) -> Unit,
    onCloseGallery: () -> Unit,
    onOpenDetail: (EmojiItem) -> Unit,
    onQuickRegister: (EmojiItem) -> Unit,
    onQuickBan: (EmojiItem) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAllPage: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchRegister: () -> Unit,
    onBatchBan: () -> Unit,
    onBatchDelete: () -> Unit,
    onGoToPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageLoader = LocalMaiImageLoader.current
    val cacheCapacity = (state.pageSize * 3).coerceAtLeast(36)
    SideEffect {
        imageLoader.configureVolatileBytesCache(maxEntries = cacheCapacity)
    }
    DisposableEffect(imageLoader) {
        onDispose {
            imageLoader.clearVolatileBytesCache()
        }
    }

    val windowClass = currentMaiWindowClass()
    val desiredColumns =
        when (state.viewLayout) {
            EmojiViewLayout.StandardGrid -> {
                when (windowClass.width) {
                    MaiWidthClass.Compact -> 3
                    MaiWidthClass.Medium -> 4
                    MaiWidthClass.Expanded -> 6
                }
            }

            EmojiViewLayout.DetailList -> {
                1
            }
        }
    LaunchedEffect(desiredColumns) {
        onColumnsChanged(desiredColumns)
    }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    LaunchedEffect(
        state.page,
        state.statusFilter,
        state.formatFilter,
        state.sortBy,
        state.sortOrder,
        state.searchQuery,
        state.viewLayout,
    ) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.scrollToItem(0)
        }
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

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
                placeholder = stringResource(R.string.learning_emoji_search_hint),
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
                text = stringResource(R.string.learning_emoji_register),
                onClick = onBatchRegister,
                enabled = !state.busyAction && state.selectedIds.isNotEmpty(),
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Small,
            )
            MaiButton(
                text = stringResource(R.string.learning_emoji_ban),
                onClick = onBatchBan,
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
            when {
                state.loading && state.items.isEmpty() -> {
                    MaiLoadingState(description = "正在加载表情包库…")
                }

                state.errorMessage != null && state.items.isEmpty() -> {
                    MaiErrorState(
                        title = "表情包加载失败",
                        description = state.errorMessage,
                        onRetry = onRefresh,
                    )
                }

                state.items.isEmpty() -> {
                    MaiEmptyState(
                        title = "当前条件下暂无表情包",
                        description = "可在右上角切换状态、格式筛选，或返回工作台上传本地表情包。",
                    )
                }

                state.viewLayout == EmojiViewLayout.DetailList -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.errorMessage != null) {
                            item(key = "emoji_list_inline_error") {
                                MaiInlineFeedbackStrip(
                                    text = state.errorMessage,
                                    status = MaiStatus.Danger,
                                    actionLabel = "重试",
                                    onAction = onRefresh,
                                )
                            }
                        }
                        itemsIndexed(state.items, key = { _, item -> item.id }) { index, emoji ->
                            val selected = emoji.id in state.selectedIds
                            EmojiDetailListRow(
                                item = emoji,
                                autoPlayAnimated = state.autoPlayAnimated,
                                selectionMode = state.selectionMode,
                                selected = selected,
                                onPreviewClick = { onOpenGalleryAt(index) },
                                onRowClick = {
                                    if (state.selectionMode) {
                                        onToggleSelect(emoji.id)
                                    } else {
                                        onOpenDetail(emoji)
                                    }
                                },
                                onLongClick = { onToggleSelect(emoji.id) },
                            )
                        }
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(desiredColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.errorMessage != null) {
                            item(key = "emoji_grid_inline_error", span = { GridItemSpan(maxLineSpan) }) {
                                MaiInlineFeedbackStrip(
                                    text = state.errorMessage,
                                    status = MaiStatus.Danger,
                                    actionLabel = "重试",
                                    onAction = onRefresh,
                                )
                            }
                        }
                        itemsIndexed(state.items, key = { _, item -> item.id }) { _, emoji ->
                            val selected = emoji.id in state.selectedIds
                            EmojiStandardGridTile(
                                item = emoji,
                                autoPlayAnimated = state.autoPlayAnimated,
                                selectionMode = state.selectionMode,
                                selected = selected,
                                onClick = {
                                    if (state.selectionMode) {
                                        onToggleSelect(emoji.id)
                                    } else {
                                        onOpenDetail(emoji)
                                    }
                                },
                                onLongClick = { onToggleSelect(emoji.id) },
                            )
                        }
                    }
                }
            }
        }

        if (state.total > 0L) {
            MaiPaginationBar(
                page = state.page,
                totalPages = state.totalPages,
                onGoToPage = onGoToPage,
                totalItems = state.total.toInt(),
            )
        }
    }

    // 相册全屏灯箱：从详情列表点击缩略图进入，支持左右滑切图、原图动图播放与存相册
    val viewerIndex = state.galleryViewerIndex
    if (viewerIndex != null && state.items.isNotEmpty()) {
        val lightboxItems =
            remember(state.items) {
                state.items.map { emoji ->
                    val ext = emoji.format.lowercase().ifBlank { "png" }
                    val mime =
                        when (ext) {
                            "gif" -> "image/gif"
                            "webp" -> "image/webp"
                            "jpg", "jpeg" -> "image/jpeg"
                            else -> "image/png"
                        }
                    val subtitle =
                        buildString {
                            if (emoji.emotions.isNotEmpty()) {
                                append(emoji.emotions.joinToString(" · "))
                                append(" · ")
                            }
                            append(ext.uppercase())
                            append(" · 使用 ${emoji.usageCount} 次")
                        }
                    MaiLightboxItem(
                        source = MediaSource.SessionPath(path = emoji.thumbnailPath, query = emoji.originalQuery),
                        previewSource = MediaSource.SessionPath(path = emoji.thumbnailPath, query = emoji.thumbnailQuery),
                        title = emoji.description.ifBlank { "表情包 #${emoji.id}" },
                        subtitle = subtitle,
                        suggestedFileName = "emoji_${emoji.id}_${emoji.emojiHash.take(8)}.$ext",
                        mimeType = mime,
                    )
                }
            }
        MaiImageGalleryLightbox(
            items = lightboxItems,
            initialIndex = viewerIndex,
            onDismiss = onCloseGallery,
            onPageChanged = onGalleryPageChanged,
            bottomActions = { idx, _ ->
                val activeEmoji = state.items.getOrNull(idx)
                if (activeEmoji != null) {
                    if (!activeEmoji.isRegistered) {
                        MaiButton(
                            text = stringResource(R.string.learning_emoji_register),
                            onClick = { onQuickRegister(activeEmoji) },
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                    } else if (!activeEmoji.isBanned) {
                        MaiButton(
                            text = stringResource(R.string.learning_emoji_ban),
                            onClick = { onQuickBan(activeEmoji) },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    MaiButton(
                        text = "编辑详情",
                        onClick = { onOpenDetail(activeEmoji) },
                        icon = MaiIcons.Action.edit,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        )
    }
}

/**
 * 三列网格卡片：完整呈现表情画布（动图直接播放）、清晰情绪标签胶囊与使用频次，点击弹出详情编辑。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmojiStandardGridTile(
    item: EmojiItem,
    autoPlayAnimated: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val imageSource = remember(item.id, item.format, autoPlayAnimated) { resolveEmojiPreviewSource(item, autoPlayAnimated) }
    val primaryLabel = item.emotions.firstOrNull() ?: item.description.ifBlank { "#${item.id}" }
    val extraTagCount = (item.emotions.size - 1).coerceAtLeast(0)
    val nonAdoptedStatusBadge: Pair<String, MaiTagTone>? =
        when (item.status) {
            EmojiItemStatus.Adopted -> null
            EmojiItemStatus.Known -> "认识" to MaiTagTone.Status(MaiStatus.Info)
            EmojiItemStatus.Unknown -> "不认识" to MaiTagTone.Status(MaiStatus.Warning)
            EmojiItemStatus.Discarded -> "丢弃" to MaiTagTone.Status(MaiStatus.Danger)
            EmojiItemStatus.Unrecognized -> "未知" to MaiTagTone.Neutral
        }

    MaiCard(
        contentPadding = PaddingValues(6.dp),
        contentSpacing = 6.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (selected) {
                        Modifier.border(1.5.dp, MaiColor.accent, MaiShape.card)
                    } else {
                        Modifier
                    },
                ).combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken),
            contentAlignment = Alignment.Center,
        ) {
            MaiMediaThumbnail(
                source = imageSource,
                contentDescription = item.description.ifBlank { "表情包 #${item.id}" },
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(3.dp),
            )
            if (selected) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaiColor.accent.copy(alpha = 0.16f)),
                )
            }
            if (selectionMode) {
                Box(modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                    MaiCheckbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                        contentDescription = "选择表情 ${item.id}",
                        compactSize = true,
                    )
                }
            }
            if (nonAdoptedStatusBadge != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp),
                ) {
                    MaiTag(text = nonAdoptedStatusBadge.first, tone = nonAdoptedStatusBadge.second)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MaiText(
                text = primaryLabel,
                role = MaiTextRole.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val metaLabel =
                    when {
                        extraTagCount > 0 -> "+$extraTagCount 标签"
                        item.emotions.isEmpty() -> "未标注"
                        else -> item.format.uppercase().ifBlank { "IMG" }
                    }
                val metaTone =
                    when {
                        extraTagCount > 0 -> MaiTextTone.AccentText
                        item.emotions.isEmpty() -> MaiTextTone.WarningText
                        else -> MaiTextTone.Secondary
                    }
                MaiText(
                    text = metaLabel,
                    role = MaiTextRole.Caption,
                    tone = metaTone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                MaiText(
                    text = "×${item.usageCount}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** 表情包详情列表行：左侧 64dp 动图预览可点开全屏画廊，右侧展示完整情绪标签、状态与使用频次。 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun EmojiDetailListRow(
    item: EmojiItem,
    autoPlayAnimated: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onPreviewClick: () -> Unit,
    onRowClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val imageSource = remember(item.id, item.format, autoPlayAnimated) { resolveEmojiPreviewSource(item, autoPlayAnimated) }
    val (statusLabel, statusTone) =
        when (item.status) {
            EmojiItemStatus.Adopted -> "据为己用" to MaiTagTone.Status(MaiStatus.Success)
            EmojiItemStatus.Known -> "认识" to MaiTagTone.Status(MaiStatus.Info)
            EmojiItemStatus.Unknown -> "不认识" to MaiTagTone.Status(MaiStatus.Warning)
            EmojiItemStatus.Discarded -> "丢弃" to MaiTagTone.Status(MaiStatus.Danger)
            EmojiItemStatus.Unrecognized -> "未知" to MaiTagTone.Neutral
        }

    MaiCard(
        accentColor = if (selected) MaiColor.accent else statusAccentColor(item.status),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onRowClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectionMode) {
                MaiCheckbox(
                    checked = selected,
                    onCheckedChange = { onRowClick() },
                    contentDescription = "选择表情 ${item.id}",
                    compactSize = true,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(64.dp)
                        .clip(MaiShape.field)
                        .background(MaiColor.surfaceSunken)
                        .clickable(role = Role.Button, onClick = onPreviewClick),
                contentAlignment = Alignment.Center,
            ) {
                MaiMediaThumbnail(
                    source = imageSource,
                    contentDescription = item.description.ifBlank { "表情包 #${item.id}" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiText(
                        text = item.description.ifBlank { "表情包 #${item.id}" },
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MaiTag(text = statusLabel, tone = statusTone)
                }
                if (item.emotions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item.emotions.take(3).forEach { tag ->
                            MaiTag(text = tag, tone = MaiTagTone.Accent)
                        }
                        if (item.emotions.size > 3) {
                            MaiTag(text = "+${item.emotions.size - 3}", tone = MaiTagTone.Neutral)
                        }
                    }
                }
                val meta =
                    buildString {
                        append(item.format.uppercase().ifBlank { "IMG" })
                        append(" · 使用 ${item.usageCount} 次")
                        val ts = formatShortEpochMillis(item.lastUsedEpochMillis ?: item.registerEpochMillis ?: item.recordEpochMillis)
                        if (ts.isNotBlank()) append(" · $ts")
                    }
                MaiText(
                    text = meta,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MaiIcon(
                ref = MaiIcons.Navigation.forward,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun statusAccentColor(status: EmojiItemStatus): Color =
    when (status) {
        EmojiItemStatus.Adopted -> MaiColor.success
        EmojiItemStatus.Known -> MaiColor.info
        EmojiItemStatus.Unknown -> MaiColor.warning
        EmojiItemStatus.Discarded -> MaiColor.danger
        EmojiItemStatus.Unrecognized -> MaiColor.border
    }
