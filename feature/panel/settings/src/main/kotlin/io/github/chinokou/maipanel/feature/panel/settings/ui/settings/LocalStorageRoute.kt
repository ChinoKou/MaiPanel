package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import android.content.ClipData
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.TextExportResult
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageExportFormat
import io.github.chinokou.maipanel.core.data.storage.StorageRecordView
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceGroup
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterKeycap
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSelect
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.time.MaiTimeRangeField
import io.github.chinokou.maipanel.core.ui.time.maiTimeRangeSummaryLabel
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 统一本机存储管理入口（docs/ARCHITECTURE.md §8、§11）。
 *
 * 概览页按面板本机与实例归组展示已注册存储域；点击任一项或携带 `domainId` 进入时，展示由筛选驱动的
 * 默认全选批量导出、批量删除与折叠式保留策略页面。
 */
@Composable
internal fun StorageRoute(
    target: LocalStorage,
    onBack: () -> Unit,
    viewModel: LocalStorageViewModel = hiltViewModel(),
) {
    LaunchedEffect(target.profileId, target.domainId, target.query) {
        viewModel.bindInitialDestination(
            profileId = target.profileId,
            domainId = target.domainId,
            query = target.query,
        )
    }

    val state: StorageManagementUiState by viewModel.state.collectAsStateWithLifecycle()
    val detail: StorageDomainDetailUiState? = state.activeDetail

    BackHandler(enabled = detail != null && target.domainId == null) {
        viewModel.closeDetail()
    }

    if (detail != null) {
        StorageDomainDetailScreen(
            detail = detail,
            viewModel = viewModel,
            onBack = {
                if (target.domainId == null) {
                    viewModel.closeDetail()
                } else {
                    onBack()
                }
            },
        )
    } else {
        StorageOverviewScreen(
            state = state,
            viewModel = viewModel,
            onBack = onBack,
        )
    }
}

@Composable
private fun StorageOverviewScreen(
    state: StorageManagementUiState,
    viewModel: LocalStorageViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var confirmVacuumOpen: Boolean by remember { mutableStateOf(false) }
    var highlightSuccessActive: Boolean by remember { mutableStateOf(false) }
    val vacuumState: StorageVacuumState = state.vacuumState
    val isVacuumRunning: Boolean = vacuumState.phase == StorageVacuumPhase.Running
    val isVacuumSucceeded: Boolean = vacuumState.phase == StorageVacuumPhase.Succeeded

    LaunchedEffect(vacuumState.token, vacuumState.phase) {
        if (vacuumState.phase == StorageVacuumPhase.Succeeded) {
            highlightSuccessActive = true
            delay(VACUUM_SUCCESS_HIGHLIGHT_MS)
            highlightSuccessActive = false
        } else {
            highlightSuccessActive = false
        }
    }

    val cardHighlight: MaiHighlightState =
        when {
            isVacuumRunning -> MaiHighlightState.Running
            isVacuumSucceeded && highlightSuccessActive -> MaiHighlightState.Success
            else -> MaiHighlightState.None
        }

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.storage_title),
                onBack = onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.refresh,
                        contentDescription = stringResource(R.string.storage_refresh),
                        onClick = viewModel::refreshOverview,
                    )
                },
            )
        },
    ) { padding ->
        if (state.loadingOverview) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                MaiLoadingState(description = stringResource(R.string.storage_loading))
            }
        } else {
            val deviceItems = state.deviceItems
            val profileGroups = state.profileGroups
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
            ) {
                item(key = "storage-summary-hero") {
                    val vacuumButtonLabel: String =
                        when {
                            isVacuumRunning -> stringResource(R.string.storage_vacuum_running_short)
                            isVacuumSucceeded && highlightSuccessActive -> stringResource(R.string.storage_vacuum_done_short)
                            else -> stringResource(R.string.storage_vacuum_action)
                        }
                    MaiCard(
                        title = stringResource(R.string.storage_overview_title),
                        icon = MaiIcons.BotSettings.files,
                        accentColor = MaiColor.accent,
                        headerTrailing = {
                            MaiCompactActionButton(
                                icon =
                                    if (isVacuumSucceeded && highlightSuccessActive) {
                                        MaiIcons.Status.success
                                    } else {
                                        MaiIcons.Action.sort
                                    },
                                contentDescription = stringResource(R.string.storage_vacuum_action),
                                label = vacuumButtonLabel,
                                loading = isVacuumRunning,
                                tint =
                                    if (isVacuumSucceeded && highlightSuccessActive) {
                                        MaiColor.successText
                                    } else {
                                        MaiColor.content
                                    },
                                highlight = cardHighlight,
                                onClick = { confirmVacuumOpen = true },
                            )
                        },
                        modifier = Modifier.fillMaxWidth().maiHighlightBorder(cardHighlight),
                    ) {
                        MaiCompactMetricStrip(
                            items =
                                listOf(
                                    MaiCompactMetricItem(
                                        label = stringResource(R.string.storage_metric_total_size),
                                        value = Formatter.formatShortFileSize(context, state.databaseSizeBytes),
                                    ),
                                    MaiCompactMetricItem(
                                        label = stringResource(R.string.storage_metric_records),
                                        value = state.totalRecordCount.toString(),
                                    ),
                                ),
                        )
                        AnimatedVisibility(
                            visible = vacuumState.phase != StorageVacuumPhase.Idle,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            MaiRecessedCard(
                                highlight =
                                    when {
                                        isVacuumRunning -> MaiHighlightState.Running
                                        isVacuumSucceeded && highlightSuccessActive -> MaiHighlightState.Success
                                        else -> MaiHighlightState.None
                                    },
                                modifier = Modifier.padding(top = MaiSpacing.inline),
                            ) {
                                if (isVacuumRunning) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                    ) {
                                        MaiStatusLed(
                                            active = true,
                                            activeColor = MaiColor.info,
                                        )
                                        MaiText(
                                            text = stringResource(R.string.storage_vacuum_running_detail),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.InfoText,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                } else if (isVacuumSucceeded) {
                                    val resultMessage: String =
                                        if (vacuumState.reclaimedBytes > 0L) {
                                            stringResource(
                                                R.string.storage_vacuum_done_reclaimed,
                                                Formatter.formatShortFileSize(context, vacuumState.reclaimedBytes),
                                                Formatter.formatShortFileSize(context, vacuumState.sizeBeforeBytes),
                                                Formatter.formatShortFileSize(context, vacuumState.sizeAfterBytes),
                                            )
                                        } else {
                                            stringResource(
                                                R.string.storage_vacuum_done_unchanged,
                                                Formatter.formatShortFileSize(context, vacuumState.sizeAfterBytes),
                                            )
                                        }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                    ) {
                                        MaiIcon(
                                            ref = MaiIcons.Status.success,
                                            contentDescription = null,
                                            tint = MaiColor.success,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        MaiText(
                                            text = resultMessage,
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.SuccessText,
                                            modifier = Modifier.weight(1f),
                                        )
                                        MaiCompactActionButton(
                                            icon = MaiIcons.Navigation.close,
                                            contentDescription = stringResource(R.string.storage_close),
                                            onClick = viewModel::dismissVacuumFeedback,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (deviceItems.isEmpty() && profileGroups.isEmpty()) {
                    item(key = "storage-empty") {
                        MaiEmptyState(
                            title = stringResource(R.string.storage_empty),
                            description = stringResource(R.string.storage_empty_domains_hint),
                            icon = MaiIcons.BotSettings.files,
                        )
                    }
                } else {
                    if (deviceItems.isNotEmpty()) {
                        item(key = "storage-device-group") {
                            MaiCard(
                                title = stringResource(R.string.storage_group_device),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                deviceItems.forEachIndexed { index, item ->
                                    StorageDomainRow(
                                        item = item,
                                        onClick = { viewModel.openDomain(item) },
                                    )
                                    if (index < deviceItems.lastIndex) {
                                        MaiDivider()
                                    }
                                }
                            }
                        }
                    }

                    if (state.profiles.size > 1 && state.items.any { item -> item.scope == StorageScopeKind.PerProfile }) {
                        item(key = "storage-profile-filter") {
                            val profileOptions: List<MaiFilterOption> =
                                listOf(MaiFilterOption("", stringResource(R.string.storage_all_profiles))) +
                                    state.profiles.map { profile ->
                                        MaiFilterOption(profile.id, profile.displayName)
                                    }
                            MaiFilterBar(
                                options = profileOptions,
                                selectedId = state.selectedProfileFilter.orEmpty(),
                                onSelect = { selected ->
                                    viewModel.selectProfileFilter(selected.takeIf(String::isNotBlank))
                                },
                                contentPadding = PaddingValues(0.dp),
                                compact = true,
                            )
                        }
                    }

                    items(
                        items = profileGroups,
                        key = { group -> "profile-group-${group.profileId}" },
                    ) { group ->
                        MaiCard(
                            title = group.displayName,
                            subtitle = group.endpoint,
                            icon = MaiIcons.Domain.connection,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            group.domains.forEachIndexed { index, item ->
                                StorageDomainRow(
                                    item = item,
                                    onClick = { viewModel.openDomain(item) },
                                )
                                if (index < group.domains.lastIndex) {
                                    MaiDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmVacuumOpen) {
        MaiDialogContent(
            title = stringResource(R.string.storage_vacuum_dialog_title),
            onDismiss = { confirmVacuumOpen = false },
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiText(
                        text = stringResource(R.string.storage_vacuum_dialog_explain),
                        role = MaiTextRole.Body,
                    )
                    MaiRecessedCard {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            MaiIcon(
                                ref = MaiIcons.Status.warning,
                                contentDescription = null,
                                tint = MaiColor.warning,
                                modifier = Modifier.padding(top = 2.dp).size(16.dp),
                            )
                            MaiText(
                                text = stringResource(R.string.storage_vacuum_dialog_warning),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.WarningText,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    MaiText(
                        text =
                            stringResource(
                                R.string.storage_vacuum_dialog_current_size,
                                Formatter.formatShortFileSize(context, state.databaseSizeBytes),
                                state.totalRecordCount,
                            ),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.storage_cancel),
                    onClick = { confirmVacuumOpen = false },
                    style = MaiButtonStyle.Text,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.storage_vacuum_dialog_confirm),
                    onClick = {
                        confirmVacuumOpen = false
                        viewModel.vacuumDatabase()
                    },
                    style = MaiButtonStyle.Primary,
                )
            },
        )
    }
}

private const val VACUUM_SUCCESS_HIGHLIGHT_MS: Long = 2_800L

@Composable
private fun StorageDomainRow(
    item: StorageDomainItemUi,
    onClick: () -> Unit,
) {
    val domainTitle: String = item.titleRes?.let { res -> stringResource(res) } ?: item.domainId
    val domainSummary: String = item.summaryRes?.let { res -> stringResource(res) }.orEmpty()
    val policySummary: String? = formatPolicyBrief(item.capabilities, item.policy)
    val subtitleText: String? =
        listOfNotNull(
            domainSummary.takeIf { it.isNotBlank() },
            policySummary,
        ).joinToString(" · ").takeIf { it.isNotBlank() }

    MaiListRow(
        title = domainTitle,
        subtitle = subtitleText,
        leading = {
            MaiIconBadge(
                icon = item.icon,
                size = MaiIconBadgeSize.Medium,
                tone =
                    if (item.capabilities.supportsToggle && !item.policy.enabled) {
                        MaiIconBadgeTone.Neutral
                    } else {
                        MaiIconBadgeTone.Accent
                    },
            )
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                if (item.capabilities.supportsToggle && !item.policy.enabled) {
                    MaiTag(
                        text = stringResource(R.string.disabled),
                        tone = MaiTagTone.Muted,
                    )
                }
                MaiTag(
                    text = stringResource(R.string.storage_record_count_badge, item.recordCount),
                    tone = MaiTagTone.Neutral,
                )
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        onClick = onClick,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageDomainDetailScreen(
    detail: StorageDomainDetailUiState,
    viewModel: LocalStorageViewModel,
    onBack: () -> Unit,
) {
    val exporter = LocalTextDocumentExporter.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val zoneId: ZoneId = remember { ZoneId.systemDefault() }
    val timeFormatter: DateTimeFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss") }

    var feedbackBanner: Pair<String, MaiStatus>? by remember { mutableStateOf(null) }
    var policyExpanded: Boolean by rememberSaveable(detail.target) { mutableStateOf(false) }
    var exportDialogOpen: Boolean by remember { mutableStateOf(false) }
    var selectedExportFormat: StorageExportFormat by rememberSaveable { mutableStateOf(StorageExportFormat.JsonLines) }
    var confirmDeleteOpen: Boolean by remember { mutableStateOf(false) }

    val domainTitle: String = detail.titleRes?.let { res -> stringResource(res) } ?: detail.target.domainId
    val timeRangeLabel: String = maiTimeRangeSummaryLabel(timeRange = detail.filter.timeRange, zoneId = zoneId)
    val failedText: String = stringResource(R.string.storage_failed)
    val resources = LocalResources.current

    val subtitleTarget: String =
        when (detail.target.scope) {
            StorageScopeKind.Device -> stringResource(R.string.storage_scope_device)
            StorageScopeKind.PerProfile -> detail.profileDisplayName ?: detail.target.profileId.orEmpty()
        }

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = domainTitle,
                onBack = onBack,
            )
        },
        bottomBar = {
            StorageDetailBottomBar(
                detail = detail,
                onRestoreAll = viewModel::restoreSelectAll,
                onExportClick = { exportDialogOpen = true },
                onDeleteClick = { confirmDeleteOpen = true },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            feedbackBanner?.let { (message, status) ->
                item(key = "detail-feedback") {
                    MaiBanner(
                        title = message,
                        status = status,
                        actionLabel = stringResource(R.string.storage_close),
                        onAction = { feedbackBanner = null },
                    )
                }
            }

            // 顶部默认折叠的保留策略卡片：一行直观看到当前策略摘要，点击展开调节
            val caps = detail.capabilities
            if (caps.supportsToggle || caps.allowedRetentionDays.isNotEmpty() || caps.allowedMaxCounts.isNotEmpty()) {
                item(key = "detail-retention-fold") {
                    val policyBrief: String = formatPolicyBrief(caps, detail.policy).orEmpty()
                    val foldSubtitle: String =
                        if (caps.supportsToggle && !detail.policy.enabled) {
                            stringResource(R.string.storage_policy_summary_disabled)
                        } else if (policyBrief.isNotBlank()) {
                            stringResource(R.string.storage_policy_summary_enabled, policyBrief)
                        } else {
                            subtitleTarget
                        }
                    MaiFoldCard(
                        title = stringResource(R.string.storage_policy_title),
                        subtitle = foldSubtitle,
                        expanded = policyExpanded,
                        onToggle = { policyExpanded = !policyExpanded },
                        compact = true,
                        leading = {
                            MaiIconBadge(
                                icon = detail.icon,
                                size = MaiIconBadgeSize.Small,
                                tone =
                                    if (caps.supportsToggle && !detail.policy.enabled) {
                                        MaiIconBadgeTone.Neutral
                                    } else {
                                        MaiIconBadgeTone.Accent
                                    },
                            )
                        },
                        titleBadge = {
                            if (detail.target.scope == StorageScopeKind.PerProfile && subtitleTarget.isNotBlank()) {
                                MaiTag(text = subtitleTarget, tone = MaiTagTone.Neutral)
                            }
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(top = MaiSpacing.inline),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                        ) {
                            if (caps.supportsToggle) {
                                MaiSettingSwitch(
                                    title = stringResource(R.string.storage_policy_save_switch),
                                    subtitle = stringResource(R.string.storage_policy_save_hint),
                                    checked = detail.policy.enabled,
                                    onCheckedChange = viewModel::setPolicyEnabled,
                                    stateKey = "storage_policy_${detail.target.domainId}",
                                )
                            }
                            if (caps.allowedRetentionDays.isNotEmpty()) {
                                MaiInlineSelect(
                                    title = stringResource(R.string.storage_policy_days_label),
                                    options =
                                        caps.allowedRetentionDays.map { days ->
                                            MaiChoiceOption(
                                                id = days.toString(),
                                                label = stringResource(R.string.storage_policy_days_option, days),
                                            )
                                        },
                                    selectedId = detail.policy.retentionDays.toString(),
                                    onSelect = { selected ->
                                        selected.toIntOrNull()?.let(viewModel::setRetentionDays)
                                    },
                                    enabled = !caps.supportsToggle || detail.policy.enabled,
                                    stateKey = "storage_days_${detail.target.domainId}",
                                )
                            }
                            if (caps.allowedMaxCounts.isNotEmpty()) {
                                MaiInlineSelect(
                                    title = stringResource(R.string.storage_policy_count_label),
                                    options =
                                        caps.allowedMaxCounts.map { count ->
                                            MaiChoiceOption(
                                                id = count.toString(),
                                                label = stringResource(R.string.storage_policy_count_option, count),
                                            )
                                        },
                                    selectedId = detail.policy.maxCount.toString(),
                                    onSelect = { selected ->
                                        selected.toIntOrNull()?.let(viewModel::setMaxCount)
                                    },
                                    enabled = !caps.supportsToggle || detail.policy.enabled,
                                    stateKey = "storage_max_count_${detail.target.domainId}",
                                )
                            }
                        }
                    }
                }
            }

            // 筛选卡片：关键词 + 通用时间范围选择器 + 域声明的等级/状态芯片
            item(key = "detail-filters") {
                MaiCard(
                    title = stringResource(R.string.storage_filter_card_title),
                    accentColor = if (detail.filter.hasActiveFilters) MaiColor.accent else null,
                    headerTrailing =
                        if (detail.filter.hasActiveFilters) {
                            {
                                MaiButton(
                                    text = stringResource(R.string.storage_filter_reset),
                                    onClick = viewModel::resetAllFilters,
                                    style = MaiButtonStyle.Text,
                                    size = MaiButtonSize.Small,
                                )
                            }
                        } else {
                            null
                        },
                    contentSpacing = MaiSpacing.inline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiTextField(
                            value = detail.filter.query,
                            onValueChange = viewModel::updateSearchQuery,
                            label = stringResource(R.string.storage_search),
                            placeholder = stringResource(R.string.storage_search_placeholder),
                            modifier = Modifier.weight(1f).testTag(SettingsTestTags.STORAGE_SEARCH_INPUT),
                        )
                        if (detail.filter.query.isNotEmpty()) {
                            MaiIconButton(
                                icon = MaiIcons.Navigation.close,
                                contentDescription = stringResource(R.string.storage_clear_search),
                                onClick = { viewModel.updateSearchQuery("") },
                                size = MaiButtonSize.Small,
                            )
                        }
                    }

                    MaiTimeRangeField(
                        timeRange = detail.filter.timeRange,
                        onSelectTimeRange = viewModel::setTimeRange,
                    )

                    val badgeOptions: List<String> = detail.filterCapabilities.badgeOptions
                    if (badgeOptions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                            MaiText(
                                text = stringResource(R.string.storage_filter_badges_label),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            ) {
                                badgeOptions.forEach { badge ->
                                    val selected: Boolean = badge in detail.filter.selectedBadges
                                    MaiFilterKeycap(
                                        label = badge,
                                        selected = selected,
                                        onSelect = { viewModel.toggleBadgeFilter(badge) },
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    val stateOptions: List<String> = detail.filterCapabilities.stateOptions
                    if (stateOptions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                            MaiText(
                                text = stringResource(R.string.storage_filter_state_label),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            ) {
                                MaiFilterKeycap(
                                    label = stringResource(R.string.storage_filter_state_all),
                                    selected = detail.filter.selectedStateFilter == null,
                                    onSelect = { viewModel.setStateFilter(null) },
                                    compact = true,
                                )
                                stateOptions.forEach { stateId ->
                                    MaiFilterKeycap(
                                        label = stateFilterLabel(stateId),
                                        selected = detail.filter.selectedStateFilter == stateId,
                                        onSelect = { viewModel.setStateFilter(stateId) },
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 命中结果计数与时间跨度栏
            item(key = "detail-result-summary") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MaiText(
                        text =
                            if (detail.filter.hasActiveFilters) {
                                stringResource(
                                    R.string.storage_records_header_filtered,
                                    detail.matchingCount,
                                    detail.totalCount,
                                )
                            } else {
                                stringResource(R.string.storage_records_header_all, detail.totalCount)
                            },
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.Secondary,
                    )
                    detail.effectiveTimeSpan?.let { span ->
                        MaiText(
                            text = stringResource(R.string.storage_records_span, formatSpanText(span, zoneId)),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }

            if (detail.loading && detail.records.isEmpty()) {
                item(key = "detail-loading") {
                    MaiLoadingState(description = stringResource(R.string.storage_loading))
                }
            } else if (detail.records.isEmpty()) {
                item(key = "detail-empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.storage_empty),
                        description = stringResource(R.string.storage_empty_records_hint),
                        icon = detail.icon,
                    )
                }
            } else {
                items(
                    items = detail.records,
                    key = { row -> row.seq },
                ) { row ->
                    val formattedTime: String =
                        remember(row.timestampEpochMillis) {
                            Instant
                                .ofEpochMilli(row.timestampEpochMillis)
                                .atZone(zoneId)
                                .format(timeFormatter)
                        }
                    val included: Boolean = row.seq !in detail.excludedSeqs
                    StorageRecordRowCard(
                        row = row,
                        formattedTime = formattedTime,
                        included = included,
                        onToggleIncluded = { viewModel.toggleRecordIncluded(row.seq) },
                        onInspect = { viewModel.inspectRecord(row) },
                    )
                }

                if (detail.pageCount > 1) {
                    item(key = "detail-pagination") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiButton(
                                text = stringResource(R.string.storage_prev_page),
                                onClick = viewModel::previousPage,
                                enabled = detail.pageIndex > 0,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                            MaiText(
                                text =
                                    stringResource(
                                        R.string.storage_page_indicator,
                                        detail.pageIndex + 1,
                                        detail.pageCount,
                                    ),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = stringResource(R.string.storage_next_page),
                                onClick = viewModel::nextPage,
                                enabled = detail.pageIndex + 1 < detail.pageCount,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }
            }
        }
    }

    // 多格式结构化导出弹窗
    if (exportDialogOpen) {
        val preview =
            viewModel.buildExportPreview(
                format = selectedExportFormat,
                domainTitle = domainTitle,
                timeRangeLabel = timeRangeLabel,
            )
        val formatOptions: List<MaiChoiceOption> =
            listOf(
                MaiChoiceOption(
                    id = StorageExportFormat.JsonLines.name,
                    label = stringResource(R.string.storage_export_format_jsonl),
                    description = stringResource(R.string.storage_export_format_jsonl_desc),
                    badge = stringResource(R.string.storage_export_badge_recommended),
                ),
                MaiChoiceOption(
                    id = StorageExportFormat.JsonDocument.name,
                    label = stringResource(R.string.storage_export_format_json),
                    description = stringResource(R.string.storage_export_format_json_desc),
                ),
                MaiChoiceOption(
                    id = StorageExportFormat.Csv.name,
                    label = stringResource(R.string.storage_export_format_csv),
                    description = stringResource(R.string.storage_export_format_csv_desc),
                ),
            )
        val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
        MaiDialogContent(
            title = stringResource(R.string.storage_export_dialog_title),
            onDismiss = { exportDialogOpen = false },
            body = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiText(
                        text =
                            stringResource(
                                R.string.storage_export_summary_line,
                                if (detail.target.scope == StorageScopeKind.PerProfile && subtitleTarget.isNotBlank()) {
                                    "$domainTitle · $subtitleTarget"
                                } else {
                                    domainTitle
                                },
                                preview?.recordCount ?: detail.selectedCount,
                            ),
                        role = MaiTextRole.Body,
                    )
                    preview?.actualTimeSpan?.let { span ->
                        MaiText(
                            text = stringResource(R.string.storage_export_span_line, formatSpanText(span, zoneId)),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                    MaiText(
                        text = stringResource(R.string.storage_export_format_label),
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiChoiceGroup(
                        options = formatOptions,
                        selectedId = selectedExportFormat.name,
                        onSelect = { id ->
                            StorageExportFormat.entries
                                .firstOrNull { candidate -> candidate.name == id }
                                ?.let { selectedExportFormat = it }
                        },
                    )
                    preview?.suggestedFileName?.let { fileName ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MaiText(
                                text = stringResource(R.string.storage_export_filename_label),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(MaiShape.field)
                                        .background(MaiColor.surfaceSunken)
                                        .border(lineWidth, MaiColor.border, MaiShape.field)
                                        .padding(MaiSpacing.inline),
                            ) {
                                MaiText(
                                    text = fileName,
                                    role = MaiTextRole.Code,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                        }
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.storage_cancel),
                    onClick = { exportDialogOpen = false },
                    style = MaiButtonStyle.Text,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.storage_export_confirm),
                    enabled = detail.selectedCount > 0,
                    onClick = {
                        val chosenFormat = selectedExportFormat
                        exportDialogOpen = false
                        scope.launch {
                            val prepared =
                                viewModel.prepareExport(
                                    format = chosenFormat,
                                    domainTitle = domainTitle,
                                    timeRangeLabel = timeRangeLabel,
                                )
                            if (prepared == null) {
                                feedbackBanner = failedText to MaiStatus.Danger
                                return@launch
                            }
                            try {
                                when (
                                    exporter.exportText(
                                        suggestedFileName = prepared.suggestedFileName,
                                        mimeType = prepared.mimeType,
                                        content = prepared.lines,
                                    )
                                ) {
                                    TextExportResult.Exported -> {
                                        val msg =
                                            resources.getString(R.string.storage_exported_count, prepared.recordCount)
                                        feedbackBanner = msg to MaiStatus.Success
                                    }

                                    TextExportResult.Cancelled -> {
                                    }

                                    TextExportResult.Failed -> {
                                        feedbackBanner = failedText to MaiStatus.Danger
                                    }
                                }
                            } catch (_: IOException) {
                                feedbackBanner = failedText to MaiStatus.Danger
                            }
                        }
                    },
                )
            },
        )
    }

    // 删除确认弹窗：明确展示域、当前筛选条件摘要与将删除条数
    if (confirmDeleteOpen) {
        val targetDisplay: String =
            if (detail.target.scope == StorageScopeKind.PerProfile && subtitleTarget.isNotBlank()) {
                "$domainTitle（$subtitleTarget）"
            } else {
                domainTitle
            }
        val stateLabel: String? = detail.filter.selectedStateFilter?.let { id -> stateFilterLabel(id) }
        MaiDialogContent(
            title = stringResource(R.string.storage_delete_confirm_title),
            onDismiss = { confirmDeleteOpen = false },
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiText(
                        text =
                            if (detail.isFullDomainSelected) {
                                stringResource(R.string.storage_delete_confirm_all, targetDisplay, detail.selectedCount)
                            } else {
                                stringResource(
                                    R.string.storage_delete_confirm_filtered,
                                    targetDisplay,
                                    detail.selectedCount,
                                )
                            },
                        role = MaiTextRole.Body,
                    )
                    if (detail.filter.hasActiveFilters || detail.excludedSeqs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (detail.filter.timeRange != TimeRangeFilter.All) {
                                MaiText(
                                    text = stringResource(R.string.storage_delete_confirm_criteria_time, timeRangeLabel),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (detail.filter.query.isNotBlank()) {
                                MaiText(
                                    text =
                                        stringResource(
                                            R.string.storage_delete_confirm_criteria_query,
                                            detail.filter.query.trim(),
                                        ),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (detail.filter.selectedBadges.isNotEmpty()) {
                                MaiText(
                                    text =
                                        stringResource(
                                            R.string.storage_delete_confirm_criteria_badges,
                                            detail.filter.selectedBadges
                                                .sorted()
                                                .joinToString(" / "),
                                        ),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (!stateLabel.isNullOrBlank()) {
                                MaiText(
                                    text = stringResource(R.string.storage_delete_confirm_criteria_state, stateLabel),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (detail.excludedSeqs.isNotEmpty()) {
                                MaiText(
                                    text =
                                        stringResource(
                                            R.string.storage_delete_confirm_criteria_excluded,
                                            detail.excludedSeqs.size,
                                        ),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.AccentText,
                                )
                            }
                        }
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.storage_cancel),
                    onClick = { confirmDeleteOpen = false },
                    style = MaiButtonStyle.Text,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.storage_delete_confirm_button, detail.selectedCount),
                    style = MaiButtonStyle.Danger,
                    onClick = {
                        confirmDeleteOpen = false
                        scope.launch {
                            val removed: Int = viewModel.deleteSelectedMatching()
                            feedbackBanner =
                                resources.getString(R.string.storage_deleted_feedback, removed) to
                                if (removed > 0) MaiStatus.Success else MaiStatus.Info
                        }
                    },
                )
            },
        )
    }

    // 单条记录详情检视弹窗
    detail.inspectedRecord?.let { inspected ->
        val inspectedTime: String =
            remember(inspected.timestampEpochMillis) {
                Instant
                    .ofEpochMilli(inspected.timestampEpochMillis)
                    .atZone(zoneId)
                    .format(timeFormatter)
            }
        val copyContent: String = inspected.detailPayload.ifBlank { inspected.summary }
        val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
        MaiDialogContent(
            title = inspected.primaryLabel.ifBlank { domainTitle },
            onDismiss = { viewModel.inspectRecord(null) },
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (inspected.badge.isNotBlank()) {
                            MaiTag(text = inspected.badge, tone = badgeToneForLabel(inspected.badge))
                        }
                        MaiText(text = inspectedTime, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                    }
                    if (inspected.secondaryLabel.isNotBlank()) {
                        MaiText(
                            text = inspected.secondaryLabel,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .clip(MaiShape.field)
                                .background(MaiColor.surfaceSunken)
                                .border(lineWidth, MaiColor.border, MaiShape.field)
                                .verticalScroll(rememberScrollState())
                                .padding(MaiSpacing.inline),
                    ) {
                        SelectionContainer {
                            MaiText(
                                text = copyContent,
                                role = MaiTextRole.Code,
                            )
                        }
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.storage_copy),
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText(inspected.primaryLabel, copyContent)),
                            )
                        }
                        viewModel.inspectRecord(null)
                    },
                    style = MaiButtonStyle.Secondary,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.storage_close),
                    onClick = { viewModel.inspectRecord(null) },
                )
            },
        )
    }
}

@Composable
private fun StorageDetailBottomBar(
    detail: StorageDomainDetailUiState,
    onRestoreAll: () -> Unit,
    onExportClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val hasSelection: Boolean = detail.selectedCount > 0 && !detail.deleting
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MaiText(
                    text =
                        if (detail.isFullDomainSelected) {
                            stringResource(R.string.storage_batch_selected_all, detail.selectedCount)
                        } else {
                            stringResource(R.string.storage_batch_selected_filtered, detail.selectedCount)
                        },
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.excludedSeqs.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        MaiText(
                            text = stringResource(R.string.storage_batch_excluded_hint, detail.excludedSeqs.size),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiButton(
                            text = stringResource(R.string.storage_batch_restore_all),
                            onClick = onRestoreAll,
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                    }
                }
            }
            MaiButton(
                text = stringResource(R.string.storage_export_action),
                onClick = onExportClick,
                enabled = hasSelection,
                icon = MaiIcons.Action.download,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
            MaiButton(
                text =
                    stringResource(
                        if (detail.deleting) R.string.storage_deleting else R.string.storage_delete_action,
                    ),
                onClick = onDeleteClick,
                enabled = hasSelection,
                loading = detail.deleting,
                icon = MaiIcons.Action.delete,
                style = MaiButtonStyle.Danger,
                size = MaiButtonSize.Small,
            )
        }
    }
}

@Composable
private fun StorageRecordRowCard(
    row: StorageRecordView,
    formattedTime: String,
    included: Boolean,
    onToggleIncluded: () -> Unit,
    onInspect: () -> Unit,
) {
    MaiCard(
        onClick = onInspect,
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        modifier = Modifier.fillMaxWidth().alpha(if (included) 1f else 0.56f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.Top,
        ) {
            MaiCompactCheckbox(
                checked = included,
                onCheckedChange = { onToggleIncluded() },
                contentDescription = stringResource(R.string.storage_record_include_desc),
                compactSize = true,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (row.badge.isNotBlank()) {
                            MaiTag(text = row.badge, tone = badgeToneForLabel(row.badge))
                        }
                        MaiText(
                            text = row.primaryLabel,
                            role = MaiTextRole.Label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MaiText(
                        text = formattedTime,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
                MaiText(
                    text = row.summary,
                    role = MaiTextRole.Body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun formatPolicyBrief(
    capabilities: StorageRetentionCapabilities,
    policy: DomainStoragePolicy,
): String? {
    val hasDays = capabilities.allowedRetentionDays.isNotEmpty()
    val hasCount = capabilities.allowedMaxCounts.isNotEmpty()
    return when {
        hasDays && hasCount -> stringResource(R.string.storage_policy_compact, policy.retentionDays, policy.maxCount)
        hasCount -> stringResource(R.string.storage_policy_count_only, policy.maxCount)
        hasDays -> stringResource(R.string.storage_policy_days_option, policy.retentionDays)
        else -> null
    }
}

@Composable
private fun stateFilterLabel(stateId: String): String =
    when (stateId) {
        StorageStateFilters.CRASH_ONLY -> stringResource(R.string.storage_filter_state_crash_only)
        StorageStateFilters.UNREAD -> stringResource(R.string.storage_filter_state_unread)
        StorageStateFilters.READ -> stringResource(R.string.storage_filter_state_read)
        else -> stateId
    }

private fun formatSpanText(
    span: StorageTimeSpan,
    zoneId: ZoneId,
): String {
    val startText: String = Instant.ofEpochMilli(span.earliestEpochMillis).atZone(zoneId).format(SPAN_FORMATTER)
    val endText: String = Instant.ofEpochMilli(span.latestEpochMillis).atZone(zoneId).format(SPAN_FORMATTER)
    return if (startText == endText) startText else "$startText ~ $endText"
}

private fun badgeToneForLabel(badge: String): MaiTagTone =
    when (badge.trim().uppercase()) {
        "ERROR", "CRITICAL", "HIGH" -> MaiTagTone.Status(MaiStatus.Danger)
        "WARN", "WARNING" -> MaiTagTone.Status(MaiStatus.Warning)
        "INFO", "DEFAULT" -> MaiTagTone.Status(MaiStatus.Info)
        else -> MaiTagTone.Neutral
    }

private val SPAN_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
