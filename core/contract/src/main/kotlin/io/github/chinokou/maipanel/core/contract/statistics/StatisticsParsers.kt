package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import java.time.LocalDateTime

/**
 * 最近调用的时间。
 *
 * 服务端按本地日期时间写出，可能带明确偏移；无法解析时返回 null。
 */
public fun RecentActivityDto.localDateTime(): LocalDateTime? = parseServerLocalDateTime(timestamp)

/**
 * 小时或日粒度时间序列点的时间。
 *
 * 服务端的 `timestamp` 是 `2026-11-08T10:00:00` 这样的本地日期时间文本；无法解析时返回 null，由显示层
 * 退回原文。
 */
public fun TimeSeriesPointDto.localDateTime(): LocalDateTime? = parseServerLocalDateTime(label)

/** 详细统计快照的生成时刻；缺失或无法解析时返回 null，界面按缺少生成时间处理。 */
public fun DetailedStatisticsDto.generatedLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(generatedAt)

/** 一个统计时段的起点；`all_time` 的起点是最早的统计时间。 */
public fun DetailedPeriodDto.startLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(startTime)

/** 一个统计时段的终点。 */
public fun DetailedPeriodDto.endLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(endTime)
