package io.github.chinokou.maipanel.feature.home.ui

/** 首页的测试标记（docs/ARCHITECTURE.md §11.10）。 */
internal object HomeTestTags {
    /** 顶部行的设置入口。 */
    const val SETTINGS: String = "home-settings"

    /** 顶部行的搜索入口。 */
    const val SEARCH: String = "home-search"

    /** 顶部行的通知入口。 */
    const val NOTIFICATIONS: String = "home-notifications"

    /** 编辑态的完成。 */
    const val EDIT_COMPLETE: String = "home-edit-complete"

    /** 编辑态的取消。 */
    const val EDIT_CANCEL: String = "home-edit-cancel"

    /** 实例行。 */
    const val INSTANCE_ROW: String = "home-instance-row"

    /** "更多"格子。 */
    const val MORE_CELL: String = "home-module-more"

    /** 隐藏模块面板。 */
    const val HIDDEN_PANEL: String = "home-hidden-panel"

    /** 编辑态进入卡片排序的分段。 */
    const val CARD_EDIT_ENTRY: String = "home-card-edit-entry"

    /** 一个模块格子。 */
    fun moduleCell(moduleId: String): String = "home-module-$moduleId"

    /** 编辑态一个模块格子的拖动抓手。 */
    fun moduleDragHandle(moduleId: String): String = "home-module-$moduleId-drag"
}
