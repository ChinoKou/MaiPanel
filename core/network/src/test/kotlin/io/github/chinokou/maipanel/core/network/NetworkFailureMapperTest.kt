package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.test.assertEquals

/** 网络失败映射的用例（docs/ARCHITECTURE.md §6.4、计划 3.7 的映射表）。 */
class NetworkFailureMapperTest {
    @Test
    fun certificateFailureNestedInCause() {
        val error = ConnectException("连接失败")
        error.initCause(SSLHandshakeException("证书不受信任").apply { initCause(CertificateException("证书无效")) })

        assertEquals(NetworkFailure.UntrustedCertificate, mapNetworkFailure(error))
    }

    @Test
    fun certificateFailureHiddenInSuppressed() {
        val error = ConnectException("多地址连接失败")
        error.addSuppressed(
            SSLHandshakeException("证书不受信任").apply { initCause(CertificateException("证书无效")) },
        )

        assertEquals(NetworkFailure.UntrustedCertificate, mapNetworkFailure(error))
    }

    @Test
    fun peerUnverified() {
        val error = SSLPeerUnverifiedException("主机名不匹配")

        assertEquals(NetworkFailure.UntrustedCertificate, mapNetworkFailure(error))
    }

    @Test
    fun timeout() {
        assertEquals(NetworkFailure.Timeout, mapNetworkFailure(SocketTimeoutException("读取超时")))
    }

    @Test
    fun dns() {
        assertEquals(NetworkFailure.Dns, mapNetworkFailure(UnknownHostException("example.invalid")))
    }

    @Test
    fun handshakeWithoutCertificate() {
        assertEquals(NetworkFailure.TlsHandshake, mapNetworkFailure(SSLHandshakeException("握手失败")))
    }

    @Test
    fun unreachable() {
        assertEquals(NetworkFailure.Unreachable, mapNetworkFailure(IOException("连接被重置")))
    }
}
