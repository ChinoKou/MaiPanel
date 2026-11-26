package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.DisplayPage
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.OVERVIEW_ROW_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsCatalog
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsGroup
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsTab

/** 导航行的种类。 */
internal enum class NavRowKind {
    /** 概览一级行；点击进入概览，不构成编辑域。 */
    Overview,

    /** 设置组；点击只展开或收起。 */
    Group,

    /** 页签；多页页签点击只展开或收起页面行，单页页签点击进入编辑域。 */
    Tab,

    /** 分支页面节点：只负责展开与收起。 */
    Branch,

    /** 可打开的页面。 */
    Page,
}

/** 一行导航；标识供抽屉定位使用。 */
internal data class NavRow(
    val id: String,
    val groupId: String,
    val tabId: String? = null,
    val pageId: String? = null,
    val depth: Int,
    val kind: NavRowKind,
    val label: SettingsLabel,
    /** 行图标；只有视觉第二层（depth 1）的行有图标，组行与更深的页面、分支子页为空。 */
    val icon: MaiIconRef? = null,
    val selected: Boolean = false,
    val expanded: Boolean = false,
    val hasChildren: Boolean = false,
    val dirty: Boolean = false,
    val failed: Boolean = false,
)

/**
 * 组块：组行与组内页签块。
 *
 * [hidesTabRow] 为真表示这是“单页签组且该页签有页面行”，渲染时组行展开后直接显示页面行，
 * 不再显示中间的页签行；页面行从页签层开始缩进。
 */
internal data class NavGroupBlock(
    val row: NavRow,
    val tabs: List<NavTabBlock>,
    val hidesTabRow: Boolean = false,
)

/** 页签块：页签行与页签内页面块；多页页签的页面块随展开状态出现与消失。 */
internal data class NavTabBlock(
    val row: NavRow,
    val pages: List<NavPageBlock>,
)

/** 页面块：页面行与分支子页；分支子页随展开状态出现与消失。 */
internal data class NavPageBlock(
    val row: NavRow,
    val children: List<NavPageBlock>,
)

/**
 * 导航选择状态。
 *
 * [currentGroupId] 与 [currentTabId] 描述当前编辑域，两者都为空表示当前在概览一级行；
 * [expandedGroupId] 是手风琴展开的组，[expandedTabId] 是同组内展开页面行的页签；它们分开后，
 * 点击组行与多页页签只改变展开状态，不切换编辑域。
 */
internal data class NavigationState(
    val currentGroupId: String? = null,
    val currentTabId: String? = null,
    val selectedPageId: String? = null,
    val expandedGroupId: String? = null,
    val expandedTabId: String? = null,
    val expandedPageIds: Set<String> = emptySet(),
)

/** 导航行的状态点来源；只来自当前编辑域。 */
internal data class NavigationBadges(
    val dirtyTabId: String? = null,
    val failedTabId: String? = null,
    val dirtyPageIds: Set<String> = emptySet(),
    val failedPageIds: Set<String> = emptySet(),
)

/** 组行的导航标识。 */
internal fun groupRowId(groupId: String): String = "group:$groupId"

/** 概览一级行的导航标识。 */
internal fun overviewRowId(): String = OVERVIEW_ROW_ID

/** 页签行的导航标识。 */
internal fun tabRowId(tabId: String): String = "tab:$tabId"

/** 页面行的导航标识。 */
internal fun pageRowId(
    tabId: String,
    pageId: String,
): String = "page:$tabId/$pageId"

/** 图标只显示在侧栏视觉第二层；概览与组行、更深的页面、分支子页不显示图标。 */
internal fun navRowShowsIcon(row: NavRow): Boolean = row.depth == 1

/** 组行、多页页签与分支页面显示展开/收起图标；概览与单页页签没有箭头。 */
internal fun navRowShowsExpandIcon(row: NavRow): Boolean =
    when (row.kind) {
        NavRowKind.Group,
        NavRowKind.Branch,
        -> row.hasChildren

        NavRowKind.Tab -> row.hasChildren

        NavRowKind.Overview,
        NavRowKind.Page,
        -> false
    }

/** 选中底色只给概览、当前页签与当前页面；组行与分支行不显示选中底色。 */
internal fun navRowShowsSelection(row: NavRow): Boolean =
    row.selected && (row.kind == NavRowKind.Overview || row.kind == NavRowKind.Tab || row.kind == NavRowKind.Page)

/** 对勾只出现在实际打开的页面或概览行：页面对勾；没有页面行的页签与概览在自身行对勾。 */
internal fun navRowShowsCheck(row: NavRow): Boolean =
    row.selected &&
        when (row.kind) {
            NavRowKind.Overview,
            NavRowKind.Page,
            -> true

            NavRowKind.Tab -> !row.hasChildren

            NavRowKind.Group,
            NavRowKind.Branch,
            -> false
        }

/** 概览一级行：与组同级，选中状态由当前没有编辑域决定。 */
internal fun buildOverviewRow(nav: NavigationState): NavRow =
    NavRow(
        id = overviewRowId(),
        groupId = "",
        depth = 0,
        kind = NavRowKind.Overview,
        label = SettingsLabel.Fixed(FixedLabel.Overview),
        selected = nav.currentTabId == null,
    )

/**
 * 生成分层导航块（docs/ARCHITECTURE.md §11.8）。
 *
 * 组、页签与页面都保留在块结构里，渲染方按展开状态用 `AnimatedVisibility` 决定显示，
 * 从而在收起时让内容参与退出动画。
 */
internal fun navTree(
    catalog: SettingsCatalog,
    nav: NavigationState,
    badges: NavigationBadges,
): List<NavGroupBlock> =
    catalog.groups.map { group ->
        val hidesTabRow: Boolean = group.hidesTabRow()
        val groupRow: NavRow =
            NavRow(
                id = groupRowId(group.id),
                groupId = group.id,
                depth = 0,
                kind = NavRowKind.Group,
                label = SettingsLabel.Fixed(group.label),
                expanded = group.id == nav.expandedGroupId,
                hasChildren = group.tabs.isNotEmpty(),
                dirty = groupContains(group = group, tabId = badges.dirtyTabId),
                failed = groupContains(group = group, tabId = badges.failedTabId),
            )
        val tabs: List<NavTabBlock> =
            group.tabs.map { tab ->
                val hasPages: Boolean = tab.hasPageRows()
                val tabRow: NavRow =
                    NavRow(
                        id = tabRowId(tab.id),
                        groupId = group.id,
                        tabId = tab.id,
                        depth = 1,
                        kind = NavRowKind.Tab,
                        label = SettingsLabel.Fixed(tab.label),
                        icon = botTabIcon(tab),
                        selected = tab.id == nav.currentTabId,
                        expanded = hasPages && tab.id == nav.expandedTabId,
                        hasChildren = hasPages,
                        dirty = badges.dirtyTabId == tab.id,
                        failed = badges.failedTabId == tab.id,
                    )
                val pages: List<NavPageBlock> =
                    if (hasPages) {
                        pageBlocks(
                            pages = tab.tree.pages,
                            groupId = group.id,
                            tabId = tab.id,
                            nav = nav,
                            badges = badges,
                            depth = if (hidesTabRow) 1 else 2,
                        )
                    } else {
                        emptyList()
                    }
                NavTabBlock(row = tabRow, pages = pages)
            }
        NavGroupBlock(row = groupRow, tabs = tabs, hidesTabRow = hidesTabRow)
    }

/**
 * 生成可见的导航行，供测试与焦点定位使用。
 *
 * 概览行始终排在最前；只展开当前组；单页签组有页面行时直接显示页面行；多页页签的页面行只在展开时
 * 显示；分支子页只在展开时显示。渲染使用的分层结构见 [navTree]。
 */
internal fun navRows(
    catalog: SettingsCatalog,
    nav: NavigationState,
    badges: NavigationBadges,
): List<NavRow> =
    listOf(buildOverviewRow(nav)) +
        navTree(catalog = catalog, nav = nav, badges = badges).flatMap { group ->
            val rows: MutableList<NavRow> = mutableListOf(group.row)
            if (!group.row.expanded) {
                return@flatMap rows
            }
            if (group.hidesTabRow) {
                group.tabs.forEach { tab -> rows += flattenPages(tab.pages) }
                return@flatMap rows
            }
            group.tabs.forEach { tab ->
                rows += tab.row
                if (tab.row.expanded) {
                    rows += flattenPages(tab.pages)
                }
            }
            rows
        }

/** 页签是否显示页面行：页面树多于一个页面。 */
internal fun SettingsTab.hasPageRows(): Boolean = !singlePage

/** 组是否隐藏页签行：只有一个页签且该页签有页面行。 */
internal fun SettingsGroup.hidesTabRow(): Boolean = tabs.size == 1 && tabs.single().hasPageRows()

private fun pageBlocks(
    pages: List<DisplayPage>,
    groupId: String,
    tabId: String,
    nav: NavigationState,
    badges: NavigationBadges,
    depth: Int,
): List<NavPageBlock> =
    pages.map { page ->
        val branch: Boolean = page.children.isNotEmpty()
        val expanded: Boolean = page.id in nav.expandedPageIds
        val insideDirty: Boolean = page.depthFirst().any { child -> child.id in badges.dirtyPageIds }
        val insideFailed: Boolean = page.depthFirst().any { child -> child.id in badges.failedPageIds }
        val row =
            NavRow(
                id = pageRowId(tabId = tabId, pageId = page.id),
                groupId = groupId,
                tabId = tabId,
                pageId = page.id,
                depth = depth,
                kind = if (branch) NavRowKind.Branch else NavRowKind.Page,
                label = SettingsLabel.Schema(page.label),
                icon =
                    if (depth == 1) {
                        botSectionIcon(section = page.primarySection ?: page.id)
                    } else {
                        null
                    },
                selected = !branch && page.id == nav.selectedPageId,
                expanded = branch && expanded,
                hasChildren = branch,
                dirty = insideDirty,
                failed = insideFailed,
            )
        val children: List<NavPageBlock> =
            if (branch) {
                pageBlocks(
                    pages = page.children,
                    groupId = groupId,
                    tabId = tabId,
                    nav = nav,
                    badges = badges,
                    depth = depth + 1,
                )
            } else {
                emptyList()
            }
        NavPageBlock(row = row, children = children)
    }

private fun flattenPages(pages: List<NavPageBlock>): List<NavRow> =
    pages.flatMap { page ->
        listOf(page.row) + if (page.row.expanded) flattenPages(page.children) else emptyList()
    }

private fun groupContains(
    group: SettingsGroup,
    tabId: String?,
): Boolean = tabId != null && group.tabs.any { tab -> tab.id == tabId }
