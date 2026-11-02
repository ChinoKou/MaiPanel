package io.github.chinokou.maipanel.core.testing.contract

import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.testing.contract.probe.ProbeApi
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 契约声明扫描的用例；探针位于 `probe` 包（docs/ARCHITECTURE.md §2）。 */
class ContractScannerTest {
    private fun scanProbes(): ContractScan = scanContract(rootPackage = PROBE_PACKAGE, rejectedPackages = listOf(REJECTED_PACKAGE))

    private fun ContractScan.apiMethods(): List<ContractDeclaration.ApiMethod> =
        declarations.filterIsInstance<ContractDeclaration.ApiMethod>()

    private fun ContractScan.endpointObjects(): List<ContractDeclaration.EndpointObject> =
        declarations.filterIsInstance<ContractDeclaration.EndpointObject>()

    @Test
    fun readsSuspendApiMethod() {
        val method = scanProbes().apiMethods().single { declaration -> declaration.source == sourceOf("a") }

        assertEquals("GET", method.method)
        assertEquals("/p/a", method.pathTemplate)
        assertTrue(method.returnsApiResult)
        assertEquals(EnvelopeKind.None, method.envelope)
    }

    @Test
    fun readsBlockingApiMethod() {
        val method = scanProbes().apiMethods().single { declaration -> declaration.source == sourceOf("b") }

        assertEquals("POST", method.method)
        assertEquals("/p/b", method.pathTemplate)
        assertEquals(false, method.returnsApiResult)
        assertEquals(EnvelopeKind.Success, method.envelope)
    }

    @Test
    fun readsHttpAnnotation() {
        val method = scanProbes().apiMethods().single { declaration -> declaration.source == sourceOf("c") }

        assertEquals("DELETE", method.method)
        assertEquals("/p/c", method.pathTemplate)
        assertTrue(method.returnsApiResult)
        assertEquals(null, method.envelope)
    }

    @Test
    fun reportsConflictingAnnotations() {
        val scan = scanProbes()

        assertTrue(scan.apiMethods().none { declaration -> declaration.source == sourceOf("d") })
        assertTrue(scan.problems.any { problem -> problem.contains(sourceOf("d")) })
    }

    @Test
    fun readsEndpointObjects() {
        val objects = scanProbes().endpointObjects()

        assertEquals(
            ContractDeclaration.EndpointObject("GET", "/p/e", objectSourceOf("ProbeDeclaration")),
            objects.single { declaration -> declaration.source == objectSourceOf("ProbeDeclaration") },
        )
        assertEquals(
            ContractDeclaration.EndpointObject("GET", "/p/f", objectSourceOf("PrivateProbeDeclaration")),
            objects.single { declaration -> declaration.source == objectSourceOf("PrivateProbeDeclaration") },
        )
        assertEquals(
            ContractDeclaration.EndpointObject("DELETE", "/p/g", objectSourceOf("IndirectProbeDeclaration")),
            objects.single { declaration -> declaration.source == objectSourceOf("IndirectProbeDeclaration") },
        )
    }

    @Test
    fun reportsNonObjectImplementation() {
        val problems = scanProbes().problems

        assertTrue(problems.any { problem -> problem.contains(objectSourceOf("ProbeClassDeclaration")) })
    }

    @Test
    fun scanIsExact() {
        val scan = scanProbes()

        assertEquals(
            setOf(
                ContractDeclaration.ApiMethod("GET", "/p/a", sourceOf("a"), true, EnvelopeKind.None),
                ContractDeclaration.ApiMethod("POST", "/p/b", sourceOf("b"), false, EnvelopeKind.Success),
                ContractDeclaration.ApiMethod("DELETE", "/p/c", sourceOf("c"), true, null),
            ),
            scan.apiMethods().toSet(),
        )
        assertEquals(3, scan.apiMethods().size)
        assertEquals(
            setOf(
                ContractDeclaration.EndpointObject("GET", "/p/e", objectSourceOf("ProbeDeclaration")),
                ContractDeclaration.EndpointObject("GET", "/p/f", objectSourceOf("PrivateProbeDeclaration")),
                ContractDeclaration.EndpointObject("DELETE", "/p/g", objectSourceOf("IndirectProbeDeclaration")),
            ),
            scan.endpointObjects().toSet(),
        )
        assertEquals(3, scan.endpointObjects().size)
        assertEquals(2, scan.problems.size)
    }

    @Test
    fun includesSubpackages() {
        val scan = scanContract(rootPackage = PROBE_PACKAGE)

        assertEquals(3, scan.apiMethods().size)
        assertEquals(4, scan.endpointObjects().size)
        assertTrue(
            scan.endpointObjects().any { declaration ->
                declaration.source == objectSourceOf("rejected.RejectedProbeDeclaration")
            },
        )
        assertEquals(2, scan.problems.size)
    }

    @Test
    fun emptyPackage() {
        val scan = scanContract(rootPackage = "$PROBE_PACKAGE.empty")

        assertTrue(scan.declarations.isEmpty())
        assertTrue(scan.problems.isEmpty())
    }

    private fun sourceOf(methodName: String): String = "${ProbeApi::class.java.name}#$methodName"

    private fun objectSourceOf(simpleName: String): String = "$PROBE_PACKAGE.$simpleName"
}

private const val PROBE_PACKAGE: String = "io.github.chinokou.maipanel.core.testing.contract.probe"

private const val REJECTED_PACKAGE: String = "$PROBE_PACKAGE.rejected"
