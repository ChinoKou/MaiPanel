package io.github.chinokou.maipanel.core.navigation.home

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 首页目的地（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页是唯一的顶层目的地，不进入"全部模块"页；设置、通知与模块页都压进首页顶层的 back stack。
 */
@Serializable
public data object Home : Destination
