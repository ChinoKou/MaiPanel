package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.EndpointDeclaration
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 系统域四个非 Api 声明的形态（docs/ARCHITECTURE.md §2 第 2、3 条）。 */
class SystemEndpointDeclarationTest {
    @Test
    fun selfUpdateStreamMatchesEndpointIndex() {
        assertDeclaration(
            declaration = SelfUpdateCheckStreamEndpoint,
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/self-update/check-stream",
        )
    }

    @Test
    fun searchStreamMatchesEndpointIndex() {
        assertDeclaration(
            declaration = AiSearchStreamEndpoint,
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/search/ai/stream",
        )
    }

    @Test
    fun monitorMediaMatchesEndpointIndex() {
        assertDeclaration(
            declaration = MaisakaMonitorMediaEndpoint,
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/maisaka-monitor/media/{media_kind}/{media_hash}",
        )
        assertEquals("application/octet-stream", MaisakaMonitorMediaEndpoint.contentType)
    }

    @Test
    fun cacheImagePreviewMatchesEndpointIndex() {
        assertDeclaration(
            declaration = CacheImagePreviewEndpoint,
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/images/preview",
        )
        assertEquals("application/octet-stream", CacheImagePreviewEndpoint.contentType)
    }

    private fun assertDeclaration(
        declaration: EndpointDeclaration,
        method: EndpointMethod,
        pathTemplate: String,
    ) {
        assertEquals(method, declaration.method)
        assertEquals(pathTemplate, declaration.pathTemplate)
        val endpoint: Endpoint =
            Endpoints.all.single { candidate ->
                candidate.method == method && candidate.pathTemplate == pathTemplate
            }
        assertEquals(EndpointDomain.System, endpoint.domain)
        assertTrue(endpoint.pathTemplate.isNotEmpty())
    }
}
