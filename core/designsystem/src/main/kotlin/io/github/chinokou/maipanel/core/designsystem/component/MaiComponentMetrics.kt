package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 组件的固有几何（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 这些取值属于组件的形状与绘制细节，不随主题变化，因此不进入 `MaiThemeTokens`；颜色、间距、
 * 线宽与动效仍从 token 取得。千禧主题重写组件形状时在这里替换取值。
 */
internal object MaiComponentMetrics {
    /** 状态标签图标的边长。 */
    val statusPillIconSize = 16.dp

    /** 按钮内加载指示的直径。 */
    val buttonProgressSize = 16.dp

    /** 按钮内加载指示的线宽。 */
    val buttonProgressStroke = 2.dp

    /** 状态页加载指示的直径。 */
    val stateProgressSize = 32.dp

    /** 底部面板手柄的宽度，也是散热栅格的总宽。 */
    val sheetHandleWidth = 56.dp

    /** 底部面板手柄的高度。 */
    val sheetHandleHeight = 8.dp

    /** 散热栅格的叶片宽度。 */
    val sheetHandleSlatWidth = 3.dp

    /** 通知角标圆点的直径。 */
    val badgeSize = 10.dp

    /** 导航套件的容器内边距。 */
    val navPadding = 10.dp

    /** 导航条目之间的间距。 */
    val navItemSpacing = 4.dp

    /** 侧栏的宽度。 */
    val navRailWidth = 80.dp

    /** 选中条目的额外底座厚度。 */
    val navSelectedExtraDepth = 2.dp

    /** 导航条目中图标与标签的间距。 */
    val navIconLabelSpacing = 2.dp

    /** 底栏与侧栏标签的字号。 */
    val navLabelSize: TextUnit = 11.sp

    /** 开关轨道的宽度。 */
    val switchTrackWidth = 52.dp

    /** 开关轨道的高度。 */
    val switchTrackHeight = 32.dp

    /** 开关滑块的边长。 */
    val switchThumbSize = 16.dp

    /** 开关滑块的边距。 */
    val switchThumbInset = 8.dp

    /** 复选框方框的边长。 */
    val checkboxBoxSize = 24.dp

    /** 复选框内对勾图标的边长。 */
    val checkboxIconSize = 16.dp

    /** 进度条的高度。 */
    val progressHeight = 8.dp

    /** 进度条色段的宽度。 */
    val progressSegmentWidth = 8.dp

    /** 进度条色段的间隔。 */
    val progressSegmentGap = 2.dp

    /** 滑块轨道的粗细。 */
    val sliderTrackThickness = 6.dp

    /** 滑块方形滑块的边长。 */
    val sliderThumbSize = 16.dp
}
