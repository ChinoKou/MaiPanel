package io.github.chinokou.maipanel.core.form.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** 数值规整与显示文字测试。 */
internal class JsonValuesTest {
    @Test
    fun `toCleanDecimalDouble eliminates single-precision expansion for 0_03f`() {
        val cleaned: Double = 0.03f.toCleanDecimalDouble(step = 0.01, range = 0.0..1.0)
        assertEquals(0.03, cleaned, 0.0)
        assertEquals("0.03", cleaned.displayText())
    }

    @Test
    fun `toCleanDecimalDouble preserves clean decimal without step`() {
        val cleaned: Double = 0.03f.toCleanDecimalDouble(step = null, range = 0.0..1.0)
        assertEquals(0.03, cleaned, 0.0)
        assertEquals("0.03", cleaned.displayText())
    }

    @Test
    fun `toCleanDecimalDouble snaps stepped values and clamps into range`() {
        val stepped: Double = (0.03f + 0.01f).toCleanDecimalDouble(step = 0.01, range = 0.0..1.0)
        assertEquals(0.04, stepped, 0.0)
        assertEquals("0.04", stepped.displayText())

        val upper: Double = 1.2f.toCleanDecimalDouble(step = 0.05, range = 0.0..1.0)
        assertEquals(1.0, upper, 0.0)
        assertEquals("1", upper.displayText())

        val zero: Double = (-0.0f).toCleanDecimalDouble(step = 0.01, range = 0.0..1.0)
        assertEquals("0", zero.displayText())
    }
}
