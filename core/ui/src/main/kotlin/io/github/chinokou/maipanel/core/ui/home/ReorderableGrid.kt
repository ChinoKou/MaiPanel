package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyGridState

/**
 * 可排序网格的状态（docs/ARCHITECTURE.md §11.2）。
 *
 * 第三方可排序网格库只在 `core:ui` 内部使用（R10），feature 只使用本封装。
 */
public class MaiReorderableGridState
    internal constructor(
        internal val delegate: ReorderableLazyGridState,
    )

/**
 * 取得可排序网格的状态。
 *
 * @param gridState 网格自身的滚动状态，与 `LazyVerticalGrid` 共用。
 * @param onMove 位置交换回调，参数是网格项的下标。
 */
@Composable
public fun rememberMaiReorderableGridState(
    gridState: LazyGridState,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
): MaiReorderableGridState {
    val delegate: ReorderableLazyGridState =
        rememberReorderableLazyGridState(gridState) { from, to -> onMove(from.index, to.index) }
    return remember(delegate) { MaiReorderableGridState(delegate = delegate) }
}

/** 网格项的抓手作用域：拖动只在抓手内开始。 */
public class MaiReorderableGridItemScope
    internal constructor(
        private val scope: ReorderableCollectionItemScope,
    ) {
        /**
         * 拖动抓手；拖动状态变化时回调。
         *
         * @param enabled 是否允许拖动。
         * @param onDragStarted 开始拖动。
         * @param onDragStopped 结束拖动。
         */
        public fun Modifier.dragHandle(
            enabled: Boolean = true,
            onDragStarted: () -> Unit = {},
            onDragStopped: () -> Unit = {},
        ): Modifier =
            with(scope) {
                // 编辑态的拖动区域避开系统返回手势（docs/ARCHITECTURE.md §11.2）。
                this@dragHandle
                    .systemGestureExclusion()
                    .draggableHandle(
                        enabled = enabled,
                        onDragStarted = { onDragStarted() },
                        onDragStopped = { onDragStopped() },
                    )
            }
    }

/**
 * 可排序的网格项。
 *
 * @param state 可排序网格的状态。
 * @param key 网格项的键；顺序变化后保存状态跟随它。
 * @param modifier 修饰符。
 * @param content 网格项内容，接收抓手作用域与拖动状态。
 */
@Composable
public fun LazyGridItemScope.MaiReorderableGridItem(
    state: MaiReorderableGridState,
    key: String,
    modifier: Modifier = Modifier,
    content: @Composable MaiReorderableGridItemScope.(isDragging: Boolean) -> Unit,
) {
    ReorderableItem(state = state.delegate, key = key, modifier = modifier) { isDragging ->
        content(MaiReorderableGridItemScope(scope = this), isDragging)
    }
}
