package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.platform.BackgroundReadinessSheet
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags

/** 实时连接与后台保活设置页的回调。 */
internal class RealtimeSettingsCallbacks(
    val onSetBackgroundKeepAlive: (Boolean) -> Unit,
    val onSetLogsOutsideReceiving: (Boolean) -> Unit,
    val onSetLogsErrorNotification: (Boolean) -> Unit,
    val onSetLogsReplayCount: (Int) -> Unit,
    val onSetLogsRetentionDays: (Int) -> Unit,
    val onSetLogsRetentionMaxCount: (Int) -> Unit,
)

/**
 * 实时连接与后台保活设置页（docs/ARCHITECTURE.md §10.2）。
 *
 * 用户开启后台保活或错误提醒而当前设备缺少系统权限或省电白名单时，弹出共享的就绪引导面板。
 */
@Composable
internal fun RealtimeSettingsScreen(
    state: SettingsUiState,
    callbacks: RealtimeSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keepAliveController = LocalBackgroundKeepAliveController.current
    val readiness: BackgroundReadinessStatus by keepAliveController.readiness.collectAsStateWithLifecycle()
    val serviceRunning: Boolean by keepAliveController.foregroundServiceRunning.collectAsStateWithLifecycle()
    var showReadinessSheet: Boolean by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    MaiCollectionTemplate(
        title = stringResource(R.string.settings_section_realtime),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "connection-policy") {
                SectionHeading(text = stringResource(R.string.settings_realtime_section_connection))
                MaiSwitch(
                    checked = state.realtimeBackgroundKeepAlive,
                    onCheckedChange = { checked ->
                        callbacks.onSetBackgroundKeepAlive(checked)
                        if (checked) {
                            keepAliveController.refreshReadiness()
                            if (!readiness.isReady) {
                                showReadinessSheet = true
                            }
                        }
                    },
                    label = stringResource(R.string.settings_realtime_keepalive_switch),
                    modifier =
                        Modifier
                            .padding(horizontal = MaiSpacing.page)
                            .testTag(SettingsTestTags.REALTIME_KEEPALIVE_SWITCH),
                )
                MaiText(
                    text = stringResource(R.string.settings_realtime_keepalive_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
                )
                ReadinessSummaryCard(
                    readiness = readiness,
                    serviceRunning = serviceRunning,
                    onOpenReadinessSheet = {
                        keepAliveController.refreshReadiness()
                        showReadinessSheet = true
                    },
                )
            }

            item(key = "logs-policy") {
                Spacer(modifier = Modifier.height(MaiSpacing.section))
                SectionHeading(text = stringResource(R.string.settings_realtime_section_logs))
                MaiSwitch(
                    checked = state.logsKeepReceivingOutsidePage,
                    onCheckedChange = callbacks.onSetLogsOutsideReceiving,
                    label = stringResource(R.string.settings_logs_outside_switch),
                    modifier =
                        Modifier
                            .padding(horizontal = MaiSpacing.page)
                            .testTag(SettingsTestTags.LOGS_OUTSIDE_RECEIVING_SWITCH),
                )
                MaiText(
                    text = stringResource(R.string.settings_logs_outside_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
                )
                Spacer(modifier = Modifier.height(MaiSpacing.inline))
                MaiSwitch(
                    checked = state.logsErrorNotificationEnabled,
                    onCheckedChange = { checked ->
                        callbacks.onSetLogsErrorNotification(checked)
                        if (checked) {
                            keepAliveController.refreshReadiness()
                            if (readiness.needsNotificationPermission) {
                                showReadinessSheet = true
                            }
                        }
                    },
                    label = stringResource(R.string.settings_logs_error_notify_switch),
                    modifier =
                        Modifier
                            .padding(horizontal = MaiSpacing.page)
                            .testTag(SettingsTestTags.LOGS_ERROR_NOTIFY_SWITCH),
                )
                MaiText(
                    text = stringResource(R.string.settings_logs_error_notify_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
                )
            }

            item(key = "logs-storage") {
                Spacer(modifier = Modifier.height(MaiSpacing.section))
                SectionHeading(text = stringResource(R.string.settings_realtime_section_storage))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    val replayOptions =
                        LogsPreferenceDefaults.replayChoices.map { value ->
                            MaiSelectOption(
                                id = value.toString(),
                                label = stringResource(R.string.settings_logs_replay_option, value),
                            )
                        }
                    MaiSelectField(
                        options = replayOptions,
                        selectedId = state.logsReplayCount.toString(),
                        onSelect = { selected ->
                            selected.toIntOrNull()?.let(callbacks.onSetLogsReplayCount)
                        },
                        label = stringResource(R.string.settings_logs_replay_label),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val dayOptions =
                        LogsPreferenceDefaults.allowedRetentionDays.map { days ->
                            MaiSelectOption(
                                id = days.toString(),
                                label = stringResource(R.string.settings_logs_retention_days_option, days),
                            )
                        }
                    MaiSelectField(
                        options = dayOptions,
                        selectedId = state.logsRetentionDays.toString(),
                        onSelect = { selected ->
                            selected.toIntOrNull()?.let(callbacks.onSetLogsRetentionDays)
                        },
                        label = stringResource(R.string.settings_logs_retention_days_label),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val maxCountOptions =
                        LogsPreferenceDefaults.allowedRetentionMaxCounts.map { maxCount ->
                            MaiSelectOption(
                                id = maxCount.toString(),
                                label = stringResource(R.string.settings_logs_retention_count_option, maxCount),
                            )
                        }
                    MaiSelectField(
                        options = maxCountOptions,
                        selectedId = state.logsRetentionMaxCount.toString(),
                        onSelect = { selected ->
                            selected.toIntOrNull()?.let(callbacks.onSetLogsRetentionMaxCount)
                        },
                        label = stringResource(R.string.settings_logs_retention_count_label),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    )

    if (showReadinessSheet) {
        BackgroundReadinessSheet(
            controller = keepAliveController,
            onDismiss = { showReadinessSheet = false },
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    MaiText(
        text = text,
        role = MaiTextRole.Subtitle,
        tone = MaiTextTone.Secondary,
        modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
    )
}

@Composable
private fun ReadinessSummaryCard(
    readiness: BackgroundReadinessStatus,
    serviceRunning: Boolean,
    onOpenReadinessSheet: () -> Unit,
) {
    MaiCard(modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiTag(
                    text =
                        stringResource(
                            if (readiness.isReady) {
                                R.string.settings_realtime_readiness_ready
                            } else {
                                R.string.settings_realtime_readiness_incomplete
                            },
                        ),
                    tone = MaiTagTone.Status(if (readiness.isReady) MaiStatus.Success else MaiStatus.Warning),
                    icon = if (readiness.isReady) MaiIcons.Status.success else MaiIcons.Status.warning,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (serviceRunning) {
                MaiText(
                    text = stringResource(R.string.settings_realtime_readiness_service_active),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.SuccessText,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                MaiButton(
                    text = stringResource(R.string.settings_realtime_readiness_button),
                    onClick = onOpenReadinessSheet,
                    style = MaiButtonStyle.Secondary,
                    modifier = Modifier.testTag(SettingsTestTags.REALTIME_READINESS_BUTTON),
                )
            }
        }
    }
}

@MaiPreviews
@Composable
private fun RealtimeSettingsScreenPreview() {
    val noop =
        remember {
            RealtimeSettingsCallbacks(
                onSetBackgroundKeepAlive = {},
                onSetLogsOutsideReceiving = {},
                onSetLogsErrorNotification = {},
                onSetLogsReplayCount = {},
                onSetLogsRetentionDays = {},
                onSetLogsRetentionMaxCount = {},
            )
        }
    SettingsPreviewHost {
        RealtimeSettingsScreen(
            state = settingsSampleState(),
            callbacks = noop,
            onBack = {},
        )
    }
}
