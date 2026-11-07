package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 设置是首页顶层 back stack 中的普通页面，不提供模块描述（docs/ARCHITECTURE.md §10.2）。
 *
 * 关于是设置的子目的地：从设置页的分组进入，返回回到设置页；设置页的返回回到首页。
 */
@Serializable
public data object Settings : Destination

/** 关于页：应用版本、支持的 Core 版本范围与项目文档入口（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public data object About : Destination

/** 开发者工具页。 */
@Serializable
public data object DeveloperTools : Destination

/** 自动性能基准、当前实例诊断与历史报告。 */
@Serializable
public data object Benchmarks : Destination
