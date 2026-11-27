package io.github.chinokou.maipanel.core.ui.list

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember

/** 回到底部悬浮按钮的默认起始触发距底条目数。 */
public const val DEFAULT_SCROLL_START_ITEMS: Float = 12f

/** 回到底部悬浮按钮达到满程（边框闭合、完全不透明）的默认距底条目数。 */
public const val DEFAULT_SCROLL_FULL_ITEMS: Float = 45f

/** 判定已贴近列表底部的默认距底条目数阈值。 */
public const val DEFAULT_NEAR_BOTTOM_ITEMS: Float = 0.35f

/** 回到顶部悬浮按钮的默认起始触发距顶条目数。 */
public const val DEFAULT_SCROLL_TOP_START_ITEMS: Float = 3f

/** 回到顶部悬浮按钮达到满程（边框闭合、完全不透明）的默认距顶条目数。 */
public const val DEFAULT_SCROLL_TOP_FULL_ITEMS: Float = 12f

/** 判定已贴近列表顶部的默认距顶条目数阈值。 */
public const val DEFAULT_NEAR_TOP_ITEMS: Float = 0.35f

/**
 * 列表底部相对位置与回到底部动效的派生指标（docs/ARCHITECTURE.md §11.5）。
 *
 * @param distanceItems 可视区底端距离列表末尾的连续浮点条目数；在底部时为 `0f`。
 * @param progress 归一化量程进度（`0f..1f`），用于驱动 [io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToBottomButton]。
 * @param isNearBottom 是否已贴近底部，可用于用户手动滑回底部时自动恢复跟随。
 */
@Immutable
public data class ScrollToBottomMetrics(
    public val distanceItems: Float,
    public val progress: Float,
    public val isNearBottom: Boolean,
)

/**
 * 列表顶部相对位置与回到顶部动效的派生指标。
 *
 * @param distanceItems 可视区顶端距离列表首条的连续浮点条目数；在顶部时为 `0f`。
 * @param progress 归一化量程进度（`0f..1f`），用于驱动 [io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToTopButton]。
 * @param isNearTop 是否已贴近顶部。
 */
@Immutable
public data class ScrollToTopMetrics(
    public val distanceItems: Float,
    public val progress: Float,
    public val isNearTop: Boolean,
)

/**
 * 计算列表当前可视区底端距离末尾的连续浮点条目数（包含末条可见项露出比例插值）。
 */
public fun computeDistanceFromBottomItems(
    totalItemsCount: Int,
    lastVisibleIndex: Int,
    lastVisibleItemEndOffsetPx: Int,
    lastVisibleItemSizePx: Int,
    viewportEndOffsetPx: Int,
): Float {
    if (totalItemsCount <= 0 || lastVisibleIndex < 0) {
        return 0f
    }
    val clampedLastIndex: Int = lastVisibleIndex.coerceAtMost(totalItemsCount - 1)
    val hiddenItemsBelow: Int = (totalItemsCount - 1 - clampedLastIndex).coerceAtLeast(0)
    val hiddenTailPx: Int = (lastVisibleItemEndOffsetPx - viewportEndOffsetPx).coerceAtLeast(0)
    val partialTailFraction: Float =
        if (lastVisibleItemSizePx > 0) {
            (hiddenTailPx.toFloat() / lastVisibleItemSizePx.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    return hiddenItemsBelow.toFloat() + partialTailFraction
}

/**
 * 按起显阈值 [startOffsetItems] 与满程上限 [fullOffsetItems] 计算归一化进度（`0f..1f`）。
 */
public fun computeScrollToBottomProgress(
    distanceFromBottomItems: Float,
    startOffsetItems: Float = DEFAULT_SCROLL_START_ITEMS,
    fullOffsetItems: Float = DEFAULT_SCROLL_FULL_ITEMS,
): Float {
    val safeStart: Float = startOffsetItems.coerceAtLeast(0f)
    val safeFull: Float = fullOffsetItems.coerceAtLeast(safeStart)
    if (distanceFromBottomItems <= safeStart) {
        return 0f
    }
    if (safeFull <= safeStart) {
        return 1f
    }
    return ((distanceFromBottomItems - safeStart) / (safeFull - safeStart)).coerceIn(0f, 1f)
}

/**
 * 追踪 [LazyListState] 距离列表底部的连续条目距离与回底按钮量程进度。
 *
 * 借助 `derivedStateOf` 避免列表滚动时对无关父组件造成多余重组，适用于日志、聊天、时间线等
 * 自底向上增长的列表界面。
 *
 * @param listState 目标列表滚动状态。
 * @param startOffsetItems 开始浮现按钮的距底条目数。
 * @param fullOffsetItems 按钮完全显现且四周进度边框闭合的距底条目数。
 * @param nearBottomThresholdItems 判定贴近底部的条目距离阈值。
 */
@Composable
public fun rememberScrollToBottomMetrics(
    listState: LazyListState,
    startOffsetItems: Float = DEFAULT_SCROLL_START_ITEMS,
    fullOffsetItems: Float = DEFAULT_SCROLL_FULL_ITEMS,
    nearBottomThresholdItems: Float = DEFAULT_NEAR_BOTTOM_ITEMS,
): State<ScrollToBottomMetrics> =
    remember(listState, startOffsetItems, fullOffsetItems, nearBottomThresholdItems) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems: Int = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
            if (totalItems <= 0 || lastVisible == null) {
                ScrollToBottomMetrics(
                    distanceItems = 0f,
                    progress = 0f,
                    isNearBottom = true,
                )
            } else {
                val distance: Float =
                    computeDistanceFromBottomItems(
                        totalItemsCount = totalItems,
                        lastVisibleIndex = lastVisible.index,
                        lastVisibleItemEndOffsetPx = lastVisible.offset + lastVisible.size,
                        lastVisibleItemSizePx = lastVisible.size,
                        viewportEndOffsetPx = layoutInfo.viewportEndOffset,
                    )
                val progress: Float =
                    computeScrollToBottomProgress(
                        distanceFromBottomItems = distance,
                        startOffsetItems = startOffsetItems,
                        fullOffsetItems = fullOffsetItems,
                    )
                ScrollToBottomMetrics(
                    distanceItems = distance,
                    progress = progress,
                    isNearBottom = distance <= nearBottomThresholdItems,
                )
            }
        }
    }

/**
 * 计算列表当前可视区顶端距离首条目的连续浮点条目数（包含首条可见项被顶部裁切比例插值）。
 */
public fun computeDistanceFromTopItems(
    totalItemsCount: Int,
    firstVisibleIndex: Int,
    firstVisibleItemOffsetPx: Int,
    firstVisibleItemSizePx: Int,
    viewportStartOffsetPx: Int,
): Float {
    if (totalItemsCount <= 0 || firstVisibleIndex < 0) {
        return 0f
    }
    val clampedFirstIndex: Int = firstVisibleIndex.coerceAtMost(totalItemsCount - 1)
    val hiddenHeadPx: Int = (viewportStartOffsetPx - firstVisibleItemOffsetPx).coerceAtLeast(0)
    val partialHeadFraction: Float =
        if (firstVisibleItemSizePx > 0) {
            (hiddenHeadPx.toFloat() / firstVisibleItemSizePx.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    return clampedFirstIndex.toFloat() + partialHeadFraction
}

/**
 * 追踪 [LazyListState] 距离列表顶部的连续条目距离与回顶按钮量程进度，适用于自上而下阅读的长列表界面。
 */
@Composable
public fun rememberScrollToTopMetrics(
    listState: LazyListState,
    startOffsetItems: Float = DEFAULT_SCROLL_TOP_START_ITEMS,
    fullOffsetItems: Float = DEFAULT_SCROLL_TOP_FULL_ITEMS,
    nearTopThresholdItems: Float = DEFAULT_NEAR_TOP_ITEMS,
): State<ScrollToTopMetrics> =
    remember(listState, startOffsetItems, fullOffsetItems, nearTopThresholdItems) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems: Int = layoutInfo.totalItemsCount
            val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
            if (totalItems <= 0 || firstVisible == null) {
                ScrollToTopMetrics(
                    distanceItems = 0f,
                    progress = 0f,
                    isNearTop = true,
                )
            } else {
                val distance: Float =
                    computeDistanceFromTopItems(
                        totalItemsCount = totalItems,
                        firstVisibleIndex = firstVisible.index,
                        firstVisibleItemOffsetPx = firstVisible.offset,
                        firstVisibleItemSizePx = firstVisible.size,
                        viewportStartOffsetPx = layoutInfo.viewportStartOffset,
                    )
                val progress: Float =
                    computeScrollToBottomProgress(
                        distanceFromBottomItems = distance,
                        startOffsetItems = startOffsetItems,
                        fullOffsetItems = fullOffsetItems,
                    )
                ScrollToTopMetrics(
                    distanceItems = distance,
                    progress = progress,
                    isNearTop = distance <= nearTopThresholdItems,
                )
            }
        }
    }
