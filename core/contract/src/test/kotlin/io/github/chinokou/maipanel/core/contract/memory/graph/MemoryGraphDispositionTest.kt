package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.dispositions.memoryGraphDispositions
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 记忆域第二组处置登记的完整性用例（docs/ARCHITECTURE.md §2 第 2、3 条）。 */
class MemoryGraphDispositionTest {
    @Test
    fun fiftyEndpointsRegisteredAsTyped() {
        assertEquals(50, memoryGraphDispositions.size, "本单元共 50 个端点")
        assertTrue(memoryGraphDispositions.all { entry -> entry.disposition is EndpointDisposition.Typed })
    }

    @Test
    fun noDuplicateRegistration() {
        val keys = memoryGraphDispositions.map { entry -> entry.method to entry.pathTemplate }

        assertEquals(keys.size, keys.distinct().size, "每个端点只登记一次")
    }

    @Test
    fun everyEntryExistsInMemoryDomain() {
        val memoryEndpoints: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.Memory }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()

        memoryGraphDispositions.forEach { entry ->
            assertTrue(
                (entry.method to entry.pathTemplate) in memoryEndpoints,
                "登记条目不在端点索引的 Memory 域：${entry.method.name} ${entry.pathTemplate}",
            )
        }
    }
}
