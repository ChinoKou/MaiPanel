package io.github.chinokou.maipanel.feature.panel.home.domain

/**
 * 把一项从 [from] 移到 [to]；越界或位置相同时返回原列表（docs/ARCHITECTURE.md §11.2）。
 *
 * "全部应用"页的抽屉与底部栏排序、编辑小组件面板的小组件排序共用这份实现。
 */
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
