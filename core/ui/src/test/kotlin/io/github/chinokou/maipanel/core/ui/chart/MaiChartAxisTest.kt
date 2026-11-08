package io.github.chinokou.maipanel.core.ui.chart

import org.junit.Assert.assertEquals
import org.junit.Test

/** 纵轴刻度文字的缩写规则（docs/ARCHITECTURE.md §11.5）。 */
class MaiChartAxisTest {
    @Test
    fun smallValuesStayPlainIntegers() {
        assertEquals("0", formatAxisValue(0.0))
        assertEquals("20000", formatAxisValue(20_000.0))
        assertEquals("90000", formatAxisValue(90_000.0))
    }

    @Test
    fun fractionalValuesKeepTwoDecimals() {
        assertEquals("0.05", formatAxisValue(0.05))
        assertEquals("12.5", formatAxisValue(12.5))
        assertEquals("0.1", formatAxisValue(0.1))
    }

    @Test
    fun largeValuesUseAbbreviations() {
        assertEquals("100K", formatAxisValue(100_000.0))
        assertEquals("750K", formatAxisValue(750_000.0))
        assertEquals("27M", formatAxisValue(27_000_000.0))
        assertEquals("1.5M", formatAxisValue(1_500_000.0))
        assertEquals("1B", formatAxisValue(1_000_000_000.0))
    }

    @Test
    fun negativeAndNonFiniteValuesAreReadable() {
        assertEquals("-12000", formatAxisValue(-12_000.0))
        assertEquals("-2.5M", formatAxisValue(-2_500_000.0))
        assertEquals("", formatAxisValue(Double.NaN))
    }
}
