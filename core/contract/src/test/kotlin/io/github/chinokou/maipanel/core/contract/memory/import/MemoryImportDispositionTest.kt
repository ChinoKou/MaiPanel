package io.github.chinokou.maipanel.core.contract.memory.import

import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.dispositions.memoryImportDispositions
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleDownloadEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleImportEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageContentEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportUploadEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningApi
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 记忆域第三组的处置登记与类型化声明用例（docs/ARCHITECTURE.md §2 第 2、3 条）。 */
class MemoryImportDispositionTest {
    @Test
    fun fortyNineEndpointsRegisteredAsTyped() {
        assertEquals(49, memoryImportDispositions.size, "本单元共 49 个端点")
        assertTrue(memoryImportDispositions.all { entry -> entry.disposition is EndpointDisposition.Typed })
    }

    @Test
    fun noDuplicateRegistration() {
        val keys = memoryImportDispositions.map { entry -> entry.method to entry.pathTemplate }

        assertEquals(keys.size, keys.distinct().size, "每个端点只登记一次")
    }

    @Test
    fun everyEntryExistsInMemoryDomain() {
        val memoryEndpoints: Set<Pair<EndpointMethod, String>> =
            Endpoints.all
                .filter { endpoint -> endpoint.domain == EndpointDomain.Memory }
                .map { endpoint -> endpoint.method to endpoint.pathTemplate }
                .toSet()

        memoryImportDispositions.forEach { entry ->
            assertTrue(
                (entry.method to entry.pathTemplate) in memoryEndpoints,
                "登记条目不在端点索引的 Memory 域：${entry.method.name} ${entry.pathTemplate}",
            )
        }
    }

    @Test
    fun typedDeclarationsMatchRegistrationOneToOne() {
        val apiCalls: List<Pair<EndpointMethod, String>> =
            listOf(MemoryImportApi::class.java, MemoryImageApi::class.java, MemoryTuningApi::class.java)
                .flatMap { type -> type.declaredMethods.mapNotNull { method -> httpCall(method) } }
        assertEquals(45, apiCalls.size, "本单元共 45 个 Api 方法")

        val objectCalls: List<Pair<EndpointMethod, String>> =
            listOf(
                MemoryImportUploadEndpoint,
                MemoryBundleImportEndpoint,
                MemoryBundleDownloadEndpoint,
                MemoryImageContentEndpoint,
            ).map { declaration -> declaration.method to declaration.pathTemplate }
        assertEquals(4, objectCalls.size, "本单元共 4 个端点 object")

        val declarations: Set<Pair<EndpointMethod, String>> = (apiCalls + objectCalls).toSet()
        val registrations: Set<Pair<EndpointMethod, String>> =
            memoryImportDispositions.map { entry -> entry.method to entry.pathTemplate }.toSet()

        assertEquals(49, declarations.size, "声明的方法与路径不得重复")
        assertEquals(registrations, declarations, "每个 Typed 端点恰好对应一个声明，声明也都已登记")
    }

    @Test
    fun everyApiMethodDeclaresSuccessEnvelope() {
        listOf(MemoryImportApi::class.java, MemoryImageApi::class.java, MemoryTuningApi::class.java)
            .flatMap { type -> type.declaredMethods.toList() }
            .forEach { method ->
                if (httpCall(method) == null) {
                    return@forEach
                }
                val envelope: ResponseEnvelope? = method.getAnnotation(ResponseEnvelope::class.java)
                assertNotNull(envelope, "Api 方法缺少响应信封注解：${method.declaringClass.name}#${method.name}")
                assertEquals(EnvelopeKind.Success, envelope.kind)
            }
    }

    @Test
    fun transferAndImageShapesMatchSnapshot() {
        val transferShapes: List<TransferShape> =
            listOf(MemoryImportUploadEndpoint, MemoryBundleImportEndpoint, MemoryBundleDownloadEndpoint)
                .map { endpoint -> endpoint.shape }
        assertEquals(3, transferShapes.size)
        assertEquals(TransferShape.MultipartUpload(fileFieldName = "files"), MemoryImportUploadEndpoint.shape)
        assertEquals(TransferShape.MultipartUpload(fileFieldName = "file"), MemoryBundleImportEndpoint.shape)
        assertEquals(
            TransferShape.Download(rangeSupported = false, etagSupported = false),
            MemoryBundleDownloadEndpoint.shape,
        )
        assertTrue(MemoryBundleDownloadEndpoint is TransferEndpoint)

        assertTrue(MemoryImageContentEndpoint is ImageEndpoint)
        assertEquals(EndpointMethod.GET, MemoryImageContentEndpoint.method)
        assertEquals("/api/webui/memory/images/{asset_id}/content", MemoryImageContentEndpoint.pathTemplate)
        assertTrue(MemoryImageContentEndpoint.contentType.isNotEmpty())
    }

    /** 读出一个 Api 方法上的 HTTP 注解，返回方法与路径模板。 */
    private fun httpCall(method: java.lang.reflect.Method): Pair<EndpointMethod, String>? {
        if (method.isSynthetic) {
            return null
        }
        method.annotations.forEach { annotation ->
            return when (annotation) {
                is GET -> EndpointMethod.GET to annotation.value
                is POST -> EndpointMethod.POST to annotation.value
                is PUT -> EndpointMethod.PUT to annotation.value
                is PATCH -> EndpointMethod.PATCH to annotation.value
                is DELETE -> EndpointMethod.DELETE to annotation.value
                else -> return@forEach
            }
        }
        return null
    }
}
