package io.github.chinokou.maipanel.core.navigation.settings

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 设置是顶层目的地，不进入功能目录，不提供 `AreaDescriptor`（docs/ARCHITECTURE.md §10.2）。
 *
 * 关于是设置顶层的子目的地：从设置页的分组进入，返回回到设置页；对外壳而言只有一个顶层设置。
 */
@Serializable
public data object Settings : Destination

/** 关于页：应用版本、支持的 Core 版本范围与项目文档入口（docs/ARCHITECTURE.md §10.2）。 */
@Serializable
public data object About : Destination
