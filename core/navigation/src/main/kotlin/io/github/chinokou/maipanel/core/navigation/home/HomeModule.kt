package io.github.chinokou.maipanel.core.navigation.home

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.R

/**
 * 首页自身的模块描述常量（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页不在模块注册表中，也不出现在"全部应用"页；外壳与 `feature:home` 都从这里取标识、标题、简称
 * 与图标，不各写一份。图标标识与图标源文件一致，图形由 `core:designsystem` 的图标集提供。
 */
public object HomeModule {
    /** 首页在导航套件里的稳定标识。 */
    public val id: String = "home"

    /** 标题的字符串资源，抽屉与顶层的说明文字使用。 */
    @get:StringRes
    public val title: Int = R.string.home_module_title

    /** 简称的字符串资源；底栏标签与首页格子使用，不超过两个字。 */
    @get:StringRes
    public val shortTitle: Int = R.string.home_module_short_title

    /** 图标标识。 */
    public val icon: MaiIconRef = MaiIconRef("home")
}
