package io.github.chinokou.maipanel.core.common.result

import java.time.Duration

/**
 * 请求失败的原因（docs/ARCHITECTURE.md §6.4）。
 *
 * 文字字段只携带服务端消息或本项目写的说明，不携带凭证、Cookie、请求体与响应体（docs/ARCHITECTURE.md R5）。
 */
public sealed interface ApiError {
    /** 失败请求的方法与路径模板，不含路径参数值、查询与请求体。 */
    public val request: RequestSummary

    /** 连接失败、域名解析失败、超时与 TLS 失败。 */
    public data class Network(
        override val request: RequestSummary,
        val failure: NetworkFailure,
    ) : ApiError

    /** 其他非 2xx 状态。 */
    public data class Http(
        override val request: RequestSummary,
        val status: Int,
        val message: String?,
    ) : ApiError

    /** 422 字段错误。 */
    public data class Validation(
        override val request: RequestSummary,
        val fieldErrors: List<FieldError>,
        val message: String?,
    ) : ApiError

    /** 响应信封给出失败标志。 */
    public data class Business(
        override val request: RequestSummary,
        val message: String?,
    ) : ApiError

    /** 401，同时经鉴权事件通道发出（docs/ARCHITECTURE.md R7）。 */
    public data class Unauthorized(
        override val request: RequestSummary,
    ) : ApiError

    /** 429；响应没有 `Retry-After` 时为 null。 */
    public data class RateLimited(
        override val request: RequestSummary,
        val retryAfter: Duration?,
    ) : ApiError

    /** 响应解析失败或形态不符；[reason] 只写字段路径与简短原因。 */
    public data class Contract(
        override val request: RequestSummary,
        val reason: String,
    ) : ApiError
}

/**
 * 鉴权请求明确拒绝凭证的失败：401、业务失败或 400/403/422。
 *
 * 只供 auth/check 与 auth/verify 这类凭证校验路径使用；其他 4xx（例如 404）表示接口或服务形态不匹配。
 */
public fun ApiError.isCredentialRejection(): Boolean =
    this is ApiError.Unauthorized ||
        this is ApiError.Business ||
        (this is ApiError.Http && status in CREDENTIAL_REJECTION_STATUSES)

private val CREDENTIAL_REJECTION_STATUSES: Set<Int> = setOf(400, 403, 422)

/** FastAPI `loc` 的各段，数字段按十进制文字保存。 */
public data class FieldError(
    val location: List<String>,
    val message: String,
    val type: String?,
)

/** 网络失败的分类。 */
public enum class NetworkFailure {
    /** 连接或读取超时。 */
    Timeout,

    /** 域名解析失败。 */
    Dns,

    /** 无法连接。 */
    Unreachable,

    /** 系统不信任该证书，或与实例档案记录的指纹不符。 */
    UntrustedCertificate,

    /** 证书以外的握手失败。 */
    TlsHandshake,
}

/** 请求摘要：只有方法与路径模板（docs/ARCHITECTURE.md §9.1 第 3 条）。 */
public data class RequestSummary(
    val method: String,
    val pathTemplate: String,
)
