package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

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

internal fun formatReasoningDuration(durationMs: Double): String =
    if (durationMs < 1_000.0) {
        "${durationMs.toInt()} ms"
    } else {
        String.format(Locale.US, "%.2f s", durationMs / 1_000.0)
    }

/** 从 ISO-8601 或其他时间戳字符串精确提取 `HH:mm:ss`（忽略缺失或 1970 占位时间）。 */
internal fun formatContextItemTimestamp(raw: String): String {
    val clean: String = raw.trim()
    if (clean.isEmpty() || clean.startsWith("1970-01-01")) return ""
    return HMS_REGEX.find(clean)?.groupValues?.getOrNull(1)
        ?: HM_REGEX.find(clean)?.groupValues?.getOrNull(1)
        ?: ""
}

/** 紧凑格式化 Token 计数（千以 `k` 表示，百万以 `M` 表示）。 */
internal fun formatCompactTokens(tokens: Int): String {
    val safe: Int = tokens.coerceAtLeast(0)
    return when {
        safe < 1_000 -> safe.toString()
        safe < 1_000_000 -> String.format(Locale.US, "%.1fk", safe / 1_000.0)
        else -> String.format(Locale.US, "%.2fM", safe / 1_000_000.0)
    }
}

/** 提取带提供商前缀的模型短名。 */
internal fun formatShortModelName(raw: String): String {
    val clean: String = raw.trim()
    if (clean.isEmpty()) return ""
    return if (clean.contains('/')) clean.substringAfterLast('/').ifBlank { clean } else clean
}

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
): String? {
    if (completionTokens == null || completionTokens <= 0) return null
    if (durationMs == null || durationMs < 100.0) return null
    val rate: Double = completionTokens.toDouble() / (durationMs / 1_000.0)
    if (!rate.isFinite() || rate <= 0.0) return null
    return if (rate >= 100.0) {
        "${rate.toInt()} t/s"
    } else {
        String.format(Locale.US, "%.1f t/s", rate)
    }
}

/** 按缓存命中与未命中数量计算命中比例与百分比文案。 */
internal fun formatCacheHitPercent(
    hit: Int?,
    miss: Int?,
): Pair<Float, String>? {
    if (hit == null && miss == null) return null
    val safeHit: Int = (hit ?: 0).coerceAtLeast(0)
    val safeMiss: Int = (miss ?: 0).coerceAtLeast(0)
    val total: Int = safeHit + safeMiss
    if (total <= 0) return null
    val ratio: Float = (safeHit.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
    return ratio to String.format(Locale.US, "%.1f%%", ratio * 100f)
}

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
