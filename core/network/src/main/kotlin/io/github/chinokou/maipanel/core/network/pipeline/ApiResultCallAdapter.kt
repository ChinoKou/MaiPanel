package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRequestEvent
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.ValidEnvelope
import io.github.chinokou.maipanel.core.contract.error.ParsedError
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
import io.github.chinokou.maipanel.core.network.diagnostics.RequestDiagnostics
import kotlinx.serialization.SerializationException
import okhttp3.Request
import okio.Timeout
import retrofit2.Call
import retrofit2.CallAdapter
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.HTTP
import retrofit2.http.OPTIONS
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import java.io.IOException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/**
 * 把 Api 方法的返回值归一为 [ApiResult]（docs/ARCHITECTURE.md §6.4）。
 *
 * Retrofit 为挂起函数构造的是 `Call<ApiResult<T>>`，因此工厂判断 `Call` 的类型参数是否为 `ApiResult`，
 * 并让转换器解码 `T` 本身。HTTP 失败与网络失败都转成 `Response.success(ApiResult.Failure(...))`，
 * 挂起函数不会抛出异常；信封与 DTO 不匹配、同源检查失败等编程错误原样抛出，OkHttp 异步路径包装过的
 * 编程错误从原因链取出后交给挂起调用。
 */
internal class ApiResultCallAdapterFactory(
    private val logger: Logger,
    private val clock: Clock,
    private val diagnostics: RequestDiagnostics = RequestDiagnostics(),
    private val instanceCode: String = "unassigned",
) : CallAdapter.Factory() {
    override fun get(
        returnType: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): CallAdapter<*, *>? {
        if (getRawType(returnType) != Call::class.java) {
            return null
        }
        if (returnType !is ParameterizedType) {
            return null
        }
        val resultType: Type = getParameterUpperBound(0, returnType)
        if (getRawType(resultType) != ApiResult::class.java) {
            return null
        }
        if (resultType !is ParameterizedType) {
            return null
        }
        val valueType: Type = getParameterUpperBound(0, resultType)
        val envelope: ResponseEnvelope =
            annotations.filterIsInstance<ResponseEnvelope>().firstOrNull()
                ?: throw IllegalStateException("Api 方法缺少 @ResponseEnvelope 注解")
        return ApiResultCallAdapter<Any>(
            valueType = valueType,
            envelopeKind = envelope.kind,
            summary = requestSummary(annotations),
            logger = logger,
            clock = clock,
            diagnostics = diagnostics,
            instanceCode = instanceCode,
        )
    }
}

private class ApiResultCallAdapter<T : Any>(
    private val valueType: Type,
    private val envelopeKind: EnvelopeKind,
    private val summary: RequestSummary,
    private val logger: Logger,
    private val clock: Clock,
    private val diagnostics: RequestDiagnostics,
    private val instanceCode: String,
) : CallAdapter<T, Call<ApiResult<T>>> {
    override fun responseType(): Type = valueType

    override fun adapt(call: Call<T>): Call<ApiResult<T>> =
        ApiResultCall(call, envelopeKind, summary, logger, clock, diagnostics, instanceCode)
}

private class ApiResultCall<T : Any>(
    private val delegate: Call<T>,
    private val envelopeKind: EnvelopeKind,
    private val summary: RequestSummary,
    private val logger: Logger,
    private val clock: Clock,
    private val diagnostics: RequestDiagnostics,
    private val instanceCode: String,
) : Call<ApiResult<T>> {
    override fun request(): Request = delegate.request()

    override fun execute(): Response<ApiResult<T>> {
        val startedAt: Long = System.nanoTime()
        val token: Long? = diagnostics.token()
        return try {
            val response: Response<T> = delegate.execute()
            val result: ApiResult<T> = normalize(response)
            log(response.code(), startedAt)
            record(token, startedAt, result.category())
            Response.success(result)
        } catch (error: IOException) {
            val programmingError: IllegalStateException? = error.wrappedProgrammingError()
            logUnknownStatus(startedAt)
            record(
                token,
                startedAt,
                when {
                    programmingError != null -> "programming-error"
                    delegate.isCanceled -> "cancelled"
                    else -> "network-failure"
                },
            )
            if (programmingError != null) {
                throw programmingError
            }
            Response.success(ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error))))
        } catch (error: SerializationException) {
            logUnknownStatus(startedAt)
            record(token, startedAt, "contract-failure")
            Response.success(ApiResult.Failure(ApiError.Contract(summary, decodeFailureReason(error))))
        }
    }

    override fun enqueue(callback: Callback<ApiResult<T>>) {
        val startedAt: Long = System.nanoTime()
        val token: Long? = diagnostics.token()
        delegate.enqueue(
            object : Callback<T> {
                override fun onResponse(
                    call: Call<T>,
                    response: Response<T>,
                ) {
                    val result: ApiResult<T> =
                        try {
                            normalize(response)
                        } catch (error: SerializationException) {
                            ApiResult.Failure(ApiError.Contract(summary, decodeFailureReason(error)))
                        } catch (error: RuntimeException) {
                            logUnknownStatus(startedAt)
                            record(token, startedAt, "programming-error")
                            callback.onFailure(this@ApiResultCall, error)
                            return
                        }
                    log(response.code(), startedAt)
                    record(token, startedAt, result.category())
                    callback.onResponse(this@ApiResultCall, Response.success(result))
                }

                override fun onFailure(
                    call: Call<T>,
                    error: Throwable,
                ) {
                    val programmingError: IllegalStateException? = error.wrappedProgrammingError()
                    if (programmingError != null) {
                        logUnknownStatus(startedAt)
                        record(token, startedAt, "programming-error")
                        callback.onFailure(this@ApiResultCall, programmingError)
                        return
                    }
                    val result: ApiResult<T> =
                        when (error) {
                            is IOException -> {
                                ApiResult.Failure(ApiError.Network(summary, mapNetworkFailure(error)))
                            }

                            is SerializationException -> {
                                ApiResult.Failure(ApiError.Contract(summary, decodeFailureReason(error)))
                            }

                            else -> {
                                logUnknownStatus(startedAt)
                                record(token, startedAt, "programming-error")
                                callback.onFailure(this@ApiResultCall, error)
                                return
                            }
                        }
                    logUnknownStatus(startedAt)
                    record(token, startedAt, if (delegate.isCanceled) "cancelled" else result.category())
                    callback.onResponse(this@ApiResultCall, Response.success(result))
                }
            },
        )
    }

    override fun isExecuted(): Boolean = delegate.isExecuted()

    override fun cancel() {
        delegate.cancel()
    }

    override fun isCanceled(): Boolean = delegate.isCanceled()

    override fun clone(): Call<ApiResult<T>> =
        ApiResultCall(delegate.clone(), envelopeKind, summary, logger, clock, diagnostics, instanceCode)

    override fun timeout(): Timeout = delegate.timeout()

    private fun normalize(response: Response<T>): ApiResult<T> {
        if (!response.isSuccessful) {
            return ApiResult.Failure(errorFor(response))
        }
        val body: T = response.body() ?: return ApiResult.Failure(ApiError.Contract(summary, "响应体为空"))
        return when (envelopeKind) {
            EnvelopeKind.None -> {
                ApiResult.Success(body)
            }

            EnvelopeKind.Success -> {
                val envelope: SuccessEnvelope =
                    body as? SuccessEnvelope
                        ?: throw IllegalStateException(
                            "@ResponseEnvelope(Success) 的响应 DTO 未实现 SuccessEnvelope：" +
                                "${summary.method} ${summary.pathTemplate}",
                        )
                if (envelope.success) {
                    ApiResult.Success(body)
                } else {
                    ApiResult.Failure(ApiError.Business(summary, envelope.message))
                }
            }

            EnvelopeKind.Valid -> {
                val envelope: ValidEnvelope =
                    body as? ValidEnvelope
                        ?: throw IllegalStateException(
                            "@ResponseEnvelope(Valid) 的响应 DTO 未实现 ValidEnvelope：" +
                                "${summary.method} ${summary.pathTemplate}",
                        )
                if (envelope.valid) {
                    ApiResult.Success(body)
                } else {
                    ApiResult.Failure(ApiError.Business(summary, envelope.message))
                }
            }
        }
    }

    private fun errorFor(response: Response<T>): ApiError {
        val text: String? = errorBodyText(response)
        return when (response.code()) {
            401 -> {
                ApiError.Unauthorized(summary)
            }

            429 -> {
                ApiError.RateLimited(summary, parseRetryAfter(response.headers(), clock.now()))
            }

            422 -> {
                val parsed: ParsedError = text?.let(::parseErrorBody) ?: ParsedError(null, emptyList())
                ApiError.Validation(summary, parsed.fieldErrors, parsed.message)
            }

            else -> {
                ApiError.Http(summary, response.code(), text?.let(::parseErrorBody)?.message)
            }
        }
    }

    private fun errorBodyText(response: Response<T>): String? =
        try {
            response.errorBody()?.string()
        } catch (_: IOException) {
            null
        }

    /** 只保留字段路径与字符位置；原始响应体在 kotlinx.serialization 的消息里跟在 `JSON input:` 之后。 */
    private fun decodeFailureReason(error: SerializationException): String {
        val reason: String =
            error.message
                .orEmpty()
                .substringBefore(JSON_INPUT_MARKER)
                .trim()
        return reason.ifEmpty { "响应体解码失败" }
    }

    private fun log(
        status: Int,
        startedAt: Long,
    ) {
        logger.info("${summary.method} ${summary.pathTemplate} $status ${elapsedMillis(startedAt)}ms")
    }

    private fun logUnknownStatus(startedAt: Long) {
        logger.info("${summary.method} ${summary.pathTemplate} - ${elapsedMillis(startedAt)}ms")
    }

    private fun record(
        token: Long?,
        startedAt: Long,
        category: String,
    ) {
        if (token == null) return
        diagnostics.record(
            token,
            BenchmarkRequestEvent(
                method = summary.method,
                pathTemplate = summary.pathTemplate,
                startNanos = startedAt,
                endNanos = System.nanoTime(),
                resultCategory = category,
                instanceCode = instanceCode,
            ),
        )
    }
}

private fun ApiResult<*>.category(): String =
    when (this) {
        is ApiResult.Success -> {
            "success"
        }

        is ApiResult.Failure -> {
            when (error) {
                is ApiError.Network -> "network-failure"
                is ApiError.Http -> "http-failure"
                is ApiError.Validation -> "validation-failure"
                is ApiError.Business -> "business-failure"
                is ApiError.Unauthorized -> "unauthorized"
                is ApiError.RateLimited -> "rate-limited"
                is ApiError.Contract -> "contract-failure"
            }
        }
    }

private const val JSON_INPUT_MARKER: String = "JSON input:"

private const val MAX_CAUSE_DEPTH: Int = 32

/**
 * 沿原因链取出被包装的编程错误。
 *
 * OkHttp 的异步路径把拦截器抛出的非 `IOException` 包装成 `IOException("canceled due to ...")`，
 * 并把原异常设为原因；编程错误必须原样交给挂起调用，不能映射成网络失败（docs/ARCHITECTURE.md R11）。
 */
private fun Throwable.wrappedProgrammingError(): IllegalStateException? {
    var current: Throwable? = this
    var depth: Int = 0
    while (current != null && depth < MAX_CAUSE_DEPTH) {
        if (current is IllegalStateException) {
            return current
        }
        current = current.cause
        depth += 1
    }
    return null
}

private fun elapsedMillis(startedAt: Long): Long = (System.nanoTime() - startedAt) / 1_000_000L

/** 从方法注解生成请求摘要：GET 等方法取注解名与路径，`HTTP` 取方法名与路径。 */
internal fun requestSummary(annotations: Array<out Annotation>): RequestSummary {
    for (annotation in annotations) {
        when (annotation) {
            is GET -> return RequestSummary("GET", annotation.value)
            is HEAD -> return RequestSummary("HEAD", annotation.value)
            is POST -> return RequestSummary("POST", annotation.value)
            is PUT -> return RequestSummary("PUT", annotation.value)
            is PATCH -> return RequestSummary("PATCH", annotation.value)
            is DELETE -> return RequestSummary("DELETE", annotation.value)
            is OPTIONS -> return RequestSummary("OPTIONS", annotation.value)
            is HTTP -> return RequestSummary(annotation.method, annotation.path)
        }
    }
    throw IllegalStateException("Api 方法缺少 HTTP 注解")
}
