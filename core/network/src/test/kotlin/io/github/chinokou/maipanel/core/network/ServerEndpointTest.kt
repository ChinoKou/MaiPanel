package io.github.chinokou.maipanel.core.network

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** [ServerEndpoint] 的构造校验与归一（docs/ARCHITECTURE.md §6.1）。 */
class ServerEndpointTest {
    @Test
    fun valid() {
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Https, "example.org", 443, "")

        assertEquals(Scheme.Https, endpoint.scheme)
        assertEquals("example.org", endpoint.host)
        assertEquals(443, endpoint.port)
        assertEquals("", endpoint.basePath)
    }

    @Test
    fun slashBasePathBecomesEmpty() {
        val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Http, "example.org", 8080, "/")

        assertEquals("", endpoint.basePath)
    }

    @Test
    fun basePathRejectsTrailingSlash() {
        assertFailsWith<IllegalArgumentException> {
            ServerEndpoint(Scheme.Https, "example.org", 443, "/maibot/")
        }
    }

    @Test
    fun upperCaseHostNormalized() {
        val upper: ServerEndpoint = ServerEndpoint(Scheme.Https, "Example.ORG", 443, "")

        assertEquals("example.org", upper.host)
        assertEquals(ServerEndpoint(Scheme.Https, "example.org", 443, ""), upper)
    }

    @Test
    fun rejectsNonAsciiHost() {
        assertFailsWith<IllegalArgumentException> {
            ServerEndpoint(Scheme.Https, "例子.example", 443, "")
        }
    }

    @Test
    fun rejectsInvalidPort() {
        assertFailsWith<IllegalArgumentException> {
            ServerEndpoint(Scheme.Https, "example.org", 0, "")
        }
        assertFailsWith<IllegalArgumentException> {
            ServerEndpoint(Scheme.Https, "example.org", 65536, "")
        }
    }
}
