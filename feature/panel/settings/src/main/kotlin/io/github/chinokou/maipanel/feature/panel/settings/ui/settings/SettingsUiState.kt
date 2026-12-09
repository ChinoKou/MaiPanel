package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle

/** 通知设置页中可动态渲染的单条通知渠道开关状态。 */
internal data class NotificationChannelSettingUi(
    val channelId: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val icon: MaiIconRef,
    val enabled: Boolean,
    val order: Int,
)

/** 后台保活设置页中可动态渲染的单条模块后台事件订阅开关状态。 */
internal data class BackgroundSubscriptionSettingUi(
    val subscriptionId: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val icon: MaiIconRef,
    val enabled: Boolean,
    val order: Int,
)

/**
 * 设置与关于共用的画面状态（docs/ARCHITECTURE.md §11.1）。
 *
 * 状态全部是已经过边界与可用性判定后的展示字段，不暴露数据库、语言控制器或具体应用模块内部结构。
 */
internal data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.System,
    val themeStyle: ThemeStyle = ThemeStyle.Millennium,
    val dynamicColor: Boolean = true,
    val localeTags: List<String> = emptyList(),
    val versionText: String = "",
    val coreRangeText: String = "",
    val realtimeBackgroundKeepAlive: Boolean = false,
    val backgroundSubscriptions: List<BackgroundSubscriptionSettingUi> = emptyList(),
    val inAppNotificationBannerEnabled: Boolean = true,
    val notificationChannels: List<NotificationChannelSettingUi> = emptyList(),
    val autoCheckUpdatesEnabled: Boolean = true,
    val updateChannel: AppUpdateChannel = AppUpdateChannel.Stable,
    val storageDomainCount: Int = 0,
    val storageTotalBytes: Long = 0L,
) {
    val enabledNotificationChannelCount: Int
        get() = notificationChannels.count { channel -> channel.enabled }

    val enabledBackgroundSubscriptionCount: Int
        get() = backgroundSubscriptions.count { subscription -> subscription.enabled }
}
