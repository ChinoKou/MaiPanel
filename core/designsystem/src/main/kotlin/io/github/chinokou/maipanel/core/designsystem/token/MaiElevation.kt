package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 高度令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 数值是承载面在背景之上的阴影高度：卡片最低，对话框最高，按压状态取卡片与面板之间的中间值。
 */
public object MaiElevation {
    /** 卡片。 */
    public val card: Dp = 1.dp

    /** 底部面板。 */
    public val sheet: Dp = 3.dp

    /** 对话框。 */
    public val dialog: Dp = 6.dp

    /** 按压与悬挂状态。 */
    public val pressed: Dp = 2.dp
}
