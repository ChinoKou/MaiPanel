package io.github.chinokou.maipanel.core.contract.dataTransfer

import io.github.chinokou.maipanel.core.contract.TransferEndpoint
import io.github.chinokou.maipanel.core.contract.TransferShape
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 数据迁移域传输声明的形态与端点索引一致性（docs/ARCHITECTURE.md §2 第 3 条、§6.6 第 2、4 条）。 */
class DataTransferTransfersTest {
    @Test
    fun exportDownloadDoesNotSupportRangeOrEtag() {
        assertEquals(EndpointMethod.GET, DataTransferExportDownloadEndpoint.method)
        assertEquals(
            "/api/webui/data-transfer/export/{job_id}/download",
            DataTransferExportDownloadEndpoint.pathTemplate,
        )
        assertEquals(
            TransferShape.Download(rangeSupported = false, etagSupported = false),
            DataTransferExportDownloadEndpoint.shape,
        )
    }

    @Test
    fun importUploadIsMultipartWithFileField() {
        assertEquals(EndpointMethod.POST, DataTransferImportUploadEndpoint.method)
        assertEquals("/api/webui/data-transfer/import", DataTransferImportUploadEndpoint.pathTemplate)
        assertEquals(
            TransferShape.MultipartUpload(fileFieldName = "file"),
            DataTransferImportUploadEndpoint.shape,
        )
    }

    @Test
    fun everyDeclarationIsInTheEndpointIndex() {
        val declarations: List<TransferEndpoint> =
            listOf(DataTransferExportDownloadEndpoint, DataTransferImportUploadEndpoint)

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
