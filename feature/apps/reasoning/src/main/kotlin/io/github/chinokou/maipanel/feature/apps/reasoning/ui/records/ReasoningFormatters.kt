package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedStructuredPrompt
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RECORD_LIST_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
private val SHORT_RECORD_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val STAGE_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val HMS_REGEX: Regex = Regex("(\\d{2}:\\d{2}:\\d{2})")
private val HM_REGEX: Regex = Regex("(\\d{2}:\\d{2})")

internal fun formatReasoningDuration(durationMs: Double): String = MaiFormatters.formatDurationMs(durationMs)

/** 从 ISO-8601 或其他时间戳字符串精确提取 `HH:mm:ss`（忽略缺失或 1970 占位时间）。 */
internal fun formatContextItemTimestamp(raw: String): String {
    val clean: String = raw.trim()
    if (clean.isEmpty() || clean.startsWith("1970-01-01")) return ""
    return HMS_REGEX.find(clean)?.groupValues?.getOrNull(1)
        ?: HM_REGEX.find(clean)?.groupValues?.getOrNull(1)
        ?: ""
}

/** 紧凑格式化 Token 计数（千以 `k` 表示，百万以 `M` 表示）。 */
internal fun formatCompactTokens(tokens: Int): String = MaiFormatters.formatCompactTokens(tokens)

/** 提取带提供商前缀的模型短名。 */
internal fun formatShortModelName(raw: String): String = MaiFormatters.formatShortModelName(raw)

/** 将请求或尝试状态值归并为简短中文状态词。 */
internal fun formatLlmStatusLabel(raw: String): String =
    when (raw.trim().lowercase(Locale.ROOT)) {
        "ok", "success", "succeeded" -> "请求成功"
        "succeeded_after_retry" -> "重试后成功"
        "error", "failed", "failure" -> "本次失败"
        "final_failed" -> "最终失败"
        "timeout" -> "超时"
        "retry", "retrying" -> "等待重试"
        "switching_model" -> "切换模型"
        "" -> "状态未知"
        else -> raw.trim()
    }

/** 按输出 Token 数与耗时计算每秒输出速度（过滤过短样本与缺失值）。 */
internal fun formatTokensPerSecond(
    completionTokens: Int?,
    durationMs: Double?,
): String? = MaiFormatters.formatTokensPerSecond(completionTokens = completionTokens, durationMs = durationMs)

/** 按缓存命中与未命中数量计算命中比例与百分比文案。 */
internal fun formatCacheHitPercent(
    hit: Int?,
    miss: Int?,
): Pair<Float, String>? = MaiFormatters.formatCacheHitPercent(hit = hit, miss = miss)

internal fun formatRecordListTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return Instant
        .ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(RECORD_LIST_TIME_FMT)
}

internal fun formatShortRecordTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return Instant
        .ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(SHORT_RECORD_TIME_FMT)
}

internal fun formatStageTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return Instant
        .ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(STAGE_TIME_FMT)
}

/** 统一详情页顶栏展示时间：优先取服务端结构化时间戳以与上下文卡片同源。 */
internal fun resolveDetailHeaderTime(
    parsedPrompt: ParsedStructuredPrompt?,
    fallbackTimestampMillis: Long,
): String {
    val fromCreated: String = parsedPrompt?.createdAt?.let(::formatContextItemTimestamp).orEmpty()
    if (fromCreated.isNotEmpty()) return fromCreated
    val fromOutput: String =
        parsedPrompt
            ?.outputItems
            ?.asReversed()
            ?.firstNotNullOfOrNull { item -> formatContextItemTimestamp(item.timestamp).takeIf(String::isNotEmpty) }
            .orEmpty()
    if (fromOutput.isNotEmpty()) return fromOutput
    val fromRequest: String =
        parsedPrompt
            ?.requestItems
            ?.asReversed()
            ?.firstNotNullOfOrNull { item -> formatContextItemTimestamp(item.timestamp).takeIf(String::isNotEmpty) }
            .orEmpty()
    if (fromRequest.isNotEmpty()) return fromRequest
    return formatShortRecordTime(fallbackTimestampMillis)
}
