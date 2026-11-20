package io.github.chinokou.maipanel.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.expert.EndpointCatalog
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.AppLockSettings
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.Benchmarks
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.LicenseText
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.feature.settings.ui.about.AboutRoute
import io.github.chinokou.maipanel.feature.settings.ui.diagnostics.BenchmarkRoute
import io.github.chinokou.maipanel.feature.settings.ui.diagnostics.DeveloperToolsScreen
import io.github.chinokou.maipanel.feature.settings.ui.legal.LicenseRoute
import io.github.chinokou.maipanel.feature.settings.ui.legal.LicenseTextRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.AppLockSettingsRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.AppearanceSettingsRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.LanguageSettingsRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.RealtimeSettingsRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsRoute

/**
 * 设置的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 设置是首页顶层的普通页面；外观、语言与应用锁是设置的子页面，关于、开源许可与许可全文依次压在同一
 * back stack 里。导航器只在条目内容中读取，以回调参数交给 Route。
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
    destination<AppLockSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        AppLockSettingsRoute(onBack = navigator::goBack)
    }
    destination<RealtimeSettings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        RealtimeSettingsRoute(onBack = navigator::goBack)
    }
    destination<About>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        AboutRoute(
            onBack = navigator::goBack,
            onOpenLicense = { navigator.navigate(License) },
        )
    }
    destination<DeveloperTools>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        DeveloperToolsScreen(
            onBack = navigator::goBack,
            onOpenBenchmarks = { navigator.navigate(Benchmarks) },
            onOpenEndpoints = { navigator.navigate(EndpointCatalog) },
        )
    }
    destination<Benchmarks>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        BenchmarkRoute(onBack = navigator::goBack)
    }
    destination<License>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        LicenseRoute(
            onBack = navigator::goBack,
            onOpenLicenseText = { textAsset -> navigator.navigate(LicenseText(textAsset = textAsset)) },
        )
    }
    destination<LicenseText>(metadata = EntryMetadata.None) { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        LicenseTextRoute(
            textAsset = key.textAsset,
            onBack = navigator::goBack,
        )
    }
}
