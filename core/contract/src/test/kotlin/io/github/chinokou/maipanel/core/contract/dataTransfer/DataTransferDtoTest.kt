package io.github.chinokou.maipanel.core.contract.dataTransfer

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `dataTransfer` 域 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class DataTransferDtoTest {
    @Test
    fun exportPending() {
        val job: DataTransferJobDto = decode("data-transfer-export-pending")

        assertEquals("a1b2c3d4e5f60718293a4b5c6d7e8f90", job.jobId)
        assertEquals("export", job.kind)
        assertEquals("pending", job.status)
        assertEquals(0, job.progress)
        assertEquals("等待处理", job.message)
        assertEquals(0L, job.totalFiles)
        assertEquals(0L, job.processedFiles)
        assertNull(job.filename)
        assertNull(job.downloadUrl)
        assertNull(job.manifest)
        assertNull(job.error)
        assertNull(job.completedAt)
        assertNull(job.expiresAt)
        assertEquals(0L, job.archiveBytes)
    }

    @Test
    fun exportCompleted() {
        val job: DataTransferJobDto = decode("data-transfer-export-completed")

        assertEquals("completed", job.status)
        assertEquals(100, job.progress)
        assertEquals("maibot-data-20261108-223000.zip", job.filename)
        assertEquals(
            "/api/webui/data-transfer/export/a1b2c3d4e5f60718293a4b5c6d7e8f90/download",
            job.downloadUrl,
        )
        assertEquals(5242880L, job.archiveBytes)
        assertEquals(1762612200.75, job.completedAt)
        assertEquals(1762698600.75, job.expiresAt)
        assertEquals(128L, job.processedFiles)
        assertEquals(52428800L, job.processedBytes)

        val manifest: DataTransferManifestDto = requireNotNull(job.manifest)
        assertEquals("maibot-data-archive", manifest.format)
        assertEquals(1, manifest.formatVersion)
        assertEquals("2026-11-08T14:30:00+00:00", manifest.createdAt)
        assertEquals("1.3.19", manifest.maibotVersion)
        assertEquals(listOf("config", "data", "logs"), manifest.included)
        assertEquals(3, manifest.parts.size)
        assertEquals(12L, manifest.parts.getValue("config").fileCount)
        assertEquals(40960L, manifest.parts.getValue("config").totalBytes)
        assertEquals(100L, manifest.parts.getValue("data").fileCount)
        assertEquals(0L, manifest.parts.getValue("logs").totalBytes)
    }

    @Test
    fun exportsIncludeExpiredRecords() {
        val jobs: List<DataTransferJobDto> = decode("data-transfer-exports")

        assertEquals(2, jobs.size)
        val downloadable: DataTransferJobDto = jobs.first()
        assertTrue(downloadable.downloadUrl != null)
        assertEquals("maibot-data-20261108-223000.zip", downloadable.filename)

        val expired: DataTransferJobDto = jobs.last()
        assertNull(expired.downloadUrl, "包已被清理的记录照样返回，download_url 为 null")
        assertEquals("导出文件已过期，请重新导出", expired.message)
        assertEquals(1759276800.0, expired.completedAt)
    }

    @Test
    fun failedJobKeepsStageAndErrorText() {
        val job: DataTransferJobDto = decode("data-transfer-job-failed")

        assertEquals("import", job.kind)
        assertEquals("failed", job.status)
        assertEquals(37, job.progress, "失败任务的进度保留失败时刻的值")
        assertEquals("导入失败", job.message, "失败阶段保留在 message 里")
        assertEquals("压缩包缺少 manifest.json", job.error)
        assertEquals(1762612600.5, job.completedAt)
        assertNull(job.manifest)
    }

    @Test
    fun importCreated() {
        val created: DataTransferImportCreatedDto = decode("data-transfer-import-created")

        assertEquals("5c4d3e2f1a0b99887766554433221100", created.jobId)
        assertEquals("pending", created.status)
    }

    @Test
    fun importRunning() {
        val job: DataTransferJobDto = decode("data-transfer-import-running")

        assertEquals("import", job.kind)
        assertEquals("running", job.status)
        assertEquals(42, job.progress)
        assertEquals("正在导入 config", job.message)
        assertEquals(40L, job.totalFiles)
        assertEquals(17L, job.processedFiles)
        assertEquals(1048576L, job.totalBytes)
        assertEquals(440401L, job.processedBytes)
        assertEquals(0L, job.archiveBytes)
        assertNull(job.error)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("dataTransfer", name))
}
