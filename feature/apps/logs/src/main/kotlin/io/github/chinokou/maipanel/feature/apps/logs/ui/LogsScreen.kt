package io.github.chinokou.maipanel.feature.apps.logs.ui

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToBottomMetrics
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.MaiLogViewer
import io.github.chinokou.maipanel.core.ui.template.MaiMonitorTemplate
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsTimeRangeFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

internal data class LogsScreenCallbacks(
    val onSearchQueryChange: (String) -> Unit,
    val onSetMinLevel: (String) -> Unit,
    val onSetTimeRange: (LogsTimeRangeFilter) -> Unit,
    val onToggleModuleVisible: (String) -> Unit,
    val onResetAllFilters: () -> Unit,
    val onUpdateFontSizeSp: (Int) -> Unit,
    val onUpdateLineSpacingDp: (Int) -> Unit,
    val onUpdateWrapMode: (LogTextWrapMode) -> Unit,
    val onSetAutoScroll: (Boolean) -> Unit,
    val onJumpToBottom: () -> Unit,
    val onSetKeepReceivingOutsidePage: (Boolean) -> Unit,
    val onSetBackgroundKeepAlive: (Boolean) -> Unit,
    val onSetErrorNotificationEnabled: (Boolean) -> Unit,
    val onClearScreenOnly: () -> Unit,
    val onRestoreScreenCleared: () -> Unit,
    val onClearLocalHistoryPermanently: () -> Unit,
    val onPullLatestReplay: () -> Unit,
    val onReconnectRealtime: () -> Unit,
    val onExportVisibleLogs: () -> Unit,
    val onSelectLogItem: (LogRenderItem) -> Unit,
    val onClearSelectedDetail: () -> Unit,
    val onDismissFeedback: () -> Unit,
    val onDismissGapForSession: () -> Unit,
    val onDismissGapForever: () -> Unit,
    val onOpenReadinessSheet: () -> Unit,
)

@Composable
internal fun LogsScreen(
    state: LogsUiState,
    callbacks: LogsScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val windowClass = currentMaiWindowClass()
    val listState = rememberLazyListState()
    val scrollMetrics by rememberScrollToBottomMetrics(listState = listState)

    var moreDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var filterSheetVisible by rememberSaveable { mutableStateOf(false) }
    var clearConfirmVisible by rememberSaveable { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var is2dUserScrolling by remember { mutableStateOf(false) }
    var activeSyncPulse by remember { mutableStateOf(false) }
    var lastObservedArrivalToken by remember { mutableStateOf(state.latestArrivalToken) }

    val effectiveDrawerExpanded = moreDrawerExpanded || state.searchQuery.isNotBlank()
    val isFullBleedViewport = windowClass.width != MaiWidthClass.Expanded

    // 接收到实时推送或历史回放完成时触发短促同步动画脉冲
    LaunchedEffect(state.latestArrivalToken) {
        if (state.latestArrivalToken != lastObservedArrivalToken) {
            lastObservedArrivalToken = state.latestArrivalToken
            activeSyncPulse = true
            delay(650L)
            activeSyncPulse = false
        }
    }

    // 被动式自动跟随：列表位于底部时新日志到达或点击回到底部按钮时自动贴底
    LaunchedEffect(state.renderItems.size, state.autoScroll, state.scrollToBottomSignal) {
        if (state.autoScroll && state.renderItems.isNotEmpty()) {
            val targetIndex = state.renderItems.lastIndex
            if (targetIndex >= 0) {
                isProgrammaticScroll = true
                try {
                    listState.scrollToItem(targetIndex)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        }
    }

    // 被动式自动跟随判定：用户向上滑动脱离底部时暂停跟随；无论水平滑到何处，只要垂直滑回最底部就恢复自动跟随
    val currentAutoScroll by rememberUpdatedState(state.autoScroll)
    val currentItemCount by rememberUpdatedState(state.renderItems.size)
    LaunchedEffect(listState) {
        snapshotFlow {
            (listState.isScrollInProgress || is2dUserScrolling) to scrollMetrics
        }.distinctUntilChanged()
            .collect { (userScrolling, metrics) ->
                if (userScrolling && !isProgrammaticScroll) {
                    if (currentAutoScroll && metrics.distanceItems > 1.2f) {
                        callbacks.onSetAutoScroll(false)
                    } else if (!currentAutoScroll && metrics.isNearBottom && currentItemCount > 0) {
                        callbacks.onSetAutoScroll(true)
                    }
                }
            }
    }

    val isSyncingNow =
        activeSyncPulse ||
            state.pullingReplay ||
            state.connectionStatus == LogsConnectionUiStatus.Connecting

    val activeFilters = hasActiveFilters(state)

    MaiMonitorTemplate(
        title = stringResource(R.string.logs_title),
        onBack = onBack,
        modifier = modifier.testTag(LogsTestTags.ROOT),
        topBarActions = {
            if (state.hasActiveProfile) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    LogsStatusCapsule(
                        visibleCount = state.visibleScreenCount,
                        connectionStatus = state.connectionStatus,
                        receivingActive = state.receivingActive,
                        isSyncing = isSyncingNow,
                        onReconnect = callbacks.onReconnectRealtime,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((-4).dp),
                    ) {
                        MaiIconButton(
                            icon = MaiIcons.Action.filter,
                            contentDescription = stringResource(R.string.logs_filter_toggle),
                            onClick = { filterSheetVisible = true },
                            size = MaiButtonSize.Small,
                            tint = if (activeFilters) MaiColor.accent else null,
                            modifier = Modifier.testTag(LogsTestTags.FILTER_SHEET_BUTTON),
                        )
                        MaiIconButton(
                            icon = MaiIcons.Action.more,
                            contentDescription = stringResource(R.string.logs_more_actions),
                            onClick = { moreDrawerExpanded = !moreDrawerExpanded },
                            size = MaiButtonSize.Small,
                            tint = if (effectiveDrawerExpanded) MaiColor.accent else null,
                            modifier = Modifier.testTag(LogsTestTags.MORE_DRAWER_BUTTON),
                        )
                    }
                }
            }
        },
        flushFilterBar = true,
        filterBar = {
            if (state.hasActiveProfile) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = effectiveDrawerExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        LogsUtilityDrawerBar(
                            searchQuery = state.searchQuery,
                            hiddenScreenCount = state.hiddenScreenCount,
                            onSearchQueryChange = callbacks.onSearchQueryChange,
                            onPullLatestReplay = callbacks.onPullLatestReplay,
                            onExportVisibleLogs = callbacks.onExportVisibleLogs,
                            onClearScreenOnly = callbacks.onClearScreenOnly,
                            onRestoreScreenCleared = callbacks.onRestoreScreenCleared,
                            onRequestClearHistory = { clearConfirmVisible = true },
                        )
                    }

                    val hasBanners =
                        state.feedback != null ||
                            state.showBackgroundGapBanner ||
                            state.hiddenScreenCount > 0
                    if (hasBanners) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = MaiSpacing.page,
                                        vertical = MaiSpacing.inline,
                                    ),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            state.feedback?.let { feedback ->
                                LogsFeedbackBanner(
                                    feedback = feedback,
                                    onDismiss = callbacks.onDismissFeedback,
                                )
                            }

                            if (state.showBackgroundGapBanner) {
                                LogsBackgroundGapCard(
                                    onPullLatestReplay = callbacks.onPullLatestReplay,
                                    onEnableKeepAlive = {
                                        callbacks.onSetBackgroundKeepAlive(true)
                                    },
                                    onDismissForSession = callbacks.onDismissGapForSession,
                                    onDismissForever = callbacks.onDismissGapForever,
                                )
                            }

                            if (state.hiddenScreenCount > 0) {
                                LogsHiddenScreenBanner(
                                    hiddenCount = state.hiddenScreenCount,
                                    onRestore = callbacks.onRestoreScreenCleared,
                                )
                            }
                        }
                    }
                }
            }
        },
        content = {
            if (!state.hasActiveProfile) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(MaiSpacing.page),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiEmptyState(
                        title = stringResource(R.string.logs_title),
                        description = stringResource(R.string.logs_no_instance),
                        icon = MaiIcons.Domain.logs,
                    )
                }
            } else if (windowClass.width == MaiWidthClass.Expanded) {
                ExpandedLogsWorkspace(
                    state = state,
                    listState = listState,
                    scrollProgress = scrollMetrics.progress,
                    onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                    callbacks = callbacks,
                )
            } else {
                LogsViewerPane(
                    state = state,
                    listState = listState,
                    scrollProgress = scrollMetrics.progress,
                    fullBleed = isFullBleedViewport,
                    onUserScrollActiveChanged = { active -> is2dUserScrolling = active },
                    callbacks = callbacks,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    )

    if (windowClass.width != MaiWidthClass.Expanded) {
        LogsDetailBottomSheet(
            detail = state.selectedDetail,
            onDismiss = callbacks.onClearSelectedDetail,
        )
    }

    LogsFilterAndSettingsSheet(
        visible = filterSheetVisible,
        state = state,
        callbacks = callbacks,
        onDismiss = { filterSheetVisible = false },
    )

    if (clearConfirmVisible) {
        MaiDialog(
            title = stringResource(R.string.logs_clear_confirm_title),
            text = stringResource(R.string.logs_clear_confirm_message),
            confirmLabel = stringResource(R.string.logs_clear_confirm_action),
            dismissLabel = stringResource(R.string.logs_detail_action_close),
            onConfirm = {
                clearConfirmVisible = false
                callbacks.onClearLocalHistoryPermanently()
            },
            onDismiss = { clearConfirmVisible = false },
            modifier = Modifier.testTag(LogsTestTags.CLEAR_CONFIRM_DIALOG),
        )
    }
}

/**
 * 顶栏右侧统一日志状态胶囊（对标麦麦设置/模型管理的 `ConfigSaveCapsule` 工业键帽规范）：
 * 左侧显示当前可见日志条数，中间以 `1.dp x 14.dp` 竖线分隔，右侧显示加载/完成/异常状态动画图标。
 */
@Composable
private fun LogsStatusCapsule(
    visibleCount: Int,
    connectionStatus: LogsConnectionUiStatus,
    receivingActive: Boolean,
    isSyncing: Boolean,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "logsSyncSpin")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "logsSyncAngle",
    )

    val (iconRef, iconTint, descRes) =
        when {
            isSyncing -> {
                Triple(
                    MaiIcons.Action.refresh,
                    MaiColor.accent,
                    R.string.logs_sync_desc_syncing,
                )
            }

            connectionStatus == LogsConnectionUiStatus.Connected && receivingActive -> {
                Triple(
                    MaiIcons.Status.success,
                    MaiColor.success,
                    R.string.logs_sync_desc_idle,
                )
            }

            connectionStatus == LogsConnectionUiStatus.Reconnecting -> {
                Triple(
                    MaiIcons.Status.warning,
                    MaiColor.warning,
                    R.string.logs_sync_desc_reconnecting,
                )
            }

            connectionStatus == LogsConnectionUiStatus.Unauthorized -> {
                Triple(
                    MaiIcons.Status.error,
                    MaiColor.danger,
                    R.string.logs_sync_desc_error,
                )
            }

            else -> {
                Triple(
                    MaiIcons.Action.pause,
                    MaiColor.contentSecondary,
                    R.string.logs_sync_desc_paused,
                )
            }
        }

    val isClickable =
        !isSyncing &&
            (connectionStatus != LogsConnectionUiStatus.Connected || !receivingActive)

    val borderColor =
        when {
            connectionStatus == LogsConnectionUiStatus.Unauthorized -> {
                MaiColor.danger.copy(alpha = 0.9f)
            }

            connectionStatus == LogsConnectionUiStatus.Reconnecting -> {
                MaiColor.warning.copy(alpha = 0.85f)
            }

            isSyncing -> {
                MaiColor.accent.copy(alpha = 0.6f)
            }

            else -> {
                MaiColor.border.copy(alpha = 0.4f)
            }
        }
    val containerColor =
        when {
            connectionStatus == LogsConnectionUiStatus.Unauthorized -> {
                MaiColor.danger.copy(alpha = 0.1f)
            }

            connectionStatus == LogsConnectionUiStatus.Reconnecting -> {
                MaiColor.warning.copy(alpha = 0.1f)
            }

            else -> {
                MaiColor.surfaceSunken.copy(alpha = 0.45f)
            }
        }
    val dividerColor = borderColor.copy(alpha = borderColor.alpha * 0.8f)

    Row(
        modifier =
            modifier
                .height(34.dp)
                .clip(MaiShape.pill)
                .background(containerColor, MaiShape.pill)
                .border(1.dp, borderColor, MaiShape.pill)
                .then(
                    if (isClickable) {
                        Modifier.clickable(role = Role.Button, onClick = onReconnect)
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 10.dp)
                .testTag(LogsTestTags.STATUS_CAPSULE),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MaiText(
            text = stringResource(R.string.logs_count_single, visibleCount),
            role = MaiTextRole.Caption,
            maxLines = 1,
            modifier = Modifier.testTag(LogsTestTags.COUNT_BADGE),
        )
        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(dividerColor),
        )
        MaiIcon(
            ref = iconRef,
            contentDescription = stringResource(descRes),
            tint = iconTint,
            modifier =
                Modifier
                    .size(15.dp)
                    .testTag(LogsTestTags.SYNC_INDICATOR)
                    .graphicsLayer {
                        rotationZ = if (isSyncing) rotation else 0f
                    },
        )
    }
}

/**
 * 点击右上角「更多」按钮后向下展开的紧凑顶栏：
 * 内置搜索输入框与四个核心操作按钮（手动补拉、导出、清空、彻底清空）。
 */
@Composable
private fun LogsUtilityDrawerBar(
    searchQuery: String,
    hiddenScreenCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onPullLatestReplay: () -> Unit,
    onExportVisibleLogs: () -> Unit,
    onClearScreenOnly: () -> Unit,
    onRestoreScreenCleared: () -> Unit,
    onRequestClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaiColor.surface)
                .testTag(LogsTestTags.MORE_DRAWER_PANEL),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = MaiSpacing.page,
                        vertical = MaiSpacing.inline,
                    ),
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
                    label = stringResource(R.string.logs_search_toggle),
                    placeholder = stringResource(R.string.logs_search_placeholder),
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag(LogsTestTags.SEARCH_INPUT),
                )
                if (searchQuery.isNotEmpty()) {
                    MaiIconButton(
                        icon = MaiIcons.Navigation.close,
                        contentDescription = stringResource(R.string.logs_search_clear),
                        onClick = { onSearchQueryChange("") },
                        size = MaiButtonSize.Small,
                        modifier = Modifier.testTag(LogsTestTags.SEARCH_CLEAR),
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
                    text = stringResource(R.string.logs_menu_pull_replay),
                    onClick = onPullLatestReplay,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.refresh,
                )
                MaiButton(
                    text = stringResource(R.string.logs_menu_export),
                    onClick = onExportVisibleLogs,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.download,
                )
                MaiButton(
                    text = stringResource(R.string.logs_menu_clear_screen),
                    onClick = onClearScreenOnly,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Navigation.close,
                )
                if (hiddenScreenCount > 0) {
                    MaiButton(
                        text = stringResource(R.string.logs_menu_restore_screen, hiddenScreenCount),
                        onClick = onRestoreScreenCleared,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                MaiButton(
                    text = stringResource(R.string.logs_menu_clear_history),
                    onClick = onRequestClearHistory,
                    style = MaiButtonStyle.Danger,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.delete,
                )
            }
        }
        MaiDivider(engraved = false)
    }
}

@Composable
private fun ExpandedLogsWorkspace(
    state: LogsUiState,
    listState: LazyListState,
    scrollProgress: Float,
    onUserScrollActiveChanged: (Boolean) -> Unit,
    callbacks: LogsScreenCallbacks,
) {
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    horizontal = MaiSpacing.page,
                    vertical = MaiSpacing.inline,
                ),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.section),
    ) {
        LogsViewerPane(
            state = state,
            listState = listState,
            scrollProgress = scrollProgress,
            fullBleed = false,
            onUserScrollActiveChanged = onUserScrollActiveChanged,
            callbacks = callbacks,
            modifier = Modifier.weight(0.64f),
        )
        Box(
            modifier = Modifier.weight(0.36f),
        ) {
            val selected = state.selectedDetail
            if (selected != null) {
                MaiCard(
                    title = stringResource(R.string.logs_detail_title),
                    headerTrailing = {
                        MaiIconButton(
                            icon = MaiIcons.Navigation.close,
                            contentDescription = stringResource(R.string.logs_detail_action_close),
                            onClick = callbacks.onClearSelectedDetail,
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
                        LogsDetailContent(detail = selected)
                    }
                }
            } else {
                MaiCard(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    MaiEmptyState(
                        title = stringResource(R.string.logs_detail_title),
                        description = stringResource(R.string.logs_empty_no_data),
                        icon = MaiIcons.Domain.logs,
                    )
                }
            }
        }
    }
}

@Composable
private fun LogsViewerPane(
    state: LogsUiState,
    listState: LazyListState,
    scrollProgress: Float,
    fullBleed: Boolean,
    onUserScrollActiveChanged: (Boolean) -> Unit,
    callbacks: LogsScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val activeFilters = hasActiveFilters(state)
    val emptyText =
        if (activeFilters && state.totalStoredCount > 0) {
            stringResource(R.string.logs_empty_filtered)
        } else {
            stringResource(R.string.logs_empty_no_data)
        }

    MaiLogViewer(
        items = state.renderItems,
        listState = listState,
        typographyConfig = state.typography,
        searchQuery = state.searchQuery,
        jumpToBottomProgress = if (state.autoScroll) 0f else scrollProgress,
        pendingNewCount = state.pendingNewCount,
        emptyText = emptyText,
        onSelectItem = callbacks.onSelectLogItem,
        onJumpToBottom = callbacks.onJumpToBottom,
        modifier = modifier.testTag(LogsTestTags.VIEWER),
        fullBleed = fullBleed,
        onUserScrollActiveChanged = onUserScrollActiveChanged,
        jumpButtonTag = LogsTestTags.JUMP_TO_BOTTOM,
        rowTagPrefix = LogsTestTags.ROW_PREFIX,
    )
}

@Composable
private fun LogsFeedbackBanner(
    feedback: LogsFeedbackUi,
    onDismiss: () -> Unit,
) {
    val (message, status) =
        when (feedback) {
            LogsFeedbackUi.ExportSuccess -> {
                stringResource(R.string.logs_feedback_exported) to MaiStatus.Success
            }

            LogsFeedbackUi.ExportCancelled -> {
                stringResource(R.string.logs_feedback_export_cancelled) to MaiStatus.Info
            }

            LogsFeedbackUi.ExportFailed -> {
                stringResource(R.string.logs_feedback_export_failed) to MaiStatus.Danger
            }

            is LogsFeedbackUi.PullSucceeded -> {
                stringResource(R.string.logs_feedback_pulled, feedback.addedCount) to MaiStatus.Success
            }

            LogsFeedbackUi.PullFailed -> {
                stringResource(R.string.logs_feedback_pull_failed) to MaiStatus.Danger
            }

            LogsFeedbackUi.HistoryCleared -> {
                stringResource(R.string.logs_feedback_history_cleared) to MaiStatus.Info
            }
        }

    MaiBanner(
        title = message,
        status = status,
        modifier = Modifier.testTag(LogsTestTags.FEEDBACK_BANNER),
        actionLabel = stringResource(R.string.logs_detail_action_close),
        onAction = onDismiss,
    )
}

@Composable
private fun LogsHiddenScreenBanner(
    hiddenCount: Int,
    onRestore: () -> Unit,
) {
    MaiBanner(
        title = stringResource(R.string.logs_view_hidden_banner, hiddenCount),
        status = MaiStatus.Info,
        modifier = Modifier.testTag(LogsTestTags.VIEW_HIDDEN_BANNER),
        actionLabel = stringResource(R.string.logs_view_hidden_restore),
        onAction = onRestore,
    )
}

@Composable
private fun LogsBackgroundGapCard(
    onPullLatestReplay: () -> Unit,
    onEnableKeepAlive: () -> Unit,
    onDismissForSession: () -> Unit,
    onDismissForever: () -> Unit,
) {
    MaiCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(LogsTestTags.GAP_BANNER),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiIcon(
                    ref = MaiIcons.Status.warning,
                    contentDescription = null,
                    tint = MaiColor.warning,
                    modifier = Modifier.size(18.dp),
                )
                MaiText(
                    text = stringResource(R.string.logs_gap_banner_title),
                    role = MaiTextRole.Title,
                )
            }
            MaiText(
                text = stringResource(R.string.logs_gap_banner_message),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiButton(
                    text = stringResource(R.string.logs_gap_action_pull),
                    onClick = onPullLatestReplay,
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.logs_gap_action_keepalive),
                    onClick = onEnableKeepAlive,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.logs_gap_action_dismiss),
                    onClick = onDismissForSession,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = stringResource(R.string.logs_gap_action_never),
                    onClick = onDismissForever,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

internal fun hasActiveFilters(state: LogsUiState): Boolean =
    state.searchQuery.isNotBlank() ||
        state.hiddenModules.isNotEmpty() ||
        state.timeRange != LogsTimeRangeFilter.All ||
        state.minLevel != LogsPreferenceDefaults.DEFAULT_MIN_LEVEL
