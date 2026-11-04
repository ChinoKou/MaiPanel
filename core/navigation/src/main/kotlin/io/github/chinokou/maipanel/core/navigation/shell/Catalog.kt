package io.github.chinokou.maipanel.core.navigation.shell

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 功能目录的 NavKey（docs/ARCHITECTURE.md §10.2）。
 *
 * 功能目录是外壳内的顶层目的地，条目由应用外壳注册；从概览的固定入口进入区域时先把功能目录切为当前
 * 顶层，区域页因此不压进概览的 back stack。
 */
@Serializable
public data object Catalog : Destination
