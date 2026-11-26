package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

/**
 * 一个页签的页面树（docs/ARCHITECTURE.md §11.8）。
 *
 * 页面标识只在所属页签内唯一：`bot.root` 同时出现在全部组与常用组的对应页签里，跨页签定位用
 * `(页签 id, 页面 id)`。查询方法不跨树查找。
 */
internal data class PageTree(
    val pages: List<DisplayPage>,
) {
    /** 全部页面，深度优先。 */
    fun allPages(): List<DisplayPage> = pages.flatMap { page -> page.depthFirst() }

    /** 按标识找页面；找不到时为空。 */
    fun page(id: String): DisplayPage? = allPages().firstOrNull { page -> page.id == id }

    /** 从页签根页面到 [pageId] 的路径；找不到时为空。 */
    fun pathTo(pageId: String): List<DisplayPage> = findPagePath(pages, pageId)

    /** [pageId] 的祖先页面标识，供导航展开使用。 */
    fun ancestorIds(pageId: String): Set<String> = pathTo(pageId).dropLast(1).map { page -> page.id }.toSet()

    /** 分区的主页面：以分区根为写出范围的页面；没有根页面时取该分区的第一个页面。 */
    fun primaryPageOf(section: String): DisplayPage? =
        allPages().firstOrNull { page ->
            page.writeScopes.any { scope -> scope.section == section && scope.path.isEmpty() }
        } ?: allPages().firstOrNull { page -> page.primarySection == section }

    /** 分区在导航中的出现顺序。 */
    fun sectionOrder(): List<String> =
        allPages()
            .flatMap { page -> page.writeScopes.map { scope -> scope.section } }
            .distinct()

    /** 页签里第一个可编辑页面：优先有写出范围的页面，其次固定页面。 */
    fun firstEditablePage(): DisplayPage? =
        allPages().firstOrNull { page -> page.writeScopes.isNotEmpty() }
            ?: allPages().firstOrNull { page -> page.kind != DisplayPageKind.Branch }

    /** 是否有需要页面行承载的多页结构。 */
    fun hasMultiplePages(): Boolean = pages.size > 1
}
