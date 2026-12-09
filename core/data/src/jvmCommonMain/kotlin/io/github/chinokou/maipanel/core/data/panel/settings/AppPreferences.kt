package io.github.chinokou.maipanel.core.data.panel.settings

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy

/** 界面主题模式（docs/ARCHITECTURE.md §8）。 */
public enum class ThemeMode {
    /** 跟随系统。 */
    System,

    /** 浅色。 */
    Light,

    /** 深色。 */
    Dark,
}

/** 主题风格（docs/ARCHITECTURE.md §8、§11.4）。 */
public enum class ThemeStyle {
    /** 原版：Material3 观感。 */
    Original,

    /** 千禧：机壳、面板、下沉屏幕与键帽。 */
    Millennium,
}

/**
 * 面板全局设置与首页布局快照（docs/ARCHITECTURE.md §8）。
 *
 * 主题风格默认千禧，明暗跟随系统；动态色彩只在原版生效。首页布局字段保存模块与卡片的顺序和
 * 隐藏状态：列表为空表示按默认排序；集合中的标识是已隐藏的条目。读到未登记的标识时只在显示时忽略，
 * 写入时清除。[navModuleIds] 是底栏挂载的模块标识，[navModulesCustomized] 为 false 时忽略这份清单、
 * 挂载默认固定到导航栏的模块；自定义后按清单顺序取，最多四项。
 *
 * 存储域策略 [domainPolicies]、通知渠道开关 [notificationChannelsEnabled] 与后台事件订阅开关
 * [backgroundSubscriptionsEnabled] 按标识索引，各功能模块的自有配置各自存放在对应的强类型配置表与配置仓储中。
 */
public data class AppPreferences(
    public val themeMode: ThemeMode = ThemeMode.System,
    public val themeStyle: ThemeStyle = ThemeStyle.Millennium,
    public val dynamicColor: Boolean = true,
    public val homeModuleIds: List<String> = emptyList(),
    public val hiddenModuleIds: Set<String> = emptySet(),
    public val homeCardIds: List<String> = emptyList(),
    public val hiddenCardIds: Set<String> = emptySet(),
    public val navModuleIds: List<String> = emptyList(),
    public val navModulesCustomized: Boolean = false,
    public val realtimeBackgroundKeepAlive: Boolean = false,
    public val inAppNotificationBannerEnabled: Boolean = true,
    public val autoCheckUpdatesEnabled: Boolean = true,
    public val updateChannel: AppUpdateChannel = AppUpdateChannel.Stable,
    public val ignoredUpdateVersion: String? = null,
    public val lastUpdateCheckEpochMillis: Long = 0L,
    public val domainPolicies: Map<String, DomainStoragePolicy> = emptyMap(),
    public val notificationChannelsEnabled: Map<String, Boolean> = emptyMap(),
    public val backgroundSubscriptionsEnabled: Map<String, Boolean> = emptyMap(),
) {
    /** 读取指定存储域的持久化保留策略，库中尚未保存记录时回退使用 [defaults]。 */
    public fun policyFor(
        domainId: String,
        defaults: DomainStoragePolicy = DomainStoragePolicy(),
    ): DomainStoragePolicy = domainPolicies[domainId] ?: defaults

    /** 返回更新单个存储域策略后的设置副本。 */
    public fun withDomainPolicy(
        domainId: String,
        policy: DomainStoragePolicy,
    ): AppPreferences = copy(domainPolicies = domainPolicies + (domainId to policy))

    /** 读取指定通知渠道开关状态；库中尚未保存记录时回退使用 [defaultEnabled]。 */
    public fun isNotificationChannelEnabled(
        channelId: String,
        defaultEnabled: Boolean = false,
    ): Boolean = notificationChannelsEnabled[channelId] ?: defaultEnabled

    /** 返回更新单个通知渠道开关后的设置副本。 */
    public fun withNotificationChannel(
        channelId: String,
        enabled: Boolean,
    ): AppPreferences = copy(notificationChannelsEnabled = notificationChannelsEnabled + (channelId to enabled))

    /** 读取指定模块的后台事件订阅开关状态；库中尚未保存记录时回退使用 [defaultEnabled]。 */
    public fun isBackgroundSubscriptionEnabled(
        subscriptionId: String,
        defaultEnabled: Boolean = false,
    ): Boolean = backgroundSubscriptionsEnabled[subscriptionId] ?: defaultEnabled

    /** 返回更新单个模块后台事件订阅开关后的设置副本。 */
    public fun withBackgroundSubscription(
        subscriptionId: String,
        enabled: Boolean,
    ): AppPreferences = copy(backgroundSubscriptionsEnabled = backgroundSubscriptionsEnabled + (subscriptionId to enabled))
}
