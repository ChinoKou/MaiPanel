package io.github.chinokou.maipanel.feature.panel.settings.ui

/**
 * 界面测试使用的标记（docs/ARCHITECTURE.md §11.10）。
 *
 * 页面里的关键控件带一个稳定的标记，语义测试按它定位；标记不进入产品文案。
 */
internal object SettingsTestTags {
    /** 设置页的外观入口。 */
    const val APPEARANCE_ROW: String = "settings-appearance"

    /** 设置页的语言入口。 */
    const val LANGUAGE_ROW: String = "settings-language"

    /** 设置页的实时连接与后台保活入口。 */
    const val REALTIME_ROW: String = "settings-realtime"

    /** 设置页的通知设置入口。 */
    const val NOTIFICATIONS_ROW: String = "settings-notifications"

    /** 设置页的自动更新设置入口。 */
    const val UPDATE_ROW: String = "settings-update"

    /** 关于页的检查更新入口。 */
    const val ABOUT_CHECK_UPDATE_ROW: String = "settings-about-check-update"

    /** 设置页的本机存储管理入口。 */
    const val STORAGE_ROW: String = "settings-storage"

    /** 语言页的一个选项。 */
    fun languageOption(name: String): String = "settings-language-$name"

    /** 深浅模式下拉选择框。 */
    const val COLOR_MODE_SELECT: String = "settings-color-mode-select"

    /** 主题风格分组的标题。 */
    const val THEME_STYLE_LABEL: String = "settings-theme-style-label"

    /** 动态色彩开关。 */
    const val DYNAMIC_COLOR_SWITCH: String = "settings-dynamic-color-switch"

    /** 千禧下动态色彩不可用的说明。 */
    const val DYNAMIC_COLOR_HINT: String = "settings-dynamic-color-hint"

    /** 高对比度说明。 */
    const val HIGH_CONTRAST_HINT: String = "settings-high-contrast-hint"

    /** 开源许可入口。 */
    const val LICENSE_ROW: String = "settings-about-license"

    /** 项目文档入口。 */
    const val ABOUT_DOCS_ROW: String = "settings-about-docs"

    /** 关于页的开发者工具入口。 */
    const val ABOUT_DEVELOPER_TOOLS_ROW: String = "settings-about-dev-tools"

    /** 开发者工具页的面板日志入口。 */
    const val DEVELOPER_PANEL_LOGS_ROW: String = "settings-dev-panel-logs"

    /** 开发者工具页的崩溃演练入口。 */
    const val DEVELOPER_CRASH_LAB_ROW: String = "settings-dev-crash-lab"

    /** 崩溃演练页面根容器。 */
    const val CRASH_LAB_ROOT: String = "settings-crash-lab-root"

    /** 许可全文的正文。 */
    const val LICENSE_TEXT_BODY: String = "settings-license-text"

    /** 后台持续连接保活开关。 */
    const val REALTIME_KEEPALIVE_SWITCH: String = "settings-realtime-keepalive-switch"

    /** 系统后台就绪检查卡片。 */
    const val REALTIME_READINESS_CARD: String = "settings-realtime-readiness-card"

    /** 动态后台事件订阅开关。 */
    fun backgroundSubscriptionSwitch(subscriptionId: String): String = "settings-bg-sub-$subscriptionId"

    /** 应用内顶部通知横幅开关。 */
    const val IN_APP_BANNER_SWITCH: String = "settings-in-app-banner-switch"

    /** 动态通知渠道开关。 */
    fun notificationChannelSwitch(channelId: String): String = "settings-channel-$channelId"

    /** 存储管理搜索输入框。 */
    const val STORAGE_SEARCH_INPUT: String = "settings-storage-search"

    /** 面板日志页面根容器。 */
    const val PANEL_LOGS_ROOT: String = "settings-panel-logs-root"

    /** 面板日志筛选抽屉开关按钮。 */
    const val PANEL_LOGS_FILTER_BUTTON: String = "settings-panel-logs-filter-button"

    /** 面板日志更多操作抽屉按钮。 */
    const val PANEL_LOGS_MORE_BUTTON: String = "settings-panel-logs-more-button"

    /** 面板日志搜索输入框。 */
    const val PANEL_LOGS_SEARCH_INPUT: String = "settings-panel-logs-search-input"

    /** 面板日志示波屏容器。 */
    const val PANEL_LOGS_VIEWER: String = "settings-panel-logs-viewer"

    /** 面板日志回到底部按钮。 */
    const val PANEL_LOGS_JUMP_TO_BOTTOM: String = "settings-panel-logs-jump-to-bottom"

    /** 面板日志筛选抽屉。 */
    const val PANEL_LOGS_FILTER_SHEET: String = "settings-panel-logs-filter-sheet"

    /** 面板日志详情抽屉。 */
    const val PANEL_LOGS_DETAIL_SHEET: String = "settings-panel-logs-detail-sheet"

    /** 面板日志条目行测试标记前缀。 */
    const val PANEL_LOGS_ROW_PREFIX: String = "settings-panel-logs-row-"
}
