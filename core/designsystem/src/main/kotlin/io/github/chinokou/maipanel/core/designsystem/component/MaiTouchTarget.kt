package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 交互组件的最小触摸目标（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 布局高度与触摸高度都按这个值保证：`minimumInteractiveComponentSize()` 负责触摸扩展，
 * `heightIn(min = ...)` 让可点击节点自身的布局也不小于它。
 */
internal val MaiMinimumTouchTarget: Dp = 48.dp
