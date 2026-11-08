package io.github.chinokou.maipanel.core.navigation.home

import io.github.chinokou.maipanel.core.navigation.BottomSheetDestination
import kotlinx.serialization.Serializable

/**
 * 编辑小组件面板：浮层目的地（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页底部的"编辑小组件"入口打开它；面板压进首页顶层的返回记录，系统返回与"完成"都关闭它。
 * 面板由 `feature:home` 用 `MaiOverlays.bottomSheet()` 注册，内容只列小组件，不列应用。
 */
@Serializable
public data object HomeCards : BottomSheetDestination
