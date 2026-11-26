package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor

/**
 * "全部应用"页的状态（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 全部、抽屉顺序与导航顺序三个页签共用 [draft] 与保存状态，由右上角保存状态胶囊统一提交。
 *
 * @param drawerModules 已保存的首页应用区可见应用顺序。
 * @param hiddenModules 已保存的隐藏应用列表。
 * @param navModules 已保存的底部或侧栏固定应用顺序。
 * @param draft 三个页签共用的编辑草稿；为空表示当前没有未保存改动。
 * @param saveState 共享保存状态，用于驱动顶栏状态胶囊显示。
 * @param navMessage 导航固定被拒绝时的提示资源；为空表示没有提示。
 */
internal data class ModuleCatalogUiState(
    val drawerModules: List<ModuleDescriptor> = emptyList(),
    val hiddenModules: List<ModuleDescriptor> = emptyList(),
    val navModules: List<ModuleDescriptor> = emptyList(),
    val draft: CatalogLayoutDraft? = null,
    val saveState: CatalogSaveState = CatalogSaveState.Synced,
    @param:StringRes val navMessage: Int? = null,
) {
    /** 当前应展示的首页应用顺序（优先取草稿）。 */
    val effectiveDrawerModules: List<ModuleDescriptor>
        get() = draft?.drawerModules ?: drawerModules

    /** 当前应展示的已隐藏应用列表（优先取草稿）。 */
    val effectiveHiddenModules: List<ModuleDescriptor>
        get() = draft?.hiddenModules ?: hiddenModules

    /** 当前应展示的导航栏固定应用顺序（优先取草稿）。 */
    val effectiveNavModules: List<ModuleDescriptor>
        get() = draft?.navModules ?: navModules

    /** 是否存在待提交的修改。 */
    val hasUnsavedChanges: Boolean
        get() = draft != null && draft.hasChangesAgainst(drawerModules, hiddenModules, navModules)
}
