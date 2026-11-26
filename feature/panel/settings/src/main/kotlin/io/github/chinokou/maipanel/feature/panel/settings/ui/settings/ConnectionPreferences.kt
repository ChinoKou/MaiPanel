package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.platform.BackgroundReadinessChecklist
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/** 实时连接与后台保活设置 Route。 */
@Composable
internal fun RealtimeSettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    RealtimeSettingsScreen(
        state = state,
        onToggleKeepAlive = viewModel::setRealtimeBackgroundKeepAlive,
        onToggleSubscription = viewModel::setBackgroundSubscriptionEnabled,
        onBack = onBack,
    )
}

@Composable
internal fun RealtimeSettingsScreen(
    state: SettingsUiState,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleSubscription: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller: BackgroundKeepAliveController = LocalBackgroundKeepAliveController.current
    ObserveReadinessOnResume(controller = controller)

    val readiness: BackgroundReadinessStatus by controller.readiness.collectAsStateWithLifecycle()
    val serviceRunning: Boolean by controller.foregroundServiceRunning.collectAsStateWithLifecycle()
    val systemReady: Boolean = readiness.isReady
    val readyCount: Int = readiness.completedCheckCount()
    val subscriptionsUnlocked: Boolean = systemReady && state.realtimeBackgroundKeepAlive
    var readinessExpanded: Boolean by rememberSaveable { mutableStateOf(!systemReady) }
    LaunchedEffect(systemReady) {
        readinessExpanded = !systemReady
    }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_section_realtime),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.section),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "realtime-readiness") {
                val accentColor = if (systemReady) MaiColor.success else MaiColor.warning
                val readinessSubtitle: String =
                    when {
                        systemReady && serviceRunning -> {
                            stringResource(R.string.settings_realtime_readiness_ready_running, readyCount, READINESS_TOTAL_CHECKS)
                        }

                        systemReady -> {
                            stringResource(R.string.settings_realtime_readiness_ready_idle, readyCount, READINESS_TOTAL_CHECKS)
                        }

                        else -> {
                            stringResource(R.string.settings_realtime_readiness_progress, readyCount, READINESS_TOTAL_CHECKS)
                        }
                    }
                MaiFoldCard(
                    title = stringResource(R.string.settings_realtime_readiness_title),
                    subtitle = readinessSubtitle,
                    expanded = readinessExpanded,
                    onToggle = { readinessExpanded = !readinessExpanded },
                    accentColor = accentColor,
                    leading = {
                        MaiIconBadge(
                            icon = MaiIcons.Domain.connection,
                            size = MaiIconBadgeSize.Small,
                            tone = MaiIconBadgeTone.Custom(accentColor),
                        )
                    },
                    trailing = {
                        MaiTag(
                            text =
                                stringResource(
                                    if (systemReady) {
                                        R.string.settings_realtime_badge_ready
                                    } else {
                                        R.string.settings_realtime_badge_incomplete
                                    },
                                ),
                            tone = MaiTagTone.Status(if (systemReady) MaiStatus.Success else MaiStatus.Warning),
                        )
                    },
                    modifier = Modifier.testTag(SettingsTestTags.REALTIME_READINESS_CARD),
                ) {
                    if (state.realtimeBackgroundKeepAlive && !systemReady) {
                        MaiBanner(
                            title = stringResource(R.string.settings_realtime_paused_by_system),
                            status = MaiStatus.Warning,
                        )
                    }
                    BackgroundReadinessChecklist(
                        status = readiness,
                        controller = controller,
                        onRefresh = { controller.refreshReadiness() },
                    )
                }
            }

            item(key = "realtime-channel-keepalive") {
                MaiCard(
                    title = stringResource(R.string.settings_realtime_section_connection),
                    subtitle = stringResource(R.string.settings_realtime_channel_subtitle),
                    contentSpacing = MaiSpacing.listItem,
                ) {
                    if (!systemReady) {
                        MaiBanner(
                            title = stringResource(R.string.settings_realtime_locked_by_readiness),
                            status = MaiStatus.Warning,
                        )
                    }
                    MaiSettingSwitch(
                        title = stringResource(R.string.settings_realtime_keepalive_switch),
                        subtitle = stringResource(R.string.settings_realtime_keepalive_hint),
                        maxSubtitleLines = 4,
                        checked = state.realtimeBackgroundKeepAlive,
                        enabled = systemReady,
                        onCheckedChange = onToggleKeepAlive,
                        modifier = Modifier.testTag(SettingsTestTags.REALTIME_KEEPALIVE_SWITCH),
                    )
                }
            }

            item(key = "realtime-subscriptions") {
                MaiCard(
                    title = stringResource(R.string.settings_realtime_subscriptions_title),
                    subtitle = stringResource(R.string.settings_realtime_subscriptions_subtitle),
                    contentSpacing = MaiSpacing.listItem,
                ) {
                    if (!subscriptionsUnlocked) {
                        MaiBanner(
                            title = stringResource(R.string.settings_realtime_subscriptions_locked_hint),
                            status = MaiStatus.Info,
                        )
                    }
                    if (state.backgroundSubscriptions.isEmpty()) {
                        MaiEmptyState(
                            title = stringResource(R.string.settings_realtime_subscriptions_empty),
                            description = stringResource(R.string.settings_realtime_subscriptions_subtitle),
                            icon = MaiIcons.Domain.connection,
                        )
                    } else {
                        state.backgroundSubscriptions.forEach { subscription ->
                            MaiSettingSwitch(
                                title = stringResource(subscription.titleRes),
                                subtitle = stringResource(subscription.descriptionRes),
                                maxSubtitleLines = 3,
                                checked = subscription.enabled,
                                enabled = subscriptionsUnlocked,
                                onCheckedChange = { enabled ->
                                    onToggleSubscription(subscription.subscriptionId, enabled)
                                },
                                leading = {
                                    MaiIconBadge(
                                        icon = subscription.icon,
                                        size = MaiIconBadgeSize.Small,
                                        tone =
                                            if (subscriptionsUnlocked && subscription.enabled) {
                                                MaiIconBadgeTone.Accent
                                            } else {
                                                MaiIconBadgeTone.Neutral
                                            },
                                    )
                                },
                                modifier =
                                    Modifier.testTag(
                                        SettingsTestTags.backgroundSubscriptionSwitch(subscription.subscriptionId),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 通知设置与渠道管理 Route。 */
@Composable
internal fun NotificationSettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    NotificationSettingsScreen(
        state = state,
        onSetInAppBannerEnabled = viewModel::setInAppNotificationBannerEnabled,
        onToggleChannel = viewModel::setNotificationChannelEnabled,
        onBack = onBack,
    )
}

@Composable
internal fun NotificationSettingsScreen(
    state: SettingsUiState,
    onSetInAppBannerEnabled: (Boolean) -> Unit,
    onToggleChannel: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller: BackgroundKeepAliveController = LocalBackgroundKeepAliveController.current
    ObserveReadinessOnResume(controller = controller)
    val readiness: BackgroundReadinessStatus by controller.readiness.collectAsStateWithLifecycle()
    val permissionGranted: Boolean = readiness.notificationPermissionGranted
    val activeCount: Int = state.enabledNotificationChannelCount
    val totalCount: Int = state.notificationChannels.size

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.notifications_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.section),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "notifications-permission") {
                val accentColor = if (permissionGranted) MaiColor.success else MaiColor.warning
                MaiCard(
                    accentColor = accentColor,
                    contentSpacing = MaiSpacing.inline,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiIconBadge(
                            icon = MaiIcons.Action.notifications,
                            size = MaiIconBadgeSize.Small,
                            tone = MaiIconBadgeTone.Custom(accentColor),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            MaiText(
                                text = stringResource(R.string.settings_notifications_permission_title),
                                role = MaiTextRole.Subtitle,
                            )
                            MaiText(
                                text =
                                    stringResource(
                                        if (permissionGranted) {
                                            R.string.settings_notifications_permission_granted_desc
                                        } else {
                                            R.string.settings_notifications_permission_missing_desc
                                        },
                                    ),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                        if (permissionGranted) {
                            MaiButton(
                                text = stringResource(R.string.settings_notifications_open_system),
                                onClick = { controller.openNotificationSettings() },
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        } else {
                            MaiTag(
                                text = stringResource(R.string.disabled),
                                tone = MaiTagTone.Status(MaiStatus.Warning),
                            )
                        }
                    }
                    if (!permissionGranted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiButton(
                                text = stringResource(R.string.settings_notifications_open_system),
                                onClick = { controller.openNotificationSettings() },
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                            MaiButton(
                                text = stringResource(R.string.settings_notifications_grant_permission),
                                onClick = { controller.requestNotificationPermission() },
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }
            }

            item(key = "notifications-presentation") {
                MaiCard(
                    title = stringResource(R.string.settings_notifications_presentation_title),
                ) {
                    MaiSettingSwitch(
                        title = stringResource(R.string.settings_notifications_banner_title),
                        subtitle = stringResource(R.string.settings_notifications_banner_desc),
                        maxSubtitleLines = 3,
                        checked = state.inAppNotificationBannerEnabled,
                        onCheckedChange = onSetInAppBannerEnabled,
                        modifier = Modifier.testTag(SettingsTestTags.IN_APP_BANNER_SWITCH),
                    )
                }
            }

            item(key = "notifications-channels") {
                val channelsSubtitle: String =
                    when {
                        totalCount == 0 -> stringResource(R.string.settings_notifications_channels_empty)
                        activeCount > 0 -> stringResource(R.string.settings_notifications_summary_active, activeCount, totalCount)
                        else -> stringResource(R.string.settings_notifications_summary_muted)
                    }
                MaiCard(
                    title = stringResource(R.string.settings_notifications_channels_title),
                    subtitle = channelsSubtitle,
                    contentSpacing = MaiSpacing.listItem,
                ) {
                    if (state.notificationChannels.isEmpty()) {
                        MaiEmptyState(
                            title = stringResource(R.string.settings_notifications_channels_empty),
                            description = stringResource(R.string.settings_notifications_channels_subtitle),
                            icon = MaiIcons.Action.notifications,
                        )
                    } else {
                        state.notificationChannels.forEach { channel ->
                            MaiSettingSwitch(
                                title = stringResource(channel.titleRes),
                                subtitle = stringResource(channel.descriptionRes),
                                maxSubtitleLines = 3,
                                checked = channel.enabled,
                                onCheckedChange = { enabled -> onToggleChannel(channel.channelId, enabled) },
                                leading = {
                                    MaiIconBadge(
                                        icon = channel.icon,
                                        size = MaiIconBadgeSize.Small,
                                        tone =
                                            if (channel.enabled) {
                                                MaiIconBadgeTone.Accent
                                            } else {
                                                MaiIconBadgeTone.Neutral
                                            },
                                    )
                                },
                                modifier =
                                    Modifier.testTag(SettingsTestTags.notificationChannelSwitch(channel.channelId)),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 在页面首次进入及每次从系统设置回到前台时重新检测系统权限与后台准备状态。 */
@Composable
private fun ObserveReadinessOnResume(controller: BackgroundKeepAliveController) {
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        controller.refreshReadiness()
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    controller.refreshReadiness()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/** 统计当前已完成的系统后台准备项数量（共 3 项）。 */
private fun BackgroundReadinessStatus.completedCheckCount(): Int {
    var count = 0
    if (notificationPermissionGranted) count += 1
    if (ignoringBatteryOptimizations) count += 1
    if (!backgroundRestricted) count += 1
    return count
}

private const val READINESS_TOTAL_CHECKS: Int = 3
