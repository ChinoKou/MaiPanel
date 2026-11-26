package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.testCard
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 首页布局的纯计算与顺序移动辅助函数（docs/ARCHITECTURE.md §11.2）。 */
class HomeLayoutControllerTest {
    private val titles: Map<String, String> =
        mapOf(
            "system" to "System",
            "monitor" to "Monitor",
            "config" to "Config",
            "plugins" to "Plugins",
        )

    private val controller: HomeLayoutController =
        HomeLayoutController(titleOf = { module -> titles.getOrDefault(module.id, module.id) }, locale = Locale.ROOT)

    @Test
    fun defaultOrderUsesGroupOrderThenLocalizedTitle() {
        val shuffled: List<ModuleDescriptor> =
            listOf(HomeTestModules.plugins, HomeTestModules.system, HomeTestModules.monitor, HomeTestModules.config)

        val ordered: List<String> = controller.defaultOrder(shuffled).map { module -> module.id }

        assertEquals(listOf("monitor", "system", "config", "plugins"), ordered)
    }

    @Test
    fun savedOrderComesFirstAndMissingModulesFollowDefaults() {
        val preferences: AppPreferences =
            AppPreferences(homeModuleIds = listOf("plugins", "monitor"))

        val layout: HomeLayout = controller.resolve(preferences, HomeTestModules.four, emptyList())

        assertEquals(listOf("plugins", "monitor", "system", "config"), layout.drawerModules.map { it.id })
    }

    @Test
    fun hiddenModulesLeaveTheDrawerAndCanBeRestored() {
        val preferences: AppPreferences = AppPreferences(hiddenModuleIds = setOf("system"))

        val layout: HomeLayout = controller.resolve(preferences, HomeTestModules.four, emptyList())

        assertEquals(listOf("monitor", "config", "plugins"), layout.drawerModules.map { module -> module.id })
        assertEquals(listOf("system"), layout.hiddenModules.map { module -> module.id })
        assertTrue("system" !in layout.drawerModules.map { module -> module.id })
    }

    @Test
    fun unknownIdentifiersAreIgnoredAndClearedOnWrite() {
        val preferences: AppPreferences =
            AppPreferences(
                homeModuleIds = listOf("missing", "config"),
                hiddenModuleIds = setOf("missing", "plugins"),
                homeCardIds = listOf("missing-card", "news"),
                hiddenCardIds = setOf("missing-card"),
            )

        val layout: HomeLayout = controller.resolve(preferences, HomeTestModules.four, emptyList())
        val written: AppPreferences = controller.toPreferences(preferences, layout)

        assertEquals(listOf("config", "monitor", "system"), layout.drawerModules.map { module -> module.id })
        assertEquals(listOf("config", "monitor", "system"), written.homeModuleIds, "写入的是当前抽屉顺序")
        assertEquals(setOf("plugins"), written.hiddenModuleIds)
        assertEquals(emptyList(), written.homeCardIds)
        assertEquals(emptySet(), written.hiddenCardIds)
    }

    @Test
    fun navModulesFollowTheSavedOrderAndDropInvalidIdentifiers() {
        val optional: ModuleDescriptor =
            HomeTestModules.module(id = "appearance", group = AreaGroup.Configure, mountable = false)
        val modules: List<ModuleDescriptor> = HomeTestModules.four + optional
        val preferences: AppPreferences =
            AppPreferences(
                navModuleIds = listOf("missing", "plugins", "appearance", "system", "system"),
                navModulesCustomized = true,
            )

        val layout: HomeLayout = controller.resolve(preferences, modules, emptyList())
        val written: AppPreferences = controller.toPreferences(preferences, layout)

        assertEquals(listOf("plugins", "system"), layout.navModuleIds, "未登记、不可挂载与重复的标识被忽略")
        assertEquals(listOf("plugins", "system"), written.navModuleIds, "写入时清除不合规的标识")
    }

    @Test
    fun navModulesAreLimitedToTheBarCapacity() {
        val modules: List<ModuleDescriptor> =
            (1..6).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val preferences: AppPreferences =
            AppPreferences(navModuleIds = modules.map { module -> module.id }, navModulesCustomized = true)

        val layout: HomeLayout = controller.resolve(preferences, modules, emptyList())

        assertEquals(modules.take(4).map { module -> module.id }, layout.navModuleIds)
    }

    @Test
    fun drawerModulesKeepEveryVisibleModuleForTheCardToTruncate() {
        val modules: List<ModuleDescriptor> =
            (1..10).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val layout: HomeLayout = controller.resolve(AppPreferences(), modules, emptyList())

        assertEquals(10, layout.drawerModules.size, "布局保留全部可见模块")
        assertEquals(9, homeModuleCapacity(columns = 5), "5 列时抽屉卡显示 9 个应用")
        assertEquals(7, homeModuleCapacity(columns = 4), "4 列时抽屉卡显示 7 个应用")
        assertEquals(1, layout.drawerModules.drop(homeModuleCapacity(5)).size)
        assertEquals(3, layout.drawerModules.drop(homeModuleCapacity(4)).size)
    }

    @Test
    fun modulesThatAreHiddenByDefaultWaitForExplicitOrder() {
        val optional: ModuleDescriptor =
            HomeTestModules.module(id = "optional", group = AreaGroup.Run, defaultHomeVisible = false)
        val modules: List<ModuleDescriptor> = listOf(HomeTestModules.system, optional)

        val defaults: HomeLayout = controller.resolve(AppPreferences(), modules, emptyList())
        val explicitlyOrdered: HomeLayout =
            controller.resolve(
                AppPreferences(homeModuleIds = listOf("optional", "system")),
                modules,
                emptyList(),
            )

        assertEquals(listOf("system"), defaults.drawerModules.map { module -> module.id })
        assertEquals(listOf("optional"), defaults.hiddenModules.map { module -> module.id })
        assertEquals(listOf("optional", "system"), explicitlyOrdered.drawerModules.map { module -> module.id })
        assertEquals(emptyList(), explicitlyOrdered.hiddenModules)
    }

    @Test
    fun cardsFollowSavedOrderAndHiddenCardsStayOut() {
        val cards =
            listOf(
                testCard(id = "status", order = 1),
                testCard(id = "news", order = 2),
                testCard(id = "notice", order = 3),
            )
        val preferences: AppPreferences =
            AppPreferences(homeCardIds = listOf("notice", "status"), hiddenCardIds = setOf("news"))

        val layout: HomeLayout = controller.resolve(preferences, HomeTestModules.four, cards)

        assertEquals(listOf("notice", "status"), layout.cards.map { card -> card.id })
        assertEquals(listOf("news"), layout.hiddenCards.map { card -> card.id })
    }

    @Test
    fun moveItemMovesAnItemAndIgnoresOutOfBounds() {
        val items: List<String> = listOf("a", "b", "c")

        assertEquals(listOf("b", "a", "c"), moveItem(items, from = 0, to = 1))
        assertEquals(listOf("b", "c", "a"), moveItem(items, from = 0, to = 2))
        assertEquals(items, moveItem(items, from = -1, to = 2))
        assertEquals(items, moveItem(items, from = 0, to = 9))
    }

    @Test
    fun defaultOrderPlacesAppDefaultOrderBeforeLocalizedTitleComparison() {
        val bot = HomeTestModules.module(id = "maibot-settings", group = AreaGroup.Configure)
        val model = HomeTestModules.module(id = "model-config", group = AreaGroup.Configure)
        val localController =
            HomeLayoutController(
                titleOf = { module ->
                    when (module.id) {
                        "model-config" -> "A Model Manager"
                        "maibot-settings" -> "Z Bot Settings"
                        else -> module.id
                    }
                },
                locale = Locale.ROOT,
            )

        val ordered: List<String> = localController.defaultOrder(listOf(model, bot)).map { it.id }

        assertEquals(listOf("maibot-settings", "model-config"), ordered)
    }
}
