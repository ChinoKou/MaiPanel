package io.github.chinokou.maipanel.core.navigation.module

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 模块描述，由各 feature 以 Hilt multibinding 提供（docs/ARCHITECTURE.md §10.2）。
 *
 * @param id 稳定标识，与设置文件、底栏挂载共用；发布后不改。
 * @param group 所属分组。
 * @param title 标题的字符串资源，"全部应用"页与全局搜索使用。
 * @param shortTitle 一至三个字的简称资源，用于首页格子与底栏。
 * @param icon 图标标识，取自 `core:designsystem` 的 `MaiIcons`。
 * @param keywords 搜索关键词的字符串数组资源。
 * @param entry 模块入口的 NavKey。
 * @param defaultHomeVisible 默认是否出现在首页抽屉。
 * @param mountable 是否可以加入导航栏。
 * @param defaultNavPinned 未自定义导航栏时是否默认固定在底部/侧边导航栏。
 */
public data class ModuleDescriptor(
    public val id: String,
    public val group: AreaGroup,
    @param:StringRes public val title: Int,
    @param:StringRes public val shortTitle: Int,
    public val icon: MaiIconRef,
    @param:ArrayRes public val keywords: Int,
    public val entry: Destination,
    public val defaultHomeVisible: Boolean = true,
    public val mountable: Boolean = true,
    public val defaultNavPinned: Boolean = true,
)
