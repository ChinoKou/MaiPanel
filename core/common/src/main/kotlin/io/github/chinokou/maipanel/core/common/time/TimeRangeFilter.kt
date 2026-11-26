package io.github.chinokou.maipanel.core.common.time

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

/** 时间范围筛选的粒度分类。 */
public enum class TimeFilterGranularity {
    /** 按分钟。 */
    Minute,

    /** 按小时。 */
    Hour,

    /** 按天。 */
    Day,

    /** 按月。 */
    Month,
}

/** 解析后的起止毫秒时间窗（闭区间，任一端为空表示该端不限）。 */
public data class TimeRangeBounds(
    public val startInclusive: Long? = null,
    public val endInclusive: Long? = null,
) {
    /** 起止两端均未限制时返回 true。 */
    public val isUnbounded: Boolean
        get() = startInclusive == null && endInclusive == null

    /** 判断指定毫秒时间戳是否落在当前时间窗内。 */
    public fun contains(epochMillis: Long): Boolean {
        if (startInclusive != null && epochMillis < startInclusive) {
            return false
        }
        if (endInclusive != null && epochMillis > endInclusive) {
            return false
        }
        return true
    }

    public companion object {
        /** 不限制时间范围的空界限。 */
        public val Unbounded: TimeRangeBounds = TimeRangeBounds(startInclusive = null, endInclusive = null)
    }
}

/**
 * 通用时间范围筛选模型，支持分钟、小时、天、月快捷范围以及精确到秒的自定义起止区间。
 */
public sealed interface TimeRangeFilter {
    /** 不限制时间范围。 */
    public data object All : TimeRangeFilter

    /** 相对当前时刻回溯最近 [amount] 个 [granularity] 单位。 */
    public data class Relative(
        public val granularity: TimeFilterGranularity,
        public val amount: Int,
    ) : TimeRangeFilter

    /** 当前自然周期（今天或本月起点至今）。 */
    public data class CalendarPeriod(
        public val granularity: TimeFilterGranularity,
    ) : TimeRangeFilter

    /** 自定义精确起止毫秒时间戳（闭区间，任一端为空表示该端不限）。 */
    public data class Custom(
        public val startEpochMillis: Long? = null,
        public val endEpochMillis: Long? = null,
    ) : TimeRangeFilter
}

private const val ONE_MINUTE_MILLIS: Long = 60L * 1000L
private const val ONE_HOUR_MILLIS: Long = 60L * ONE_MINUTE_MILLIS
private const val ONE_DAY_MILLIS: Long = 24L * ONE_HOUR_MILLIS

/** 将 [TimeRangeFilter] 解析为相对于 [nowEpochMillis] 的闭区间毫秒界限。 */
public fun TimeRangeFilter.resolveBounds(
    nowEpochMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): TimeRangeBounds =
    when (this) {
        TimeRangeFilter.All -> {
            TimeRangeBounds.Unbounded
        }

        is TimeRangeFilter.Relative -> {
            val safeAmount: Long = amount.coerceAtLeast(1).toLong()
            val startMillis: Long =
                when (granularity) {
                    TimeFilterGranularity.Minute -> {
                        nowEpochMillis - safeAmount * ONE_MINUTE_MILLIS
                    }

                    TimeFilterGranularity.Hour -> {
                        nowEpochMillis - safeAmount * ONE_HOUR_MILLIS
                    }

                    TimeFilterGranularity.Day -> {
                        nowEpochMillis - safeAmount * ONE_DAY_MILLIS
                    }

                    TimeFilterGranularity.Month -> {
                        Instant
                            .ofEpochMilli(nowEpochMillis)
                            .atZone(zoneId)
                            .minusMonths(safeAmount)
                            .toInstant()
                            .toEpochMilli()
                    }
                }
            TimeRangeBounds(startInclusive = startMillis, endInclusive = null)
        }

        is TimeRangeFilter.CalendarPeriod -> {
            val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId)
            val startMillis: Long =
                when (granularity) {
                    TimeFilterGranularity.Minute -> {
                        nowZoned
                            .withSecond(0)
                            .withNano(0)
                            .toInstant()
                            .toEpochMilli()
                    }

                    TimeFilterGranularity.Hour -> {
                        nowZoned
                            .withMinute(0)
                            .withSecond(0)
                            .withNano(0)
                            .toInstant()
                            .toEpochMilli()
                    }

                    TimeFilterGranularity.Day -> {
                        nowZoned
                            .toLocalDate()
                            .atStartOfDay(zoneId)
                            .toInstant()
                            .toEpochMilli()
                    }

                    TimeFilterGranularity.Month -> {
                        nowZoned
                            .toLocalDate()
                            .withDayOfMonth(1)
                            .atStartOfDay(zoneId)
                            .toInstant()
                            .toEpochMilli()
                    }
                }
            TimeRangeBounds(startInclusive = startMillis, endInclusive = null)
        }

        is TimeRangeFilter.Custom -> {
            val start: Long? = startEpochMillis
            val end: Long? = endEpochMillis
            if (start != null && end != null) {
                TimeRangeBounds(
                    startInclusive = min(start, end),
                    endInclusive = max(start, end),
                )
            } else {
                TimeRangeBounds(startInclusive = start, endInclusive = end)
            }
        }
    }

/** 返回适合写入导出元信息的结构化规范描述。 */
public fun TimeRangeFilter.toCanonicalLabel(zoneId: ZoneId = ZoneId.systemDefault()): String =
    when (this) {
        TimeRangeFilter.All -> {
            "all"
        }

        is TimeRangeFilter.Relative -> {
            val unit: String =
                when (granularity) {
                    TimeFilterGranularity.Minute -> "m"
                    TimeFilterGranularity.Hour -> "h"
                    TimeFilterGranularity.Day -> "d"
                    TimeFilterGranularity.Month -> "mo"
                }
            "last_${amount.coerceAtLeast(1)}$unit"
        }

        is TimeRangeFilter.CalendarPeriod -> {
            when (granularity) {
                TimeFilterGranularity.Minute -> "this_minute"
                TimeFilterGranularity.Hour -> "this_hour"
                TimeFilterGranularity.Day -> "today"
                TimeFilterGranularity.Month -> "this_month"
            }
        }

        is TimeRangeFilter.Custom -> {
            val bounds: TimeRangeBounds = resolveBounds(nowEpochMillis = 0L, zoneId = zoneId)
            val startText: String =
                bounds.startInclusive?.let { millis ->
                    DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(zoneId))
                } ?: "*"
            val endText: String =
                bounds.endInclusive?.let { millis ->
                    DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(zoneId))
                } ?: "*"
            "custom:$startText..$endText"
        }
    }
