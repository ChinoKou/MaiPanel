package io.github.chinokou.maipanel.feature.panel.settings.ui.developer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.languageLabelRes
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.themeModeLabelRes
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.themeStyleLabelRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal enum class InlineDiagnosticPhase {
    Idle,
    Running,
    Success,
}

internal data class InlineDiagnosticStatus(
    val phase: InlineDiagnosticPhase = InlineDiagnosticPhase.Idle,
    val detail: String? = null,
    val token: Int = 0,
)

/** 开发者工具页 Route。 */
@Composable
internal fun DeveloperToolsRoute(
    onBack: () -> Unit,
    onOpenPanelLogs: () -> Unit,
    onOpenCrashLab: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeveloperToolsViewModel = hiltViewModel(),
) {
    val state: DeveloperToolsUiState by viewModel.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var notificationStatus: InlineDiagnosticStatus by remember { mutableStateOf(InlineDiagnosticStatus()) }
    var errorLogStatus: InlineDiagnosticStatus by remember { mutableStateOf(InlineDiagnosticStatus()) }

    DeveloperToolsScreen(
        state = state,
        notificationStatus = notificationStatus,
        errorLogStatus = errorLogStatus,
        onBack = onBack,
        onOpenPanelLogs = onOpenPanelLogs,
        onOpenCrashLab = onOpenCrashLab,
        onSendTestNotification = {
            if (notificationStatus.phase == InlineDiagnosticPhase.Running) {
                return@DeveloperToolsScreen
            }
            val nextToken: Int = notificationStatus.token + 1
            notificationStatus = InlineDiagnosticStatus(phase = InlineDiagnosticPhase.Running, token = nextToken)
            scope.launch {
                viewModel.sendTestNotification(
                    title = resources.getString(R.string.dev_test_notification_payload_title),
                    body = resources.getString(R.string.dev_test_notification_payload_body),
                    details =
                        resources.getString(
                            R.string.dev_test_notification_payload_details,
                            state.versionText,
                            state.androidVersionText,
                        ),
                )
                delay(DIAGNOSTIC_SPIN_MS)
                val timestamp: String = LocalTime.now().format(TIME_FORMATTER)
                notificationStatus =
                    InlineDiagnosticStatus(
                        phase = InlineDiagnosticPhase.Success,
                        detail = resources.getString(R.string.dev_test_notification_sent, timestamp),
                        token = nextToken,
                    )
                delay(DIAGNOSTIC_RESET_MS)
                if (notificationStatus.token == nextToken) {
                    notificationStatus = notificationStatus.copy(phase = InlineDiagnosticPhase.Idle)
                }
            }
        },
        onRecordHandledError = {
            if (errorLogStatus.phase == InlineDiagnosticPhase.Running) {
                return@DeveloperToolsScreen
            }
            val nextToken: Int = errorLogStatus.token + 1
            errorLogStatus = InlineDiagnosticStatus(phase = InlineDiagnosticPhase.Running, token = nextToken)
            scope.launch {
                viewModel.recordHandledErrorLog(
                    message = resources.getString(R.string.dev_record_error_payload),
                )
                delay(DIAGNOSTIC_SPIN_MS)
                val timestamp: String = LocalTime.now().format(TIME_FORMATTER)
                errorLogStatus =
                    InlineDiagnosticStatus(
                        phase = InlineDiagnosticPhase.Success,
                        detail = resources.getString(R.string.dev_record_error_done, timestamp),
                        token = nextToken,
                    )
                delay(DIAGNOSTIC_RESET_MS)
                if (errorLogStatus.token == nextToken) {
                    errorLogStatus = errorLogStatus.copy(phase = InlineDiagnosticPhase.Idle)
                }
            }
        },
        modifier = modifier,
    )
}

/**
 * 开发者工具首页：收纳面板日志、卡片内诊断动作、崩溃与异常触发入口以及完整运行环境信息。
 */
@Composable
internal fun DeveloperToolsScreen(
    state: DeveloperToolsUiState,
    onBack: () -> Unit,
    onOpenPanelLogs: () -> Unit,
    onOpenCrashLab: () -> Unit,
    onSendTestNotification: () -> Unit,
    onRecordHandledError: () -> Unit,
    modifier: Modifier = Modifier,
    notificationStatus: InlineDiagnosticStatus = InlineDiagnosticStatus(),
    errorLogStatus: InlineDiagnosticStatus = InlineDiagnosticStatus(),
) {
    val context: Context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val isDebuggable: Boolean = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val buildLabel: String =
        "${if (isDebuggable) "Debug" else "Release"} · ${context.packageName}"
    val deviceWithAbi: String =
        buildList {
            if (state.deviceModelText.isNotBlank()) add(state.deviceModelText)
            if (state.primaryAbi.isNotBlank()) add(state.primaryAbi)
        }.joinToString(" · ")
    val windowSize = LocalWindowInfo.current.containerSize
    val screenWidthDp: Int =
        with(density) {
            windowSize.width
                .toDp()
                .value
                .roundToInt()
        }
    val screenHeightDp: Int =
        with(density) {
            windowSize.height
                .toDp()
                .value
                .roundToInt()
        }
    val displayText: String =
        String.format(
            Locale.ROOT,
            "%d × %d dp · %d dpi · %.2fx",
            screenWidthDp,
            screenHeightDp,
            configuration.densityDpi,
            density.fontScale,
        )
    val appearanceText: String =
        listOf(
            stringResource(languageLabelRes(state.localeTags)),
            stringResource(themeStyleLabelRes(state.themeStyle)),
            stringResource(themeModeLabelRes(state.themeMode)),
        ).joinToString(" · ")
    val memoryText: String =
        remember(state.totalLogCount, state.databaseSizeBytes) {
            val runtime: Runtime = Runtime.getRuntime()
            val usedMb: Long = (runtime.totalMemory() - runtime.freeMemory()) / BYTES_PER_MIB
            val maxMb: Long = runtime.maxMemory() / BYTES_PER_MIB
            "$usedMb MB / $maxMb MB"
        }
    val databaseText: String =
        stringResource(
            R.string.dev_env_database_value,
            Formatter.formatShortFileSize(context, state.databaseSizeBytes),
            state.totalStoredRecords,
        )
    val instanceText: String =
        state.activeInstanceName?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.dev_env_instance_none)

    val diagnosticsHighlight: MaiHighlightState =
        when {
            notificationStatus.phase == InlineDiagnosticPhase.Running ||
                errorLogStatus.phase == InlineDiagnosticPhase.Running -> MaiHighlightState.Running

            notificationStatus.phase == InlineDiagnosticPhase.Success ||
                errorLogStatus.phase == InlineDiagnosticPhase.Success -> MaiHighlightState.Success

            else -> MaiHighlightState.None
        }

    var copiedEnv: Boolean by remember { mutableStateOf(false) }
    LaunchedEffect(copiedEnv) {
        if (copiedEnv) {
            delay(COPY_FEEDBACK_MS)
            copiedEnv = false
        }
    }

    val envRows: List<Pair<String, String>> =
        buildList {
            add(stringResource(R.string.settings_about_version_label) to state.versionText)
            add(stringResource(R.string.dev_env_build_label) to buildLabel)
            add(stringResource(R.string.settings_about_core_range_label) to state.coreRangeText)
            add(stringResource(R.string.dev_env_instance_label) to instanceText)
            if (state.androidVersionText.isNotBlank()) {
                add(stringResource(R.string.dev_env_android_label) to state.androidVersionText)
            }
            if (deviceWithAbi.isNotBlank()) {
                add(stringResource(R.string.dev_env_device_label) to deviceWithAbi)
            }
            add(stringResource(R.string.dev_env_display_label) to displayText)
            add(stringResource(R.string.dev_env_appearance_label) to appearanceText)
            add(stringResource(R.string.dev_env_memory_label) to memoryText)
            add(stringResource(R.string.dev_env_database_label) to databaseText)
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.dev_tools_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "dev-logs-and-diagnostics") {
                MaiCard(
                    title = stringResource(R.string.dev_section_diagnostics),
                    subtitle = stringResource(R.string.dev_section_diagnostics_desc),
                    accentColor = MaiColor.domain(MaiDomain.Monitor),
                    modifier = Modifier.maiHighlightBorder(diagnosticsHighlight),
                ) {
                    val logsSubtitle: String =
                        if (state.crashLogCount > 0) {
                            stringResource(
                                R.string.dev_panel_logs_subtitle_with_crashes,
                                state.totalLogCount,
                                state.crashLogCount,
                            )
                        } else {
                            stringResource(R.string.dev_panel_logs_subtitle_count, state.totalLogCount)
                        }
                    MaiListRow(
                        title = stringResource(R.string.panel_logs_title),
                        subtitle = logsSubtitle,
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.BotSettings.debug,
                                size = MaiIconBadgeSize.Medium,
                                tone = MaiIconBadgeTone.Domain(MaiDomain.Monitor),
                            )
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                if (state.crashLogCount > 0) {
                                    MaiTag(
                                        text = stringResource(R.string.dev_crash_count_badge, state.crashLogCount),
                                        tone = MaiTagTone.Status(MaiStatus.Danger),
                                    )
                                }
                                MaiIcon(
                                    ref = MaiIcons.Navigation.forward,
                                    contentDescription = null,
                                    tint = MaiColor.contentSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = onOpenPanelLogs,
                        modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.DEVELOPER_PANEL_LOGS_ROW),
                    )
                    MaiDivider()
                    DiagnosticActionRow(
                        title = stringResource(R.string.dev_send_test_notification),
                        subtitle = stringResource(R.string.dev_send_test_notification_desc),
                        leadingIcon = MaiIcons.Action.notifications,
                        leadingTone = MaiIconBadgeTone.Accent,
                        actionTint = MaiColor.accentText,
                        status = notificationStatus,
                        onTrigger = onSendTestNotification,
                    )
                    MaiDivider()
                    DiagnosticActionRow(
                        title = stringResource(R.string.dev_record_error_log),
                        subtitle = stringResource(R.string.dev_record_error_log_desc),
                        leadingIcon = MaiIcons.Status.error,
                        leadingTone = MaiIconBadgeTone.Status(MaiStatus.Warning),
                        actionTint = MaiColor.warningText,
                        status = errorLogStatus,
                        onTrigger = onRecordHandledError,
                    )
                }
            }

            item(key = "dev-fault-injection") {
                MaiCard(
                    title = stringResource(R.string.dev_section_fault_injection),
                    subtitle = stringResource(R.string.dev_section_fault_injection_desc),
                    accentColor = MaiColor.danger,
                ) {
                    MaiListRow(
                        title = stringResource(R.string.dev_crash_lab_title),
                        subtitle = stringResource(R.string.dev_crash_lab_entry_desc),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Status.warning,
                                size = MaiIconBadgeSize.Medium,
                                tone = MaiIconBadgeTone.Status(MaiStatus.Danger),
                            )
                        },
                        trailing = {
                            MaiIcon(
                                ref = MaiIcons.Navigation.forward,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = onOpenCrashLab,
                        modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.DEVELOPER_CRASH_LAB_ROW),
                    )
                }
            }

            item(key = "dev-environment") {
                val copyActionLabel: String = stringResource(R.string.dev_env_copy_action)
                val copiedLabel: String = stringResource(R.string.dev_env_copied)
                MaiCard(
                    title = stringResource(R.string.dev_section_environment),
                    headerTrailing = {
                        MaiCompactActionButton(
                            icon = if (copiedEnv) MaiIcons.Status.success else MaiIcons.Action.copy,
                            contentDescription = copyActionLabel,
                            onClick = {
                                val snapshot: String =
                                    envRows.joinToString("\n") { (label, value) -> "$label: $value" }
                                copyEnvironmentSnapshot(context, snapshot)
                                copiedEnv = true
                            },
                            tint = if (copiedEnv) MaiColor.success else MaiColor.contentSecondary,
                            highlight = if (copiedEnv) MaiHighlightState.Success else MaiHighlightState.None,
                        )
                    },
                    modifier =
                        Modifier.maiHighlightBorder(
                            if (copiedEnv) MaiHighlightState.Success else MaiHighlightState.None,
                        ),
                ) {
                    AnimatedVisibility(
                        visible = copiedEnv,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        MaiRecessedCard(
                            highlight = MaiHighlightState.Success,
                            modifier = Modifier.padding(bottom = MaiSpacing.inline),
                        ) {
                            MaiText(
                                text = copiedLabel,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.SuccessText,
                            )
                        }
                    }
                    envRows.forEachIndexed { index, (label, value) ->
                        if (index > 0) {
                            MaiDivider()
                        }
                        MaiKeyValueRow(
                            label = label,
                            value = value,
                            monospaceValue = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticActionRow(
    title: String,
    subtitle: String,
    leadingIcon: MaiIconRef,
    leadingTone: MaiIconBadgeTone,
    actionTint: Color,
    status: InlineDiagnosticStatus,
    onTrigger: () -> Unit,
) {
    val highlight: MaiHighlightState =
        when (status.phase) {
            InlineDiagnosticPhase.Idle -> MaiHighlightState.None
            InlineDiagnosticPhase.Running -> MaiHighlightState.Running
            InlineDiagnosticPhase.Success -> MaiHighlightState.Success
        }
    val actionIcon: MaiIconRef =
        if (status.phase == InlineDiagnosticPhase.Success) {
            MaiIcons.Status.success
        } else {
            MaiIcons.Action.test
        }
    val resolvedTint: Color =
        if (status.phase == InlineDiagnosticPhase.Success) {
            MaiColor.success
        } else {
            actionTint
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        MaiListRow(
            title = title,
            subtitle = subtitle,
            leading = {
                MaiIconBadge(
                    icon = leadingIcon,
                    size = MaiIconBadgeSize.Medium,
                    tone = leadingTone,
                )
            },
            trailing = {
                MaiCompactActionButton(
                    icon = actionIcon,
                    contentDescription = title,
                    onClick = onTrigger,
                    loading = status.phase == InlineDiagnosticPhase.Running,
                    tint = resolvedTint,
                    highlight = highlight,
                )
            },
            onClick = onTrigger,
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedVisibility(
            visible = !status.detail.isNullOrBlank(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            status.detail?.let { detailText ->
                MaiInlineFeedbackStrip(
                    text = detailText,
                    status = MaiStatus.Success,
                    highlight =
                        if (status.phase == InlineDiagnosticPhase.Success) {
                            MaiHighlightState.Success
                        } else {
                            MaiHighlightState.None
                        },
                    icon = MaiIcons.Status.success,
                    iconSize = 14.dp,
                    horizontalGap = MaiSpacing.inline / 2,
                    modifier = Modifier.padding(bottom = MaiSpacing.inline),
                )
            }
        }
    }
}

private fun copyEnvironmentSnapshot(
    context: Context,
    text: String,
) {
    val manager: ClipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("MaiPanel Runtime Environment", text))
}

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
private const val BYTES_PER_MIB: Long = 1_048_576L
private const val DIAGNOSTIC_SPIN_MS: Long = 240L
private const val DIAGNOSTIC_RESET_MS: Long = 2_400L
private const val COPY_FEEDBACK_MS: Long = 2_200L

@MaiPreviews
@Composable
private fun DeveloperToolsScreenPreview() {
    MaiPreviewSurface {
        DeveloperToolsScreen(
            state =
                DeveloperToolsUiState(
                    versionText = "1.0.0（1）",
                    coreRangeText = "1.3.0 - 1.3.19",
                    androidVersionText = "Android 15 (API 35)",
                    deviceModelText = "Pixel 9",
                    primaryAbi = "arm64-v8a",
                    activeInstanceName = "192.168.100.101",
                    databaseSizeBytes = 2_457_600L,
                    totalStoredRecords = 1_240,
                    totalLogCount = 128,
                    crashLogCount = 2,
                ),
            onBack = {},
            onOpenPanelLogs = {},
            onOpenCrashLab = {},
            onSendTestNotification = {},
            onRecordHandledError = {},
        )
    }
}
