package io.github.chinokou.maipanel.core.network.endpoint

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.network.pipeline.CERTIFICATE_PROBE_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.CONNECT_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import kotlinx.coroutines.withContext
import okhttp3.internal.tls.OkHostnameVerifier
import java.io.IOException
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.time.Instant
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * 一次 TLS 握手展示的证书（docs/ARCHITECTURE.md §6.7 第 3 条）。
 *
 * [sha256] 是叶证书 DER 的 SHA-256，与 [TrustPolicy.PinnedCertificate] 同一口径；构造与读取时复制数组，
 * 相等性按内容判定。[hostMatches] 是主机名校验的结果：固定指纹只替换证书链信任，OkHttp 在握手后仍校验
 * 主机名，为 false 的证书即使被确认也无法连接。
 */
public class PresentedCertificate(
    sha256: ByteArray,
    public val subject: String,
    public val issuer: String,
    public val notAfter: Instant,
    subjectAltNames: List<String>,
    public val hostMatches: Boolean,
) {
    private companion object {
        /** SHA-256 摘要的字节数。 */
        private const val SHA_256_BYTES: Int = 32
    }

    private val value: ByteArray = sha256.copyOf()

    private val names: List<String> = subjectAltNames.toList()

    init {
        require(sha256.size == SHA_256_BYTES) {
            "证书指纹必须是 SHA-256 摘要（$SHA_256_BYTES 字节）：实际 ${sha256.size} 字节"
        }
    }

    /** 指纹内容的副本。 */
    public val sha256: ByteArray
        get() = value.copyOf()

    /** 叶证书的 DNS 与 IP 名称。 */
    public val subjectAltNames: List<String>
        get() = names

    override fun equals(other: Any?): Boolean =
        other is PresentedCertificate &&
            value.contentEquals(other.value) &&
            subject == other.subject &&
            issuer == other.issuer &&
            notAfter == other.notAfter &&
            names == other.names &&
            hostMatches == other.hostMatches

    override fun hashCode(): Int {
        var result: Int = value.contentHashCode()
        result = 31 * result + subject.hashCode()
        result = 31 * result + issuer.hashCode()
        result = 31 * result + notAfter.hashCode()
        result = 31 * result + names.hashCode()
        result = 31 * result + hostMatches.hashCode()
        return result
    }

    override fun toString(): String =
        "PresentedCertificate(subject=$subject, issuer=$issuer, notAfter=$notAfter, " +
            "subjectAltNames=$names, hostMatches=$hostMatches, sha256=${certificateFingerprintText(value)})"
}

/**
 * 证书探测（docs/ARCHITECTURE.md §6.7 第 3 条）。
 *
 * 建立 TLS 连接、读取对端证书链后立即关闭，不发送任何 HTTP 请求与 Cookie；信任管理器接受任意证书，
 * 结果只用于展示，不建立会话。只用于 [Scheme.Https] 端点，传入明文端点属于编程错误。
 */
public class CertificateProbe(
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
) {
    /** 与 [endpoint] 完成一次 TLS 握手，返回对端叶证书的信息。 */
    public suspend fun fetch(endpoint: ServerEndpoint): ApiResult<PresentedCertificate> {
        require(endpoint.scheme == Scheme.Https) { "证书探测只用于 HTTPS 端点（docs/ARCHITECTURE.md §6.7）：$endpoint" }
        return withContext(dispatchers.io) {
            try {
                ApiResult.Success(read(endpoint))
            } catch (error: IOException) {
                logger.warn("证书探测失败：${endpoint.host}:${endpoint.port}", error)
                ApiResult.Failure(ApiError.Network(REQUEST_SUMMARY, mapNetworkFailure(error)))
            }
        }
    }

    private fun read(endpoint: ServerEndpoint): PresentedCertificate {
        val socket: SSLSocket = openSocket(endpoint)
        socket.use { ssl ->
            ssl.startHandshake()
            val leaf: X509Certificate =
                ssl.session.peerCertificates.firstOrNull() as? X509Certificate
                    ?: throw IllegalStateException("TLS 握手完成但没有对端证书")
            logger.debug("证书探测完成：${endpoint.host}:${endpoint.port}")
            return PresentedCertificate(
                sha256 = MessageDigest.getInstance("SHA-256").digest(leaf.encoded),
                subject = leaf.subjectX500Principal.name,
                issuer = leaf.issuerX500Principal.name,
                notAfter = leaf.notAfter.toInstant(),
                subjectAltNames = subjectAltNamesOf(leaf),
                hostMatches = OkHostnameVerifier.verify(endpoint.host, leaf),
            )
        }
    }

    /**
     * 建立到 [endpoint] 的 TLS 套接字。
     *
     * `SSLSocketFactory.createSocket()` 返回的套接字由工厂决定具体类型，这里按其声明的返回类型创建后
     * 再用 [SSLSocket.connect] 连接，以使用请求管线的连接与读取超时。
     */
    private fun openSocket(endpoint: ServerEndpoint): SSLSocket {
        val trustManager: X509TrustManager = AcceptAllCertificatesTrustManager()
        val sslContext: SSLContext = SSLContext.getInstance(TLS_PROTOCOL)
        sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        val socket: SSLSocket =
            sslContext.socketFactory.createSocket() as? SSLSocket
                ?: throw IllegalStateException("TLS 套接字工厂没有返回 SSLSocket")
        socket.soTimeout = CERTIFICATE_PROBE_TIMEOUT.inWholeMilliseconds.toInt()
        socket.connect(
            InetSocketAddress(endpoint.host, endpoint.port),
            CONNECT_TIMEOUT.inWholeMilliseconds.toInt(),
        )
        return socket
    }

    private fun subjectAltNamesOf(leaf: X509Certificate): List<String> {
        val entries: Collection<List<*>> = leaf.subjectAlternativeNames ?: return emptyList()
        return entries.mapNotNull { entry -> nameOf(entry) }
    }

    private fun nameOf(entry: List<*>): String? {
        val type: Int = entry.getOrNull(0) as? Int ?: return null
        if (type != SAN_DNS_NAME && type != SAN_IP_ADDRESS) {
            return null
        }
        return entry.getOrNull(1) as? String
    }
}

private val REQUEST_SUMMARY: RequestSummary = RequestSummary(method = "TLS", pathTemplate = "")

private const val TLS_PROTOCOL: String = "TLS"

/** `subjectAlternativeNames` 的类型编号（RFC 5280 §4.2.1.6）。 */
private const val SAN_DNS_NAME: Int = 2
private const val SAN_IP_ADDRESS: Int = 7

/** 只用于展示的信任管理器：接受任意证书，主机名校验由调用方单独执行。 */
private class AcceptAllCertificatesTrustManager : X509TrustManager {
    override fun checkClientTrusted(
        chain: Array<out X509Certificate>,
        authType: String,
    ): Unit = throw CertificateException("证书探测不校验客户端证书")

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>,
        authType: String,
    ): Unit = Unit

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
