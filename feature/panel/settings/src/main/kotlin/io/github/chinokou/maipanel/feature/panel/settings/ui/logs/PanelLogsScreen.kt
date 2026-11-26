package io.github.chinokou.maipanel.feature.panel.settings.ui.logs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsLayoutLimits
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToBottomMetrics
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig
import io.github.chinokou.maipanel.core.ui.log.MaiLogViewer
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.core.ui.template.MaiMonitorTemplate
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.core.ui.time.MaiTimeRangeField
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/** 面板运行日志查看路由入口。 */
@Composable
internal fun PanelLogsRoute(
    onBack: () -> Unit,
    onManageStorage: () -> Unit,
    viewModel: PanelLogsViewModel = hiltViewModel(),
) {
    val state: PanelLogsUiState by viewModel.state.collectAsStateWithLifecycle()

    PanelLogsScreen(
        state = state,
        onBack = onBack,
        onLoadOlder = viewModel::loadOlderEntries,
        onSearchQueryChange = viewModel::setSearchQuery,
        onSetMinLevel = viewModel::setMinLevel,
        onSetTimeRange = viewModel::setTimeRange,
        onResetFilters = viewModel::resetAllFilters,
        onUpdateWrapMode = viewModel::updateWrapMode,
        onUpdateFontSizeSp = viewModel::updateFontSizeSp,
        onUpdateLineSpacingDp = viewModel::updateLineSpacingDp,
        onResetTypography = viewModel::resetTypography,
        onSetAutoScroll = viewModel::setAutoScroll,
        onJumpToBottom = viewModel::jumpToBottom,
        onSelectEntryKey = viewModel::selectItemByKey,
        onClearSelectedDetail = viewModel::clearSelectedDetail,
        onManageStorage = onManageStorage,
    )
}

/** 复用日志示波屏交互的 MaiPanel 面板日志主页面。 */
@Composable
internal fun PanelLogsScreen(
    state: PanelLogsUiState,
    onBack: () -> Unit,
    onLoadOlder: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetMinLevel: (PanelLogsLevel) -> Unit,
    onSetTimeRange: (TimeRangeFilter) -> Unit,
    onResetFilters: () -> Unit,
    onUpdateWrapMode: (LogTextWrapMode) -> Unit,
    onUpdateFontSizeSp: (Int) -> Unit,
    onUpdateLineSpacingDp: (Int) -> Unit,
    onResetTypography: () -> Unit,
    onSetAutoScroll: (Boolean) -> Unit,
    onJumpToBottom: () -> Unit,
    onSelectEntryKey: (String) -> Unit,
    onClearSelectedDetail: () -> Unit,
    onManageStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowClass = currentMaiWindowClass()
    val listState = rememberLazyListState()
    val scrollMetrics by rememberScrollToBottomMetrics(listState = listState)

    var moreDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var filterSheetVisible by rememberSaveable { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var is2dUserScrolling by remember { mutableStateOf(false) }

    val effectiveDrawerExpanded: Boolean = moreDrawerExpanded || state.searchQuery.isNotBlank()
    val isFullBleedViewport: Boolean = windowClass.width != MaiWidthClass.Expanded

    LaunchedEffect(state.renderItems.size, state.autoScroll, state.scrollToBottomSignal) {
        if (state.autoScroll && state.renderItems.isNotEmpty()) {
            val targetIndex: Int = state.renderItems.lastIndex
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(state.olderPrependedNotice?.sequence) {
        val notice: OlderEntriesPrependedNotice = state.olderPrependedNotice ?: return@LaunchedEffect
        if (notice.addedVisibleCount > 0 && state.renderItems.isNotEmpty()) {
            val targetIndex: Int =
                (listState.firstVisibleItemIndex + notice.addedVisibleCount)
                    .coerceIn(0, state.renderItems.lastIndex)
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIndex, listState.firstVisibleItemScrollOffset)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    val currentAutoScroll by rememberUpdatedState(state.autoScroll)
    val currentItemCount by rememberUpdatedState(state.renderItems.size)
    val currentHasMoreOlder by rememberUpdatedState(state.hasMoreOlder)
    val currentLoadingOlder by rememberUpdatedState(state.loadingOlder)
    LaunchedEffect(listState) {
        snapshotFlow {
            (listState.isScrollInProgress || is2dUserScrolling) to scrollMetrics
        }.distinctUntilChanged()
            .collect { (userScrolling, metrics) ->
                if (userScrolling && !isProgrammaticScroll) {
                    if (currentAutoScroll && metrics.distanceItems > 1.2f) {
                        onSetAutoScroll(false)
                    } else if (!currentAutoScroll && metrics.isNearBottom && currentItemCount > 0) {
                        onSetAutoScroll(true)
                    }
                }
            }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.isScrollInProgress || is2dUserScrolling,
            )
        }.distinctUntilChanged()
            .collect { (firstIndex, firstOffset, userScrolling) ->
                if (
                    !isProgrammaticScroll &&
                    userScrolling &&
                    firstIndex == 0 &&
                    firstOffset == 0 &&
                    !currentAutoScroll &&
                    currentHasMoreOlder &&
                    !currentLoadingOlder
                ) {
                    onLoadOlder()
                }
            }
    }

    MaiMonitorTemplate(
        title = stringResource(R.string.panel_logs_title),
        onBack = onBack,
        modifier = modifier.testTag(SettingsTestTags.PANEL_LOGS_ROOT),
        topBarActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                PanelLogsStatusCapsule(
                    visibleCount = state.visibleCount,
                    hasMoreOlder = state.hasMoreOlder,
                    isLoadingMore = state.loadingOlder,
                    onLoadOlder = onLoadOlder,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-4).dp),
                ) {
                    MaiIconButton(
                        icon = MaiIcons.Action.filter,
                        contentDescription = stringResource(R.string.panel_logs_filter_toggle),
                        onClick = { filterSheetVisible = true },
                        size = MaiButtonSize.Small,
                        tint = if (state.hasSheetFilter) MaiColor.accent else null,
                        modifier = Modifier.testTag(SettingsTestTags.PANEL_LOGS_FILTER_BUTTON),
                    )
                    MaiIconButton(
                        icon = MaiIcons.Action.more,
                        contentDescription = stringResource(R.string.panel_logs_more_actions),
                        onClick = { moreDrawerExpanded = !moreDrawerExpanded },
                        size = MaiButtonSize.Small,
                        tint = if (effectiveDrawerExpanded) MaiColor.accent else null,
                        modifier = Modifier.testTag(SettingsTestTags.PANEL_LOGS_MORE_BUTTON),
                    )
                }
            }
        },
        flushFilterBar = true,
        filterBar = {
            AnimatedVisibility(
                visible = effectiveDrawerExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                PanelLogsUtilityDrawerBar(
                    searchQuery = state.searchQuery,
                    hasMoreOlder = state.hasMoreOlder,
                    isLoadingMore = state.loadingOlder,
                    onSearchQueryChange = onSearchQueryChange,
                    onLoadOlder = onLoadOlder,
                    onManageStorage = onManageStorage,
                )
            }
        },
        content = {
            if (state.loading && state.totalStoredCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MaiLoadingState(description = stringResource(R.string.panel_logs_loading))
                }
            } else if (windowClass.width == MaiWidthClass.Expanded) {
                ExpandedPanelLogsWorkspace(
                    state = state,
                    listState = listState,
                    scrollProgress = scrollMetrics.progress,
                    onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                    onSelectEntryKey = onSelectEntryKey,
                    onClearSelectedDetail = onClearSelectedDetail,
                    onJumpToBottom = onJumpToBottom,
                )
            } else {
                PanelLogsViewerPane(
                    state = state,
                    listState = listState,
                    scrollProgress = scrollMetrics.progress,
                    fullBleed = isFullBleedViewport,
                    onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                    onSelectEntryKey = onSelectEntryKey,
                    onJumpToBottom = onJumpToBottom,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    )

    if (windowClass.width != MaiWidthClass.Expanded) {
        PanelLogsDetailBottomSheet(
            detail = state.selectedDetail,
            onDismiss = onClearSelectedDetail,
        )
    }

    PanelLogsFilterAndSettingsSheet(
        visible = filterSheetVisible,
        state = state,
        onSetMinLevel = onSetMinLevel,
        onSetTimeRange = onSetTimeRange,
        onResetFilters = onResetFilters,
        onUpdateWrapMode = onUpdateWrapMode,
        onUpdateFontSizeSp = onUpdateFontSizeSp,
        onUpdateLineSpacingDp = onUpdateLineSpacingDp,
        onResetTypography = onResetTypography,
        onDismiss = { filterSheetVisible = false },
    )
}

@Composable
private fun PanelLogsStatusCapsule(
    visibleCount: Int,
    hasMoreOlder: Boolean,
    isLoadingMore: Boolean,
    onLoadOlder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "panelLogsLoadOlderSpin")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "panelLogsLoadOlderAngle",
    )

    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val borderColor: Color =
        if (isLoadingMore) {
            MaiColor.accent.copy(alpha = 0.6f)
        } else {
            MaiColor.border.copy(alpha = 0.45f)
        }
    val desc: String =
        when {
            isLoadingMore -> stringResource(R.string.panel_logs_sync_refreshing)
            hasMoreOlder -> stringResource(R.string.panel_logs_sync_idle)
            else -> stringResource(R.string.panel_logs_sync_all_loaded)
        }

    Row(
        modifier =
            modifier
                .clip(MaiShape.pill)
                .background(MaiColor.surfaceSunken.copy(alpha = 0.72f))
                .border(width = lineWidth, color = borderColor, shape = MaiShape.pill)
                .clickable(
                    enabled = !isLoadingMore && hasMoreOlder,
                    role = Role.Button,
                    onClick = onLoadOlder,
                ).defaultMinSize(minHeight = 28.dp)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        BasicText(
            text = visibleCount.toString(),
            style =
                MaiTypography.caption.copy(
                    color = MaiColor.content,
                    fontWeight = FontWeight.Medium,
                ),
            maxLines = 1,
        )
        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(MaiColor.border.copy(alpha = 0.5f)),
        )
        MaiIcon(
            ref = if (isLoadingMore) MaiIcons.Action.refresh else MaiIcons.Status.success,
            contentDescription = desc,
            tint = if (isLoadingMore) MaiColor.accent else MaiColor.success,
            modifier =
                Modifier
                    .size(16.dp)
                    .then(if (isLoadingMore) Modifier.rotate(rotation) else Modifier),
        )
    }
}

@Composable
private fun PanelLogsUtilityDrawerBar(
    searchQuery: String,
    hasMoreOlder: Boolean,
    isLoadingMore: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onLoadOlder: () -> Unit,
    onManageStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaiColor.surface),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = stringResource(R.string.panel_logs_search_label),
                    placeholder = stringResource(R.string.panel_logs_search_placeholder),
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag(SettingsTestTags.PANEL_LOGS_SEARCH_INPUT),
                )
                if (searchQuery.isNotEmpty()) {
                    MaiIconButton(
                        icon = MaiIcons.Navigation.close,
                        contentDescription = stringResource(R.string.panel_logs_search_clear),
                        onClick = { onSearchQueryChange("") },
                        size = MaiButtonSize.Small,
                    )
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiButton(
                    text = stringResource(R.string.panel_logs_action_load_older),
                    onClick = onLoadOlder,
                    enabled = hasMoreOlder && !isLoadingMore,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.refresh,
                )
                MaiButton(
                    text = stringResource(R.string.panel_logs_action_storage),
                    onClick = onManageStorage,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.BotSettings.files,
                )
            }
        }
    }
}

@Composable
private fun ExpandedPanelLogsWorkspace(
    state: PanelLogsUiState,
    listState: LazyListState,
    scrollProgress: Float,
    onUserScrollActiveChanged: (Boolean) -> Unit,
    onSelectEntryKey: (String) -> Unit,
    onClearSelectedDetail: () -> Unit,
    onJumpToBottom: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.section),
    ) {
        PanelLogsViewerPane(
            state = state,
            listState = listState,
            scrollProgress = scrollProgress,
            fullBleed = false,
            onUserScrollActiveChanged = onUserScrollActiveChanged,
            onSelectEntryKey = onSelectEntryKey,
            onJumpToBottom = onJumpToBottom,
            modifier = Modifier.weight(0.64f),
        )
        Box(modifier = Modifier.weight(0.36f)) {
            val selected: PanelLogsDetailUiModel? = state.selectedDetail
            if (selected != null) {
                MaiCard(
                    title = stringResource(R.string.panel_logs_detail_title),
                    headerTrailing = {
                        MaiIconButton(
                            icon = MaiIcons.Navigation.close,
                            contentDescription = stringResource(R.string.panel_logs_detail_close),
                            onClick = onClearSelectedDetail,
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                    ) {
                        PanelLogsDetailContent(detail = selected)
                    }
                }
            } else {
                MaiCard(modifier = Modifier.fillMaxSize()) {
                    MaiEmptyState(
                        title = stringResource(R.string.panel_logs_detail_title),
                        description = stringResource(R.string.panel_logs_detail_empty),
                        icon = MaiIcons.BotSettings.debug,
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelLogsViewerPane(
    state: PanelLogsUiState,
    listState: LazyListState,
    scrollProgress: Float,
    fullBleed: Boolean,
    onUserScrollActiveChanged: (Boolean) -> Unit,
    onSelectEntryKey: (String) -> Unit,
    onJumpToBottom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val emptyText: String =
        if (state.hasActiveFilters && state.totalStoredCount > 0) {
            stringResource(R.string.panel_logs_empty_filtered)
        } else {
            stringResource(R.string.panel_logs_empty_all)
        }

    MaiLogViewer(
        items = state.renderItems,
        listState = listState,
        typographyConfig = state.typography,
        searchQuery = state.searchQuery,
        jumpToBottomProgress = if (state.autoScroll) 0f else scrollProgress,
        pendingNewCount = state.pendingNewCount,
        emptyText = emptyText,
        onSelectItem = { item -> onSelectEntryKey(item.key) },
        onJumpToBottom = onJumpToBottom,
        modifier = modifier.testTag(SettingsTestTags.PANEL_LOGS_VIEWER),
        fullBleed = fullBleed,
        onUserScrollActiveChanged = onUserScrollActiveChanged,
        jumpButtonTag = SettingsTestTags.PANEL_LOGS_JUMP_TO_BOTTOM,
        rowTagPrefix = SettingsTestTags.PANEL_LOGS_ROW_PREFIX,
    )
}

@Composable
private fun PanelLogsDetailBottomSheet(
    detail: PanelLogsDetailUiModel?,
    onDismiss: () -> Unit,
) {
    MaiEditorSheet(
        visible = detail != null,
        title = stringResource(R.string.panel_logs_detail_title),
        onDismiss = onDismiss,
        confirmLabel = null,
        onConfirm = null,
        modifier = Modifier.testTag(SettingsTestTags.PANEL_LOGS_DETAIL_SHEET),
    ) {
        if (detail != null) {
            PanelLogsDetailContent(detail = detail)
        }
    }
}

@Composable
private fun PanelLogsDetailContent(
    detail: PanelLogsDetailUiModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                DetailRow(
                    label = stringResource(R.string.panel_logs_detail_time),
                    value = detail.fullTimestamp,
                )
                DetailRow(
                    label = stringResource(R.string.panel_logs_detail_level),
                    value = detail.level.label,
                )
                if (detail.appVersion.isNotBlank()) {
                    DetailRow(
                        label = stringResource(R.string.panel_logs_detail_version),
                        value = detail.appVersion,
                    )
                }
            }
        }

        MaiSurface(
            kind = MaiSurfaceKind.Scope,
            shape = MaiShape.field,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SelectionContainer {
                BasicText(
                    text = detail.message,
                    style = MaiTypography.code.copy(color = MaiColor.scopeText),
                    modifier = Modifier.fillMaxWidth().padding(MaiSpacing.card),
                )
            }
        }

        if (detail.stackTrace.isNotBlank()) {
            MaiText(
                text = stringResource(R.string.panel_logs_detail_trace),
                role = MaiTextRole.Subtitle,
            )
            MaiSurface(
                kind = MaiSurfaceKind.Scope,
                shape = MaiShape.field,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SelectionContainer {
                    BasicText(
                        text = detail.stackTrace,
                        style = MaiTypography.code.copy(color = MaiColor.scopeText),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(MaiSpacing.card),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text = value,
            role = MaiTextRole.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PanelLogsFilterAndSettingsSheet(
    visible: Boolean,
    state: PanelLogsUiState,
    onSetMinLevel: (PanelLogsLevel) -> Unit,
    onSetTimeRange: (TimeRangeFilter) -> Unit,
    onResetFilters: () -> Unit,
    onUpdateWrapMode: (LogTextWrapMode) -> Unit,
    onUpdateFontSizeSp: (Int) -> Unit,
    onUpdateLineSpacingDp: (Int) -> Unit,
    onResetTypography: () -> Unit,
    onDismiss: () -> Unit,
) {
    val levelOptions: List<MaiSelectOption> = buildLevelOptions()
    val wrapModeOptions: List<MaiSelectOption> = buildWrapModeOptions()

    MaiEditorSheet(
        visible = visible,
        title = stringResource(R.string.panel_logs_sheet_title),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.panel_logs_sheet_close),
        onConfirm = onDismiss,
        modifier = Modifier.testTag(SettingsTestTags.PANEL_LOGS_FILTER_SHEET),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            PanelLogsSheetCard(
                title = stringResource(R.string.panel_logs_sheet_card_filters),
                trailing =
                    if (state.hasActiveFilters) {
                        {
                            MaiButton(
                                text = stringResource(R.string.panel_logs_sheet_reset_filters),
                                onClick = onResetFilters,
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    } else {
                        null
                    },
            ) {
                MaiExpandableSelect(
                    title = stringResource(R.string.panel_logs_sheet_min_level),
                    options = levelOptions,
                    selectedId = state.minLevel.name,
                    onSelect = { selected ->
                        PanelLogsLevel.entries
                            .firstOrNull { level -> level.name == selected }
                            ?.let(onSetMinLevel)
                    },
                    modified = state.minLevel != PanelLogsLevel.Debug,
                    stateKey = "panel_logs_min_level",
                )
                MaiTimeRangeField(
                    timeRange = state.timeRange,
                    onSelectTimeRange = onSetTimeRange,
                )
            }

            PanelLogsSheetCard(
                title = stringResource(R.string.panel_logs_sheet_typography),
                trailing =
                    if (state.typography != LogViewerTypographyConfig()) {
                        {
                            MaiButton(
                                text = stringResource(R.string.panel_logs_sheet_reset_filters),
                                onClick = onResetTypography,
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    } else {
                        null
                    },
            ) {
                MaiExpandableSelect(
                    title = stringResource(R.string.panel_logs_sheet_wrap_mode),
                    options = wrapModeOptions,
                    selectedId = state.typography.wrapMode.name,
                    onSelect = { selected ->
                        LogTextWrapMode.entries
                            .firstOrNull { mode -> mode.name == selected }
                            ?.let(onUpdateWrapMode)
                    },
                    stateKey = "panel_logs_wrap_mode",
                )
                val fontMin = PanelLogsLayoutLimits.MIN_FONT_SIZE_SP.toFloat()
                val fontMax = PanelLogsLayoutLimits.MAX_FONT_SIZE_SP.toFloat()
                MaiSlider(
                    value = state.typography.fontSizeSp.toFloat(),
                    onValueChange = { raw -> onUpdateFontSizeSp(raw.roundToInt()) },
                    range = fontMin..fontMax,
                    steps =
                        PanelLogsLayoutLimits.MAX_FONT_SIZE_SP -
                            PanelLogsLayoutLimits.MIN_FONT_SIZE_SP -
                            1,
                    label = stringResource(R.string.panel_logs_sheet_font_size, state.typography.fontSizeSp),
                    valueText = "${state.typography.fontSizeSp} sp",
                )
                val spacingMin = PanelLogsLayoutLimits.MIN_LINE_SPACING_DP.toFloat()
                val spacingMax = PanelLogsLayoutLimits.MAX_LINE_SPACING_DP.toFloat()
                MaiSlider(
                    value = state.typography.lineSpacingDp.toFloat(),
                    onValueChange = { raw -> onUpdateLineSpacingDp(raw.roundToInt()) },
                    range = spacingMin..spacingMax,
                    steps =
                        PanelLogsLayoutLimits.MAX_LINE_SPACING_DP -
                            PanelLogsLayoutLimits.MIN_LINE_SPACING_DP -
                            1,
                    label =
                        stringResource(
                            R.string.panel_logs_sheet_line_spacing,
                            state.typography.lineSpacingDp,
                        ),
                    valueText = "${state.typography.lineSpacingDp} dp",
                )
            }

            Spacer(modifier = Modifier.height(MaiSpacing.inline))
        }
    }
}

@Composable
private fun PanelLogsSheetCard(
    title: String,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MaiCard(
        title = title,
        accentColor = MaiColor.accent,
        headerTrailing = trailing,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            content = content,
        )
    }
}

@Composable
private fun buildLevelOptions(): List<MaiSelectOption> =
    listOf(
        MaiSelectOption(
            id = PanelLogsLevel.Debug.name,
            label = stringResource(R.string.panel_logs_level_debug),
        ),
        MaiSelectOption(
            id = PanelLogsLevel.Info.name,
            label = stringResource(R.string.panel_logs_level_info),
        ),
        MaiSelectOption(
            id = PanelLogsLevel.Warning.name,
            label = stringResource(R.string.panel_logs_level_warning),
        ),
        MaiSelectOption(
            id = PanelLogsLevel.Error.name,
            label = stringResource(R.string.panel_logs_level_error),
        ),
        MaiSelectOption(
            id = PanelLogsLevel.Critical.name,
            label = stringResource(R.string.panel_logs_level_critical),
        ),
    )

@Composable
private fun buildWrapModeOptions(): List<MaiSelectOption> =
    listOf(
        MaiSelectOption(
            id = LogTextWrapMode.Wrap.name,
            label = stringResource(R.string.panel_logs_wrap_full),
            description = stringResource(R.string.panel_logs_wrap_full_desc),
        ),
        MaiSelectOption(
            id = LogTextWrapMode.CompactPreview.name,
            label = stringResource(R.string.panel_logs_wrap_compact),
            description = stringResource(R.string.panel_logs_wrap_compact_desc),
        ),
        MaiSelectOption(
            id = LogTextWrapMode.SingleLineScroll.name,
            label = stringResource(R.string.panel_logs_wrap_single),
            description = stringResource(R.string.panel_logs_wrap_single_desc),
        ),
    )
