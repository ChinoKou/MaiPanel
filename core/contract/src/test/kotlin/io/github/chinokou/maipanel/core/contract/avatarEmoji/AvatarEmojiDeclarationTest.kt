package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.testing.contract.ContractDeclaration
import io.github.chinokou.maipanel.core.testing.contract.ContractScan
import io.github.chinokou.maipanel.core.testing.contract.scanContract
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 头像与表情域 21 个端点的声明形态用例（docs/ARCHITECTURE.md §2 第 2、3 条）。
 *
 * 扫描限定在产品代码输出上，测试源码不进入结果；声明集合与端点索引逐条比对，保证一个端点
 * 只有一种声明。
 */
class AvatarEmojiDeclarationTest {
    @Test
    fun twentyOneDeclarationsMatchTheIndex() {
        val scan: ContractScan = scanAvatarEmoji()
        assertTrue(scan.problems.isEmpty(), "扫描问题：${scan.problems}")

        val domainKeys: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.AvatarEmoji }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()
        assertEquals(21, domainKeys.size, "AvatarEmoji 域共 21 个端点")

        val declaredKeys: List<Pair<EndpointMethod, String>> =
            scan.declarations.map { declaration -> EndpointMethod.valueOf(declaration.method) to declaration.pathTemplate }
        assertEquals(21, declaredKeys.size, "21 个端点各有一个类型化声明")
        assertEquals(21, declaredKeys.distinct().size, "一个端点只能有一种声明")
        assertEquals(domainKeys, declaredKeys.toSet())
    }

    @Test
    fun apiMethodsReturnApiResultAndDeclareEnvelope() {
        val apiMethods: List<ContractDeclaration.ApiMethod> =
            scanAvatarEmoji().declarations.filterIsInstance<ContractDeclaration.ApiMethod>()
        assertEquals(14, apiMethods.size, "JSON 响应由 14 个 Api 方法承载")

        apiMethods.forEach { method ->
            assertTrue(method.returnsApiResult, "Api 方法必须返回 ApiResult 家族：${method.source}")
            assertNotNull(method.envelope, "Api 方法缺少响应信封注解：${method.source}")
        }
        val userEmojiList: ContractDeclaration.ApiMethod =
            apiMethods.single { method -> method.method == "GET" && method.pathTemplate == "/api/webui/user-emojis" }
        assertEquals(EnvelopeKind.None, userEmojiList.envelope, "用户表情列表没有 success 字段")
        val emojiList: ContractDeclaration.ApiMethod =
            apiMethods.single { method -> method.method == "GET" && method.pathTemplate == "/api/webui/emoji/list" }
        assertEquals(EnvelopeKind.Success, emojiList.envelope)
    }

    @Test
    fun imageDeclarationsFixPathAndContentType() {
        assertEquals(EndpointMethod.GET, ImageEndpoints.Avatar.method)
        assertEquals("/api/webui/avatar", ImageEndpoints.Avatar.pathTemplate)
        assertEquals("image/jpeg", ImageEndpoints.Avatar.contentType)
        assertEquals(EndpointMethod.GET, ImageEndpoints.EmojiThumbnail.method)
        assertEquals("/api/webui/emoji/{emoji_id}/thumbnail", ImageEndpoints.EmojiThumbnail.pathTemplate)
        assertEquals("image/webp", ImageEndpoints.EmojiThumbnail.contentType)
        assertEquals(EndpointMethod.GET, ImageEndpoints.UserEmojiContent.method)
        assertEquals("/api/webui/user-emojis/{emoji_id}/content", ImageEndpoints.UserEmojiContent.pathTemplate)
        assertEquals("image/png", ImageEndpoints.UserEmojiContent.contentType)
    }

    @Test
    fun transferDeclarationsAreMultipartWithSnapshotFieldNames() {
        assertEquals(EndpointMethod.PUT, TransferEndpoints.WebuiAvatarUpload.method)
        assertEquals("/api/webui/avatar/webui-user", TransferEndpoints.WebuiAvatarUpload.pathTemplate)
        assertEquals("file", TransferEndpoints.WebuiAvatarUpload.fileFieldName())
        assertEquals(EndpointMethod.POST, TransferEndpoints.EmojiUpload.method)
        assertEquals("/api/webui/emoji/upload", TransferEndpoints.EmojiUpload.pathTemplate)
        assertEquals("file", TransferEndpoints.EmojiUpload.fileFieldName())
        assertEquals(EndpointMethod.POST, TransferEndpoints.EmojiBatchUpload.method)
        assertEquals("/api/webui/emoji/batch/upload", TransferEndpoints.EmojiBatchUpload.pathTemplate)
        assertEquals("files", TransferEndpoints.EmojiBatchUpload.fileFieldName(), "批量上传的文件字段是 files")
        assertEquals(EndpointMethod.POST, TransferEndpoints.UserEmojiUpload.method)
        assertEquals("/api/webui/user-emojis", TransferEndpoints.UserEmojiUpload.pathTemplate)
        assertEquals("file", TransferEndpoints.UserEmojiUpload.fileFieldName())
    }

    private fun io.github.chinokou.maipanel.core.contract.TransferEndpoint.fileFieldName(): String =
        assertIs<TransferShape.MultipartUpload>(shape, "上传端点必须是 multipart 形态").fileFieldName

    private fun scanAvatarEmoji(): ContractScan =
        scanContract(
            rootPackage = AVATAR_EMOJI_PACKAGE,
            classpathRoots = listOf(classpathRootOf(Endpoints::class.java)),
        )

    /** 类所在输出目录或 jar，取自该类的类来源。 */
    private fun classpathRootOf(type: Class<*>): File {
        val codeSource =
            requireNotNull(type.protectionDomain.codeSource) {
                "无法取得 ${type.name} 的类路径来源"
            }
        return File(codeSource.location.toURI())
    }

    private companion object {
        private const val AVATAR_EMOJI_PACKAGE: String = "io.github.chinokou.maipanel.core.contract.avatarEmoji"
    }
}
