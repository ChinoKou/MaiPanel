package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.contract.RequestTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 普通请求的整体时限（docs/ARCHITECTURE.md §6.4 第 5 条）。 */
internal val DEFAULT_REQUEST_TIMEOUT: Duration = 30.seconds

/** 连接超时。 */
internal val CONNECT_TIMEOUT: Duration = 10.seconds

/** 端点时限的上限；覆盖服务端最长等待（向量重建与图片重建的 600 秒）并留出余量。 */
internal val ENDPOINT_TIMEOUT_MAX: Duration = 620.seconds

/** 读取超时取端点上限；单次调用的实际时限由 [DEFAULT_REQUEST_TIMEOUT] 或注解收紧。 */
internal val READ_TIMEOUT: Duration = ENDPOINT_TIMEOUT_MAX

/**
 * 证书探测的 socket 读取超时。
 *
 * 证书探测只做一次 TLS 握手，与普通请求的读取超时无关；单独取值，避免端点时限放宽时顺带拉长探测等待。
 */
internal val CERTIFICATE_PROBE_TIMEOUT: Duration = 20.seconds

/** 写入超时。 */
internal val WRITE_TIMEOUT: Duration = 30.seconds

/**
 * 读取一个 Api 方法的整体时限秒数：有 [RequestTimeout] 时取声明值，否则取普通请求时限。
 *
 * 没有注解、注解值非正或重复声明时按普通请求处理；重复声明属于契约缺陷，取第一个。
 */
internal fun requestTimeoutSeconds(annotations: Array<out Annotation>): Long =
    annotations
        .filterIsInstance<RequestTimeout>()
        .firstOrNull()
        ?.seconds
        ?.takeIf { seconds -> seconds > 0 }
        ?: DEFAULT_REQUEST_TIMEOUT.inWholeSeconds

/** 端点声明的注解值；没有注解或值非正时为 null。 */
internal fun declaredRequestTimeoutSeconds(annotations: Array<out Annotation>): Long? =
    annotations
        .filterIsInstance<RequestTimeout>()
        .firstOrNull()
        ?.seconds
        ?.takeIf { seconds -> seconds > 0 }
