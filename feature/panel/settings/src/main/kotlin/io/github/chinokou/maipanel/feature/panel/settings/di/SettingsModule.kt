package io.github.chinokou.maipanel.feature.panel.settings.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.navigation.settings.UpdateSettings
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.navigation.settingsEntries

/**
 * 设置的依赖注入（docs/ARCHITECTURE.md §10.3、§11.5）。
 *
 * 条目与全局搜索候选均通过 Hilt Set multibinding 提供给应用外壳。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {
    /** 设置的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.settingsEntries() }

    @Provides
    @IntoSet
    fun searchSettingsRoot(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:root",
            titleRes = R.string.settings_title,
            subtitleRes = R.string.settings_overview_subtitle,
            icon = MaiIcons.Navigation.settings,
            keywordsRes = R.array.settings_search_kw_root,
            destination = Settings,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchRealtime(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:realtime",
            titleRes = R.string.settings_section_realtime,
            subtitleRes = R.string.settings_realtime_section_connection,
            icon = MaiIcons.Domain.connection,
            keywordsRes = R.array.settings_search_kw_realtime,
            destination = RealtimeSettings,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchNotifications(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:notifications",
            titleRes = R.string.notifications_title,
            subtitleRes = R.string.settings_notifications_banner_title,
            icon = MaiIcons.Action.notifications,
            keywordsRes = R.array.settings_search_kw_notifications,
            destination = NotificationSettings,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchStorage(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:storage",
            titleRes = R.string.storage_title,
            subtitleRes = R.string.storage_summary,
            icon = MaiIcons.BotSettings.files,
            keywordsRes = R.array.settings_search_kw_storage,
            destination = LocalStorage(),
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchPanelLogs(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:panel_logs",
            titleRes = R.string.panel_logs_title,
            subtitleRes = R.string.panel_logs_summary,
            icon = MaiIcons.BotSettings.debug,
            keywordsRes = R.array.settings_search_kw_panel_logs,
            destination = PanelLogs,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchAppearance(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:appearance",
            titleRes = R.string.settings_section_appearance,
            subtitleRes = R.string.settings_color_mode_label,
            icon = MaiIcons.Domain.theme,
            keywordsRes = R.array.settings_search_kw_appearance,
            destination = AppearanceSettings,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchLanguage(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:language",
            titleRes = R.string.settings_section_language,
            subtitleRes = R.string.settings_language_label,
            icon = MaiIcons.Domain.language,
            keywordsRes = R.array.settings_search_kw_language,
            destination = LanguageSettings,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchAbout(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:about",
            titleRes = R.string.settings_about_title,
            subtitleRes = R.string.settings_about_subtitle,
            icon = MaiIcons.Status.info,
            keywordsRes = R.array.settings_search_kw_about,
            destination = About,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchDeveloperTools(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:developer_tools",
            titleRes = R.string.dev_tools_title,
            subtitleRes = R.string.dev_tools_entry_subtitle,
            icon = MaiIcons.Domain.expert,
            keywordsRes = R.array.settings_search_kw_dev_tools,
            destination = DeveloperTools,
            groupLabelRes = R.string.settings_title,
        )

    @Provides
    @IntoSet
    fun searchUpdates(): GlobalSearchSource =
        GlobalSearchSource(
            id = "settings:updates",
            titleRes = R.string.settings_update_title,
            subtitleRes = R.string.settings_update_policy_desc,
            icon = MaiIcons.Action.download,
            keywordsRes = R.array.settings_search_kw_updates,
            destination = UpdateSettings,
            groupLabelRes = R.string.settings_title,
        )
}
