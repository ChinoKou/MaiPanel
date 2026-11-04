package io.github.chinokou.maipanel.feature.expert.domain

import java.util.Locale

/** 发出原始请求前的确认等级（docs/ARCHITECTURE.md §7.4 第 4 条）。 */
internal enum class RequestConfirmation {
    /** 直接发出。 */
    None,

    /** 执行前确认。 */
    Irreversible,

    /** 先解锁再要求输入完整路径确认。 */
    Destructive,
}

/**
 * 一次原始请求的执行计划。
 *
 * @param confirmation 确认等级。
 * @param confirmText 需要用户输入的确认文字；只有 [RequestConfirmation.Destructive] 用到。
 */
internal data class ExecutionPlan(
    val confirmation: RequestConfirmation,
    val confirmText: String?,
)

/** GET 与 HEAD 直接执行；DELETE 要求输入完整路径确认；其余方法执行前确认。 */
internal fun executionPlan(
    method: String,
    resolvedPath: ResolvedPath,
): ExecutionPlan =
    when (method.uppercase(Locale.ROOT)) {
        "GET", "HEAD" -> ExecutionPlan(confirmation = RequestConfirmation.None, confirmText = null)
        "DELETE" -> ExecutionPlan(confirmation = RequestConfirmation.Destructive, confirmText = resolvedPath.display)
        else -> ExecutionPlan(confirmation = RequestConfirmation.Irreversible, confirmText = null)
    }
