package io.github.chinokou.maipanel.feature.panel.home.ui

/** 首页的测试标记（docs/ARCHITECTURE.md §11.10）。 */
internal object HomeTestTags {
    /** 顶部行的应用菜单入口。 */
    const val MENU: String = "home-menu"

    /** 顶部行的搜索入口。 */
    const val SEARCH: String = "home-search"

    /** 顶部行的通知入口。 */
    const val NOTIFICATIONS: String = "home-notifications"

    /** 实例卡。 */
    const val INSTANCE_ROW: String = "home-instance-row"

    /** 实例卡的心跳点。 */
    const val INSTANCE_PULSE_DOT: String = "home-instance-pulse"

    /** 实例卡的 WS 实时通道重连按钮。 */
    const val INSTANCE_WS_RECONNECT: String = "home-instance-ws-reconnect"

    /** 固定抽屉卡。 */
    const val DRAWER_CARD: String = "home-drawer-card"

    /** "更多"格子。 */
    const val MORE_CELL: String = "home-module-more"

    /** 底部的"编辑小组件"入口。 */
    const val CARD_ENTRY: String = "home-card-entry"

    /** 编辑小组件面板的内容根节点。 */
    const val CARDS_SHEET: String = "home-cards-sheet"

    /** 一个应用格子。 */
    fun moduleCell(moduleId: String): String = "home-module-$moduleId"

    /** "全部应用"页首页应用区的一行。 */
    fun catalogModuleRow(moduleId: String): String = "catalog-module-$moduleId"
}
