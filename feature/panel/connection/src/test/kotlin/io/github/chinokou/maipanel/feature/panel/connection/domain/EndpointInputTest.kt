package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 实例地址的文本解析（docs/ARCHITECTURE.md §6.7）。 */
class EndpointInputTest {
    @Test
    fun withoutSchemeDefaultsToHttp() {
        val result: EndpointParseResult = EndpointInput.parse("192.168.1.2")

        val endpoint = assertIs<EndpointParseResult.Parsed>(result).endpoint
        assertEquals(Scheme.Http, endpoint.scheme, "没有协议时补 http")
        assertEquals("192.168.1.2", endpoint.host)
        assertEquals(HTTP_DEFAULT_PORT, endpoint.port, "http 的缺省端口为 MaiBot 默认监听端口")
        assertEquals("", endpoint.basePath)
    }

    @Test
    fun explicitSchemeAndPort() {
        val result: EndpointParseResult = EndpointInput.parse("https://maibot.example:8443")

        val endpoint = assertIs<EndpointParseResult.Parsed>(result).endpoint
        assertEquals(Scheme.Https, endpoint.scheme)
        assertEquals("maibot.example", endpoint.host)
        assertEquals(8443, endpoint.port)
    }

    @Test
    fun httpsDefaultPort() {
        val result: EndpointParseResult = EndpointInput.parse("https://maibot.example")

        assertEquals(HTTPS_DEFAULT_PORT, assertIs<EndpointParseResult.Parsed>(result).endpoint.port)
    }

    @Test
    fun trailingSlashIsRemovedFromBasePath() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:8001/maibot/")

        assertEquals("/maibot", assertIs<EndpointParseResult.Parsed>(result).endpoint.basePath)
    }

    @Test
    fun rootPathBecomesEmptyBasePath() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:8001/")

        assertEquals("", assertIs<EndpointParseResult.Parsed>(result).endpoint.basePath)
    }

    @Test
    fun internationalDomainIsConverted() {
        val result: EndpointParseResult = EndpointInput.parse("http://例子.测试:8001")

        assertEquals("xn--fsqu00a.xn--0zwm56d", assertIs<EndpointParseResult.Parsed>(result).endpoint.host)
    }

    @Test
    fun uppercaseHostIsNormalized() {
        val result: EndpointParseResult = EndpointInput.parse("HTTP://MAIBOT.EXAMPLE:8001")

        assertEquals("maibot.example", assertIs<EndpointParseResult.Parsed>(result).endpoint.host)
    }

    @Test
    fun queryIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:8001?x=1")

        assertEquals(EndpointFieldError.HasQueryOrFragment, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun fragmentIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:8001#section")

        assertEquals(EndpointFieldError.HasQueryOrFragment, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun userInfoIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://user:secret@maibot.example:8001")

        assertEquals(EndpointFieldError.HasUserInfo, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun unsupportedSchemeIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("ftp://maibot.example:8001")

        assertEquals(EndpointFieldError.UnsupportedScheme, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun invalidPortIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:70000")

        assertEquals(EndpointFieldError.InvalidPort, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun nonNumericPortIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://maibot.example:abc")

        assertEquals(EndpointFieldError.InvalidFormat, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun ipv6LiteralIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("http://[::1]:8001")

        assertEquals(EndpointFieldError.Ipv6Unsupported, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun emptyInputIsRejected() {
        val result: EndpointParseResult = EndpointInput.parse("   ")

        assertEquals(EndpointFieldError.Empty, assertIs<EndpointParseResult.Invalid>(result).error)
    }

    @Test
    fun loopbackHostsAreRecognized() {
        assertTrue(isLocalLoopbackHost("localhost"))
        assertTrue(isLocalLoopbackHost("LOCALHOST."))
        assertTrue(isLocalLoopbackHost("127.0.0.1"))
        assertTrue(isLocalLoopbackHost("127.1"))
        assertFalse(isLocalLoopbackHost("192.168.1.2"))
        assertFalse(isLocalLoopbackHost("127.example.com"))
    }

    private companion object {
        private const val HTTP_DEFAULT_PORT: Int = 8001
        private const val HTTPS_DEFAULT_PORT: Int = 443
    }
}
