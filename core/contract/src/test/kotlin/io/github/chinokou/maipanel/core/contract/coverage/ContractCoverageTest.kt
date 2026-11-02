package io.github.chinokou.maipanel.core.contract.coverage

import io.github.chinokou.maipanel.core.contract.EndpointDispositions
import io.github.chinokou.maipanel.core.contract.UnscannedContractProbe
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import io.github.chinokou.maipanel.core.testing.contract.scanContract
import org.junit.Test
import java.io.File
import java.security.CodeSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 真实生成物与处置表的契约覆盖测试（docs/ARCHITECTURE.md §2 第 3 条、R12）。
 *
 * 扫描只读取 `core:contract` 的产品代码输出，测试源码中的类不会被当作契约声明。
 */
class ContractCoverageTest {
    @Test
    fun coverageRulesHold() {
        val scan: ContractScan = scanCoverage()

        val violations: List<String> = checkCoverage(Endpoints.all, EndpointDispositions.entries, scan)
        assertTrue(violations.isEmpty(), "契约覆盖检查违规：$violations")
        assertEquals(Endpoints.CHECKSUM, endpointsChecksum(Endpoints.all), "生成物的校验值不符（R12）")
    }

    @Test
    fun scanStaysWithinProductionOutput() {
        val probeSource: String = UnscannedContractProbe::class.java.name

        val productionScan: ContractScan = scanCoverage()
        assertTrue(
            productionScan.declarations.none { declaration -> declaration.source == probeSource },
            "测试源码中的契约声明进入了产品代码扫描结果：$probeSource",
        )
        val violations: List<String> = checkCoverage(Endpoints.all, EndpointDispositions.entries, productionScan)
        assertTrue(violations.isEmpty(), "契约覆盖检查违规：$violations")

        // 同一个根包限定到测试源码输出时能读到回归替身，证明类路径限定确实按给定的根扫描。
        val testScan: ContractScan =
            scanContract(
                rootPackage = CONTRACT_PACKAGE,
                rejectedPackages = listOf(COVERAGE_PACKAGE),
                classpathRoots = listOf(classpathRootOf(UnscannedContractProbe::class.java)),
            )
        assertTrue(
            testScan.declarations.any { declaration -> declaration.source == probeSource },
            "测试源码输出中的回归替身未被扫描读到，类路径限定没有生效",
        )
    }

    @Test
    fun reportPendingEndpoints() {
        val pending: Map<EndpointDomain, List<Endpoint>> =
            pendingByDomain(Endpoints.all, EndpointDispositions.entries)
        println("Pending ${pending.values.sumOf { endpointsInDomain -> endpointsInDomain.size }}")
        EndpointDomain.entries.forEach { domain ->
            println("${domain.name} ${pending[domain].orEmpty().size}")
        }
        EndpointDomain.entries.forEach { domain ->
            pending[domain].orEmpty().forEach { endpoint ->
                println("${endpoint.method.name} ${endpoint.pathTemplate}")
            }
        }
    }

    private fun scanCoverage(): ContractScan =
        scanContract(
            rootPackage = CONTRACT_PACKAGE,
            rejectedPackages = listOf(COVERAGE_PACKAGE),
            classpathRoots = listOf(classpathRootOf(Endpoints::class.java)),
        )

    /** 类所在输出目录或 jar，取自该类的类来源。 */
    private fun classpathRootOf(type: Class<*>): File {
        val codeSource: CodeSource =
            requireNotNull(type.protectionDomain.codeSource) {
                "无法取得 ${type.name} 的类路径来源"
            }
        return File(codeSource.location.toURI())
    }
}

private const val CONTRACT_PACKAGE: String = "io.github.chinokou.maipanel.core.contract"

private const val COVERAGE_PACKAGE: String = "$CONTRACT_PACKAGE.coverage"
