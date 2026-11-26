package io.github.chinokou.maipanel.core.contract.coverage

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.testing.contract.ContractDeclaration
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 覆盖检查的用例；每个用例只引入一处违规，期望违规恰好一条。 */
class CoverageRulesTest {
    private val e1: Endpoint = Endpoint(EndpointMethod.GET, "/a", EndpointDomain.Auth)
    private val e2: Endpoint = Endpoint(EndpointMethod.POST, "/a", EndpointDomain.Auth)
    private val e3: Endpoint = Endpoint(EndpointMethod.GET, "/b", EndpointDomain.AssetsStatisticsPage)
    private val e4: Endpoint = Endpoint(EndpointMethod.GET, "/c", EndpointDomain.Auth)
    private val endpoints: List<Endpoint> = listOf(e1, e2, e3, e4)

    private val declarationForE1: ContractDeclaration.ApiMethod = apiMethod("GET", "/a")

    private val cleanEntries: List<DispositionEntry> =
        listOf(
            entry(EndpointMethod.GET, "/a", EndpointDisposition.Typed),
            entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
            entry(EndpointMethod.GET, "/b", EndpointDisposition.Alias(EndpointMethod.GET, "/a")),
        )

    private fun apiMethod(
        method: String,
        path: String,
        returnsApiResult: Boolean = true,
        envelope: EnvelopeKind? = EnvelopeKind.None,
    ): ContractDeclaration.ApiMethod =
        ContractDeclaration.ApiMethod(
            method = method,
            pathTemplate = path,
            source = "$method $path",
            returnsApiResult = returnsApiResult,
            envelope = envelope,
        )

    private fun entry(
        method: EndpointMethod,
        path: String,
        disposition: EndpointDisposition,
    ): DispositionEntry = DispositionEntry(method = method, pathTemplate = path, disposition = disposition)

    private fun scanOf(
        declarations: List<ContractDeclaration> = emptyList(),
        problems: List<String> = emptyList(),
    ): ContractScan = ContractScan(declarations = declarations, problems = problems)

    private fun check(
        entries: List<DispositionEntry>,
        scan: ContractScan,
    ): List<String> = checkCoverage(endpoints, entries, scan)

    @Test
    fun cleanCoverage() {
        assertTrue(check(cleanEntries, scanOf(listOf(declarationForE1))).isEmpty())
    }

    @Test
    fun unknownEntry() {
        val entries = cleanEntries + entry(EndpointMethod.GET, "/z", EndpointDisposition.Ignored)

        assertEquals(1, check(entries, scanOf(listOf(declarationForE1))).size)
    }

    @Test
    fun duplicateEntry() {
        val entries =
            listOf(
                entry(EndpointMethod.GET, "/a", EndpointDisposition.Typed),
                entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
                entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
                entry(EndpointMethod.GET, "/b", EndpointDisposition.Alias(EndpointMethod.GET, "/a")),
            )

        assertEquals(1, check(entries, scanOf(listOf(declarationForE1))).size)
    }

    @Test
    fun typedWithoutDeclaration() {
        assertEquals(1, check(cleanEntries, scanOf()).size)
    }

    @Test
    fun typedWithTwoDeclarations() {
        val declarations =
            listOf(
                declarationForE1,
                ContractDeclaration.EndpointObject("GET", "/a", "object#GET /a"),
            )

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun declarationForUnregistered() {
        val declarations = listOf(declarationForE1, apiMethod("GET", "/c"))

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun declarationForRaw() {
        val declarations = listOf(declarationForE1, apiMethod("POST", "/a"))

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun declarationOutsideIndex() {
        val declarations = listOf(declarationForE1, apiMethod("GET", "/z"))

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun aliasToRaw() {
        val entries =
            listOf(
                entry(EndpointMethod.GET, "/a", EndpointDisposition.Typed),
                entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
                entry(EndpointMethod.GET, "/b", EndpointDisposition.Alias(EndpointMethod.POST, "/a")),
            )

        assertEquals(1, check(entries, scanOf(listOf(declarationForE1))).size)
    }

    @Test
    fun aliasToUnknown() {
        val entries =
            listOf(
                entry(EndpointMethod.GET, "/a", EndpointDisposition.Typed),
                entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
                entry(EndpointMethod.GET, "/b", EndpointDisposition.Alias(EndpointMethod.GET, "/z")),
            )

        assertEquals(1, check(entries, scanOf(listOf(declarationForE1))).size)
    }

    @Test
    fun apiMethodWithoutApiResult() {
        val declarations = listOf(apiMethod("GET", "/a", returnsApiResult = false))

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun apiMethodWithoutEnvelope() {
        val declarations = listOf(apiMethod("GET", "/a", envelope = null))

        assertEquals(1, check(cleanEntries, scanOf(declarations)).size)
    }

    @Test
    fun scanProblemsPropagate() {
        val scan = scanOf(declarations = listOf(declarationForE1), problems = listOf("问题一", "问题二"))

        assertEquals(2, check(cleanEntries, scan).size)
    }

    @Test
    fun pendingGroupsByDomain() {
        val entries =
            listOf(
                entry(EndpointMethod.GET, "/a", EndpointDisposition.Typed),
                entry(EndpointMethod.POST, "/a", EndpointDisposition.Ignored),
            )

        val pending = pendingByDomain(endpoints, entries)

        assertEquals(listOf(EndpointDomain.AssetsStatisticsPage, EndpointDomain.Auth), pending.keys.toList())
        assertEquals(listOf(e3), pending[EndpointDomain.AssetsStatisticsPage])
        assertEquals(listOf(e4), pending[EndpointDomain.Auth])
    }

    @Test
    fun checksumMatchesGenerator() {
        assertEquals(
            "373d96ae5da9917a7e7a75f96e684d8859570dfaaafcedfc476f962dff6df9e3",
            endpointsChecksum(listOf(e1, e2)),
        )
    }
}
