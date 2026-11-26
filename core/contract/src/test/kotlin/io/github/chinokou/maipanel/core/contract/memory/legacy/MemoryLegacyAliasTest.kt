package io.github.chinokou.maipanel.core.contract.memory.legacy

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.dispositions.memoryGraphDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryImportDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryLegacyDispositions
import io.github.chinokou.maipanel.core.contract.dispositions.memoryRecordDispositions
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 记忆域旧前缀兼容族的处置登记与别名映射用例（docs/ARCHITECTURE.md §2 第 3 条、第 5 条）。
 *
 * 本组固定旧前缀的 75 条处置为 71 条 `Alias` 与 4 条 `Ignored`，并核对每个 `Alias` 的主端点存在于 Memory 域
 * 端点索引、已登记 `Typed`、路径模板逐字一致；主端点改路径而没有同步别名时本用例失败。
 * 另外核对 Memory 域四个施工单元的登记合起来正好覆盖索引里的 210 个端点。
 */
class MemoryLegacyAliasTest {
    /** 主端点的路径前缀，旧前缀条目不在这个前缀下。 */
    private val mainPrefix: String = "/api/webui/memory/"

    private val memoryEndpoints: Set<Pair<EndpointMethod, String>> =
        Endpoints.all
            .filter { endpoint -> endpoint.domain == EndpointDomain.Memory }
            .map { endpoint -> endpoint.method to endpoint.pathTemplate }
            .toSet()

    private val allMemoryEntries: List<DispositionEntry> =
        memoryRecordDispositions + memoryGraphDispositions + memoryImportDispositions + memoryLegacyDispositions

    @Test
    fun seventyFiveLegacyEndpointsRegisteredAsAliasOrIgnored() {
        assertEquals(75, memoryLegacyDispositions.size, "旧前缀兼容族共 75 个端点")
        assertEquals(71, aliasCount(), "71 条旧路径能按能力找到主端点，登记 Alias")
        assertEquals(4, ignoredCount(), "4 条旧路径没有主端点路径写法，登记 Ignored")
        assertEquals(
            0,
            memoryLegacyDispositions.count { entry -> entry.disposition is EndpointDisposition.Typed },
            "旧前缀没有独有能力端点，不建 Typed 声明",
        )
    }

    @Test
    fun everyLegacyEntryIsIndexedOutsideMainPrefixAndRegisteredOnce() {
        val keys: List<Pair<EndpointMethod, String>> =
            memoryLegacyDispositions.map { entry -> entry.method to entry.pathTemplate }
        assertEquals(keys.size, keys.distinct().size, "每条旧路径只登记一次")

        memoryLegacyDispositions.forEach { entry ->
            assertTrue(
                (entry.method to entry.pathTemplate) in memoryEndpoints,
                "旧路径不在端点索引的 Memory 域：${entry.method.name} ${entry.pathTemplate}",
            )
            assertTrue(
                entry.pathTemplate.startsWith("/api/") && !entry.pathTemplate.startsWith(mainPrefix),
                "旧前缀条目应当位于 /api/ 下且不在主端点前缀内：${entry.pathTemplate}",
            )
        }
    }

    @Test
    fun everyAliasResolvesToTypedPrimaryInMemoryDomain() {
        val typedKeys: Set<Pair<EndpointMethod, String>> =
            allMemoryEntries
                .filter { entry -> entry.disposition is EndpointDisposition.Typed }
                .map { entry -> entry.method to entry.pathTemplate }
                .toSet()
        var checked: Int = 0

        memoryLegacyDispositions.forEach { entry ->
            val alias: EndpointDisposition.Alias =
                entry.disposition as? EndpointDisposition.Alias ?: return@forEach
            val primaryKey: Pair<EndpointMethod, String> = alias.primaryMethod to alias.primaryPathTemplate

            assertTrue(
                primaryKey in memoryEndpoints,
                "Alias 的主端点不在端点索引的 Memory 域：${alias.primaryMethod.name} ${alias.primaryPathTemplate}",
            )
            assertTrue(
                alias.primaryPathTemplate.startsWith(mainPrefix),
                "Alias 的主端点应当位于主端点前缀内：${alias.primaryPathTemplate}",
            )
            assertTrue(
                primaryKey in typedKeys,
                "Alias 的主端点没有登记 Typed：${alias.primaryMethod.name} ${alias.primaryPathTemplate}",
            )
            assertEquals(
                entry.method,
                alias.primaryMethod,
                "旧路径与主端点的 HTTP 方法一致：${entry.pathTemplate}",
            )
            checked += 1
        }

        assertEquals(71, checked, "71 条 Alias 的主端点全部核对通过")
    }

    @Test
    fun ignoredEntriesAreTheFourOldOnlyPaths() {
        val ignoredKeys: Set<Pair<EndpointMethod, String>> =
            memoryLegacyDispositions
                .filter { entry -> entry.disposition is EndpointDisposition.Ignored }
                .map { entry -> entry.method to entry.pathTemplate }
                .toSet()
        val expected: Set<Pair<EndpointMethod, String>> =
            setOf(
                EndpointMethod.GET to "/api/import/tasks/{task_id}/files/{file_id}/chunks",
                EndpointMethod.POST to "/api/import/tasks/{task_id}/retry_failed",
                EndpointMethod.GET to "/api/retrieval_tuning/profile/export_toml",
                EndpointMethod.POST to "/api/retrieval_tuning/tasks/{task_id}/apply_best",
            )

        assertEquals(expected, ignoredKeys, "主端点路径没有对应写法的四个旧路径登记 Ignored")
    }

    @Test
    fun memoryDomainFullyRegisteredByFourUnits() {
        val keys: List<Pair<EndpointMethod, String>> =
            allMemoryEntries.map { entry -> entry.method to entry.pathTemplate }

        assertEquals(210, allMemoryEntries.size, "Memory 域 210 个端点全部登记")
        assertEquals(210, keys.distinct().size, "同一端点只登记一次")
        assertEquals(memoryEndpoints, keys.toSet(), "登记集合与端点索引的 Memory 域逐条一致")
    }

    private fun aliasCount(): Int = memoryLegacyDispositions.count { entry -> entry.disposition is EndpointDisposition.Alias }

    private fun ignoredCount(): Int = memoryLegacyDispositions.count { entry -> entry.disposition is EndpointDisposition.Ignored }
}
