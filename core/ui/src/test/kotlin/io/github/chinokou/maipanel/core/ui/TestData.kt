package io.github.chinokou.maipanel.core.ui

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import java.time.Duration

/** 测试用的请求摘要：只含方法与路径模板。 */
internal val sampleRequest: RequestSummary = RequestSummary(method = "GET", pathTemplate = "/api/webui/health")

/** 测试用的网络错误。 */
internal val networkError: ApiError =
    ApiError.Network(request = sampleRequest, failure = NetworkFailure.Timeout)

/** 测试用的限流错误。 */
internal fun rateLimitedError(retryAfter: Duration?): ApiError = ApiError.RateLimited(request = sampleRequest, retryAfter = retryAfter)

/** 测试用的契约错误。 */
internal val contractError: ApiError = ApiError.Contract(request = sampleRequest, reason = "缺少字段 data")

/** 测试用的校验错误。 */
internal val validationError: ApiError =
    ApiError.Validation(
        request = sampleRequest,
        fieldErrors =
            listOf(
                FieldError(location = listOf("mode"), message = "必填", type = "missing"),
                FieldError(location = emptyList(), message = "整体无效", type = null),
            ),
        message = null,
    )

/** 测试用的业务错误。 */
internal val businessError: ApiError = ApiError.Business(request = sampleRequest, message = "服务端拒绝了这次操作")
