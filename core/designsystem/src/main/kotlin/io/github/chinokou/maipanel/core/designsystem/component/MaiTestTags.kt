package io.github.chinokou.maipanel.core.designsystem.component

/**
 * 组件内部的稳定标记，供语义测试按标记定位元素。
 *
 * 调用方通过 `modifier` 传入的标记作用在组件根节点上；这里的标记只用于组件的组成部分，
 * 不参与公开 API。
 */
internal object MaiTestTags {
    const val SECTION_TITLE: String = "mai-section-title"
    const val STATUS_PILL_ICON: String = "mai-status-pill-icon"
    const val ERROR_RETRY: String = "mai-error-state-retry"
    const val SECRET_TOGGLE: String = "mai-secret-field-toggle"
    const val SELECT_MENU: String = "mai-select-field-menu"
    const val CONFIRM_INPUT: String = "mai-confirm-panel-input"
    const val CONFIRM_ACTION: String = "mai-confirm-panel-confirm"
    const val BOTTOM_SHEET_HANDLE: String = "mai-bottom-sheet-handle"
    const val SWITCH_TRACK: String = "mai-switch-track"
    const val CHECKBOX_BOX: String = "mai-checkbox-box"
    const val SIMPLE_PROGRESS: String = "mai-progress"
    const val NAVIGATION_SUITE: String = "mai-navigation-suite"
    const val APP_DRAWER_SCRIM: String = "mai-app-drawer-scrim"
    const val APP_DRAWER: String = "mai-app-drawer"

    /** 下拉选择的菜单项，按选项标识区分。 */
    fun selectOption(id: String): String = "mai-select-field-option-$id"

    /** 导航条目的标记，按条目标识区分。 */
    fun navigationEntry(id: String): String = "mai-navigation-entry-$id"

    /** 应用菜单条目的标记，按条目标识区分。 */
    fun appDrawerItem(id: String): String = "mai-app-drawer-item-$id"
}
