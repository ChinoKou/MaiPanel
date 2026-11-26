package io.github.chinokou.maipanel.core.data.database

/** `maipanel.db` 中的全部三段式表名常量（docs/ARCHITECTURE.md §8）。 */
public object DatabaseTables {
    public const val PANEL_CONNECTION_PROFILES: String = "panel_connection_profiles"
    public const val PANEL_SETTINGS_GENERAL: String = "panel_settings_general"
    public const val PANEL_HOME_LAYOUT: String = "panel_home_layout"
    public const val PANEL_SETTINGS_STORAGE_POLICIES: String = "panel_settings_storage_policies"
    public const val PANEL_SETTINGS_NOTIFICATION_CHANNELS: String = "panel_settings_notification_channels"
    public const val PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS: String = "panel_settings_background_subscriptions"
    public const val PANEL_HOME_NOTIFICATIONS: String = "panel_home_notifications"
    public const val PANEL_LOGS_ENTRIES: String = "panel_logs_entries"
    public const val PANEL_LOGS_CONFIG: String = "panel_logs_config"
    public const val APP_LOGS_ENTRIES: String = "app_logs_entries"
    public const val APP_LOGS_CONFIG: String = "app_logs_config"
}

/** 统一本机存储域标识常量（docs/ARCHITECTURE.md §8）。 */
public object StorageDomainIds {
    /** 面板本体运行与崩溃日志域（对应 `panel_logs_entries`）。 */
    public const val PANEL_LOGS: String = "panel_logs"

    /** 面板本地通知中心收件箱域（对应 `panel_home_notifications`）。 */
    public const val PANEL_NOTIFICATIONS: String = "panel_notifications"

    /** 麦麦实时日志应用数据域（对应 `app_logs_entries`）。 */
    public const val APP_LOGS: String = "app_logs"
}
