package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 实时端点声明与端点索引的一致性（docs/ARCHITECTURE.md §2、§6.5）。 */
class RealtimeWsEndpointTest {
    @Test
    fun declarationMatchesEndpointIndex() {
        assertEquals(EndpointMethod.WEBSOCKET, RealtimeWsEndpoint.method)
        assertEquals("/api/webui/ws", RealtimeWsEndpoint.pathTemplate)

        val endpoint: Endpoint = Endpoints.all.single { candidate -> candidate.method == EndpointMethod.WEBSOCKET }
        assertEquals(RealtimeWsEndpoint.pathTemplate, endpoint.pathTemplate)
        assertEquals(EndpointDomain.Websocket, endpoint.domain)
    }

    @Test
    fun subscriptionDomainsAreTheSubscribeCapableDomains() {
        assertEquals(
            setOf("logs", "plugin_progress", "plugin_runtime", "maisaka_monitor"),
            RealtimeWsEndpoint.subscriptionDomains,
        )
        assertTrue(RealtimeWsEndpoint.subscriptionDomains.containsAll(RealtimeDomainNames.all - setOf("system", "chat")))
    }

    @Test
    fun domainNamesDistinguishKnownAndUnknown() {
        assertTrue(isKnownRealtimeDomain("chat"))
        assertTrue(isKnownRealtimeDomain("system"))
        assertTrue(isKnownRealtimeDomain("maisaka_monitor"))
        assertFalse(isKnownRealtimeDomain("future_domain"))
    }
}
