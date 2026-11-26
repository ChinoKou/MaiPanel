package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass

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
 * 首页模板：复用 [MaiScaffold] 承载通栏 `MaiTopBar`，内容区居中限宽排布实例卡、固定抽屉卡、
 * 可动小组件与小组件管理入口（docs/ARCHITECTURE.md §10.2、§11.2）。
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
    MaiScaffold(
        modifier = modifier,
        topBar = topBar,
    ) { innerPadding ->
        val layoutDirection: LayoutDirection = LocalLayoutDirection.current
        val startInset: Dp = innerPadding.calculateStartPadding(layoutDirection)
        val endInset: Dp = innerPadding.calculateEndPadding(layoutDirection)
        val topInset: Dp = innerPadding.calculateTopPadding()
        val bottomInset: Dp = innerPadding.calculateBottomPadding()

        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = topInset, start = startInset, end = endInset)
                    .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val twoColumns: Boolean = maxWidth >= TWO_COLUMN_MIN_WIDTH
            val contentCap: Dp = if (twoColumns) MaxTwoColumnWidth else MaxContentWidth
            val contentPadding: PaddingValues =
                PaddingValues(
                    start = MaiSpacing.page,
                    end = MaiSpacing.page,
                    top = if (windowClass.compactHeight) MaiSpacing.inline else MaiSpacing.field,
                    bottom = bottomInset + MaiSpacing.page,
                )
            val containerModifier: Modifier =
                Modifier
                    .widthIn(max = contentCap)
                    .fillMaxSize()
            val grid: @Composable () -> Unit = {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(if (twoColumns) 2 else 1),
                    state = gridState,
                    modifier = containerModifier,
                    contentPadding = contentPadding,
                    verticalItemSpacing = MaiSpacing.field,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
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
                    modifier = containerModifier,
                ) {
                    grid()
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
