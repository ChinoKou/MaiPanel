package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EndpointDispositions
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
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
 * 聊天域 22 个端点的类型化声明与处置登记（docs/ARCHITECTURE.md §2 第 2、3 条）。
 *
 * 扫描器与契约覆盖测试使用的是同一个；这里限定到聊天包与产品代码输出，断言声明与登记逐条对应，
 * 因此聊天域的 Pending 端点为 0。扫描器读到的方法、路径与 [expectedDeclarations] 逐字比较。
 * 实时聊天事件是 `chat` 域的 WebSocket DTO，不属于本域 HTTP 声明。
 */
class ChatDeclarationTest {
    @Test
    fun chatEndpointsAreRegisteredOnceAsTyped() {
        val chatEndpoints: List<Endpoint> = Endpoints.all.filter { endpoint -> endpoint.domain == EndpointDomain.Chat }
        val chatKeys: Set<Pair<EndpointMethod, String>> =
            chatEndpoints.map { endpoint -> endpoint.method to endpoint.pathTemplate }.toSet()
        val chatEntries =
            EndpointDispositions.entries.filter { entry -> (entry.method to entry.pathTemplate) in chatKeys }

        assertEquals(22, chatEndpoints.size, "端点索引里的聊天域端点数不是 22")
        assertEquals(22, chatEntries.size, "聊天域处置登记数不是 22（存在未登记端点或重复登记）")
        assertEquals(
            chatEntries.size,
            chatEntries.map { entry -> entry.method to entry.pathTemplate }.distinct().size,
            "聊天域存在重复登记的端点",
        )
        chatEntries.forEach { entry ->
            assertEquals(
                EndpointDisposition.Typed,
                entry.disposition,
                "聊天域端点未登记为 Typed：${entry.method.name} ${entry.pathTemplate}",
            )
        }
    }

    @Test
    fun expectedDeclarationSetMatchesEndpointIndex() {
        val chatKeys: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.Chat }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()
        val expectedKeys: Set<Pair<EndpointMethod, String>> =
            expectedDeclarations().map { declaration -> declaration.method to declaration.pathTemplate }.toSet()

        assertEquals(chatKeys, expectedKeys, "用例内的聊天域端点清单与端点索引不一致")
        assertEquals(22, expectedDeclarations().size, "用例内的聊天域类型化声明数不是 22")
    }

    @Test
    fun everyExpectedEndpointHasExactlyOneDeclaration() {
        val scan: ContractScan = scanChat()
        val expected: List<ExpectedDeclaration> = expectedDeclarations()

        assertTrue(scan.problems.isEmpty(), "契约扫描发现问题：${scan.problems}")
        assertEquals(22, scan.declarations.size, "扫描到的聊天域类型化声明数不是 22")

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
            val apiMethod =
                assertNotNull(
                    matches.single() as? ContractDeclaration.ApiMethod,
                    "JSON 端点应声明为 Api 方法：${declaration.pathTemplate}",
                )
            assertEquals(declaration.envelope, apiMethod.envelope, "响应信封标注不符：${declaration.pathTemplate}")
            assertTrue(apiMethod.returnsApiResult, "Api 方法没有返回 ApiResult 家族：${declaration.pathTemplate}")
        }
    }

    @Test
    fun apiInterfaceHasTwentyTwoUniquelyNamedMethods() {
        val methods = ChatApi::class.java.declaredMethods

        assertEquals(22, methods.size, "ChatApi 的方法数不是 22")
        assertEquals(
            methods.size,
            methods.map { method -> method.name }.distinct().size,
            "ChatApi 存在同名方法，分组之间不允许共享方法名",
        )
    }

    private fun scanChat(): ContractScan =
        scanContract(
            rootPackage = CHAT_PACKAGE,
            classpathRoots = listOf(classpathRootOf(ChatApi::class.java)),
        )

    /** 类所在输出目录或 jar，取自该类的类来源。 */
    private fun classpathRootOf(type: Class<*>): File {
        val codeSource: CodeSource =
            requireNotNull(type.protectionDomain.codeSource) {
                "无法取得 ${type.name} 的类路径来源"
            }
        return File(codeSource.location.toURI())
    }

    /** 聊天域 22 个端点的类型化声明。 */
    private fun expectedDeclarations(): List<ExpectedDeclaration> =
        listOf(
            // 一、适配器策略
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/adapters/plugins/{plugin_id}/policy", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.PUT, "/api/chat/adapters/plugins/{plugin_id}/policy", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/adapters/policy/defaults", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.PUT, "/api/chat/adapters/policy/defaults", EnvelopeKind.Success),
            // 二、内置聊天室历史与元信息
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/history", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.DELETE, "/api/chat/history", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/info", EnvelopeKind.None),
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/persons", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/platforms", EnvelopeKind.Success),
            // 三、配置目标解析
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/resolve-target", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/chat/resolve-targets", EnvelopeKind.Success),
            // 四、聊天流清单与详情
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/sessions", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.POST, "/api/chat/sessions/adapter-status", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.GET, "/api/chat/sessions/{session_id}", EnvelopeKind.Success),
            ExpectedDeclaration(EndpointMethod.DELETE, "/api/chat/sessions/{session_id}", EnvelopeKind.Success),
            // 五、聊天流配置写入
            ExpectedDeclaration(
                EndpointMethod.PUT,
                "/api/chat/sessions/{session_id}/adapters/policy",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(EndpointMethod.PUT, "/api/chat/sessions/{session_id}/learning/{kind}", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.PUT,
                "/api/chat/sessions/{session_id}/private-reply-pause",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(EndpointMethod.PUT, "/api/chat/sessions/{session_id}/prompts", EnvelopeKind.Success),
            ExpectedDeclaration(
                EndpointMethod.DELETE,
                "/api/chat/sessions/{session_id}/prompts/{index}",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(
                EndpointMethod.PUT,
                "/api/chat/sessions/{session_id}/talk-frequency",
                EnvelopeKind.Success,
            ),
            ExpectedDeclaration(
                EndpointMethod.DELETE,
                "/api/chat/sessions/{session_id}/talk-frequency",
                EnvelopeKind.Success,
            ),
        )
}

/** 期望的一个类型化声明。 */
private data class ExpectedDeclaration(
    val method: EndpointMethod,
    val pathTemplate: String,
    val envelope: EnvelopeKind,
)

private const val CHAT_PACKAGE: String = "io.github.chinokou.maipanel.core.contract.chat"
