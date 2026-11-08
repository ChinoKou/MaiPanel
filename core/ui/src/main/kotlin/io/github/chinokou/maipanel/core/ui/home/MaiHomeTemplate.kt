package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.core.ui.template.pageVerticalPadding

/**
 * 首页的网格列数（docs/ARCHITECTURE.md §11.2）。
 *
 * 宽度不小于 360dp 且字号缩放不大于 1.3 时是 5 列，其余情况是 4 列。
 *
 * @param widthDp 窗口宽度。
 * @param fontScale 系统字号缩放。
 */
public fun homeGridColumns(
    widthDp: Int,
    fontScale: Float,
): Int = if (widthDp >= MIN_FIVE_COLUMN_WIDTH_DP && fontScale <= MAX_FIVE_COLUMN_FONT_SCALE) 5 else 4

/**
 * 首页可见应用的数量上限：列数乘二减一（docs/ARCHITECTURE.md §11.2）。
 *
 * 容量只计应用格，末尾的"更多"格不计入；5 列时 9 个应用加"更多"正好两行，4 列时 7 个应用加
 * "更多"正好两行。
 *
 * @param columns 网格列数。
 */
public fun homeModuleCapacity(columns: Int): Int = columns * 2 - 1

/**
 * 首页模板：顶部行在网格之外，网格里依次是实例卡、固定抽屉卡、可动小组件与小组件管理入口
 * （docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 页面只有一个惰性容器，不存在同方向嵌套的惰性容器；顶部行不参与滚动，实例卡与小组件管理入口占满
 * 整行。内容区宽度达到 [TWO_COLUMN_MIN_WIDTH] 时网格是双列：小组件按保存顺序流入两列，固定抽屉卡
 * 不出现（wide 宽度的侧导航已经列出全部功能）。模板处理继承外层消费状态后剩余的 `safeDrawing`，
 * 顶部、左右与底部各留一次；顶部行与网格因此都不再单独为系统栏加留白，滚动区只另外加页面设计间距。
 *
 * @param modifier 修饰符。
 * @param gridState 网格的滚动状态。
 * @param isRefreshing 是否正在刷新。
 * @param onRefresh 下拉刷新回调；为空时不提供刷新手势。
 * @param topBar 顶部行（菜单、搜索与通知），在网格之外。
 * @param instanceRow 实例卡，占整行。
 * @param drawerCard 固定抽屉卡，占整行；只在单列网格里出现。
 * @param cards 已准备的小组件，双列时按同一顺序流入两列。
 * @param cardEntry 小组件管理入口，占整行；始终出现在小组件之后。
 */
@Composable
public fun MaiHomeTemplate(
    modifier: Modifier = Modifier,
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    topBar: @Composable () -> Unit = {},
    instanceRow: @Composable () -> Unit = {},
    drawerCard: @Composable () -> Unit = {},
    cards: List<PreparedHomeCard> = emptyList(),
    cardEntry: @Composable () -> Unit = {},
) {
    val windowClass = currentMaiWindowClass()
    MaiSurface(
        kind = MaiSurfaceKind.Shell,
        modifier = modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val twoColumns: Boolean = maxWidth >= TWO_COLUMN_MIN_WIDTH
            val contentCap: Dp = if (twoColumns) MaxTwoColumnWidth else MaxContentWidth
            Column(
                modifier =
                    Modifier
                        .widthIn(max = contentCap)
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                topBar()
                val contentPadding: PaddingValues =
                    PaddingValues(
                        start = MaiSpacing.page,
                        end = MaiSpacing.page,
                        top = windowClass.pageVerticalPadding,
                        bottom = MaiSpacing.page,
                    )
                val grid: @Composable () -> Unit = {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(if (twoColumns) 2 else 1),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalItemSpacing = MaiSpacing.inline,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        item(
                            key = "home-instance-card",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            instanceRow()
                        }
                        if (!twoColumns) {
                            item(
                                key = "home-drawer-card",
                                span = StaggeredGridItemSpan.FullLine,
                            ) {
                                drawerCard()
                            }
                        }
                        homeCards(cards = cards)
                        item(
                            key = "home-card-entry",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            cardEntry()
                        }
                    }
                }
                if (onRefresh == null) {
                    grid()
                } else {
                    MaiPullToRefresh(
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        grid()
                    }
                }
            }
        }
    }
}

/** 单列时内容的最大宽度；两个方向都居中留白。 */
private val MaxContentWidth = 840.dp

/** 双列时内容的最大宽度，宽窗口下留出两列卡片的空间。 */
private val MaxTwoColumnWidth = 1200.dp

/** 内容区宽度达到这个值后首页改用双列。 */
private val TWO_COLUMN_MIN_WIDTH = 720.dp

private const val MIN_FIVE_COLUMN_WIDTH_DP: Int = 360

private const val MAX_FIVE_COLUMN_FONT_SCALE: Float = 1.3f
