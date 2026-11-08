package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.contract.TokenUsage
import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 文件域传输声明的形态与端点索引一致性（docs/ARCHITECTURE.md §2 第 3 条、§6.6 第 2、3、4 条）。 */
class FileTransferEndpointsTest {
    @Test
    fun rawByteUploadsDeclareTheirShape() {
        assertEquals(EndpointMethod.POST, FilesChatUploadEndpoint.method)
        assertEquals("/api/webui/files/chat-uploads", FilesChatUploadEndpoint.pathTemplate)
        assertTrue(FilesChatUploadEndpoint.shape is TransferShape.RawUpload)

        assertEquals(EndpointMethod.POST, FilesUploadEndpoint.method)
        assertEquals("/api/webui/files/uploads", FilesUploadEndpoint.pathTemplate)
        assertTrue(FilesUploadEndpoint.shape is TransferShape.RawUpload)
    }

    @Test
    fun onePathCarriesThreeSeparateTokenEndpoints() {
        assertEquals("/api/files/transfers/{token}", FilesTransferDownloadEndpoint.pathTemplate)
        assertEquals("/api/files/transfers/{token}", FilesTransferUploadEndpoint.pathTemplate)
        assertEquals("/api/files/transfers/{token}", FilesTransferMetadataEndpoint.pathTemplate)
        assertEquals(
            setOf(EndpointMethod.GET, EndpointMethod.PUT, EndpointMethod.HEAD),
            setOf(
                FilesTransferDownloadEndpoint.method,
                FilesTransferUploadEndpoint.method,
                FilesTransferMetadataEndpoint.method,
            ),
        )
    }

    @Test
    fun tokenShapesCarryTheirUsage() {
        assertEquals(
            TransferShape.Token(TokenUsage.Download),
            FilesTransferDownloadEndpoint.shape,
        )
        assertEquals(
            TransferShape.Token(TokenUsage.Upload),
            FilesTransferUploadEndpoint.shape,
        )
        assertEquals(
            TransferShape.Token(TokenUsage.Metadata),
            FilesTransferMetadataEndpoint.shape,
        )
    }

    @Test
    fun everyDeclarationIsInTheEndpointIndex() {
        val declarations: List<TransferEndpoint> =
            listOf(
                FilesChatUploadEndpoint,
                FilesUploadEndpoint,
                FilesTransferDownloadEndpoint,
                FilesTransferUploadEndpoint,
                FilesTransferMetadataEndpoint,
            )

        declarations.forEach { declaration ->
            assertTrue(
                Endpoints.all.any { endpoint ->
                    endpoint.method == declaration.method && endpoint.pathTemplate == declaration.pathTemplate
                },
                "声明不在端点索引中：${declaration.method.name} ${declaration.pathTemplate}",
            )
        }
    }
}
