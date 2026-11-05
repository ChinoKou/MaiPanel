package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * 高度令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 数值是承载面在背景之上的阴影高度：卡片最低，对话框最高，按压状态取卡片与面板之间的中间值。
 */
public object MaiElevation {
    /** 卡片。 */
    public val card: Dp
        @Composable get() = LocalMaiThemeTokens.current.depth.elevationCard

    /** 底部面板。 */
    public val sheet: Dp
        @Composable get() = LocalMaiThemeTokens.current.depth.elevationSheet

    /** 对话框。 */
    public val dialog: Dp
        @Composable get() = LocalMaiThemeTokens.current.depth.elevationDialog

    /** 按压与悬挂状态。 */
    public val pressed: Dp
        @Composable get() = LocalMaiThemeTokens.current.depth.elevationPressed
}
