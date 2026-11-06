package io.github.chinokou.maipanel.core.navigation.home

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * "全部应用"页：首页应用、首页底部栏与应用列表三段（docs/ARCHITECTURE.md §10.2）。
 *
 * 页面从顶部开始，没有分段参数；首页"更多"格与 expanded 外壳抽屉的末行打开它。小组件的顺序与显示
 * 在 [HomeCards] 面板里调整，本页不出现小组件。
 */
@Serializable
public data object ModuleCatalog : Destination
