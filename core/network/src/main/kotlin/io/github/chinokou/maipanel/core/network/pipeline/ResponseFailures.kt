package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.error.ParsedError
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
import kotlinx.serialization.SerializationException
import okhttp3.Headers
import java.time.Instant

/**
 * HTTP 失败状态到 [ApiError] 的归一（docs/ARCHITECTURE.md §6.4）。
 *
 * Api 方法、流式读取与传输通道共用这一份映射：401、429 与 422 的分支保持服务端给定的信息，
 * 其余非 2xx 记为 [ApiError.Http]。
 */
internal fun httpErrorFor(
    code: Int,
    errorBodyText: String?,
    headers: Headers,
    now: Instant,
    summary: RequestSummary,
): ApiError =
    when (code) {
        HTTP_UNAUTHORIZED -> {
            ApiError.Unauthorized(summary)
        }

        HTTP_RATE_LIMITED -> {
            ApiError.RateLimited(summary, parseRetryAfter(headers, now))
        }

        HTTP_UNPROCESSABLE_ENTITY -> {
            val parsed: ParsedError = errorBodyText?.let(::parseErrorBody) ?: ParsedError(null, emptyList())
            ApiError.Validation(summary, parsed.fieldErrors, parsed.message)
        }

        else -> {
            ApiError.Http(summary, code, errorBodyText?.let(::parseErrorBody)?.message)
        }
    }

/** 只保留字段路径与字符位置；原始响应体在 kotlinx.serialization 的消息里跟在 `JSON input:` 之后。 */
internal fun decodeFailureReason(error: SerializationException): String {
    val reason: String =
        error.message
            .orEmpty()
            .substringBefore(JSON_INPUT_MARKER)
            .trim()
    return reason.ifEmpty { "响应体解码失败" }
}

private const val JSON_INPUT_MARKER: String = "JSON input:"

private const val HTTP_UNAUTHORIZED: Int = 401
private const val HTTP_RATE_LIMITED: Int = 429
private const val HTTP_UNPROCESSABLE_ENTITY: Int = 422
