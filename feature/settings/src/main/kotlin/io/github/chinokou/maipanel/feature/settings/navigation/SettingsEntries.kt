package io.github.chinokou.maipanel.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.feature.settings.ui.about.AboutRoute
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsRoute

/**
 * 设置的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 设置是顶层目的地，关于是设置在同一个顶层 back stack 中的下一层；两个条目都不带窗格与浮层 metadata。
 * 导航器只在条目内容中读取，以回调参数交给 Route。
 */
internal fun EntryProviderScope<NavKey>.settingsEntries() {
    destination<Settings>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        SettingsRoute(onNavigate = navigator::navigate)
    }
    destination<About>(metadata = EntryMetadata.None) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        AboutRoute(onBack = navigator::goBack)
    }
}
