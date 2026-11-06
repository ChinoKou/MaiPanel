package io.github.chinokou.maipanel.core.navigation.home

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** "全部模块"页的分段（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public enum class ModuleCatalogSection {
    /** 首页抽屉：排序、编辑入口与容量提示。 */
    Drawer,

    /** 首页卡片：顺序与可见性。 */
    Cards,

    /** 首页底部栏：后续计划提供。 */
    BottomBar,

    /** 全部模块：按分组列出与显示开关。 */
    AllModules,
}

/**
 * "全部模块"页：四段配置与模块可见性（docs/ARCHITECTURE.md §10.2）。
 *
 * @param section 打开时定位到的分段；首页长按卡片区打开卡片段。
 */
@Serializable
public data class ModuleCatalog(
    public val section: ModuleCatalogSection = ModuleCatalogSection.Drawer,
) : Destination
