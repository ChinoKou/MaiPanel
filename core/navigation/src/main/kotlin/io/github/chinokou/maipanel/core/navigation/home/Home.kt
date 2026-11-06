package io.github.chinokou.maipanel.core.navigation.home

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/**
 * 首页目的地（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页是起始顶层，固定出现在底栏最前，不进入"全部应用"页；设置、通知与未挂载的模块页都压进
 * 当前顶层的 back stack。首页自身的标识、标题、简称与图标见 [HomeModule]。
 */
@Serializable
public data object Home : Destination
