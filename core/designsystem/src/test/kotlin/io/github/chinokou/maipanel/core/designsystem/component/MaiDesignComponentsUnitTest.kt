package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.resolveKeycapFaceTopInset
import io.github.chinokou.maipanel.core.designsystem.material.resolveSurfaceDepth
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.normalizeDomainIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 设计系统组件与辅助计算逻辑的纯 JVM 单元测试。 */
class MaiDesignComponentsUnitTest {
    @Test
    fun `domain enum indices match fixed six-domain order`() {
        assertEquals(6, MaiDomain.entries.size)
        assertEquals(0, MaiDomain.Connection.index)
        assertEquals(1, MaiDomain.Chat.index)
        assertEquals(2, MaiDomain.Memory.index)
        assertEquals(3, MaiDomain.Plugins.index)
        assertEquals(4, MaiDomain.Monitor.index)
        assertEquals(5, MaiDomain.Statistics.index)
    }

    @Test
    fun `normalizeDomainIndex wraps negative and overflowing values`() {
        assertEquals(0, normalizeDomainIndex(0, 6))
        assertEquals(5, normalizeDomainIndex(5, 6))
        assertEquals(0, normalizeDomainIndex(6, 6))
        assertEquals(5, normalizeDomainIndex(-1, 6))
        assertEquals(4, normalizeDomainIndex(-8, 6))
    }

    @Test
    fun `text tone includes screen and scope surface roles`() {
        val names = MaiTextTone.entries.map { it.name }.toSet()
        assertTrue(names.contains("ScreenContent"))
        assertTrue(names.contains("ScreenSecondary"))
        assertTrue(names.contains("ScopeContent"))
    }

    @Test
    fun `icon badge sizes increase monotonically from small to large`() {
        assertTrue(MaiIconBadgeSize.Small.containerSize < MaiIconBadgeSize.Medium.containerSize)
        assertTrue(MaiIconBadgeSize.Medium.containerSize < MaiIconBadgeSize.Large.containerSize)
        assertTrue(MaiIconBadgeSize.Small.iconSize < MaiIconBadgeSize.Medium.iconSize)
        assertTrue(MaiIconBadgeSize.Medium.iconSize < MaiIconBadgeSize.Large.iconSize)
    }

    @Test
    fun `clampMeterFraction bounds finite values and zeroes non-finite inputs`() {
        assertEquals(0f, clampMeterFraction(-0.5f))
        assertEquals(0f, clampMeterFraction(0f))
        assertEquals(0.42f, clampMeterFraction(0.42f))
        assertEquals(1f, clampMeterFraction(1.8f))
        assertEquals(0f, clampMeterFraction(Float.NaN))
        assertEquals(0f, clampMeterFraction(Float.POSITIVE_INFINITY))
        assertEquals(0f, clampMeterFraction(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun `calculateFilledSegments handles zero tiny and full fractions`() {
        assertEquals(0, calculateFilledSegments(0f, 12))
        assertEquals(0, calculateFilledSegments(-0.2f, 12))
        assertEquals(1, calculateFilledSegments(0.01f, 12))
        assertEquals(6, calculateFilledSegments(0.5f, 12))
        assertEquals(12, calculateFilledSegments(1f, 12))
        assertEquals(12, calculateFilledSegments(1.5f, 12))
        assertEquals(0, calculateFilledSegments(0.5f, 0))
    }

    @Test
    fun `chunkSummaryGridRows groups items cleanly and rejects non-positive columns`() {
        assertEquals(
            listOf(listOf(1, 2), listOf(3)),
            chunkSummaryGridRows(items = listOf(1, 2, 3), columns = 2),
        )
        assertEquals(
            emptyList<List<Int>>(),
            chunkSummaryGridRows(items = emptyList<Int>(), columns = 2),
        )
        var threw = false
        try {
            chunkSummaryGridRows(items = listOf(1), columns = 0)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `foldChevronRotation matches expanded and collapsed orientation`() {
        assertEquals(0f, foldChevronRotation(expanded = false), 0.001f)
        assertEquals(180f, foldChevronRotation(expanded = true), 0.001f)
    }

    @Test
    fun `resolveSurfaceDepth applies floatDepth only to floating panels`() {
        val tokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        assertEquals(
            tokens.depth.floatDepth,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Floating,
                tokens = tokens,
                pressed = false,
            ),
        )
        assertEquals(
            0.dp,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Bottom,
                tokens = tokens,
                pressed = false,
            ),
        )
        assertEquals(
            0.dp,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Start,
                tokens = tokens,
                pressed = false,
            ),
        )
        assertEquals(
            0.dp,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.End,
                tokens = tokens,
                pressed = false,
            ),
        )
        assertEquals(
            tokens.depth.keycapDepth,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Keycap,
                dock = MaiSurfaceDock.Floating,
                tokens = tokens,
                pressed = false,
            ),
        )
        assertEquals(
            tokens.depth.keycapPressedDepth,
            resolveSurfaceDepth(
                kind = MaiSurfaceKind.Keycap,
                dock = MaiSurfaceDock.Floating,
                tokens = tokens,
                pressed = true,
            ),
        )
    }

    @Test
    fun `resolveNavigationExtraDepth gates selected depth by physical keycap thickness`() {
        assertEquals(2.dp, resolveNavigationExtraDepth(selected = true, keycapDepth = 5.dp, selectedExtraDepth = 2.dp))
        assertEquals(0.dp, resolveNavigationExtraDepth(selected = false, keycapDepth = 5.dp, selectedExtraDepth = 2.dp))
        assertEquals(0.dp, resolveNavigationExtraDepth(selected = true, keycapDepth = 0.dp, selectedExtraDepth = 2.dp))
    }

    @Test
    fun `resolveKeycapFaceTopInset compensates border width only on textured theme`() {
        assertEquals(2.dp, resolveKeycapFaceTopInset(hasTexture = true, lineWidth = 2.dp))
        assertEquals(0.dp, resolveKeycapFaceTopInset(hasTexture = false, lineWidth = 1.dp))
    }

    @Test
    fun `resolveSegmentedSelectedIndex and divider visibility track active slot`() {
        val options =
            listOf(
                MaiSegmentedOption(id = "a", label = "表达方式"),
                MaiSegmentedOption(id = "b", label = "黑话"),
                MaiSegmentedOption(id = "c", label = "表情包"),
            )
        assertEquals(0, resolveSegmentedSelectedIndex(options, "a"))
        assertEquals(2, resolveSegmentedSelectedIndex(options, "c"))
        assertEquals(-1, resolveSegmentedSelectedIndex(options, "missing"))
        assertEquals(-1, resolveSegmentedSelectedIndex(options, null))

        // 选中第 0 项：0-1 之间隐藏，1-2 之间显示
        assertEquals(false, resolveSegmentedDividerVisible(dividerIndex = 0, selectedIndex = 0))
        assertEquals(true, resolveSegmentedDividerVisible(dividerIndex = 1, selectedIndex = 0))

        // 选中第 1 项：两侧分隔线均隐藏
        assertEquals(false, resolveSegmentedDividerVisible(dividerIndex = 0, selectedIndex = 1))
        assertEquals(false, resolveSegmentedDividerVisible(dividerIndex = 1, selectedIndex = 1))

        // 选中第 2 项：0-1 之间显示，1-2 之间隐藏
        assertEquals(true, resolveSegmentedDividerVisible(dividerIndex = 0, selectedIndex = 2))
        assertEquals(false, resolveSegmentedDividerVisible(dividerIndex = 1, selectedIndex = 2))
    }

    @Test
    fun `millennium monitor and statistics domains use chromatic hues in light and dark themes`() {
        val lightDomains = millenniumStaticTokens(darkTheme = false, contrast = 0f).color.domains
        val darkDomains = millenniumStaticTokens(darkTheme = true, contrast = 0f).color.domains

        assertEquals(Color(0xFF2E8F8F), lightDomains[MaiDomain.Monitor.index])
        assertEquals(Color(0xFF8B67A8), lightDomains[MaiDomain.Statistics.index])
        assertEquals(Color(0xFF6AC7C7), darkDomains[MaiDomain.Monitor.index])
        assertEquals(Color(0xFFB99AD8), darkDomains[MaiDomain.Statistics.index])
        assertEquals(6, lightDomains.toSet().size)
        assertEquals(6, darkDomains.toSet().size)
    }

    @Test
    fun `filterNumberInput allows single leading sign and at most one decimal`() {
        assertEquals("-42", filterNumberInput("-42", allowDecimal = false))
        assertEquals("+1234", filterNumberInput("+12-3.4", allowDecimal = false))
        assertEquals("-12.345", filterNumberInput("-12.3.4-5abc", allowDecimal = true))
        assertEquals("+.5", filterNumberInput("+.5..", allowDecimal = true))
        assertEquals(".5", filterNumberInput(".5", allowDecimal = true))
        assertEquals("+", filterNumberInput("+", allowDecimal = false))
        assertEquals("-", filterNumberInput("-", allowDecimal = true))
        assertEquals("-12", filterNumberInput("--12", allowDecimal = false))
        assertEquals("+3", filterNumberInput("+-3", allowDecimal = false))
        assertEquals("123", filterNumberInput("12-3", allowDecimal = true))
        assertEquals("", filterNumberInput("abc", allowDecimal = true))
    }

    @Test
    fun `resolveCheckboxToggleState maps indeterminate before checked`() {
        assertEquals(ToggleableState.Indeterminate, resolveCheckboxToggleState(checked = false, indeterminate = true))
        assertEquals(ToggleableState.Indeterminate, resolveCheckboxToggleState(checked = true, indeterminate = true))
        assertEquals(ToggleableState.On, resolveCheckboxToggleState(checked = true, indeterminate = false))
        assertEquals(ToggleableState.Off, resolveCheckboxToggleState(checked = false, indeterminate = false))
    }
}
