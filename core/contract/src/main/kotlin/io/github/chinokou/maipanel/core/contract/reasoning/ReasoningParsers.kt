package io.github.chinokou.maipanel.core.contract.reasoning

import java.time.Duration
import java.time.Instant

private const val MILLIS_PER_SECOND: Double = 1000.0

/*
 * 推理过程域的时间换算（docs/ARCHITECTURE.md §2 第 6 条）。
 *
 * 同一响应里同时存在秒级文件时间与毫秒级日志时间戳：`modified_at`、`latest_modified_at` 是秒，
 * `timestamp`、`replyer_timestamp` 与 `stem` 是毫秒。两者不互相换算。缺省、零与负数按"服务端没有
 * 给出时间"处理，返回 null。
 */

/** 毫秒时间戳换算为 [Instant]。 */
public fun reasoningTimestampInstant(millis: Long?): Instant? {
    if (millis == null || millis <= 0L) {
        return null
    }
    return Instant.ofEpochMilli(millis)
}

/** 秒级文件时间换算为 [Instant]；带小数时保留到毫秒。 */
public fun reasoningModifiedInstant(seconds: Double?): Instant? {
    if (seconds == null || seconds <= 0.0) {
        return null
    }
    return Instant.ofEpochMilli((seconds * MILLIS_PER_SECOND).toLong())
}

/** 毫秒时长换算为 [Duration]；缺省与负数返回 null。 */
public fun reasoningDuration(millis: Double?): Duration? {
    if (millis == null || millis < 0.0) {
        return null
    }
    return Duration.ofMillis(millis.toLong())
}

/** 表达习惯来源快照的时间（毫秒）。 */
public fun ReasoningActiveContextDto.replyerInstant(): Instant? = reasoningTimestampInstant(replyerTimestamp)

/** 日志文件的修改时间（秒）。 */
public fun ReasoningFileDto.modifiedInstant(): Instant? = reasoningModifiedInstant(modifiedAt)

/** 日志文件条目记录的请求耗时（毫秒）。 */
public fun ReasoningFileDto.duration(): Duration? = reasoningDuration(durationMs)

/** 日志条目的时间（毫秒）；`timestamp` 缺失时退回 `stem`。 */
public fun ReasoningFileItemDto.timestampInstant(): Instant? =
    reasoningTimestampInstant(timestamp)
        ?: reasoningTimestampInstant(stem.toLongOrNull())

/** 日志条目的最后修改时间（秒）。 */
public fun ReasoningFileItemDto.modifiedInstant(): Instant? = reasoningModifiedInstant(modifiedAt)

/** 日志条目记录的请求耗时（毫秒）。 */
public fun ReasoningFileItemDto.duration(): Duration? = reasoningDuration(durationMs)

/** 会话目录最近修改时间（秒）。 */
public fun ReasoningStageInfoDto.latestModifiedInstant(): Instant? = reasoningModifiedInstant(latestModifiedAt)

/** 一次重放请求的耗时（毫秒）。 */
public fun ReasoningReplayResponseDto.duration(): Duration? = reasoningDuration(durationMs)

/** 工具调用记录的时间（毫秒），来自 `stem`。 */
public fun ReasoningToolCallRecordDto.stemInstant(): Instant? = reasoningTimestampInstant(stem.toLongOrNull())

/**
 * 解析服务端给出的 WebUI 头像代理相对路径与查询参数。
 *
 * 仅接受以 `/` 开头的相对路径，排除空值或外部地址；返回值依次为路径与查询键值列表。
 */
public fun ReasoningMessageAvatarDto.parseAvatarEndpointTarget(): Pair<String, List<Pair<String, String>>>? {
    val raw: String = avatarUrl?.trim()?.takeIf { it.startsWith("/") } ?: return null
    val basePath: String = raw.substringBefore('?')
    if (basePath.isBlank()) return null
    val queryPart: String = raw.substringAfter('?', "")
    val query: List<Pair<String, String>> =
        if (queryPart.isBlank()) {
            emptyList()
        } else {
            queryPart.split('&').mapNotNull { entry ->
                val key: String = entry.substringBefore('=')
                val value: String = entry.substringAfter('=', "")
                if (key.isNotBlank()) key to value else null
            }
        }
    return basePath to query
}
