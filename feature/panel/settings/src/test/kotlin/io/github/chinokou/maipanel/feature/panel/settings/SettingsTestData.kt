package io.github.chinokou.maipanel.feature.panel.settings

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.testing.fixedAppVersion
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.NotificationChannelSettingUi
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsUiState
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.coreRangeText
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.versionText

/** 设置页与关于页的测试样本。 */
internal object SettingsTestData {
    /** 应用版本的样本。 */
    val version: AppVersion = fixedAppVersion(name = "sample", code = 0L)

    /** 内容状态；每个字段可以单独覆盖。 */
    fun state(
        themeMode: ThemeMode = ThemeMode.System,
        themeStyle: ThemeStyle = ThemeStyle.Original,
        dynamicColor: Boolean = true,
        localeTags: List<String> = emptyList(),
        realtimeBackgroundKeepAlive: Boolean = false,
        inAppNotificationBannerEnabled: Boolean = true,
        notificationChannels: List<NotificationChannelSettingUi> = sampleChannels,
        storageDomainCount: Int = 2,
        storageTotalBytes: Long = 2_048L,
    ): SettingsUiState =
        SettingsUiState(
            themeMode = themeMode,
            themeStyle = themeStyle,
            dynamicColor = dynamicColor,
            localeTags = localeTags,
            versionText = versionText(version = version),
            coreRangeText = coreRangeText(),
            realtimeBackgroundKeepAlive = realtimeBackgroundKeepAlive,
            inAppNotificationBannerEnabled = inAppNotificationBannerEnabled,
            notificationChannels = notificationChannels,
            storageDomainCount = storageDomainCount,
            storageTotalBytes = storageTotalBytes,
        )

    private val sampleChannels: List<NotificationChannelSettingUi> =
        listOf(
            NotificationChannelSettingUi(
                channelId = "system_crash",
                titleRes = R.string.panel_logs_title,
                descriptionRes = R.string.panel_logs_summary,
                icon = MaiIcons.BotSettings.debug,
                enabled = true,
                order = 10,
            ),
        )
}
