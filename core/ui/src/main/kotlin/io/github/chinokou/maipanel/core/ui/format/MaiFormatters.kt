package io.github.chinokou.maipanel.core.ui.format

import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import java.util.Locale

/**
 * 面板与各应用模块共用的轻量数值与文本格式化工具。
 */
public object MaiFormatters {
    /** 将字节数格式化为可读容量（B / KB / MB / GB）。 */
    public fun formatByteSize(bytes: Long): String {
        val safe: Long = bytes.coerceAtLeast(0L)
        return when {
            safe < BYTE_UNIT -> {
                "$safe B"
            }

            safe < BYTE_UNIT * BYTE_UNIT -> {
                String.format(Locale.US, "%.1f KB", safe.toDouble() / BYTE_UNIT)
            }

            safe < BYTE_UNIT * BYTE_UNIT * BYTE_UNIT -> {
                String.format(Locale.US, "%.1f MB", safe.toDouble() / (BYTE_UNIT * BYTE_UNIT))
            }

            else -> {
                String.format(Locale.US, "%.2f GB", safe.toDouble() / (BYTE_UNIT * BYTE_UNIT * BYTE_UNIT))
            }
        }
    }

    /** 紧凑格式化整数计数（千以 `k` 表示，百万以 `M` 表示）。 */
    public fun formatCompactCount(value: Long): String {
        val safe: Long = value.coerceAtLeast(0L)
        return when {
            safe < 1_000L -> safe.toString()
            safe < 1_000_000L -> String.format(Locale.US, "%.1fk", safe / 1_000.0)
            else -> String.format(Locale.US, "%.2fM", safe / 1_000_000.0)
        }
    }

    /** 紧凑格式化 Token 计数。 */
    public fun formatCompactTokens(tokens: Int): String = formatCompactCount(tokens.coerceAtLeast(0).toLong())

    /** 格式化毫秒耗时：小于 1 秒显示整数 `ms`，大于等于 1 秒显示两位小数 `s`。 */
    public fun formatDurationMs(durationMs: Double): String {
        val safe: Double = if (durationMs.isFinite()) durationMs.coerceAtLeast(0.0) else 0.0
        return if (safe < 1_000.0) {
            "${safe.toInt()} ms"
        } else {
            String.format(Locale.US, "%.2f s", safe / 1_000.0)
        }
    }

    /** 提取带提供商前缀的模型短名（例如 `openai/gpt-4o` -> `gpt-4o`）。 */
    public fun formatShortModelName(raw: String): String {
        val clean: String = raw.trim()
        if (clean.isEmpty()) return ""
        return if (clean.contains('/')) clean.substringAfterLast('/').ifBlank { clean } else clean
    }

    /** 按输出 Token 数与耗时计算每秒输出速度；样本不足或耗时过短时返回 null。 */
    public fun formatTokensPerSecond(
        completionTokens: Int?,
        durationMs: Double?,
    ): String? {
        if (completionTokens == null || completionTokens <= 0) return null
        if (durationMs == null || !durationMs.isFinite() || durationMs < MIN_SPEED_DURATION_MS) return null
        val rate: Double = completionTokens.toDouble() / (durationMs / 1_000.0)
        if (!rate.isFinite() || rate <= 0.0) return null
        return if (rate >= 100.0) {
            "${rate.toInt()} t/s"
        } else {
            String.format(Locale.US, "%.1f t/s", rate)
        }
    }

    /** 按缓存命中与未命中数量计算命中比例（0..1）与百分比文案。 */
    public fun formatCacheHitPercent(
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

    /** 按统一阈值映射缓存命中率的语义状态（>= 60% 成功，>= 30% 警告，其余危险）。 */
    public fun cacheHitStatus(ratio: Float): MaiStatus =
        when {
            ratio >= CACHE_HIT_SUCCESS_THRESHOLD -> MaiStatus.Success
            ratio >= CACHE_HIT_WARNING_THRESHOLD -> MaiStatus.Warning
            else -> MaiStatus.Danger
        }

    private const val BYTE_UNIT: Long = 1024L
    private const val MIN_SPEED_DURATION_MS: Double = 100.0
    private const val CACHE_HIT_SUCCESS_THRESHOLD: Float = 0.6f
    private const val CACHE_HIT_WARNING_THRESHOLD: Float = 0.3f
}
