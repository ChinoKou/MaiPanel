package io.github.chinokou.maipanel.feature.home.ui.catalog

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard

/**
 * "全部模块"页的状态（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * @param drawerModules 首页抽屉中可见的模块，按保存顺序。
 * @param hiddenModules 已隐藏的模块。
 * @param cards 可见卡片。
 * @param hiddenCards 已隐藏的卡片。
 * @param draftOrder 抽屉排序的草稿；为空表示没有未保存的排序。
 * @param navModules 底栏挂载的模块，按底栏顺序。
 * @param mountableModules 可以加入底栏、当前没有挂载的模块。
 * @param draftNavOrder 底栏排序的草稿；为空表示没有未保存的排序。
 * @param navMessage 挂载被拒绝时的提示资源；为空表示没有提示。
 */
internal data class ModuleCatalogUiState(
    val drawerModules: List<ModuleDescriptor> = emptyList(),
    val hiddenModules: List<ModuleDescriptor> = emptyList(),
    val cards: List<HomeCard> = emptyList(),
    val hiddenCards: List<HomeCard> = emptyList(),
    val draftOrder: List<ModuleDescriptor>? = null,
    val navModules: List<ModuleDescriptor> = emptyList(),
    val mountableModules: List<ModuleDescriptor> = emptyList(),
    val draftNavOrder: List<ModuleDescriptor>? = null,
    @param:StringRes val navMessage: Int? = null,
)
