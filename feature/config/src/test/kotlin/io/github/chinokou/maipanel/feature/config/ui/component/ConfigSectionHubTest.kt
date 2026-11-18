package io.github.chinokou.maipanel.feature.config.ui.component

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 验证分区居中标题卡片的折叠进度与顶栏切换时机。 */
class ConfigSectionHubTest {
    @Test
    fun hubCollapseProgressAndStickyTriggerOnlyWhenHeaderReachesTop() {
        val headerHeight = 120
        val viewportStart = 20
        val touchSlop = 4

        // 标题卡片尚在下方时保持原始展示，不提前变化页面标题。
        assertEquals(
            0f,
            computeHubCollapseProgress(
                firstVisibleItemIndex = 0,
                hubItemIndex = 1,
                hubOffsetPx = 180,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
            ),
        )
        assertFalse(
            isHubHeaderSticky(
                firstVisibleItemIndex = 0,
                hubItemIndex = 1,
                hubOffsetPx = 180,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                stickyTouchSlopPx = touchSlop,
            ),
        )

        // 上滑一半时朝左上角按比例缩小，页面标题尚未切换。
        assertEquals(
            0.5f,
            computeHubCollapseProgress(
                firstVisibleItemIndex = 1,
                hubItemIndex = 1,
                hubOffsetPx = viewportStart - 60,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
            ),
        )
        assertFalse(
            isHubHeaderSticky(
                firstVisibleItemIndex = 1,
                hubItemIndex = 1,
                hubOffsetPx = viewportStart - 60,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                stickyTouchSlopPx = touchSlop,
            ),
        )

        // 标题区块底部接触页面顶部时触发切换。
        assertTrue(
            isHubHeaderSticky(
                firstVisibleItemIndex = 1,
                hubItemIndex = 1,
                hubOffsetPx = viewportStart - (headerHeight - touchSlop),
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                stickyTouchSlopPx = touchSlop,
            ),
        )

        // 完全划出视口后保持满折叠与吸顶状态。
        assertEquals(
            1f,
            computeHubCollapseProgress(
                firstVisibleItemIndex = 2,
                hubItemIndex = 1,
                hubOffsetPx = null,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
            ),
        )
        assertTrue(
            isHubHeaderSticky(
                firstVisibleItemIndex = 2,
                hubItemIndex = 1,
                hubOffsetPx = null,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                stickyTouchSlopPx = touchSlop,
            ),
        )

        // 禁用态下恒定复位。
        assertEquals(
            0f,
            computeHubCollapseProgress(
                firstVisibleItemIndex = 2,
                hubItemIndex = 1,
                hubOffsetPx = null,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                enabled = false,
            ),
        )
        assertFalse(
            isHubHeaderSticky(
                firstVisibleItemIndex = 2,
                hubItemIndex = 1,
                hubOffsetPx = null,
                viewportStartOffsetPx = viewportStart,
                hubSpanPx = headerHeight,
                stickyTouchSlopPx = touchSlop,
                enabled = false,
            ),
        )
    }
}
