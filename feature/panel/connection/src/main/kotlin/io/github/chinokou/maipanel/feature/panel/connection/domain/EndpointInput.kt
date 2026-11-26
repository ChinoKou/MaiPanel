package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import java.net.IDN
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** 实例地址输入的字段错误。 */
internal enum class EndpointFieldError {
    /** 没有输入内容。 */
    Empty,

    /** 无法解析为地址。 */
    InvalidFormat,

    /** 协议不是 http 或 https。 */
    UnsupportedScheme,

    /** 带查询或片段。 */
    HasQueryOrFragment,

    /** 带用户信息。 */
    HasUserInfo,

    /** 端口不在 1 到 65535 之间。 */
    InvalidPort,

    /** 当前不支持 IPv6 字面地址。 */
    Ipv6Unsupported,
}

/** 实例地址的解析结果。 */
internal sealed interface EndpointParseResult {
    /** 解析成功。 */
    data class Parsed(
        val endpoint: ServerEndpoint,
    ) : EndpointParseResult

    /** 解析失败，携带字段错误。 */
    data class Invalid(
        val error: EndpointFieldError,
    ) : EndpointParseResult
}

/**
 * 实例地址的文本解析（docs/ARCHITECTURE.md §6.7）。
 *
 * 去掉首尾空白；没有协议时补 `http://`；协议只接受 http 与 https；端口缺省为 http 的 8001 与 https 的 443；
 * 路径去掉末尾 `/` 作为 basePath；国际化域名用 `IDN.toASCII` 转换；当前不支持 IPv6 字面地址。
 */
internal object EndpointInput {
    /** 解析 [text]。 */
    fun parse(text: String): EndpointParseResult {
        val trimmed: String = text.trim()
        if (trimmed.isEmpty()) {
            return EndpointParseResult.Invalid(EndpointFieldError.Empty)
        }
        val withScheme: String = if (trimmed.contains("://")) trimmed else "http://$trimmed"
        val uri: URI =
            try {
                URI(withScheme)
            } catch (_: URISyntaxException) {
                return EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
            }
        if (uri.rawQuery != null || uri.rawFragment != null) {
            return EndpointParseResult.Invalid(EndpointFieldError.HasQueryOrFragment)
        }
        if (uri.rawUserInfo != null) {
            return EndpointParseResult.Invalid(EndpointFieldError.HasUserInfo)
        }
        val scheme: Scheme =
            when (uri.scheme?.lowercase()) {
                HTTP_SCHEME -> Scheme.Http
                HTTPS_SCHEME -> Scheme.Https
                null -> return EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
                else -> return EndpointParseResult.Invalid(EndpointFieldError.UnsupportedScheme)
            }
        val authority: String =
            uri.rawAuthority
                ?: return EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
        val hostAndPort: HostAndPort =
            splitHostAndPort(authority)
                ?: return EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
        if (hostAndPort.host.startsWith("[") || hostAndPort.host.contains(':')) {
            return EndpointParseResult.Invalid(EndpointFieldError.Ipv6Unsupported)
        }
        val host: String =
            try {
                IDN.toASCII(hostAndPort.host)
            } catch (_: IllegalArgumentException) {
                return EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
            }
        val port: Int = hostAndPort.port ?: if (scheme == Scheme.Http) DEFAULT_HTTP_PORT else DEFAULT_HTTPS_PORT
        if (port !in PORT_RANGE) {
            return EndpointParseResult.Invalid(EndpointFieldError.InvalidPort)
        }
        val basePath: String = uri.rawPath.orEmpty().trimEnd('/')
        return try {
            EndpointParseResult.Parsed(ServerEndpoint(scheme = scheme, host = host, port = port, basePath = basePath))
        } catch (_: IllegalArgumentException) {
            EndpointParseResult.Invalid(EndpointFieldError.InvalidFormat)
        }
    }

    /** 拆分 authority 中的主机与端口；端口不是数字时返回 null。 */
    private fun splitHostAndPort(authority: String): HostAndPort? {
        val separator: Int = authority.lastIndexOf(':')
        if (separator < 0) {
            return if (authority.isEmpty()) null else HostAndPort(host = authority, port = null)
        }
        val portText: String = authority.substring(separator + 1)
        if (portText.isEmpty() || portText.any { character -> !character.isDigit() }) {
            return null
        }
        val host: String = authority.substring(0, separator)
        if (host.isEmpty()) {
            return null
        }
        return HostAndPort(host = host, port = portText.toIntOrNull())
    }

    private data class HostAndPort(
        val host: String,
        val port: Int?,
    )

    private const val HTTP_SCHEME: String = "http"
    private const val HTTPS_SCHEME: String = "https"
    private const val DEFAULT_HTTP_PORT: Int = 8001
    private const val DEFAULT_HTTPS_PORT: Int = 443
    private val PORT_RANGE: IntRange = 1..65535
}

/** 该主机是否为本机回环地址：`localhost` 或 `127.0.0.0/8`。 */
internal fun isLocalLoopbackHost(host: String): Boolean {
    val normalized: String = host.lowercase(Locale.ROOT).trimEnd('.')
    if (normalized == "localhost") return true
    val parts: List<String> = normalized.split('.')
    if (parts.isEmpty() || parts.size > 4 || parts.first() != "127") return false
    return parts.all { part ->
        val value: Int? = part.toIntOrNull()
        value != null && value in IPV4_OCTET_RANGE
    }
}

private val IPV4_OCTET_RANGE: IntRange = 0..255
