package io.github.chinokou.maipanel.feature.apps.logs.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSplitStatusCapsule
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.MaiLogMonitorScaffold
import io.github.chinokou.maipanel.core.ui.platform.BackgroundGapCard
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults
import kotlinx.coroutines.delay

internal data class LogsScreenCallbacks(
    val onSearchQueryChange: (String) -> Unit,
    val onSetMinLevel: (String) -> Unit,
    val onSetTimeRange: (TimeRangeFilter) -> Unit,
    val onToggleModuleVisible: (String) -> Unit,
    val onResetAllFilters: () -> Unit,
    val onUpdateFontSizeSp: (Int) -> Unit,
    val onUpdateLineSpacingDp: (Int) -> Unit,
    val onUpdateWrapMode: (LogTextWrapMode) -> Unit,
    val onSetAutoScroll: (Boolean) -> Unit,
    val onJumpToBottom: () -> Unit,
    val onOpenConnection: () -> Unit,
    val onSetReplayCount: (Int) -> Unit,
    val onOpenNotifications: () -> Unit,
    val onClearScreenOnly: () -> Unit,
    val onRestoreScreenCleared: () -> Unit,
    val onPullLatestReplay: () -> Unit,
    val onReconnectRealtime: () -> Unit,
    val onManageStorage: () -> Unit,
    val onSelectLogItem: (LogRenderItem) -> Unit,
    val onClearSelectedDetail: () -> Unit,
    val onDismissFeedback: () -> Unit,
    val onDismissGapForSession: () -> Unit,
    val onDismissGapForever: () -> Unit,
)

@Composable
internal fun LogsScreen(
    state: LogsUiState,
    callbacks: LogsScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var moreDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var filterSheetVisible by rememberSaveable { mutableStateOf(false) }
    var activeSyncPulse by remember { mutableStateOf(false) }
    var lastObservedArrivalToken by remember { mutableLongStateOf(state.latestArrivalToken) }

    val effectiveDrawerExpanded: Boolean = moreDrawerExpanded || state.searchQuery.isNotBlank()

    // 接收到实时推送或历史回放完成时触发短促同步动画脉冲
    LaunchedEffect(state.latestArrivalToken) {
        if (state.latestArrivalToken != lastObservedArrivalToken) {
            lastObservedArrivalToken = state.latestArrivalToken
            activeSyncPulse = true
            delay(SYNC_PULSE_DURATION_MS)
            activeSyncPulse = false
        }
    }

    val isSyncingNow: Boolean =
        activeSyncPulse ||
            state.pullingReplay ||
            state.connectionStatus == LogsConnectionUiStatus.Connecting
    val activeFilters: Boolean = hasActiveFilters(state)
    val emptyText: String =
        if (activeFilters && state.totalStoredCount > 0) {
            stringResource(R.string.logs_empty_filtered)
        } else {
            stringResource(R.string.logs_empty_no_data)
        }

    MaiLogMonitorScaffold(
        title = stringResource(R.string.logs_title),
        onBack = onBack,
        items = state.renderItems,
        typography = state.typography,
        searchQuery = state.searchQuery,
        autoScroll = state.autoScroll,
        scrollToBottomSignal = state.scrollToBottomSignal,
        pendingNewCount = state.pendingNewCount,
        emptyText = emptyText,
        onSetAutoScroll = callbacks.onSetAutoScroll,
        onJumpToBottom = callbacks.onJumpToBottom,
        onSelectItem = callbacks.onSelectLogItem,
        hasSelectedDetail = state.selectedDetail != null,
        onClearSelectedDetail = callbacks.onClearSelectedDetail,
        detailTitle = stringResource(R.string.logs_detail_title),
        detailEmptyText = stringResource(R.string.logs_empty_no_data),
        detailEmptyIcon = MaiIcons.Domain.logs,
        viewerTestTag = LogsTestTags.VIEWER,
        jumpButtonTag = LogsTestTags.JUMP_TO_BOTTOM,
        rowTagPrefix = LogsTestTags.ROW_PREFIX,
        detailSheetTag = LogsTestTags.DETAIL_SHEET,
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
        filterBar =
            if (state.hasActiveProfile) {
                {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LogsUtilityDrawerBar(
                            expanded = effectiveDrawerExpanded,
                            searchQuery = state.searchQuery,
                            hiddenScreenCount = state.hiddenScreenCount,
                            onSearchQueryChange = callbacks.onSearchQueryChange,
                            onPullLatestReplay = callbacks.onPullLatestReplay,
                            onManageStorage = callbacks.onManageStorage,
                            onOpenNotifications = callbacks.onOpenNotifications,
                            onClearScreenOnly = callbacks.onClearScreenOnly,
                            onRestoreScreenCleared = callbacks.onRestoreScreenCleared,
                        )

                        val hasBanners: Boolean =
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
                                        onEnableKeepAlive = callbacks.onOpenConnection,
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
            } else {
                null
            },
        emptyOverrideContent =
            if (!state.hasActiveProfile) {
                {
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
                }
            } else {
                null
            },
        detailContent = {
            state.selectedDetail?.let { selected ->
                LogsDetailContent(detail = selected)
            }
        },
    )

    LogsFilterAndSettingsSheet(
        visible = filterSheetVisible,
        state = state,
        callbacks = callbacks,
        onDismiss = { filterSheetVisible = false },
    )
}

@Composable
private fun LogsStatusCapsule(
    visibleCount: Int,
    connectionStatus: LogsConnectionUiStatus,
    receivingActive: Boolean,
    isSyncing: Boolean,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

    val capsuleStatus: MaiStatus =
        when (connectionStatus) {
            LogsConnectionUiStatus.Unauthorized -> MaiStatus.Danger
            LogsConnectionUiStatus.Reconnecting -> MaiStatus.Warning
            else -> MaiStatus.Neutral
        }
    val isClickable: Boolean =
        !isSyncing &&
            (connectionStatus != LogsConnectionUiStatus.Connected || !receivingActive)
    val resolvedTint: Color = iconTint

    MaiSplitStatusCapsule(
        label = stringResource(R.string.logs_count_single, visibleCount),
        actionIcon = iconRef,
        actionContentDescription = stringResource(descRes),
        status = capsuleStatus,
        actionSpinning = isSyncing,
        actionTint = resolvedTint,
        onClick = if (isClickable) onReconnect else null,
        modifier = modifier.testTag(LogsTestTags.STATUS_CAPSULE),
        labelModifier = Modifier.testTag(LogsTestTags.COUNT_BADGE),
        actionModifier = Modifier.testTag(LogsTestTags.SYNC_INDICATOR),
    )
}

@Composable
private fun LogsUtilityDrawerBar(
    expanded: Boolean,
    searchQuery: String,
    hiddenScreenCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onPullLatestReplay: () -> Unit,
    onManageStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onClearScreenOnly: () -> Unit,
    onRestoreScreenCleared: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiUtilityDrawer(
        expanded = expanded,
        modifier = modifier,
        contentModifier = Modifier.testTag(LogsTestTags.MORE_DRAWER_PANEL),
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
                text = stringResource(R.string.logs_manage_storage),
                onClick = onManageStorage,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                icon = MaiIcons.BotSettings.files,
            )
            MaiButton(
                text = stringResource(R.string.logs_notification_settings),
                onClick = onOpenNotifications,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                icon = MaiIcons.Action.notifications,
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
        }
    }
}

@Composable
private fun LogsFeedbackBanner(
    feedback: LogsFeedbackUi,
    onDismiss: () -> Unit,
) {
    val (message, status) =
        when (feedback) {
            is LogsFeedbackUi.PullSucceeded -> {
                stringResource(R.string.logs_feedback_pulled, feedback.addedCount) to MaiStatus.Success
            }

            LogsFeedbackUi.PullFailed -> {
                stringResource(R.string.logs_feedback_pull_failed) to MaiStatus.Danger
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
    BackgroundGapCard(
        title = stringResource(R.string.logs_gap_banner_title),
        message = stringResource(R.string.logs_gap_banner_message),
        primaryActionText = stringResource(R.string.logs_gap_action_pull),
        onPrimaryAction = onPullLatestReplay,
        onEnableKeepAlive = onEnableKeepAlive,
        onDismissForSession = onDismissForSession,
        onDismissForever = onDismissForever,
        keepAliveActionText = stringResource(R.string.logs_gap_action_keepalive),
        dismissForeverText = stringResource(R.string.logs_gap_action_never),
        closeContentDescription = stringResource(R.string.logs_gap_action_dismiss),
        modifier = Modifier.testTag(LogsTestTags.GAP_BANNER),
    )
}

internal fun hasActiveFilters(state: LogsUiState): Boolean =
    state.searchQuery.isNotBlank() ||
        state.hiddenModules.isNotEmpty() ||
        state.timeRange != TimeRangeFilter.All ||
        state.minLevel != LogsPreferenceDefaults.DEFAULT_MIN_LEVEL

private const val SYNC_PULSE_DURATION_MS: Long = 650L
