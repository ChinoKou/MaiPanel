package io.github.chinokou.maipanel.feature.panel.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.CrashLab
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.LicenseText
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.navigation.settings.UpdateSettings
import io.github.chinokou.maipanel.feature.panel.settings.ui.about.AboutRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.developer.CrashLabRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.developer.DeveloperToolsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.legal.LicenseRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.legal.LicenseTextRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.logs.PanelLogsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.AppearanceSettingsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.LanguageSettingsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.NotificationSettingsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.RealtimeSettingsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.StorageRoute
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.UpdateSettingsRoute

/**
 * 设置、通知、存储与面板日志的导航条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 */
internal fun EntryProviderScope<NavKey>.settingsEntries() {
    destination<Settings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        SettingsRoute(
            onBack = navigator::goBack,
            onNavigate = navigator::navigate,
        )
    }
    destination<AppearanceSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        AppearanceSettingsRoute(onBack = navigator::goBack)
    }
    destination<LanguageSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        LanguageSettingsRoute(onBack = navigator::goBack)
    }
    destination<RealtimeSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        RealtimeSettingsRoute(onBack = navigator::goBack)
    }
    destination<NotificationSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        NotificationSettingsRoute(onBack = navigator::goBack)
    }
    destination<UpdateSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        UpdateSettingsRoute(onBack = navigator::goBack)
    }
    destination<LocalStorage>(metadata = EntryMetadata.None) { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        StorageRoute(
            target = key,
            onBack = navigator::goBack,
        )
    }
    destination<PanelLogs>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        PanelLogsRoute(
            onBack = navigator::goBack,
            onManageStorage = {
                navigator.navigate(LocalStorage(domainId = PanelLogStore.DOMAIN_ID))
            },
        )
    }
    destination<About>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        AboutRoute(
            onBack = navigator::goBack,
            onOpenLicense = { navigator.navigate(License) },
            onOpenDeveloperTools = { navigator.navigate(DeveloperTools) },
        )
    }
    destination<DeveloperTools>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        DeveloperToolsRoute(
            onBack = navigator::goBack,
            onOpenPanelLogs = { navigator.navigate(PanelLogs) },
            onOpenCrashLab = { navigator.navigate(CrashLab) },
        )
    }
    destination<CrashLab>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        CrashLabRoute(onBack = navigator::goBack)
    }
    destination<License>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        LicenseRoute(
            onBack = navigator::goBack,
            onOpenLibrary = { libraryId -> navigator.navigate(LicenseText(libraryId = libraryId)) },
        )
    }
    destination<LicenseText>(metadata = EntryMetadata.None) { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        LicenseTextRoute(
            libraryId = key.libraryId,
            onBack = navigator::goBack,
        )
    }
}
