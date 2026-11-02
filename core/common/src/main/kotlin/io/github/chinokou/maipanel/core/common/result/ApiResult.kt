package io.github.chinokou.maipanel.core.common.result

/**
 * 请求结果：成功分支携带值，失败分支携带 [ApiError]（docs/ARCHITECTURE.md §6.4）。
 *
 * 不提供把失败换成默认值的函数，失败只能由调用方显式处理（docs/ARCHITECTURE.md R6）。
 */
public sealed interface ApiResult<out T> {
    /** 请求成功，携带响应值。 */
    public data class Success<out T>(
        val value: T,
    ) : ApiResult<T>

    /** 请求失败，携带建模后的错误。 */
    public data class Failure(
        val error: ApiError,
    ) : ApiResult<Nothing>
}

/** 只变换成功分支，失败分支原样返回。 */
public inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> =
    when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(value))
        is ApiResult.Failure -> this
    }

/** 成功时继续一次可能失败的计算，失败分支原样返回。 */
public inline fun <T, R> ApiResult<T>.flatMap(transform: (T) -> ApiResult<R>): ApiResult<R> =
    when (this) {
        is ApiResult.Success -> transform(value)
        is ApiResult.Failure -> this
    }

/** 按分支取值。 */
public inline fun <T, R> ApiResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (ApiError) -> R,
): R =
    when (this) {
        is ApiResult.Success -> onSuccess(value)
        is ApiResult.Failure -> onFailure(error)
    }

/** 只在成功分支执行动作，返回接收者本身。 */
public inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) {
        action(value)
    }
    return this
}

/** 只在失败分支执行动作，返回接收者本身。 */
public inline fun <T> ApiResult<T>.onFailure(action: (ApiError) -> Unit): ApiResult<T> {
    if (this is ApiResult.Failure) {
        action(error)
    }
    return this
}
