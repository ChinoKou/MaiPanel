package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 设置与面板维护区域的导航目的地（docs/ARCHITECTURE.md §10.2）。
 *
 * 全部属于二级页面：不带参数打开时沿用设置里选定的内容，或从应用菜单直接打开目标页。
 */
@Serializable
public data object Settings : Destination

/** 外观设置页：主题模式、主题风格与动态色彩。 */
@Serializable
public data object AppearanceSettings : Destination

/** 语言设置页：在简体中文、英文与跟随系统间切换。 */
@Serializable
public data object LanguageSettings : Destination

/** 实时连接与后台保活设置页：保活开关、权限自检向导与连接状态。 */
@Serializable
public data object RealtimeSettings : Destination

/** 通知设置页：通知权限状态、应用内横幅与各渠道启用控制。 */
@Serializable
public data object NotificationSettings : Destination

/** 自动更新设置页：自动检查更新开关、订阅通道与 GitHub 镜像源管理。 */
@Serializable
public data object UpdateSettings : Destination

/** 本机存储管理页：汇总单库体积及各注册存储域；指定 [domainId] 时直达对应域详情与记录浏览器。 */
@Serializable
public data class LocalStorage(
    public val profileId: String? = null,
    public val domainId: String? = null,
    public val query: String = "",
) : Destination

/** 面板本体运行日志与崩溃报告页。 */
@Serializable
public data object PanelLogs : Destination

/** 关于页：应用版本、支持的 Core 版本范围、开源许可与开发者工具入口。 */
@Serializable
public data object About : Destination

/** 开发者工具页：收纳面板日志、通知诊断与崩溃演练入口。 */
@Serializable
public data object DeveloperTools : Destination

/** 崩溃与异常演练二级页：触发各类真实崩溃以验证捕获、落盘与通知链路。 */
@Serializable
public data object CrashLab : Destination
