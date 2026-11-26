package io.github.chinokou.maipanel.feature.panel.home.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiOverlays
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeCards
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationDetail
import io.github.chinokou.maipanel.core.navigation.home.notifications.Notifications
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.ui.home.GlobalSearchController
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.HomeCardsRoute
import io.github.chinokou.maipanel.feature.panel.home.ui.catalog.ModuleCatalogRoute
import io.github.chinokou.maipanel.feature.panel.home.ui.home.HomeRoute
import io.github.chinokou.maipanel.feature.panel.home.ui.notifications.NotificationDetailRoute
import io.github.chinokou.maipanel.feature.panel.home.ui.notifications.NotificationsRoute

/**
 * 首页、设置与通知的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 首页是起始顶层，挂载的模块也各自是顶层；设置、通知与未挂载的模块页都压进当前顶层的 back stack。
 * "全部应用"页是普通页面；编辑小组件面板是浮层，压在首页顶层之上。模块入口用 `navigate` 进入：
 * 收到清单中的顶层 key 时切换顶层，其余压进当前顶层。
 */
internal fun EntryProviderScope<NavKey>.homeEntries() {
    destination<Home> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        val search: GlobalSearchController = LocalGlobalSearch.current
        val appMenu: AppMenuController? = LocalAppMenu.current
        HomeRoute(
            onOpenMenu = { appMenu?.open() },
            onOpenNotifications = { navigator.navigate(Notifications()) },
            onOpenModule = { entry -> navigator.navigate(entry) },
            onOpenCatalog = { navigator.navigate(ModuleCatalog) },
            onOpenCards = { navigator.navigate(HomeCards) },
            onOpenProfileSwitcher = { navigator.navigate(ConnectionDestination.ProfileSwitcher) },
            onOpenSearch = search::open,
        )
    }
    destination<ModuleCatalog> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ModuleCatalogRoute(onBack = navigator::goBack, onOpen = navigator::navigate)
    }
    destination<HomeCards>(metadata = MaiOverlays.bottomSheet()) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        HomeCardsRoute(onDone = { navigator.goBack() })
    }
    destination<Notifications> { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        NotificationsRoute(
            initialTab = key.initialTab,
            onBack = navigator::goBack,
            onOpenNotice = { noticeId -> navigator.navigate(NotificationDetail(noticeId = noticeId)) },
            onOpenNotificationSettings = { navigator.navigate(NotificationSettings) },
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
