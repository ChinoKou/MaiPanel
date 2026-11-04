package io.github.chinokou.maipanel.feature.expert.domain

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 端点目录（docs/ARCHITECTURE.md §2 第 2 条、§7.4 第 2 条）。
 *
 * 条目来自生成的全部端点；处置来自手写登记，没有登记的端点显示为 Pending；Websocket 端点不可打开。
 */
class EndpointCatalogTest {
    @Test
    fun catalogCoversEveryGeneratedEndpoint() {
        val entries: List<EndpointCatalogEntry> = catalogEntries()

        assertEquals(Endpoints.all.size, entries.size)
        assertEquals(Endpoints.all.map { endpoint -> endpoint.pathTemplate }.sorted(), entries.map { entry -> entry.pathTemplate }.sorted())
    }

    @Test
    fun groupsKeepDomainOrderAndCoverEveryEntry() {
        val entries: List<EndpointCatalogEntry> = catalogEntries()

        val groups: List<EndpointDomainGroup> = domainGroups(entries)

        assertEquals(groups.map { group -> group.domain }.distinct(), groups.map { group -> group.domain })
        assertEquals(entries.size, groups.sumOf { group -> group.entries.size })
        assertEquals(
            EndpointDomain.entries.filter { domain ->
                entries.any { entry -> entry.domain == domain }
            },
            groups.map { group -> group.domain },
        )
    }

    @Test
    fun registeredDispositionsAreShown() {
        val entries: List<EndpointCatalogEntry> = catalogEntries()

        assertEquals(
            EndpointStatus.Typed,
            entries.single { entry -> entry.method == EndpointMethod.GET && entry.pathTemplate == "/api/webui/health" }.status,
        )
        assertEquals(
            EndpointStatus.Raw,
            entries.single { entry -> entry.method == EndpointMethod.GET && entry.pathTemplate == "/robots.txt" }.status,
        )
    }

    @Test
    fun unregisteredEndpointIsPending() {
        val entries: List<EndpointCatalogEntry> =
            catalogEntries(dispositions = emptyList())

        assertTrue(entries.all { entry -> entry.status == EndpointStatus.Pending })
    }

    @Test
    fun aliasDispositionIsShown() {
        val entries: List<EndpointCatalogEntry> =
            catalogEntries(
                dispositions =
                    listOf(
                        DispositionEntry(
                            method = EndpointMethod.GET,
                            pathTemplate = "/api/webui/health",
                            disposition =
                                EndpointDisposition.Alias(
                                    primaryMethod = EndpointMethod.GET,
                                    primaryPathTemplate = "/api/webui/health",
                                ),
                        ),
                    ),
            )

        assertEquals(
            EndpointStatus.Alias,
            entries.single { entry -> entry.method == EndpointMethod.GET && entry.pathTemplate == "/api/webui/health" }.status,
        )
    }

    @Test
    fun websocketEndpointsCannotBeOpened() {
        val entries: List<EndpointCatalogEntry> = catalogEntries()
        val websocket: List<EndpointCatalogEntry> = entries.filter { entry -> entry.method == EndpointMethod.WEBSOCKET }

        assertTrue(websocket.isNotEmpty())
        websocket.forEach { entry -> assertFalse(entry.openable) }
    }

    @Test
    fun nonWebsocketEndpointsCanBeOpened() {
        catalogEntries()
            .filter { entry -> entry.method != EndpointMethod.WEBSOCKET }
            .forEach { entry -> assertTrue(entry.openable) }
    }

    @Test
    fun filterMatchesMethodAndPath() {
        val entries: List<EndpointCatalogEntry> = catalogEntries()

        val byPath: List<EndpointCatalogEntry> = filterCatalogEntries(entries = entries, query = "auth/check")
        val byMethod: List<EndpointCatalogEntry> = filterCatalogEntries(entries = entries, query = "patch")

        assertTrue(byPath.isNotEmpty())
        assertTrue(byPath.all { entry -> entry.pathTemplate.contains("auth/check") })
        assertTrue(byMethod.isNotEmpty())
        assertTrue(byMethod.all { entry -> entry.method == EndpointMethod.PATCH })
        assertEquals(entries.size, filterCatalogEntries(entries = entries, query = "  ").size)
    }
}
