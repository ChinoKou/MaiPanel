package io.github.chinokou.maipanel.feature.home.ui.catalog

import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard

/**
 * "全部模块"页的状态（docs/ARCHITECTURE.md §11.2）。
 *
 * @param drawerModules 首页抽屉中可见的模块，按保存顺序。
 * @param hiddenModules 已隐藏的模块。
 * @param cards 可见卡片。
 * @param hiddenCards 已隐藏的卡片。
 * @param draftOrder 抽屉排序的草稿；为空表示没有未保存的排序。
 */
internal data class ModuleCatalogUiState(
    val drawerModules: List<ModuleDescriptor> = emptyList(),
    val hiddenModules: List<ModuleDescriptor> = emptyList(),
    val cards: List<HomeCard> = emptyList(),
    val hiddenCards: List<HomeCard> = emptyList(),
    val draftOrder: List<ModuleDescriptor>? = null,
)
