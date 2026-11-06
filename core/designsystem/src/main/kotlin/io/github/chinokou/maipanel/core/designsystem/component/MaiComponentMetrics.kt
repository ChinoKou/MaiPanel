package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.unit.dp

/**
 * 组件的固有几何（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 这些取值属于组件的形状与绘制细节，不随主题变化，因此不进入 `MaiThemeTokens`；颜色、间距、
 * 线宽与动效仍从 token 取得。千禧主题重写组件形状时在这里替换取值。
 */
internal object MaiComponentMetrics {
    /** 状态标签底色的不透明度。 */
    const val STATUS_PILL_BACKGROUND_ALPHA: Float = 0.12f

    /** 状态标签描边的不透明度。 */
    const val STATUS_PILL_BORDER_ALPHA: Float = 0.4f

    /** 状态标签图标的边长。 */
    val statusPillIconSize = 16.dp

    /** 按钮内加载指示的直径。 */
    val buttonProgressSize = 16.dp

    /** 按钮内加载指示的线宽。 */
    val buttonProgressStroke = 2.dp

    /** 状态页加载指示的直径。 */
    val stateProgressSize = 32.dp

    /** 底部面板手柄的宽度。 */
    val sheetHandleWidth = 32.dp

    /** 底部面板手柄的高度。 */
    val sheetHandleHeight = 4.dp

    /** 通知角标圆点的直径。 */
    val badgeSize = 10.dp
}
