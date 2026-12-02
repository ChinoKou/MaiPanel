package io.github.chinokou.maipanel.feature.panel.settings.ui.logs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsLayoutLimits
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewBox
import io.github.chinokou.maipanel.core.designsystem.component.MaiCodePreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSplitStatusCapsule
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.ui.chrome.MaiUtilityDrawer
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig
import io.github.chinokou.maipanel.core.ui.log.MaiLogDetailBlock
import io.github.chinokou.maipanel.core.ui.log.MaiLogMonitorScaffold
import io.github.chinokou.maipanel.core.ui.log.MaiLogTypographySettingsCard
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.core.ui.time.MaiTimeRangeField
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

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

/** 复用日志示波屏统一脚手架的 MaiPanel 面板日志主页面。 */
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
    var moreDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var filterSheetVisible by rememberSaveable { mutableStateOf(false) }
    val effectiveDrawerExpanded: Boolean = moreDrawerExpanded || state.searchQuery.isNotBlank()

    val emptyText: String =
        if (state.hasActiveFilters && state.totalStoredCount > 0) {
            stringResource(R.string.panel_logs_empty_filtered)
        } else {
            stringResource(R.string.panel_logs_empty_all)
        }
    val statusDesc: String =
        when {
            state.loadingOlder -> stringResource(R.string.panel_logs_sync_refreshing)
            state.hasMoreOlder -> stringResource(R.string.panel_logs_sync_idle)
            else -> stringResource(R.string.panel_logs_sync_all_loaded)
        }

    MaiLogMonitorScaffold(
        title = stringResource(R.string.panel_logs_title),
        onBack = onBack,
        items = state.renderItems,
        typography = state.typography,
        searchQuery = state.searchQuery,
        autoScroll = state.autoScroll,
        scrollToBottomSignal = state.scrollToBottomSignal.toLong(),
        pendingNewCount = state.pendingNewCount,
        emptyText = emptyText,
        onSetAutoScroll = onSetAutoScroll,
        onJumpToBottom = onJumpToBottom,
        onSelectItem = { item -> onSelectEntryKey(item.key) },
        hasSelectedDetail = state.selectedDetail != null,
        onClearSelectedDetail = onClearSelectedDetail,
        detailTitle = stringResource(R.string.panel_logs_detail_title),
        detailEmptyText = stringResource(R.string.panel_logs_detail_empty),
        detailEmptyIcon = MaiIcons.BotSettings.debug,
        hasMoreOlder = state.hasMoreOlder,
        loadingOlder = state.loadingOlder,
        onLoadOlder = onLoadOlder,
        prependedSequence = state.olderPrependedNotice?.sequence ?: 0L,
        prependedAddedCount = state.olderPrependedNotice?.addedVisibleCount ?: 0,
        viewerTestTag = SettingsTestTags.PANEL_LOGS_VIEWER,
        jumpButtonTag = SettingsTestTags.PANEL_LOGS_JUMP_TO_BOTTOM,
        rowTagPrefix = SettingsTestTags.PANEL_LOGS_ROW_PREFIX,
        detailSheetTag = SettingsTestTags.PANEL_LOGS_DETAIL_SHEET,
        modifier = modifier.testTag(SettingsTestTags.PANEL_LOGS_ROOT),
        topBarActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiSplitStatusCapsule(
                    label = state.visibleCount.toString(),
                    actionIcon = if (state.loadingOlder) MaiIcons.Action.refresh else MaiIcons.Status.success,
                    actionContentDescription = statusDesc,
                    status = if (state.loadingOlder) MaiStatus.Neutral else MaiStatus.Success,
                    actionSpinning = state.loadingOlder,
                    onClick = if (!state.loadingOlder && state.hasMoreOlder) onLoadOlder else null,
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
        filterBar = {
            MaiUtilityDrawer(
                expanded = effectiveDrawerExpanded,
                showBottomDivider = false,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        label = stringResource(R.string.panel_logs_search_label),
                        placeholder = stringResource(R.string.panel_logs_search_placeholder),
                        modifier =
                            Modifier
                                .weight(1f)
                                .testTag(SettingsTestTags.PANEL_LOGS_SEARCH_INPUT),
                    )
                    if (state.searchQuery.isNotEmpty()) {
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
                        enabled = state.hasMoreOlder && !state.loadingOlder,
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
        },
        emptyOverrideContent =
            if (state.loading && state.totalStoredCount == 0) {
                {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MaiLoadingState(description = stringResource(R.string.panel_logs_loading))
                    }
                }
            } else {
                null
            },
        detailContent = {
            state.selectedDetail?.let { detail ->
                PanelLogsDetailContent(detail = detail)
            }
        },
    )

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
private fun PanelLogsDetailContent(detail: PanelLogsDetailUiModel) {
    val rows: List<Pair<String, String>> =
        buildList {
            add(stringResource(R.string.panel_logs_detail_time) to detail.fullTimestamp)
            add(stringResource(R.string.panel_logs_detail_level) to detail.level.label)
            if (detail.appVersion.isNotBlank()) {
                add(stringResource(R.string.panel_logs_detail_version) to detail.appVersion)
            }
        }
    MaiLogDetailBlock(
        metadataRows = rows,
        messageText = detail.message,
        extraContent =
            if (detail.stackTrace.isNotBlank()) {
                {
                    MaiText(
                        text = stringResource(R.string.panel_logs_detail_trace),
                        role = MaiTextRole.Subtitle,
                    )
                    MaiCodePreviewBox(
                        text = detail.stackTrace,
                        surface = MaiCodePreviewSurface.Scope,
                        horizontalScroll = true,
                    )
                }
            } else {
                null
            },
    )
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
            MaiCard(
                title = stringResource(R.string.panel_logs_sheet_card_filters),
                accentColor = MaiColor.accent,
                headerTrailing =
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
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
            }

            MaiLogTypographySettingsCard(
                typography = state.typography,
                fontSizeRange = PanelLogsLayoutLimits.MIN_FONT_SIZE_SP..PanelLogsLayoutLimits.MAX_FONT_SIZE_SP,
                lineSpacingRange = PanelLogsLayoutLimits.MIN_LINE_SPACING_DP..PanelLogsLayoutLimits.MAX_LINE_SPACING_DP,
                onUpdateWrapMode = onUpdateWrapMode,
                onUpdateFontSizeSp = onUpdateFontSizeSp,
                onUpdateLineSpacingDp = onUpdateLineSpacingDp,
                title = stringResource(R.string.panel_logs_sheet_typography),
                accentColor = MaiColor.accent,
                wrapSoftDescription = stringResource(R.string.panel_logs_wrap_full_desc),
                wrapCompactDescription = stringResource(R.string.panel_logs_wrap_compact_desc),
                wrapScrollDescription = stringResource(R.string.panel_logs_wrap_single_desc),
                canReset = state.typography != LogViewerTypographyConfig(),
                onReset = onResetTypography,
                stateKeyPrefix = "panel_logs",
            )

            Spacer(modifier = Modifier.height(MaiSpacing.inline))
        }
    }
}

@Composable
private fun buildLevelOptions(): List<MaiSelectOption> =
    listOf(
        MaiSelectOption(id = PanelLogsLevel.Debug.name, label = stringResource(R.string.panel_logs_level_debug)),
        MaiSelectOption(id = PanelLogsLevel.Info.name, label = stringResource(R.string.panel_logs_level_info)),
        MaiSelectOption(id = PanelLogsLevel.Warning.name, label = stringResource(R.string.panel_logs_level_warning)),
        MaiSelectOption(id = PanelLogsLevel.Error.name, label = stringResource(R.string.panel_logs_level_error)),
        MaiSelectOption(id = PanelLogsLevel.Critical.name, label = stringResource(R.string.panel_logs_level_critical)),
    )
