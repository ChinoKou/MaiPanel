package io.github.chinokou.maipanel.core.common.time

import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimeRangeFilterTest {
    private val fixedZone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun resolvesAllRelativeCalendarAndCustomBounds() {
        val nowMillis: Long =
            LocalDateTime
                .of(2026, 11, 26, 18, 30, 45)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()

        val allBounds = TimeRangeFilter.All.resolveBounds(nowMillis, fixedZone)
        assertTrue(allBounds.isUnbounded)
        assertTrue(allBounds.contains(0L))

        val last15m = TimeRangeFilter.Relative(TimeFilterGranularity.Minute, 15).resolveBounds(nowMillis, fixedZone)
        assertEquals(nowMillis - 15L * 60_000L, last15m.startInclusive)
        assertNull(last15m.endInclusive)
        assertTrue(last15m.contains(nowMillis - 15L * 60_000L))
        assertFalse(last15m.contains(nowMillis - 15L * 60_000L - 1L))

        val todayBounds = TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Day).resolveBounds(nowMillis, fixedZone)
        val expectedTodayStart =
            LocalDateTime
                .of(2026, 11, 26, 0, 0, 0)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        assertEquals(expectedTodayStart, todayBounds.startInclusive)

        val monthBounds = TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Month).resolveBounds(nowMillis, fixedZone)
        val expectedMonthStart =
            LocalDateTime
                .of(2026, 11, 1, 0, 0, 0)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        assertEquals(expectedMonthStart, monthBounds.startInclusive)

        val reversedCustom =
            TimeRangeFilter
                .Custom(startEpochMillis = 5_000L, endEpochMillis = 2_000L)
                .resolveBounds(nowMillis, fixedZone)
        assertEquals(2_000L, reversedCustom.startInclusive)
        assertEquals(5_000L, reversedCustom.endInclusive)
        assertTrue(reversedCustom.contains(3_000L))
        assertFalse(reversedCustom.contains(6_000L))
    }

    @Test
    fun producesCanonicalLabelsForExportMetadata() {
        assertEquals("all", TimeRangeFilter.All.toCanonicalLabel(fixedZone))
        assertEquals("last_30m", TimeRangeFilter.Relative(TimeFilterGranularity.Minute, 30).toCanonicalLabel(fixedZone))
        assertEquals("today", TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Day).toCanonicalLabel(fixedZone))
        assertEquals("this_month", TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Month).toCanonicalLabel(fixedZone))
        assertTrue(
            TimeRangeFilter
                .Custom(startEpochMillis = 1_700_000_000_000L, endEpochMillis = null)
                .toCanonicalLabel(fixedZone)
                .startsWith("custom:"),
        )
    }
}
