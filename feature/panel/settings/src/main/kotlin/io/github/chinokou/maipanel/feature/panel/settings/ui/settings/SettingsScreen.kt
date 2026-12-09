package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.UpdateSettings
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/** 设置页的导航回调；由 Route 传给无状态视图。 */
internal class SettingsCallbacks(
    val onNavigate: (Destination) -> Unit,
)

/**
 * 面板设置总览页（docs/ARCHITECTURE.md §10.3、§11.2）。
 *
 * 仅展示纯面板配置项（外观、语言、实时连接与后台保活、通知设置），平铺于统一卡片列表；
 * 存储空间、实例管理与关于由左侧应用抽屉菜单承接。
 */
@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabledChannels: Int = state.enabledNotificationChannelCount
    val totalChannels: Int = state.notificationChannels.size

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            contentPadding =
                PaddingValues(
                    horizontal = MaiSpacing.page,
                    vertical = MaiSpacing.field,
                ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "settings-entries") {
                MaiCard(
                    contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
                ) {
                    SettingsEntryRow(
                        title = stringResource(R.string.settings_section_appearance),
                        subtitle =
                            stringResource(
                                R.string.settings_appearance_subtitle,
                                stringResource(themeModeLabelRes(state.themeMode)),
                                stringResource(themeStyleLabelRes(state.themeStyle)),
                            ),
                        icon = MaiIcons.Domain.theme,
                        badgeTone = MaiIconBadgeTone.Domain(MaiDomain.Chat),
                        tag = SettingsTestTags.APPEARANCE_ROW,
                        onClick = { callbacks.onNavigate(AppearanceSettings) },
                    )
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    SettingsEntryRow(
                        title = stringResource(R.string.settings_section_language),
                        subtitle = stringResource(languageLabelRes(state.localeTags)),
                        icon = MaiIcons.Domain.language,
                        badgeTone = MaiIconBadgeTone.Domain(MaiDomain.Memory),
                        tag = SettingsTestTags.LANGUAGE_ROW,
                        onClick = { callbacks.onNavigate(LanguageSettings) },
                    )
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    SettingsEntryRow(
                        title = stringResource(R.string.settings_section_realtime),
                        subtitle =
                            stringResource(
                                if (state.realtimeBackgroundKeepAlive) {
                                    R.string.settings_realtime_subtitle_on
                                } else {
                                    R.string.settings_realtime_subtitle_off
                                },
                            ),
                        icon = MaiIcons.Domain.connection,
                        badgeTone =
                            if (state.realtimeBackgroundKeepAlive) {
                                MaiIconBadgeTone.Status(MaiStatus.Success)
                            } else {
                                MaiIconBadgeTone.Domain(MaiDomain.Connection)
                            },
                        statusTag = {
                            MaiTag(
                                text =
                                    stringResource(
                                        if (state.realtimeBackgroundKeepAlive) {
                                            R.string.settings_badge_keepalive_on
                                        } else {
                                            R.string.settings_badge_power_save
                                        },
                                    ),
                                tone =
                                    if (state.realtimeBackgroundKeepAlive) {
                                        MaiTagTone.Status(MaiStatus.Success)
                                    } else {
                                        MaiTagTone.Neutral
                                    },
                            )
                        },
                        tag = SettingsTestTags.REALTIME_ROW,
                        onClick = { callbacks.onNavigate(RealtimeSettings) },
                    )
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    val notificationSubtitle: String =
                        when {
                            totalChannels > 0 && enabledChannels > 0 -> {
                                stringResource(R.string.settings_notifications_summary_active, enabledChannels, totalChannels)
                            }

                            totalChannels > 0 -> {
                                stringResource(R.string.settings_notifications_summary_muted)
                            }

                            else -> {
                                stringResource(R.string.settings_notifications_summary_system_only)
                            }
                        }
                    SettingsEntryRow(
                        title = stringResource(R.string.notifications_title),
                        subtitle = notificationSubtitle,
                        icon = MaiIcons.Action.notifications,
                        badgeTone = MaiIconBadgeTone.Domain(MaiDomain.Statistics),
                        statusTag = {
                            if (state.inAppNotificationBannerEnabled || enabledChannels > 0) {
                                MaiTag(
                                    text =
                                        if (totalChannels > 0) {
                                            "$enabledChannels/$totalChannels"
                                        } else {
                                            stringResource(R.string.settings_badge_banner_on)
                                        },
                                    tone =
                                        if (enabledChannels > 0 || state.inAppNotificationBannerEnabled) {
                                            MaiTagTone.Status(MaiStatus.Info)
                                        } else {
                                            MaiTagTone.Muted
                                        },
                                )
                            }
                        },
                        tag = SettingsTestTags.NOTIFICATIONS_ROW,
                        onClick = { callbacks.onNavigate(NotificationSettings) },
                    )
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    SettingsEntryRow(
                        title = stringResource(R.string.settings_update_title),
                        subtitle =
                            stringResource(
                                if (state.autoCheckUpdatesEnabled) {
                                    R.string.settings_update_entry_subtitle_on
                                } else {
                                    R.string.settings_update_entry_subtitle_off
                                },
                                stringResource(
                                    if (state.updateChannel == io.github.chinokou.maipanel.core.common.update.AppUpdateChannel.Nightly) {
                                        R.string.settings_update_channel_nightly
                                    } else {
                                        R.string.settings_update_channel_stable
                                    },
                                ),
                            ),
                        icon = MaiIcons.Action.download,
                        badgeTone = MaiIconBadgeTone.Domain(MaiDomain.Monitor),
                        tag = SettingsTestTags.UPDATE_ROW,
                        onClick = { callbacks.onNavigate(UpdateSettings) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsEntryRow(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    badgeTone: MaiIconBadgeTone,
    tag: String,
    onClick: () -> Unit,
    statusTag: (@Composable () -> Unit)? = null,
) {
    MaiListRow(
        title = title,
        subtitle = subtitle,
        leading = {
            MaiIconBadge(
                icon = icon,
                tone = badgeTone,
                size = MaiIconBadgeSize.Medium,
            )
        },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                statusTag?.invoke()
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@MaiPreviews
@Composable
private fun SettingsScreenPreview() {
    MaiPreviewSurface {
        SettingsScreen(state = settingsSampleState(), callbacks = PreviewCallbacks, onBack = {})
    }
}
