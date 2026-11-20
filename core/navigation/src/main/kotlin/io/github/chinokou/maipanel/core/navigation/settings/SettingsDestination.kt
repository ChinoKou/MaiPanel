package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 设置是首页顶层 back stack 中的普通页面，不提供模块描述（docs/ARCHITECTURE.md §10.2）。
 *
 * 外观、语言与应用锁从设置页的分组进入，各自是独立页面，返回回到设置页；设置页的返回回到首页。
 * 关于与开发者工具同样压在设置的 back stack 里。
 */
@Serializable
public data object Settings : Destination

/** 外观页：主题模式、主题风格、动态色彩与高对比度说明。 */
@Serializable
public data object AppearanceSettings : Destination

/** 语言页：界面语言的可选列表。 */
@Serializable
public data object LanguageSettings : Destination

/** 应用锁页：开关状态、解锁验证与锁定时长。 */
@Serializable
public data object AppLockSettings : Destination

/** 实时连接与后台保活设置页：保活策略、权限就绪状态、日志持续接收与本地保留配额。 */
@Serializable
public data object RealtimeSettings : Destination

/** 关于页：应用版本、支持的 Core 版本范围与项目文档入口（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public data object About : Destination

/** 开发者工具页。 */
@Serializable
public data object DeveloperTools : Destination

/** 自动性能基准、当前实例诊断与历史报告。 */
@Serializable
public data object Benchmarks : Destination
