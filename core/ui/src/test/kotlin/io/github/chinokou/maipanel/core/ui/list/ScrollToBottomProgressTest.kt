package io.github.chinokou.maipanel.core.ui.list

import org.junit.Test
import kotlin.test.assertEquals

/** 回到底部量程距离与进度映射的纯逻辑测试。 */
class ScrollToBottomProgressTest {
    @Test
    fun distanceFromBottomCombinesHiddenItemsAndTailFraction() {
        assertEquals(
            0f,
            computeDistanceFromBottomItems(
                totalItemsCount = 0,
                lastVisibleIndex = -1,
                lastVisibleItemEndOffsetPx = 0,
                lastVisibleItemSizePx = 0,
                viewportEndOffsetPx = 1000,
            ),
        )
        assertEquals(
            0f,
            computeDistanceFromBottomItems(
                totalItemsCount = 20,
                lastVisibleIndex = 19,
                lastVisibleItemEndOffsetPx = 960,
                lastVisibleItemSizePx = 80,
                viewportEndOffsetPx = 1000,
            ),
        )
        assertEquals(
            0.5f,
            computeDistanceFromBottomItems(
                totalItemsCount = 20,
                lastVisibleIndex = 19,
                lastVisibleItemEndOffsetPx = 1040,
                lastVisibleItemSizePx = 80,
                viewportEndOffsetPx = 1000,
            ),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            6.25f,
            computeDistanceFromBottomItems(
                totalItemsCount = 20,
                lastVisibleIndex = 13,
                lastVisibleItemEndOffsetPx = 1020,
                lastVisibleItemSizePx = 80,
                viewportEndOffsetPx = 1000,
            ),
            absoluteTolerance = 0.0001f,
        )
    }

    @Test
    fun progressRemainsZeroBelowStartAndRampsLinearlyToFull() {
        assertEquals(12f, DEFAULT_SCROLL_START_ITEMS)
        assertEquals(45f, DEFAULT_SCROLL_FULL_ITEMS)
        assertEquals(0f, computeScrollToBottomProgress(0f))
        assertEquals(0f, computeScrollToBottomProgress(11.9f))
        assertEquals(0f, computeScrollToBottomProgress(12f))
        assertEquals(
            0.5f,
            computeScrollToBottomProgress(28.5f),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(1f, computeScrollToBottomProgress(45f))
        assertEquals(1f, computeScrollToBottomProgress(80f))
    }

    @Test
    fun distanceFromTopCombinesHiddenHeadAndFraction() {
        assertEquals(
            0f,
            computeDistanceFromTopItems(
                totalItemsCount = 0,
                firstVisibleIndex = 0,
                firstVisibleItemOffsetPx = 0,
                firstVisibleItemSizePx = 100,
                viewportStartOffsetPx = 0,
            ),
        )
        assertEquals(
            0f,
            computeDistanceFromTopItems(
                totalItemsCount = 15,
                firstVisibleIndex = 0,
                firstVisibleItemOffsetPx = 20,
                firstVisibleItemSizePx = 100,
                viewportStartOffsetPx = 0,
            ),
        )
        assertEquals(
            3.25f,
            computeDistanceFromTopItems(
                totalItemsCount = 15,
                firstVisibleIndex = 3,
                firstVisibleItemOffsetPx = -25,
                firstVisibleItemSizePx = 100,
                viewportStartOffsetPx = 0,
            ),
            absoluteTolerance = 0.0001f,
        )
        assertEquals(
            0.5f,
            computeScrollToBottomProgress(
                distanceFromBottomItems = 7.5f,
                startOffsetItems = DEFAULT_SCROLL_TOP_START_ITEMS,
                fullOffsetItems = DEFAULT_SCROLL_TOP_FULL_ITEMS,
            ),
            absoluteTolerance = 0.0001f,
        )
    }
}
