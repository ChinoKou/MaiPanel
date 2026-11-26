package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import io.github.chinokou.maipanel.core.navigation.apps.AppDefaultOrder
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.feature.panel.home.domain.NavMountResult
import io.github.chinokou.maipanel.feature.panel.home.domain.moveItem

/** 全部应用页顶部的三个分区页签。 */
internal enum class CatalogTab {
    /** 全部应用列表，展示所有已注册应用并支持快捷开关。 */
    All,

    /** 首页抽屉应用顺序编辑页签。 */
    DrawerOrder,

    /** 底部与侧栏导航应用顺序编辑页签。 */
    NavOrder,
}

/** 全部应用共享草稿的保存状态。 */
internal enum class CatalogSaveState {
    /** 与已持久化设置保持一致。 */
    Synced,

    /** 正在提交保存草稿。 */
    Saving,

    /** 本次保存刚完成。 */
    Saved,
}

/** 三个页签共享的统一编辑草稿。 */
internal data class CatalogLayoutDraft(
    val drawerModules: List<ModuleDescriptor>,
    val hiddenModules: List<ModuleDescriptor>,
    val navModules: List<ModuleDescriptor>,
) {
    /** 判断草稿与已保存布局之间是否存在实际改动。 */
    fun hasChangesAgainst(
        savedDrawer: List<ModuleDescriptor>,
        savedHidden: List<ModuleDescriptor>,
        savedNav: List<ModuleDescriptor>,
    ): Boolean {
        val drawerChanged: Boolean =
            drawerModules.map { module -> module.id } != savedDrawer.map { module -> module.id }
        val navChanged: Boolean =
            navModules.map { module -> module.id } != savedNav.map { module -> module.id }
        val hiddenChanged: Boolean =
            hiddenModules.mapTo(HashSet()) { module -> module.id } !=
                savedHidden.mapTo(HashSet()) { module -> module.id }
        return drawerChanged || navChanged || hiddenChanged
    }
}

/** 单个应用在首页与导航栏中的挂载状态。 */
internal data class CatalogAppStatus(
    val visibleOnHome: Boolean,
    val drawerIndex: Int,
    val overflowOnHome: Boolean,
    val pinnedToNav: Boolean,
    val navIndex: Int,
)

/** 在共享草稿中固定应用到导航栏的结果。 */
internal sealed interface DraftNavMountOutcome {
    /** 固定成功，返回更新后的草稿。 */
    data class Updated(
        val draft: CatalogLayoutDraft,
    ) : DraftNavMountOutcome

    /** 固定被拒绝，返回拒绝原因。 */
    data class Rejected(
        val reason: NavMountResult,
    ) : DraftNavMountOutcome
}

/** 计算单个应用在当前生效草稿下的首页与导航栏状态标记。 */
internal fun resolveAppStatus(
    module: ModuleDescriptor,
    effectiveDrawerModules: List<ModuleDescriptor>,
    effectiveNavModules: List<ModuleDescriptor>,
    homeCapacity: Int,
): CatalogAppStatus {
    val drawerIndex: Int = effectiveDrawerModules.indexOfFirst { item -> item.id == module.id }
    val visibleOnHome: Boolean = drawerIndex >= 0
    val overflowOnHome: Boolean = visibleOnHome && drawerIndex >= homeCapacity
    val navIndex: Int = effectiveNavModules.indexOfFirst { item -> item.id == module.id }
    return CatalogAppStatus(
        visibleOnHome = visibleOnHome,
        drawerIndex = drawerIndex,
        overflowOnHome = overflowOnHome,
        pinnedToNav = navIndex >= 0,
        navIndex = navIndex,
    )
}

/** 汇总当前有效布局内的全部已注册应用，优先遵循 [AppDefaultOrder]，其余按本地化标题排序。 */
internal fun catalogBrowseModules(
    effectiveDrawerModules: List<ModuleDescriptor>,
    effectiveHiddenModules: List<ModuleDescriptor>,
    titleOf: (ModuleDescriptor) -> String,
): List<ModuleDescriptor> =
    AppDefaultOrder.sortModules(
        modules = effectiveDrawerModules + effectiveHiddenModules,
        fallbackComparator = compareBy { module -> titleOf(module) },
    )

/** 在共享草稿中切换应用是否展示在首页应用区。 */
internal fun applyVisibilityToDraft(
    current: CatalogLayoutDraft,
    moduleId: String,
    visible: Boolean,
): CatalogLayoutDraft {
    val allModules: List<ModuleDescriptor> =
        (current.drawerModules + current.hiddenModules).distinctBy { module -> module.id }
    val target: ModuleDescriptor =
        allModules.firstOrNull { candidate -> candidate.id == moduleId } ?: return current
    return if (visible) {
        if (current.drawerModules.any { candidate -> candidate.id == moduleId }) {
            current.copy(hiddenModules = current.hiddenModules.filterNot { candidate -> candidate.id == moduleId })
        } else {
            current.copy(
                drawerModules = current.drawerModules + target,
                hiddenModules = current.hiddenModules.filterNot { candidate -> candidate.id == moduleId },
            )
        }
    } else {
        if (current.hiddenModules.any { candidate -> candidate.id == moduleId }) {
            current.copy(drawerModules = current.drawerModules.filterNot { candidate -> candidate.id == moduleId })
        } else {
            current.copy(
                drawerModules = current.drawerModules.filterNot { candidate -> candidate.id == moduleId },
                hiddenModules = current.hiddenModules + target,
            )
        }
    }
}

/** 在共享草稿中将一个应用固定到导航栏。 */
internal fun applyMountNavToDraft(
    current: CatalogLayoutDraft,
    moduleId: String,
    limit: Int = NAV_MODULE_LIMIT,
): DraftNavMountOutcome {
    val allModules: List<ModuleDescriptor> =
        (current.drawerModules + current.hiddenModules).distinctBy { module -> module.id }
    val target: ModuleDescriptor? = allModules.firstOrNull { candidate -> candidate.id == moduleId }
    return when {
        target == null || !target.mountable -> {
            DraftNavMountOutcome.Rejected(NavMountResult.NotMountable)
        }

        current.navModules.any { mounted -> mounted.id == moduleId } -> {
            DraftNavMountOutcome.Rejected(NavMountResult.Duplicate)
        }

        current.navModules.size >= limit -> {
            DraftNavMountOutcome.Rejected(NavMountResult.LimitReached)
        }

        else -> {
            DraftNavMountOutcome.Updated(current.copy(navModules = current.navModules + target))
        }
    }
}

/** 在共享草稿中将一个应用从导航栏移出。 */
internal fun applyUnmountNavToDraft(
    current: CatalogLayoutDraft,
    moduleId: String,
): CatalogLayoutDraft =
    if (current.navModules.any { mounted -> mounted.id == moduleId }) {
        current.copy(navModules = current.navModules.filterNot { mounted -> mounted.id == moduleId })
    } else {
        current
    }

/** 根据完整标识顺序重排已有模块列表；数量或集合不一致时返回 null。 */
internal fun reorderModulesByIds(
    source: List<ModuleDescriptor>,
    orderedIds: List<String>,
): List<ModuleDescriptor>? {
    if (orderedIds.size != source.size) {
        return null
    }
    val moduleById: Map<String, ModuleDescriptor> = source.associateBy { module -> module.id }
    val resolved: List<ModuleDescriptor> = orderedIds.mapNotNull { id -> moduleById[id] }
    if (resolved.size != source.size || resolved.distinctBy { module -> module.id }.size != source.size) {
        return null
    }
    return resolved
}

/** 按增量位置移动模块并返回更新后的列表；索引越界时返回 null。 */
internal fun moveModuleInListByDelta(
    source: List<ModuleDescriptor>,
    moduleId: String,
    delta: Int,
): List<ModuleDescriptor>? {
    val index: Int = source.indexOfFirst { module -> module.id == moduleId }
    val target: Int = index + delta
    if (index < 0 || target !in source.indices) {
        return null
    }
    return moveItem(source, from = index, to = target)
}
