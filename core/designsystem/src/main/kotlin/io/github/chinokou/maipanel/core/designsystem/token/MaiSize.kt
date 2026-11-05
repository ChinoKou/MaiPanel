package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 控件尺寸令牌（docs/ARCHITECTURE.md §11.4 第 1 条、§11.9 第 3 条）。
 *
 * 控件高度决定输入类控件与键帽的视觉高度；`touchTarget` 是可点击元素的最小触摸目标，整个
 * 设计系统只在这里定义一次，组件经 `heightIn(min = MaiSize.touchTarget)` 与
 * `minimumInteractiveComponentSize()` 取用。
 */
public object MaiSize {
    /** 常规控件高度，包含键帽厚度。 */
    public val control: Dp = 46.dp

    /** 小号控件高度。 */
    public val controlSmall: Dp = 36.dp

    /** 最小号控件高度。 */
    public val controlExtraSmall: Dp = 30.dp

    /** 大号控件高度。 */
    public val controlLarge: Dp = 52.dp

    /** 底栏键帽的视觉高度。 */
    public val navKeycap: Dp = 58.dp

    /** 可点击元素的最小触摸目标（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
    public val touchTarget: Dp = 48.dp
}
