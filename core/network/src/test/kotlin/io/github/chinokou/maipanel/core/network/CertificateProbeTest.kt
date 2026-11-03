package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.runBlocking
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Test
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** 证书探测（docs/ARCHITECTURE.md §6.7 第 3 条）。 */
class CertificateProbeTest {
    private val probe: CertificateProbe = CertificateProbe(RecordingLogger(), DefaultAppDispatchers)

    @Test
    fun fingerprintAndHostMatch() {
        val certificate: HeldCertificate = heldCertificate(includeIpAddress = true)
        val server: FakeMaiBotServer = httpsServer(certificate)
        try {
            val presented: PresentedCertificate = fetchSuccessfully(server)

            assertTrue(
                MessageDigest.getInstance("SHA-256").digest(certificate.certificate.encoded).contentEquals(presented.sha256),
                "指纹应为叶证书 DER 的 SHA-256",
            )
            assertTrue(presented.hostMatches, "SAN 含目标主机时主机名校验应通过")
            assertTrue(presented.subjectAltNames.contains("127.0.0.1"), "SAN 应列出 IP 名称")
            assertTrue(presented.subjectAltNames.contains("localhost"), "SAN 应列出 DNS 名称")
            assertEquals(certificate.certificate.notAfter.toInstant(), presented.notAfter, "到期时间应来自叶证书")
        } finally {
            server.close()
        }
    }

    @Test
    fun hostMissingFromSanFailsHostMatch() {
        val certificate: HeldCertificate = heldCertificate(includeIpAddress = false)
        val server: FakeMaiBotServer = httpsServer(certificate)
        try {
            val presented: PresentedCertificate = fetchSuccessfully(server)

            assertFalse(presented.hostMatches, "SAN 不含目标主机时主机名校验应失败")
            assertEquals(listOf("localhost"), presented.subjectAltNames, "SAN 只列出证书声明的名称")
        } finally {
            server.close()
        }
    }

    @Test
    fun unreachablePortFailsWithNetwork() {
        val closedPort: Int = freePort()
        val endpoint = ServerEndpoint(Scheme.Https, "127.0.0.1", closedPort, "")

        val result: ApiResult<PresentedCertificate> = runBlocking { probe.fetch(endpoint) }

        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals(
            NetworkFailure.Unreachable,
            assertIs<ApiError.Network>(failure.error).failure,
            "连接失败应映射为网络失败",
        )
    }

    @Test
    fun httpEndpointIsProgrammingError() {
        assertFailsWith<IllegalArgumentException> {
            runBlocking { probe.fetch(ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, "")) }
        }
    }

    @Test
    fun fingerprintArrayIsCopiedOnRead() {
        val certificate: HeldCertificate = heldCertificate(includeIpAddress = true)
        val server: FakeMaiBotServer = httpsServer(certificate)
        try {
            val presented: PresentedCertificate = fetchSuccessfully(server)

            assertNotSame(presented.sha256, presented.sha256, "读取指纹应返回内容相同的副本")
        } finally {
            server.close()
        }
    }

    private fun fetchSuccessfully(server: FakeMaiBotServer): PresentedCertificate {
        val url = server.url("/")
        val endpoint = ServerEndpoint(Scheme.Https, url.host, url.port, "")
        val result: ApiResult<PresentedCertificate> = runBlocking { probe.fetch(endpoint) }
        return assertIs<ApiResult.Success<PresentedCertificate>>(result).value
    }

    private fun heldCertificate(includeIpAddress: Boolean): HeldCertificate {
        val builder: HeldCertificate.Builder =
            HeldCertificate
                .Builder()
                .commonName("localhost")
                .addSubjectAlternativeName("localhost")
        if (includeIpAddress) {
            builder.addSubjectAlternativeName("127.0.0.1")
        }
        return builder.signedBy(null).build()
    }

    private fun httpsServer(certificate: HeldCertificate): FakeMaiBotServer {
        val server = FakeMaiBotServer()
        server.useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build())
        server.start()
        return server
    }

    /** 绑定一个由系统分配的端口后立即释放，得到一个当前没有监听的端口。 */
    private fun freePort(): Int = ServerSocket(0).use { socket -> socket.localPort }
}
