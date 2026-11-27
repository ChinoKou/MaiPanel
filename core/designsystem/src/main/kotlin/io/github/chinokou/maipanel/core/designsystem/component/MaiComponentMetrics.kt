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

    /** 导航条目图标的边长。 */
    val navIconSize = 22.dp

    /** 导航条目中图标与标签的间距。 */
    val navIconLabelSpacing = 2.dp

    /** 底栏与侧栏标签的字号。 */
    val navLabelSize: TextUnit = 11.sp

    /** 底栏与侧栏标签的行高，与字号紧密匹配以消除额外字体盒留白。 */
    val navLabelLineHeight: TextUnit = 14.sp

    /** 侧导航键帽标签的行高。 */
    val navEntryLabelLineHeight: TextUnit = 16.sp

    /** 列表项轻量水平分隔线的高度。 */
    val subtleDividerHeight = 1.dp

    /** 拟物主题结构刻槽每条刻线的高度（暗线加亮线共 2dp）。 */
    val engravedDividerLineHeight = 1.dp

    /** 抽屉选中条目的左侧指示条宽度。 */
    val drawerSelectionBarWidth = 3.dp

    /** 开关轨道的宽度。 */
    val switchTrackWidth = 44.dp

    /** 开关轨道的高度。 */
    val switchTrackHeight = 24.dp

    /** 开关滑块的边长。 */
    val switchThumbSize = 18.dp

    /** 开关滑块的边距。 */
    val switchThumbInset = 3.dp

    /** 紧凑行内开关轨道的宽度。 */
    val compactSwitchTrackWidth = 36.dp

    /** 紧凑行内开关轨道的高度。 */
    val compactSwitchTrackHeight = 20.dp

    /** 紧凑行内开关滑块的边长。 */
    val compactSwitchThumbSize = 12.dp

    /** 紧凑行内开关滑块的边距。 */
    val compactSwitchThumbInset = 4.dp

    /** 复选框方框的边长。 */
    val checkboxBoxSize = 24.dp

    /** 复选框内对勾图标的边长。 */
    val checkboxIconSize = 16.dp

    /** 进度条的高度。 */
    val progressHeight = 5.dp

    /** 进度条色段的宽度。 */
    val progressSegmentWidth = 8.dp

    /** 进度条色段的间隔。 */
    val progressSegmentGap = 2.dp

    /** 滑块轨道的粗细。 */
    val sliderTrackThickness = 6.dp

    /** 滑块圆形滑块的直径。 */
    val sliderThumbSize = 20.dp

    /** 小号图标徽章的边长。 */
    val iconBadgeSmallContainerSize = 28.dp

    /** 小号图标徽章内部图标的边长。 */
    val iconBadgeSmallIconSize = 16.dp

    /** 中号图标徽章的边长。 */
    val iconBadgeMediumContainerSize = 36.dp

    /** 中号图标徽章内部图标的边长。 */
    val iconBadgeMediumIconSize = 20.dp

    /** 大号图标徽章的边长。 */
    val iconBadgeLargeContainerSize = 44.dp

    /** 大号图标徽章内部图标的边长。 */
    val iconBadgeLargeIconSize = 24.dp

    /** 小号标签的统一最小高度，避免中英文与图标混排时高低不齐。 */
    val tagMinHeight = 22.dp

    /** 小号标签的内部垂直留白。 */
    val tagVerticalPadding = 2.dp

    /** 标签内部小圆点与图标的边长。 */
    val tagIconSize = 13.dp

    /** 状态圆点的直径。 */
    val statusDotSize = 8.dp

    /** 卡片左侧识别色带的宽度。 */
    val cardAccentStripeWidth = 3.dp

    /** 提示横幅左侧识别色带的宽度。 */
    val bannerAccentStripeWidth = 3.dp

    /** 提示横幅外框描边宽度。 */
    val bannerBorderWidth = 1.dp

    /** 提示横幅内部垂直留白。 */
    val bannerVerticalPadding = 10.dp

    /** 提示横幅图标尺寸。 */
    val bannerIconSize = 18.dp

    /** 分段刻度指示条单格宽度。 */
    val meterSegmentWidth = 8.dp

    /** 分段刻度指示条单格高度。 */
    val meterSegmentHeight = 10.dp

    /** 分段刻度指示条相邻格子的间距。 */
    val meterSegmentGap = 3.dp

    /** 连续比例条轨道的高度。 */
    val meterBarHeight = 8.dp

    /** 示波屏面板内指标行的分割线尺寸倍数（相对于主题线宽）。 */
    val scopeMinHeight = 96.dp

    /** 摘要列表行尾随指向箭头的边长。 */
    val summaryChevronSize = 16.dp

    /** 可折叠提示横幅展开区的最大高度。 */
    val bannerExpandedMaxHeight = 160.dp
}
