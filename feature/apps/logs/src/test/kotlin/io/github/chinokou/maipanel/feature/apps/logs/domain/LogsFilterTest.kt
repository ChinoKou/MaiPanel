package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.time.TimeFilterGranularity
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LogsFilterTest {
    private val fixedZone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun filterEntriesFiltersByLevelHiddenModulesTimeRangeAndSearchQuery() {
        val nowMillis = 1_760_000_000_000L
        val entries =
            listOf(
                sampleEntry(
                    id = "1",
                    recordedAt = nowMillis - 120_000L,
                    level = "DEBUG",
                    module = "chat",
                    message = "debug trace",
                ),
                sampleEntry(
                    id = "2",
                    recordedAt = nowMillis - 60_000L,
                    level = "INFO",
                    module = "chat",
                    message = "hello world",
                ),
                sampleEntry(
                    id = "3",
                    recordedAt = nowMillis - 30_000L,
                    level = "ERROR",
                    module = "plugin_system",
                    message = "plugin timeout",
                ),
                sampleEntry(
                    id = "4",
                    recordedAt = nowMillis - 7_200_000L,
                    level = "ERROR",
                    module = "chat",
                    message = "old error beyond 15m",
                ),
            )

        val filtered =
            LogsFilterEngine.filterEntries(
                entries = entries,
                criteria =
                    LogsFilterCriteria(
                        minLevel = "INFO",
                        searchQuery = "hello",
                        hiddenModules = setOf("plugin_system"),
                        timeRange =
                            TimeRangeFilter.Relative(
                                granularity = TimeFilterGranularity.Minute,
                                amount = 15,
                            ),
                    ),
                nowEpochMillis = nowMillis,
                zoneId = fixedZone,
            )

        assertEquals(listOf("2"), filtered.map { it.id })
    }

    @Test
    fun filterEntriesSupportsCustomStartAndEndEpochMillisWithSecondPrecision() {
        val startMillis =
            LocalDateTime
                .of(2026, 11, 18, 12, 30, 15)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val midMillis =
            LocalDateTime
                .of(2026, 11, 18, 12, 30, 45)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val endMillis =
            LocalDateTime
                .of(2026, 11, 18, 12, 31, 0)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val afterMillis =
            LocalDateTime
                .of(2026, 11, 18, 12, 31, 1)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()

        val entries =
            listOf(
                sampleEntry(
                    id = "1",
                    timestamp = "2026-11-18 12:30:14",
                    recordedAt = startMillis - 1_000L,
                    level = "INFO",
                    module = "chat",
                    message = "before",
                ),
                sampleEntry(
                    id = "2",
                    timestamp = "2026-11-18 12:30:15",
                    recordedAt = startMillis,
                    level = "INFO",
                    module = "chat",
                    message = "at start",
                ),
                sampleEntry(
                    id = "3",
                    timestamp = "2026-11-18 12:30:45",
                    recordedAt = midMillis,
                    level = "INFO",
                    module = "chat",
                    message = "middle",
                ),
                sampleEntry(
                    id = "4",
                    timestamp = "2026-11-18 12:31:00",
                    recordedAt = endMillis,
                    level = "INFO",
                    module = "chat",
                    message = "at end",
                ),
                sampleEntry(
                    id = "5",
                    timestamp = "2026-11-18 12:31:01",
                    recordedAt = afterMillis,
                    level = "INFO",
                    module = "chat",
                    message = "after",
                ),
            )

        val filtered =
            LogsFilterEngine.filterEntries(
                entries = entries,
                criteria =
                    LogsFilterCriteria(
                        timeRange =
                            TimeRangeFilter.Custom(
                                startEpochMillis = startMillis,
                                endEpochMillis = endMillis,
                            ),
                    ),
                nowEpochMillis = afterMillis,
                zoneId = fixedZone,
            )

        assertEquals(listOf("2", "3", "4"), filtered.map { it.id })
    }

    @Test
    fun filterEntriesSupportsCalendarPeriodTodayAndCurrentMonth() {
        val nowMillis =
            LocalDateTime
                .of(2026, 11, 18, 15, 0, 0)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val todayMorningMillis =
            LocalDateTime
                .of(2026, 11, 18, 0, 0, 5)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val earlierThisMonthMillis =
            LocalDateTime
                .of(2026, 11, 2, 10, 0, 0)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()
        val previousMonthMillis =
            LocalDateTime
                .of(2026, 10, 31, 23, 59, 59)
                .atZone(fixedZone)
                .toInstant()
                .toEpochMilli()

        val entries =
            listOf(
                sampleEntry(
                    id = "1",
                    timestamp = "2026-10-31 23:59:59",
                    recordedAt = previousMonthMillis,
                    level = "INFO",
                    module = "chat",
                    message = "oct",
                ),
                sampleEntry(
                    id = "2",
                    timestamp = "2026-11-02 10:00:00",
                    recordedAt = earlierThisMonthMillis,
                    level = "INFO",
                    module = "chat",
                    message = "nov2",
                ),
                sampleEntry(
                    id = "3",
                    timestamp = "2026-11-18 00:00:05",
                    recordedAt = todayMorningMillis,
                    level = "INFO",
                    module = "chat",
                    message = "today",
                ),
            )

        val todayFiltered =
            LogsFilterEngine.filterEntries(
                entries = entries,
                criteria =
                    LogsFilterCriteria(
                        timeRange = TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Day),
                    ),
                nowEpochMillis = nowMillis,
                zoneId = fixedZone,
            )
        assertEquals(listOf("3"), todayFiltered.map { it.id })

        val monthFiltered =
            LogsFilterEngine.filterEntries(
                entries = entries,
                criteria =
                    LogsFilterCriteria(
                        timeRange = TimeRangeFilter.CalendarPeriod(TimeFilterGranularity.Month),
                    ),
                nowEpochMillis = nowMillis,
                zoneId = fixedZone,
            )
        assertEquals(listOf("2", "3"), monthFiltered.map { it.id })
    }

    @Test
    fun collectModuleSummariesAggregatesCountsAndMarksDefaultVisibleState() {
        val entries =
            listOf(
                sampleEntry(id = "1", recordedAt = 1_000L, level = "INFO", module = "chat", message = "a"),
                sampleEntry(id = "2", recordedAt = 2_000L, level = "INFO", module = "chat", message = "b"),
                sampleEntry(id = "3", recordedAt = 3_000L, level = "WARNING", module = "config", message = "c"),
            )

        val summaries =
            LogsFilterEngine.collectModuleSummaries(
                entries = entries,
                hiddenModules = setOf("config", "emoji"),
            )

        assertEquals(3, summaries.size)
        val chat = summaries.first { it.rawId == "chat" }
        assertEquals(2, chat.entryCount)
        assertTrue(chat.visible)

        val config = summaries.first { it.rawId == "config" }
        assertEquals(1, config.entryCount)
        assertFalse(config.visible)

        val emoji = summaries.first { it.rawId == "emoji" }
        assertEquals(0, emoji.entryCount)
        assertFalse(emoji.visible)
    }

    private fun sampleEntry(
        id: String,
        recordedAt: Long,
        level: String,
        module: String,
        message: String,
        timestamp: String = "",
    ): StoredLogEntry =
        StoredLogEntry(
            id = id,
            timestamp = timestamp,
            level = level,
            module = module,
            message = message,
            recordedAtEpochMillis = recordedAt,
        )
}
