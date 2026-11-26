package io.github.chinokou.maipanel.feature.panel.home.ui.home

import io.github.chinokou.maipanel.feature.panel.home.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

/** 首页运行时长分段格式化逻辑的纯 JVM 单元测试。 */
class HomeFormattingTest {
    @Test
    fun `uptimeSegments returns days hours and minutes when at least one day`() {
        val duration =
            Duration
                .ofDays(3)
                .plusHours(0)
                .plusMinutes(39)
                .plusSeconds(42)
        assertEquals(
            listOf(
                UptimeSegment(value = 3L, unitRes = R.string.home_uptime_unit_days),
                UptimeSegment(value = 0L, unitRes = R.string.home_uptime_unit_hours),
                UptimeSegment(value = 39L, unitRes = R.string.home_uptime_unit_minutes),
            ),
            uptimeSegments(duration),
        )
    }

    @Test
    fun `uptimeSegments returns hours and minutes when under one day`() {
        val duration = Duration.ofHours(5).plusMinutes(12).plusSeconds(8)
        assertEquals(
            listOf(
                UptimeSegment(value = 5L, unitRes = R.string.home_uptime_unit_hours),
                UptimeSegment(value = 12L, unitRes = R.string.home_uptime_unit_minutes),
            ),
            uptimeSegments(duration),
        )
    }

    @Test
    fun `uptimeSegments returns minutes when under one hour`() {
        val duration = Duration.ofMinutes(18).plusSeconds(45)
        assertEquals(
            listOf(
                UptimeSegment(value = 18L, unitRes = R.string.home_uptime_unit_minutes),
            ),
            uptimeSegments(duration),
        )
    }

    @Test
    fun `uptimeSegments returns seconds when under one minute and clamps negative duration`() {
        assertEquals(
            listOf(UptimeSegment(value = 27L, unitRes = R.string.home_uptime_unit_seconds)),
            uptimeSegments(Duration.ofSeconds(27)),
        )
        assertEquals(
            listOf(UptimeSegment(value = 0L, unitRes = R.string.home_uptime_unit_seconds)),
            uptimeSegments(Duration.ofSeconds(-5)),
        )
    }
}
