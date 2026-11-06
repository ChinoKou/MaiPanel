package io.github.chinokou.maipanel.core.ui.home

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
 * 页面只有一个 `LazyVerticalGrid`，不存在同方向嵌套的惰性容器；顶部行不参与滚动，其余四项都占整行。
 * 顶部行与网格承担状态栏与导航栏的内边距；外壳在提示条出现时消耗状态栏内边距，页面据此不重复留白。
 *
 * @param columns 网格列数，取自 [homeGridColumns]。
 * @param modifier 修饰符。
 * @param gridState 网格的滚动状态。
 * @param topBar 顶部行（设置、搜索与通知），在网格之外。
 * @param instanceRow 实例卡，占整行。
 * @param drawerCard 固定抽屉卡，占整行。
 * @param cards 可动小组件，用 [homeCards] 发出。
 * @param cardEntry 小组件管理入口，占整行；始终出现在小组件之后。
 */
@Composable
public fun MaiHomeTemplate(
    columns: Int,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    topBar: @Composable () -> Unit = {},
    instanceRow: @Composable () -> Unit = {},
    drawerCard: @Composable () -> Unit = {},
    cards: LazyGridScope.() -> Unit = {},
    cardEntry: @Composable () -> Unit = {},
) {
    val windowClass = currentMaiWindowClass()
    MaiSurface(
        kind = MaiSurfaceKind.Shell,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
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
                        key = "home-instance-card",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        instanceRow()
                    }
                    item(
                        key = "home-drawer-card",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        drawerCard()
                    }
                    cards()
                    item(
                        key = "home-card-entry",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        cardEntry()
                    }
                }
            }
        }
    }
}

/** 宽窗口下内容的最大宽度；两个方向都居中留白。 */
private val MaxContentWidth = 840.dp

private const val MIN_FIVE_COLUMN_WIDTH_DP: Int = 360

private const val MAX_FIVE_COLUMN_FONT_SCALE: Float = 1.3f
