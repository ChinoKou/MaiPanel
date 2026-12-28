package io.github.chinokou.maipanel.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.text.TextRange
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.ui.editor.CodeSearchMatch
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeSearchState
import io.github.chinokou.maipanel.core.ui.editor.computeSearchTargetScrollY
import io.github.chinokou.maipanel.core.ui.editor.findCodeSearchMatches
import io.github.chinokou.maipanel.core.ui.editor.replaceCodeSearchAll
import io.github.chinokou.maipanel.core.ui.editor.shouldClearManagedSelection
import io.github.chinokou.maipanel.core.ui.editor.visibleSearchHighlightIndices
import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.core.ui.list.clampTargetPage
import io.github.chinokou.maipanel.core.ui.timeline.MaiBulkExpandState
import io.github.chinokou.maipanel.core.ui.timeline.isTextExceedingCollapseLimit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `core:ui` 格式化、分页钳制、代码查找与时间线展开状态纯 JVM 单元测试。 */
class CoreUiPrimitivesTest {
    @Test
    fun formattersHandleBytesCountsDurationModelAndCache() {
        assertEquals("0 B", MaiFormatters.formatByteSize(-10L))
        assertEquals("512 B", MaiFormatters.formatByteSize(512L))
        assertEquals("1.5 KB", MaiFormatters.formatByteSize(1536L))
        assertEquals("2.0 MB", MaiFormatters.formatByteSize(2L * 1024L * 1024L))
        assertEquals("1.50 GB", MaiFormatters.formatByteSize(1610612736L))

        assertEquals("999", MaiFormatters.formatCompactCount(999L))
        assertEquals("1.5k", MaiFormatters.formatCompactCount(1_500L))
        assertEquals("2.50M", MaiFormatters.formatCompactCount(2_500_000L))
        assertEquals("420 ms", MaiFormatters.formatDurationMs(420.9))
        assertEquals("1.25 s", MaiFormatters.formatDurationMs(1_250.0))
        assertEquals("0 ms", MaiFormatters.formatDurationMs(-5.0))
        assertEquals("0 ms", MaiFormatters.formatDurationMs(Double.NaN))
        assertEquals("0 ms", MaiFormatters.formatDurationMs(Double.POSITIVE_INFINITY))

        assertEquals("gpt-4o", MaiFormatters.formatShortModelName("openai/gpt-4o"))
        assertEquals("model", MaiFormatters.formatShortModelName("a/b/c/model"))
        assertEquals("openai/", MaiFormatters.formatShortModelName("openai/"))
        assertEquals("", MaiFormatters.formatShortModelName("   "))

        assertEquals("50.0 t/s", MaiFormatters.formatTokensPerSecond(100, 2_000.0))
        assertEquals("120 t/s", MaiFormatters.formatTokensPerSecond(240, 2_000.0))
        assertNull(MaiFormatters.formatTokensPerSecond(100, 50.0))
        assertNull(MaiFormatters.formatTokensPerSecond(null, 1_000.0))
        assertNull(MaiFormatters.formatTokensPerSecond(0, 1_000.0))
        assertNull(MaiFormatters.formatTokensPerSecond(100, Double.NaN))

        val hit = MaiFormatters.formatCacheHitPercent(hit = 6, miss = 4)
        assertEquals("60.0%", hit?.second)
        assertNull(MaiFormatters.formatCacheHitPercent(hit = null, miss = null))
        assertNull(MaiFormatters.formatCacheHitPercent(hit = 0, miss = 0))
        assertNull(MaiFormatters.formatCacheHitPercent(hit = -5, miss = 0))
        assertEquals(MaiStatus.Success, MaiFormatters.cacheHitStatus(0.6f))
        assertEquals(MaiStatus.Warning, MaiFormatters.cacheHitStatus(0.599f))
        assertEquals(MaiStatus.Warning, MaiFormatters.cacheHitStatus(0.3f))
        assertEquals(MaiStatus.Danger, MaiFormatters.cacheHitStatus(0.299f))
    }

    @Test
    fun clampTargetPageRejectsInvalidOrSamePage() {
        assertNull(clampTargetPage(raw = "", currentPage = 2, totalPages = 5))
        assertNull(clampTargetPage(raw = "abc", currentPage = 2, totalPages = 5))
        assertNull(clampTargetPage(raw = "2", currentPage = 2, totalPages = 5))
        assertNull(clampTargetPage(raw = "1", currentPage = 1, totalPages = 0))
        assertNull(clampTargetPage(raw = "99999999999999999999", currentPage = 2, totalPages = 5))
        assertEquals(1, clampTargetPage(raw = "0", currentPage = 2, totalPages = 5))
        assertEquals(1, clampTargetPage(raw = "-3", currentPage = 2, totalPages = 5))
        assertEquals(5, clampTargetPage(raw = "99", currentPage = 2, totalPages = 5))
        assertEquals(4, clampTargetPage(raw = "  4  ", currentPage = 2, totalPages = 5))
    }

    @Test
    fun codeSearchFindsAndReplacesLiteralAndRegexMatches() {
        val (literalMatches, literalErr) =
            findCodeSearchMatches(
                text = "Alpha alpha ALPHA",
                query = "alpha",
                caseSensitive = false,
                isRegex = false,
            )
        assertFalse(literalErr)
        assertEquals(
            listOf(CodeSearchMatch(0, 5), CodeSearchMatch(6, 11), CodeSearchMatch(12, 17)),
            literalMatches,
        )

        val (caseMatches, caseErr) =
            findCodeSearchMatches(
                text = "Alpha alpha ALPHA",
                query = "alpha",
                caseSensitive = true,
                isRegex = false,
            )
        assertFalse(caseErr)
        assertEquals(listOf(CodeSearchMatch(6, 11)), caseMatches)

        val (emptyMatches, emptyErr) =
            findCodeSearchMatches(
                text = "",
                query = "alpha",
                caseSensitive = false,
                isRegex = false,
            )
        assertFalse(emptyErr)
        assertTrue(emptyMatches.isEmpty())

        val (zeroWidthMatches, zeroWidthErr) =
            findCodeSearchMatches(
                text = "abc",
                query = "^",
                caseSensitive = false,
                isRegex = true,
            )
        assertFalse(zeroWidthErr)
        assertEquals(listOf(CodeSearchMatch(0, 0)), zeroWidthMatches)

        val (badMatches, badRegex) =
            findCodeSearchMatches(
                text = "abc",
                query = "[unclosed",
                caseSensitive = false,
                isRegex = true,
            )
        assertTrue(badRegex)
        assertTrue(badMatches.isEmpty())

        assertEquals(
            "X X X",
            replaceCodeSearchAll(
                text = "a1 b2 c3",
                query = "[a-z]\\d",
                replacement = "X",
                caseSensitive = true,
                isRegex = true,
            ),
        )
        assertEquals(
            "\$foo \\",
            replaceCodeSearchAll(
                text = "abc",
                query = "abc",
                replacement = "\$foo \\",
                caseSensitive = true,
                isRegex = true,
            ),
        )
        assertNull(
            replaceCodeSearchAll(
                text = "abc",
                query = "[unclosed",
                replacement = "x",
                caseSensitive = true,
                isRegex = true,
            ),
        )
    }

    @Test
    fun codeSearchScrollCalculationAndHighlightWindowRespectBounds() {
        assertNull(
            computeSearchTargetScrollY(
                lineTop = 100f,
                lineBottom = 120f,
                viewportHeightPx = 0,
                maxScrollPx = 1000,
            ),
        )
        assertNull(
            computeSearchTargetScrollY(
                lineTop = 100f,
                lineBottom = 120f,
                viewportHeightPx = 600,
                maxScrollPx = Int.MAX_VALUE,
            ),
        )
        assertNull(
            computeSearchTargetScrollY(
                lineTop = 100f,
                lineBottom = 120f,
                viewportHeightPx = 600,
                maxScrollPx = -1,
            ),
        )
        assertEquals(
            0,
            computeSearchTargetScrollY(
                lineTop = 100f,
                lineBottom = 120f,
                viewportHeightPx = 600,
                maxScrollPx = 0,
            ),
        )
        assertEquals(
            0,
            computeSearchTargetScrollY(
                lineTop = 20f,
                lineBottom = 40f,
                viewportHeightPx = 600,
                maxScrollPx = 1000,
            ),
        )
        // 行中心 510px，减去视口三分之一（200px）得到 310px。
        assertEquals(
            310,
            computeSearchTargetScrollY(
                lineTop = 500f,
                lineBottom = 520f,
                viewportHeightPx = 600,
                maxScrollPx = 1000,
            ),
        )
        assertEquals(
            1000,
            computeSearchTargetScrollY(
                lineTop = 1500f,
                lineBottom = 1520f,
                viewportHeightPx = 600,
                maxScrollPx = 1000,
            ),
        )

        assertTrue(visibleSearchHighlightIndices(totalMatches = 0, activeIndex = 0, maxCount = 10).isEmpty())
        assertEquals(0..4, visibleSearchHighlightIndices(totalMatches = 5, activeIndex = 2, maxCount = 10))
        assertEquals(0..9, visibleSearchHighlightIndices(totalMatches = 100, activeIndex = 0, maxCount = 10))
        assertEquals(45..54, visibleSearchHighlightIndices(totalMatches = 100, activeIndex = 50, maxCount = 10))
        assertEquals(90..99, visibleSearchHighlightIndices(totalMatches = 100, activeIndex = 99, maxCount = 10))
        assertEquals(0..9, visibleSearchHighlightIndices(totalMatches = 100, activeIndex = -5, maxCount = 10))

        val searchState = MaiCodeSearchState(scrollState = ScrollState(initial = 0))
        assertNull(searchState.pendingScrollRequest)
        searchState.requestScrollToOffset(-8)
        assertEquals(0, searchState.pendingScrollRequest?.offset)
        assertEquals(1L, searchState.pendingScrollRequest?.version)
        searchState.requestScrollToOffset(0)
        assertEquals(0, searchState.pendingScrollRequest?.offset)
        assertEquals(2L, searchState.pendingScrollRequest?.version)

        assertTrue(shouldClearManagedSelection(currentSelection = TextRange(4, 9), managedSelection = TextRange(4, 9)))
        assertFalse(shouldClearManagedSelection(currentSelection = TextRange(0, 3), managedSelection = TextRange(4, 9)))
        assertFalse(shouldClearManagedSelection(currentSelection = TextRange(4, 4), managedSelection = TextRange(4, 4)))
        assertFalse(shouldClearManagedSelection(currentSelection = TextRange(4, 9), managedSelection = null))
    }

    @Test
    fun bulkExpandStateTracksEpochAndTarget() {
        val state = MaiBulkExpandState()
        assertEquals(0, state.epoch)
        assertNull(state.targetExpanded)

        state.expandAll()
        assertEquals(1, state.epoch)
        assertEquals(true, state.targetExpanded)

        state.expandAll()
        assertEquals(2, state.epoch)
        assertEquals(true, state.targetExpanded)

        state.collapseAll()
        assertEquals(3, state.epoch)
        assertEquals(false, state.targetExpanded)

        state.toggle(currentlyAllExpanded = false)
        assertEquals(4, state.epoch)
        assertEquals(true, state.targetExpanded)

        state.toggle(currentlyAllExpanded = true)
        assertEquals(5, state.epoch)
        assertEquals(false, state.targetExpanded)

        assertTrue(isTextExceedingCollapseLimit(text = "a\nb\nc\nd", maxLines = 3, charThreshold = 100))
        assertFalse(isTextExceedingCollapseLimit(text = "a\nb\nc", maxLines = 3, charThreshold = 100))
        assertFalse(isTextExceedingCollapseLimit(text = "12345", maxLines = 3, charThreshold = 5))
        assertTrue(isTextExceedingCollapseLimit(text = "123456", maxLines = 3, charThreshold = 5))
    }
}
