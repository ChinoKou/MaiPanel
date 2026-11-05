package io.github.chinokou.maipanel.core.navigation

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef

/** 功能目录的分组，顺序即目录中的排列顺序（docs/ARCHITECTURE.md §10.2）。 */
public enum class AreaGroup {
    /** 运行。 */
    Run,

    /** 配置。 */
    Configure,

    /** 扩展。 */
    Extend,

    /** 数据。 */
    Data,

    /** 交互。 */
    Interact,

    /** 工具。 */
    Tools,
}

/** 分组标题的字符串资源；功能目录与概览的固定入口选择共用。 */
@get:StringRes
public val AreaGroup.titleRes: Int
    get() =
        when (this) {
            AreaGroup.Run -> R.string.area_group_run
            AreaGroup.Configure -> R.string.area_group_configure
            AreaGroup.Extend -> R.string.area_group_extend
            AreaGroup.Data -> R.string.area_group_data
            AreaGroup.Interact -> R.string.area_group_interact
            AreaGroup.Tools -> R.string.area_group_tools
        }

/**
 * 能力区域描述，由各 feature 以 Hilt multibinding 提供（docs/ARCHITECTURE.md §10.2）。
 *
 * @param id 稳定标识，供固定入口保存。
 * @param group 所属分组。
 * @param title 标题的字符串资源。
 * @param icon 图标标识，取自 `core:designsystem` 的 `MaiIcons`。
 * @param keywords 搜索关键词的字符串数组资源。
 * @param entry 区域入口的 NavKey。
 */
public data class AreaDescriptor(
    public val id: String,
    public val group: AreaGroup,
    @param:StringRes public val title: Int,
    public val icon: MaiIconRef,
    @param:ArrayRes public val keywords: Int,
    public val entry: Destination,
)
