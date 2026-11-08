package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester

/**
 * 应用菜单的控制接口（docs/ARCHITECTURE.md §10.2）。
 *
 * 接口不持有 UI 状态：抽屉的 [androidx.compose.material3.DrawerState]、菜单条目与导航分派由应用外壳
 * 持有，页面只通过 [LocalAppMenu] 发出打开请求。设计系统只接收条目、选中状态与回调。
 */
public interface AppMenuController {
    /** 打开菜单。 */
    public fun open()

    /** 关闭菜单。 */
    public fun close()
}

/**
 * 当前组合的应用菜单；没有安装菜单外壳的预览与测试为 null，页面据此隐藏菜单入口。
 */
public val LocalAppMenu: ProvidableCompositionLocal<AppMenuController?> = staticCompositionLocalOf { null }

/**
 * 菜单来源入口的焦点请求者（docs/ARCHITECTURE.md §10.2）。
 *
 * 外壳提供同一个请求者，菜单按钮把它挂到自己的修饰符上；菜单关闭后外壳请求焦点，焦点回到打开菜单
 * 的入口。没有安装菜单外壳时为 null，按钮不附加焦点请求者。
 */
public val LocalAppMenuTriggerFocus: ProvidableCompositionLocal<FocusRequester?> = staticCompositionLocalOf { null }
