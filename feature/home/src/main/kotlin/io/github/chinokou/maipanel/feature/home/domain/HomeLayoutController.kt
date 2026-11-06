package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.resolveNavModules
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import java.text.Collator
import java.util.Locale

/**
 * 首页布局：抽屉里可见的模块、已隐藏的模块、卡片、已隐藏的卡片与底栏挂载的模块
 * （docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * @param drawerModules 抽屉中可见模块，按保存顺序或默认顺序。
 * @param hiddenModules 已隐藏的模块，保持顺序。
 * @param cards 可见卡片，按保存顺序或默认顺序。
 * @param hiddenCards 已隐藏的卡片，保持顺序。
 * @param navModuleIds 底栏挂载的模块标识，按底栏顺序；已按注册表校验。
 */
internal data class HomeLayout(
    val drawerModules: List<ModuleDescriptor>,
    val hiddenModules: List<ModuleDescriptor>,
    val cards: List<HomeCard>,
    val hiddenCards: List<HomeCard>,
    val navModuleIds: List<String>,
) {
    /**
     * 按列数截取后的抽屉模块。
     *
     * @param columns 网格列数。
     */
    fun visibleModules(columns: Int): List<ModuleDescriptor> = drawerModules.take(homeModuleCapacity(columns))
}

/**
 * 首页布局的纯计算（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 注入的模块集合没有顺序：默认顺序按 [io.github.chinokou.maipanel.core.navigation.AreaGroup] 的固定顺序，
 * 组内按本地化标题排序。设置里的顺序优先，未登记的标识在显示时忽略；写入前用 [toPreferences] 把布局
 * 写回设置，只保留当前布局里的条目。
 *
 * @param titleOf 取模块的本地化标题。
 * @param locale 排序用的语言。
 */
internal class HomeLayoutController(
    private val titleOf: (ModuleDescriptor) -> String,
    private val locale: Locale = Locale.getDefault(),
) {
    private val collator: Collator = Collator.getInstance(locale)

    /**
     * 默认顺序：分组按枚举顺序，组内按本地化标题。
     *
     * @param modules 注入的模块集合。
     */
    fun defaultOrder(modules: List<ModuleDescriptor>): List<ModuleDescriptor> {
        val seen: MutableSet<String> = mutableSetOf()
        val unique: List<ModuleDescriptor> = modules.filter { module -> seen.add(module.id) }
        return unique.sortedWith(
            compareBy<ModuleDescriptor> { module -> module.group.ordinal }
                .thenComparator { left, right -> collator.compare(titleOf(left), titleOf(right)) },
        )
    }

    /**
     * 合并设置与模块、卡片集合。
     *
     * @param preferences 应用设置。
     * @param modules 注入的模块集合。
     * @param cards 注入的卡片集合。
     */
    fun resolve(
        preferences: AppPreferences,
        modules: List<ModuleDescriptor>,
        cards: List<HomeCard>,
    ): HomeLayout {
        val defaults: List<ModuleDescriptor> = defaultOrder(modules)
        val moduleById: Map<String, ModuleDescriptor> = defaults.associateBy { module -> module.id }
        val orderedModules: List<ModuleDescriptor> =
            applySavedOrder(savedIds = preferences.homeModuleIds, defaults = defaults, ids = { module -> module.id })
        val explicitlyOrdered: Set<String> = preferences.homeModuleIds.toSet()
        val defaultHidden: Set<String> =
            defaults
                .filter { module -> !module.defaultHomeVisible && module.id !in explicitlyOrdered }
                .map { module -> module.id }
                .toSet()
        val hiddenModules: Set<String> =
            preferences.hiddenModuleIds.filter { id -> moduleById.containsKey(id) }.toSet() + defaultHidden
        val defaultCards: List<HomeCard> = cards.sortedBy { card -> card.defaultOrder }
        val cardById: Map<String, HomeCard> = defaultCards.associateBy { card -> card.id }
        val orderedCards: List<HomeCard> =
            applySavedOrder(savedIds = preferences.homeCardIds, defaults = defaultCards, ids = { card -> card.id })
        val hiddenCards: Set<String> = preferences.hiddenCardIds.filter { id -> cardById.containsKey(id) }.toSet()
        val navModules: List<ModuleDescriptor> = resolveNavModules(moduleIds = preferences.navModuleIds, modules = modules)
        return HomeLayout(
            drawerModules = orderedModules.filter { module -> module.id !in hiddenModules },
            hiddenModules = orderedModules.filter { module -> module.id in hiddenModules },
            cards = orderedCards.filter { card -> card.id !in hiddenCards },
            hiddenCards = orderedCards.filter { card -> card.id in hiddenCards },
            navModuleIds = navModules.map { module -> module.id },
        )
    }

    /**
     * 把布局写回设置；纯函数。
     *
     * 顺序与隐藏状态取自布局，未登记、不可挂载、重复与超过上限的底栏标识因此在下一次写入时清除。
     * 与布局无关的字段（主题、应用锁、动态色彩）保持 [preferences] 中的取值。
     *
     * @param preferences 写入前读到的设置。
     * @param layout 要写入的布局。
     */
    fun toPreferences(
        preferences: AppPreferences,
        layout: HomeLayout,
    ): AppPreferences =
        preferences.copy(
            homeModuleIds = layout.drawerModules.map { module -> module.id },
            hiddenModuleIds = layout.hiddenModules.map { module -> module.id }.toSet(),
            homeCardIds = (layout.cards + layout.hiddenCards).map { card -> card.id },
            hiddenCardIds = layout.hiddenCards.map { card -> card.id }.toSet(),
            navModuleIds = layout.navModuleIds,
        )

    /**
     * 交换顺序中的两项；越界时返回原列表。
     *
     * @param ids 顺序。
     * @param from 起始下标。
     * @param to 目标下标。
     */
    fun <T> move(
        items: List<T>,
        from: Int,
        to: Int,
    ): List<T> {
        if (from !in items.indices || to !in items.indices || from == to) {
            return items
        }
        return items.toMutableList().apply {
            val moving: T = this[from]
            removeAt(from)
            add(to, moving)
        }
    }

    private fun <T> applySavedOrder(
        savedIds: List<String>,
        defaults: List<T>,
        ids: (T) -> String,
    ): List<T> {
        val byId: Map<String, T> = defaults.associateBy(ids)
        val ordered: List<T> = savedIds.distinct().mapNotNull { id -> byId[id] }
        val orderedIds: Set<String> = ordered.map(ids).toSet()
        return ordered + defaults.filter { item -> ids(item) !in orderedIds }
    }
}
