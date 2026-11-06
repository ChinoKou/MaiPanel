package io.github.chinokou.maipanel.feature.home.ui.home

import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor

/**
 * 首页的编辑态草稿（docs/ARCHITECTURE.md §11.2）。
 *
 * 编辑期间只改草稿；"完成"把草稿写入设置，"取消"丢弃草稿。已隐藏的模块放在底部面板里，可以恢复。
 *
 * @param moduleOrder 抽屉中可见模块的草稿顺序。
 * @param hiddenModules 已隐藏的模块草稿。
 * @param hiddenPanelExpanded 隐藏模块面板是否全展开。
 */
internal data class HomeEditState(
    val moduleOrder: List<ModuleDescriptor>,
    val hiddenModules: List<ModuleDescriptor>,
    val hiddenPanelExpanded: Boolean = false,
) {
    /** 切换一个模块的隐藏状态；恢复的模块排在末尾。 */
    fun toggleHidden(moduleId: String): HomeEditState {
        val visible: ModuleDescriptor? = moduleOrder.firstOrNull { module -> module.id == moduleId }
        if (visible != null) {
            return copy(
                moduleOrder = moduleOrder.filterNot { module -> module.id == moduleId },
                hiddenModules = hiddenModules + visible,
            )
        }
        val hidden: ModuleDescriptor = hiddenModules.firstOrNull { module -> module.id == moduleId } ?: return this
        return copy(
            moduleOrder = moduleOrder + hidden,
            hiddenModules = hiddenModules.filterNot { module -> module.id == moduleId },
        )
    }

    /** 上移一步；已经在顶部时不变。 */
    fun moveUp(moduleId: String): HomeEditState {
        val index: Int = moduleOrder.indexOfFirst { module -> module.id == moduleId }
        if (index <= 0) {
            return this
        }
        return copy(moduleOrder = moveItem(moduleOrder, from = index, to = index - 1))
    }

    /** 下移一步；已经在末尾时不变。 */
    fun moveDown(moduleId: String): HomeEditState {
        val index: Int = moduleOrder.indexOfFirst { module -> module.id == moduleId }
        if (index < 0 || index >= moduleOrder.lastIndex) {
            return this
        }
        return copy(moduleOrder = moveItem(moduleOrder, from = index, to = index + 1))
    }
}

/** 把一项从 [from] 移到 [to]；越界时返回原列表。 */
internal fun <T> moveItem(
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
