package io.github.chinokou.maipanel.feature.home.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalogSection
import io.github.chinokou.maipanel.core.navigation.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.navigation.notifications.Notifications
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.ui.home.GlobalSearchController
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogRoute
import io.github.chinokou.maipanel.feature.home.ui.home.HomeRoute
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationDetailRoute
import io.github.chinokou.maipanel.feature.home.ui.notifications.NotificationsRoute

/**
 * 首页与首页顶层的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 首页是唯一的顶层目的地；设置、通知与模块页都压进首页顶层的 back stack。模块入口用 `navigate`
 * 进入，返回键回到首页。
 */
internal fun EntryProviderScope<NavKey>.homeEntries() {
    destination<Home> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        val search: GlobalSearchController = LocalGlobalSearch.current
        HomeRoute(
            onOpenSettings = { navigator.navigate(Settings) },
            onOpenNotifications = { navigator.navigate(Notifications) },
            onOpenModule = { entry -> navigator.navigate(entry) },
            onOpenCatalog = { navigator.navigate(ModuleCatalog()) },
            onOpenCardSettings = { navigator.navigate(ModuleCatalog(section = ModuleCatalogSection.Cards)) },
            onOpenProfileSwitcher = { navigator.navigate(ConnectionDestination.ProfileSwitcher) },
            onOpenSearch = search::open,
        )
    }
    destination<ModuleCatalog> { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ModuleCatalogRoute(
            onBack = navigator::goBack,
            onBackToHome = navigator::popToStart,
            section = key.section,
        )
    }
    destination<Notifications> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        NotificationsRoute(
            onBack = navigator::goBack,
            onOpenNotice = { noticeId -> navigator.navigate(NotificationDetail(noticeId = noticeId)) },
        )
    }
    destination<NotificationDetail> { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        NotificationDetailRoute(
            noticeId = key.noticeId,
            onBack = navigator::goBack,
        )
    }
}
