package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 分时价格时段解析与跨午夜区间重叠校验的纯 JVM 测试。 */
class ModelPricePeriodsTest {
    @Test
    fun parsesAndNormalizesValidTimes() {
        val singleDigitHour = assertNotNull(parsePricePeriodTime("8:30"))
        assertEquals("08:30", singleDigitHour.normalized)
        assertEquals(8 * 60 + 30, singleDigitHour.minutesOfDay)

        val midnight = assertNotNull(parsePricePeriodTime(" 00:00 "))
        assertEquals("00:00", midnight.normalized)
        assertEquals(0, midnight.minutesOfDay)

        assertNull(parsePricePeriodTime("24:00"))
        assertNull(parsePricePeriodTime("12:60"))
        assertNull(parsePricePeriodTime("ab:cd"))
        assertNull(parsePricePeriodTime("1230"))
    }

    @Test
    fun detectsDaytimeAndOvernightOverlapsWhileAllowingAdjacentEdges() {
        // 相邻边界（左闭右开）允许首尾相接。
        assertFalse(pricePeriodsOverlap(0, 8 * 60 + 30, 8 * 60 + 30, 12 * 60))

        // 22:00-00:00（跨日到 0 分钟）不与 08:00-12:00 重叠。
        assertFalse(pricePeriodsOverlap(22 * 60, 0, 8 * 60, 12 * 60))

        // 22:00-06:00 与 05:30-08:00 在 05:30-06:00 重叠。
        assertTrue(pricePeriodsOverlap(22 * 60, 6 * 60, 5 * 60 + 30, 8 * 60))

        // 22:00-06:00 与 21:00-23:00 在 22:00-23:00 重叠。
        assertTrue(pricePeriodsOverlap(22 * 60, 6 * 60, 21 * 60, 23 * 60))

        // 两个跨午夜时段一定跨过零点并在 00:00 重叠。
        assertTrue(pricePeriodsOverlap(23 * 60, 2 * 60, 22 * 60, 1 * 60))
    }
}
