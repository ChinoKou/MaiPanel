package io.github.chinokou.maipanel.core.ui.state

import android.content.res.Resources
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.ui.R
import java.time.Duration

/** 状态容器为一条错误决定的显示内容（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
internal data class ErrorPresentation(
    val title: String,
    val message: String?,
    val retryable: Boolean,
)

/**
 * 把 `ApiError` 映射为界面文案。
 *
 * `Unauthorized` 的标题为空：会话进入 `NeedsLogin` 后由应用外壳切换页面，容器不显示错误。
 */
internal fun ApiError.presentation(resources: Resources): ErrorPresentation =
    when (this) {
        is ApiError.Network -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_network_title),
                message = resources.getString(R.string.mai_state_error_network_message),
                retryable = true,
            )
        }

        is ApiError.Http -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_http_title),
                message =
                    if (message.isNullOrBlank()) {
                        resources.getString(R.string.mai_state_error_http_status, status)
                    } else {
                        resources.getString(R.string.mai_state_error_http_status_message, status, message)
                    },
                retryable = false,
            )
        }

        is ApiError.Validation -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_validation_title),
                message = validationMessage(resources),
                retryable = false,
            )
        }

        is ApiError.Business -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_business_title),
                message = message,
                retryable = false,
            )
        }

        is ApiError.Unauthorized -> {
            ErrorPresentation(
                title = "",
                message = null,
                retryable = false,
            )
        }

        is ApiError.RateLimited -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_rate_limited_title),
                message = null,
                retryable = true,
            )
        }

        is ApiError.Contract -> {
            ErrorPresentation(
                title = resources.getString(R.string.mai_state_error_contract_title),
                message = "${request.method} ${request.pathTemplate}",
                retryable = false,
            )
        }
    }

/**
 * 失败原因的短标题，供状态胶囊这类空间有限的位置使用。
 *
 * 与 `MaiSubmitFeedback` 共用同一份映射；`Unauthorized` 没有标题，返回空串，由会话状态机接管页面切换。
 */
public fun ApiError.summaryTitle(resources: Resources): String = presentation(resources).title

/**
 * 失败原因的紧凑摘要，供卡片内联提示条使用。
 *
 * 与 `MaiSubmitFeedback` 共用同一份映射；存在详细说明时以 `·` 连接标题与说明，`Unauthorized` 返回空串。
 */
public fun ApiError.summaryText(resources: Resources): String {
    val info: ErrorPresentation = presentation(resources)
    val message: String? = info.message?.takeIf { text -> text.isNotBlank() && text != info.title }
    return when {
        info.title.isBlank() -> message.orEmpty()
        message != null -> "${info.title} · $message"
        else -> info.title
    }
}

/** 倒计时文案由界面语言决定，秒数向上取整。 */
internal fun countdownText(
    resources: Resources,
    duration: Duration,
): String {
    val totalSeconds: Long = (duration.toMillis() + 999L) / 1_000L
    val minutes: Long = totalSeconds / 60L
    val seconds: Long = totalSeconds % 60L
    return if (minutes > 0L) {
        resources.getString(R.string.mai_state_countdown_minutes, minutes, seconds)
    } else {
        resources.getString(R.string.mai_state_countdown_seconds, seconds)
    }
}

private fun ApiError.Validation.validationMessage(resources: Resources): String {
    val lines: List<String> =
        buildList {
            add(
                resources.getQuantityString(
                    R.plurals.mai_state_error_validation_count,
                    fieldErrors.size,
                    fieldErrors.size,
                ),
            )
            fieldErrors.forEach { fieldError ->
                val location: String = fieldError.location.joinToString(separator = ".")
                add(
                    if (location.isEmpty()) {
                        fieldError.message
                    } else {
                        resources.getString(R.string.mai_state_error_validation_item, location, fieldError.message)
                    },
                )
            }
        }
    return lines.joinToString(separator = "\n")
}
