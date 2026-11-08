package io.github.chinokou.maipanel.core.network.declaration

import io.github.chinokou.maipanel.core.contract.EndpointDeclaration
import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.StreamEndpoint
import io.github.chinokou.maipanel.core.contract.TokenUsage
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.testing.contract.ContractDeclaration
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import io.github.chinokou.maipanel.core.testing.contract.scanContract
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 测试用的流请求与元素；序列化器由 kotlinx.serialization 生成。 */
@Serializable
internal data class TestStreamRequest(
    val source_id: String = "github",
)

/** 测试用的流元素。 */
@Serializable
internal data class TestStreamElement(
    val type: String,
)

/** 测试用的实时声明，路径取自端点索引。 */
internal object TestRealtimeDeclaration : RealtimeEndpoint {
    override val pathTemplate: String = "/api/webui/ws"

    override val subscriptionDomains: Set<String> = setOf("logs", "chat")
}

/** 测试用的流声明，路径取自端点索引。 */
internal object TestStreamDeclaration : StreamEndpoint<TestStreamRequest, TestStreamElement> {
    override val method: EndpointMethod = EndpointMethod.POST

    override val pathTemplate: String = "/api/webui/system/self-update/check-stream"

    override val requestSerializer = TestStreamRequest.serializer()

    override val elementSerializer = TestStreamElement.serializer()
}

/** 测试用的传输声明，路径取自端点索引。 */
internal object TestTransferDeclaration : TransferEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/files/transfers/{token}"

    override val shape: TransferShape = TransferShape.Token(TokenUsage.Download)
}

/** 测试用的图片声明，路径取自端点索引。 */
internal object TestImageDeclaration : ImageEndpoint {
    override val method: EndpointMethod = EndpointMethod.GET

    override val pathTemplate: String = "/api/webui/avatar"

    override val contentType: String = "image/jpeg"
}

/** 四个声明接口的形态与扫描识别（docs/ARCHITECTURE.md §2 第 2、3 条）。 */
class DeclarationFormsTest {
    @Test
    fun realtimeDeclarationFixesWebSocketMethod() {
        assertEquals(EndpointMethod.WEBSOCKET, TestRealtimeDeclaration.method)
        assertEquals("/api/webui/ws", TestRealtimeDeclaration.pathTemplate)
    }

    @Test
    fun declarationsAreRecognisedByTheScanner() {
        val scan: ContractScan =
            scanContract(
                rootPackage = ROOT_PACKAGE,
                classpathRoots = listOf(classpathRootOf(TestRealtimeDeclaration::class.java)),
            )

        assertTrue(scan.problems.isEmpty(), "扫描问题：${scan.problems}")
        val objects: List<ContractDeclaration.EndpointObject> = scan.declarations.filterIsInstance<ContractDeclaration.EndpointObject>()
        val expected: Map<String, Pair<String, String>> =
            mapOf(
                TestRealtimeDeclaration::class.java.name to ("WEBSOCKET" to TestRealtimeDeclaration.pathTemplate),
                TestStreamDeclaration::class.java.name to ("POST" to TestStreamDeclaration.pathTemplate),
                TestTransferDeclaration::class.java.name to ("GET" to TestTransferDeclaration.pathTemplate),
                TestImageDeclaration::class.java.name to ("GET" to TestImageDeclaration.pathTemplate),
            )
        expected.forEach { (source, methodAndPath) ->
            val declaration: ContractDeclaration.EndpointObject =
                requireNotNull(objects.firstOrNull { candidate -> candidate.source == source }) {
                    "扫描没有识别声明：$source"
                }
            assertEquals(methodAndPath.first, declaration.method)
            assertEquals(methodAndPath.second, declaration.pathTemplate)
            assertTrue(
                Endpoints.all.any { endpoint ->
                    endpoint.method.name == declaration.method && endpoint.pathTemplate == declaration.pathTemplate
                },
                "声明的端点不在端点索引中：${declaration.method} ${declaration.pathTemplate}",
            )
        }
    }

    @Test
    fun allDeclarationInterfacesImplementEndpointDeclaration() {
        val declarations: List<EndpointDeclaration> =
            listOf(TestRealtimeDeclaration, TestStreamDeclaration, TestTransferDeclaration, TestImageDeclaration)

        assertEquals(4, declarations.map { declaration -> declaration.pathTemplate }.distinct().size)
    }

    /** 类所在输出目录或 jar，取自该类的类来源。 */
    private fun classpathRootOf(type: Class<*>): File {
        val codeSource =
            requireNotNull(type.protectionDomain.codeSource) {
                "无法取得 ${type.name} 的类路径来源"
            }
        return File(codeSource.location.toURI())
    }

    private companion object {
        private const val ROOT_PACKAGE: String = "io.github.chinokou.maipanel.core.network.declaration"
    }
}
