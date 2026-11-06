package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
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
 * 首页可见模块的上限：列数乘二减一（docs/ARCHITECTURE.md §11.2）。
 *
 * @param columns 网格列数。
 */
public fun homeModuleCapacity(columns: Int): Int = columns * 2 - 1

/**
 * 首页网格中模块格子之前的网格项数量（docs/ARCHITECTURE.md §11.2）。
 *
 * 模板在模块格子之前发出实例行，它占一个网格项；拖动排序的回调按网格项下标给出位置，
 * 页面用该数量把网格下标换算成模块列表下标。
 */
public const val HOME_MODULE_GRID_LEADING_ITEMS: Int = 1

/**
 * 首页模板：实例行、模块格子与卡片放在同一个网格里，顶部行在网格之外（docs/ARCHITECTURE.md §11.2）。
 *
 * 页面只有一个 `LazyVerticalGrid`，不存在同方向嵌套的惰性容器；顶部行不参与滚动，实例行占整行，
 * 模块格子占一列，卡片按各自的跨度排布。顶部行与网格承担状态栏与导航栏的内边距；外壳在提示条出现时
 * 消耗状态栏内边距，页面据此不重复留白。
 *
 * @param columns 网格列数，取自 [homeGridColumns]。
 * @param modifier 修饰符。
 * @param gridState 网格的滚动状态；编辑态与可排序网格共用它。
 * @param topBar 顶部行（设置、搜索与通知），在网格之外。
 * @param instanceRow 实例行，占整行。
 * @param moduleGrid 模块格子；网格下标从 [HOME_MODULE_GRID_LEADING_ITEMS] 开始。
 * @param cards 卡片，用 [homeCards] 发出。
 */
@Composable
public fun MaiHomeTemplate(
    columns: Int,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    topBar: @Composable () -> Unit = {},
    instanceRow: @Composable () -> Unit = {},
    moduleGrid: LazyGridScope.() -> Unit = {},
    cards: LazyGridScope.() -> Unit = {},
) {
    val windowClass = currentMaiWindowClass()
    Box(
        modifier = modifier.fillMaxSize().background(MaiColor.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = MaxContentWidth)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            topBar()
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = MaiSpacing.page,
                        end = MaiSpacing.page,
                        top = windowClass.pageVerticalPadding,
                        bottom = MaiSpacing.page,
                    ),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                item(
                    key = "home-instance-row",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    instanceRow()
                }
                moduleGrid()
                cards()
            }
        }
    }
}

/** 宽窗口下内容的最大宽度；两个方向都居中留白。 */
private val MaxContentWidth = 840.dp

private const val MIN_FIVE_COLUMN_WIDTH_DP: Int = 360

private const val MAX_FIVE_COLUMN_FONT_SCALE: Float = 1.3f
