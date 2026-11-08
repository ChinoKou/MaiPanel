package io.github.chinokou.maipanel.core.contract.statistics

import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import java.time.LocalDateTime

/**
 * 最近调用的时间（契约快照 `statistics.md` 的 recent_activity）。
 *
 * 服务端按本地日期时间写出，可能带明确偏移；无法解析时返回 null。
 */
public fun RecentActivityDto.localDateTime(): LocalDateTime? = parseServerLocalDateTime(timestamp)

/**
 * 小时或日粒度时间序列点的时间（契约快照 `statistics.md` 的 TimeSeriesData）。
 *
 * 服务端的 `timestamp` 是 `2026-11-08T10:00:00` 这样的本地日期时间文本；无法解析时返回 null，由显示层
 * 退回原文。
 */
public fun TimeSeriesPointDto.localDateTime(): LocalDateTime? = parseServerLocalDateTime(label)
