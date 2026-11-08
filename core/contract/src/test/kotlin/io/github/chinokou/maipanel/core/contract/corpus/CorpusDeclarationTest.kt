package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EndpointDispositions
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.testing.contract.ContractDeclaration
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import io.github.chinokou.maipanel.core.testing.contract.scanContract
import org.junit.Test
import java.io.File
import java.security.CodeSource
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 语料域 47 个端点的类型化声明与处置登记（docs/ARCHITECTURE.md §2 第 2、3 条）。
 *
 * 扫描器与契约覆盖测试使用的是同一个；这里限定到语料包与产品代码输出，断言声明与登记逐条对应，
 * 因此语料域的 Pending 端点为 0。扫描器读到的方法、路径与 [expectedDeclarations] 逐字比较。
 */
class CorpusDeclarationTest {
    @Test
    fun corpusEndpointsAreRegisteredOnceAsTyped() {
        val corpusEndpoints: List<Endpoint> = Endpoints.all.filter { endpoint -> endpoint.domain == EndpointDomain.Corpus }
        val corpusKeys: Set<Pair<EndpointMethod, String>> =
            corpusEndpoints.map { endpoint -> endpoint.method to endpoint.pathTemplate }.toSet()
        val corpusEntries =
            EndpointDispositions.entries.filter { entry -> (entry.method to entry.pathTemplate) in corpusKeys }

        assertEquals(47, corpusEndpoints.size, "端点索引里的语料域端点数不是 47")
        assertEquals(47, corpusEntries.size, "语料域处置登记数不是 47（存在未登记端点或重复登记）")
        assertEquals(
            corpusEntries.size,
            corpusEntries.map { entry -> entry.method to entry.pathTemplate }.distinct().size,
            "语料域存在重复登记的端点",
        )
        corpusEntries.forEach { entry ->
            assertEquals(
                EndpointDisposition.Typed,
                entry.disposition,
                "语料域端点未登记为 Typed：${entry.method.name} ${entry.pathTemplate}",
            )
        }
    }

    @Test
    fun expectedDeclarationSetMatchesEndpointIndex() {
        val corpusKeys: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.Corpus }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()
        val expectedKeys: Set<Pair<EndpointMethod, String>> =
            expectedDeclarations().map { declaration -> declaration.method to declaration.pathTemplate }.toSet()

        assertEquals(corpusKeys, expectedKeys, "用例内的语料域端点清单与端点索引不一致")
        assertEquals(47, expectedDeclarations().size, "用例内的语料域类型化声明数不是 47")
    }

    @Test
    fun everyExpectedEndpointHasExactlyOneDeclaration() {
        val scan: ContractScan = scanCorpus()
        val expected: List<ExpectedDeclaration> = expectedDeclarations()

        assertTrue(scan.problems.isEmpty(), "契约扫描发现问题：${scan.problems}")
        assertEquals(47, scan.declarations.size, "扫描到的语料域类型化声明数不是 47")

        expected.forEach { declaration ->
            val matches: List<ContractDeclaration> =
                scan.declarations.filter { candidate ->
                    candidate.method == declaration.method.name && candidate.pathTemplate == declaration.pathTemplate
                }
            assertEquals(
                1,
                matches.size,
                "端点 ${declaration.method.name} ${declaration.pathTemplate} 的类型化声明数不是 1",
            )
            val declarationMatch: ContractDeclaration = matches.single()
            val envelope: EnvelopeKind? = declaration.envelope
            if (envelope == null) {
                assertTrue(
                    declarationMatch is ContractDeclaration.EndpointObject,
                    "multipart 端点应声明为 Kotlin object：${declaration.pathTemplate}",
                )
            } else {
                val apiMethod =
                    assertNotNull(
                        declarationMatch as? ContractDeclaration.ApiMethod,
                        "JSON 端点应声明为 Api 方法：${declaration.pathTemplate}",
                    )
                assertEquals(envelope, apiMethod.envelope, "响应信封标注不符：${declaration.pathTemplate}")
                assertTrue(apiMethod.returnsApiResult, "Api 方法没有返回 ApiResult 家族：${declaration.pathTemplate}")
            }
        }
    }

    @Test
    fun apiInterfaceHasFortySixUniquelyNamedMethods() {
        val methods = CorpusApi::class.java.declaredMethods

        assertEquals(46, methods.size, "CorpusApi 的 JSON 方法数不是 46")
        assertEquals(
            methods.size,
            methods.map { method -> method.name }.distinct().size,
            "CorpusApi 存在同名方法，分组之间不允许共享方法名",
        )
    }

    @Test
    fun multipartDeclarationMatchesSnapshot() {
        val endpoint = LegacyExpressionImportPreviewFileEndpoint
        val shape = endpoint.shape

        assertEquals(EndpointMethod.POST, endpoint.method)
        assertEquals("/api/webui/expression/legacy-import/preview-file", endpoint.pathTemplate)
        assertEquals(TransferShape.MultipartUpload(fileFieldName = "file"), shape)
    }

    private fun scanCorpus(): ContractScan =
        scanContract(
            rootPackage = CORPUS_PACKAGE,
            classpathRoots = listOf(classpathRootOf(CorpusApi::class.java)),
        )

    /** 类所在输出目录或 jar，取自该类的类来源。 */
    private fun classpathRootOf(type: Class<*>): File {
        val codeSource: CodeSource =
            requireNotNull(type.protectionDomain.codeSource) {
                "无法取得 ${type.name} 的类路径来源"
            }
        return File(codeSource.location.toURI())
    }

    /** 语料域 47 个端点的类型化声明；信封为 null 的条目是 multipart 传输声明。 */
    private fun expectedDeclarations(): List<ExpectedDeclaration> =
        listOf(
            // 一、人物与画像
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/person/batch/delete", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/person/list", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/person/stats/summary", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/person/{person_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.PATCH, "/api/webui/person/{person_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.DELETE, "/api/webui/person/{person_id}", EnvelopeKind.Success),
            // 二、表达方式与审核
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/batch/delete", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/chat-targets", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/chats", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/clear", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/clusters", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.GET,
                "/api/webui/expression/clusters/{cluster_id}/members",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/export", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/groups", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/import", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/legacy-import/import", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/legacy-import/preview", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/legacy-import/preview-file", null),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/list", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/expression/review/batch", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/review/list", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/review/logs", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.POST,
                "/api/webui/expression/review/logs/{review_log_id}/approve",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/review/stats", EnvelopeKind.None),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/runtime/vectors/spaces", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.DELETE,
                "/api/webui/expression/runtime/vectors/spaces/{space_id}",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/stats/summary", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/vector-build-progress", EnvelopeKind.None),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/expression/{expression_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.PATCH, "/api/webui/expression/{expression_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.DELETE, "/api/webui/expression/{expression_id}", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.PATCH,
                "/api/webui/expression/{expression_id}/review-status",
                EnvelopeKind.Success,
            ),
            // 三、黑话
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/jargon/", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/jargon/batch/delete", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/jargon/batch/set-jargon", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/jargon/chats", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/jargon/export", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/jargon/groups", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/jargon/import", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/jargon/list", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/jargon/stats/summary", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/webui/jargon/{jargon_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.PATCH, "/api/webui/jargon/{jargon_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.DELETE, "/api/webui/jargon/{jargon_id}", EnvelopeKind.Success),
            // 四、文本学习语料
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/learning/text/extract", EnvelopeKind.None),
            ExpectedDeclaration(EndpointMethod.POST, "/api/webui/learning/text/prepare", EnvelopeKind.None),
        )
}

/** 期望的一个类型化声明；[envelope] 为 null 表示 multipart 传输声明。 */
private data class ExpectedDeclaration(
    val method: EndpointMethod,
    val pathTemplate: String,
    val envelope: EnvelopeKind?,
)

private const val CORPUS_PACKAGE: String = "io.github.chinokou.maipanel.core.contract.corpus"
