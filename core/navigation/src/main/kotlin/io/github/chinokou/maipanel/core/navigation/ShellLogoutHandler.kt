package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/**
 * 应用外壳提供的统一退出登录入口（docs/ARCHITECTURE.md §10.1、§10.2）。
 *
 * 二级页面（例如实例管理页）经此入口发起退出时，由外壳先执行离场守卫确认、回退到首页，再播放
 * 首页组件与导航栏的退场动画并退出会话。
 */
public fun interface ShellLogoutHandler {
    /** 发起受外壳协调的退出登录流程。 */
    public fun logout()
}

/** 外壳注入的退出登录处理器；独立测试或无外壳环境为空。 */
public val LocalShellLogoutHandler: ProvidableCompositionLocal<ShellLogoutHandler?> =
    compositionLocalOf { null }
