package io.github.chinokou.maipanel.core.network.pipeline

import okhttp3.Headers
import java.time.Duration
import java.time.Instant

/**
 * 解析 `Retry-After` 响应头（RFC 9110 §10.2.3）。
 *
 * 先按 `delay-seconds` 解析纯数字；失败后用 OkHttp 的 HTTP-date 解析（三种格式都接受）。
 * 头缺失或无法解析时返回 null；解析结果早于 [now] 时取零。
 */
internal fun parseRetryAfter(
    headers: Headers,
    now: Instant,
): Duration? {
    val raw: String = headers["Retry-After"]?.trim() ?: return null
    val seconds: Long? =
        raw
            .takeIf { value -> value.isNotEmpty() && value.all { character -> character in '0'..'9' } }
            ?.toLongOrNull()
    if (seconds != null) {
        return Duration.ofSeconds(seconds)
    }
    val retryAt: Instant = headers.getInstant("Retry-After") ?: return null
    val delay: Duration = Duration.between(now, retryAt)
    return if (delay.isNegative) Duration.ZERO else delay
}
