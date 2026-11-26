package io.github.chinokou.maipanel.core.navigation.apps

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.navigation.R

/** 模块的分组，顺序即首页应用区与"全部应用"页中的排列顺序（docs/ARCHITECTURE.md §10.2）。 */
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

/** 分组标题的字符串资源；"全部应用"页按它分组显示。 */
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
