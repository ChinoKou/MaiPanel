package io.github.chinokou.maipanel.core.contract.memory.import

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleContentLevel
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleExportResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleFormatVersion
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleImportResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleInstallMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleRetrievalStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleSelectorType
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleUninstallResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportCancelOrigin
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportChatTargetsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportChunksResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportGuideResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportInputMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportPathAliasesResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportResolvePathResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportSettingsResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskListResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskSource
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskStatus
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskSummaryResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryScopeType
import io.github.chinokou.maipanel.core.contract.memory.cancelOriginKind
import io.github.chinokou.maipanel.core.contract.memory.cancelRequestedInstant
import io.github.chinokou.maipanel.core.contract.memory.contentLevelKind
import io.github.chinokou.maipanel.core.contract.memory.createdInstant
import io.github.chinokou.maipanel.core.contract.memory.formatVersionKind
import io.github.chinokou.maipanel.core.contract.memory.inputModeKind
import io.github.chinokou.maipanel.core.contract.memory.installedInstant
import io.github.chinokou.maipanel.core.contract.memory.lastActiveInstant
import io.github.chinokou.maipanel.core.contract.memory.modeKind
import io.github.chinokou.maipanel.core.contract.memory.retrievalStatusKind
import io.github.chinokou.maipanel.core.contract.memory.scopeKind
import io.github.chinokou.maipanel.core.contract.memory.sourceKind
import io.github.chinokou.maipanel.core.contract.memory.statusKind
import io.github.chinokou.maipanel.core.contract.memory.typeKind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 记忆导入与记忆包的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryImportDtoTest {
    @Test
    fun createdTaskCarriesQueuedState() {
        val response: MemoryImportTaskSummaryResponseDto = decode("import-task-created")

        assertTrue(response.success)
        val task = assertNotNull(response.task)
        assertEquals("import-task-sample-0001", task.taskId)
        assertEquals("paste", task.source)
        assertEquals(MemoryImportTaskStatus.Queued, task.statusKind())
        assertEquals(MemoryImportTaskSource.Paste, task.sourceKind())
        assertEquals(1, task.fileCount)
        assertNotNull(task.createdInstant())
        assertNull(task.startedAt)
        assertEquals(MemoryImportCancelOrigin.Empty, task.cancelOriginKind())
    }

    @Test
    fun failedTaskCreationIsBusinessFailure() {
        val response: MemoryImportTaskSummaryResponseDto = decode("import-task-failed")

        assertFalse(response.success)
        assertEquals("任务队列已满，请稍后重试", response.message)
        assertNull(response.task)
    }

    @Test
    fun cancelledTaskKeepsCancelOrigin() {
        val response: MemoryImportTaskSummaryResponseDto = decode("import-task-cancelled")

        val task = assertNotNull(response.task)
        assertEquals(MemoryImportTaskStatus.CancelRequested, task.statusKind())
        assertEquals(MemoryImportCancelOrigin.UserRequest, task.cancelOriginKind())
        assertNotNull(task.cancelRequestedInstant())
        assertEquals(0.42, task.progress)
        assertEquals(5, task.doneChunks)
    }

    @Test
    fun taskDetailDecodesParamsAndFiles() {
        val response: MemoryImportTaskDetailResponseDto = decode("import-task-detail")

        val task = assertNotNull(response.task)
        assertEquals(MemoryImportTaskStatus.Completed, task.statusKind())
        val inputMode = task.params["input_mode"]
        assertTrue(inputMode is JsonPrimitive)
        assertEquals("json", inputMode.content)
        assertEquals(1, task.files.size)
        val file = task.files.first()
        assertEquals(MemoryImportInputMode.Json, file.inputModeKind())
        assertEquals(1, file.warningCount)
        assertEquals(listOf("import:import-task-sample-0003"), file.importedSources)
        assertEquals(2, file.chunks.size)
        assertEquals("import-chunk-sample-0001", file.chunks.first().chunkId)
        assertEquals(1, file.chunks.last().index)
        assertEquals(1.0, file.chunks.last().progress)
    }

    @Test
    fun chunkPageCarriesFileSummaryAndItems() {
        val response: MemoryImportChunksResponseDto = decode("import-task-chunks")

        assertTrue(response.success)
        assertEquals("import-task-sample-0003", response.taskId)
        assertEquals(2, response.total)
        val file = assertNotNull(response.file)
        assertEquals("sample-openie.json", file.name)
        assertEquals(2, response.items.size)
        assertTrue(response.items.last().retryable)
        assertEquals("示例失败原因：抽取超时", response.items.last().chunkError)
    }

    @Test
    fun taskListDecodesSettingsAndSources() {
        val response: MemoryImportTaskListResponseDto = decode("import-tasks")

        assertTrue(response.success)
        assertEquals(2, response.count)
        assertEquals(MemoryImportTaskStatus.Running, response.items.first().statusKind())
        assertEquals(MemoryImportTaskStatus.Failed, response.items.last().statusKind())
        assertEquals(MemoryImportTaskSource.MaiBotMigration, response.items.last().sourceKind())
        assertEquals("示例失败原因：源数据库不可读", response.items.last().taskError)
        val settings = assertNotNull(response.settings)
        assertEquals(200000, settings.maxPasteChars)
        assertEquals(1200, settings.pollIntervalMs)
        assertEquals("/srv/maibot/data/imports/raw", settings.pathAliases.raw)
        assertTrue(settings.llmRetry.isNotEmpty())
    }

    @Test
    fun settingsAndGuideDecode() {
        val settings: MemoryImportSettingsResponseDto = decode("import-settings")
        assertTrue(settings.success)
        assertEquals(8, settings.settings?.maxQueueSize)

        val guide: MemoryImportGuideResponseDto = decode("import-guide")
        assertTrue(guide.success)
        assertEquals("local", guide.source)
        assertEquals("generated://memory_import_guide", guide.path)
        assertTrue(guide.content.startsWith("# 示例导入说明"))
        assertEquals(64, guide.settings?.maxFileSizeMb)
    }

    @Test
    fun chatTargetsCarryOptionalFields() {
        val response: MemoryImportChatTargetsResponseDto = decode("import-chat-targets")

        assertEquals(2, response.data.size)
        val group = response.data.first()
        assertTrue(group.isGroup)
        assertEquals("示例聊天流甲", group.chatName)
        assertNotNull(group.lastActiveInstant())
        val privateChat = response.data.last()
        assertFalse(privateChat.isGroup)
        assertNull(privateChat.platform)
        assertNull(privateChat.lastActiveInstant())
    }

    @Test
    fun pathAliasesAndResolvePathDecode() {
        val aliases: MemoryImportPathAliasesResponseDto = decode("import-path-aliases")
        assertEquals("/srv/maibot/data/imports/converted", aliases.pathAliases.converted)

        val resolved: MemoryImportResolvePathResponseDto = decode("import-resolve-path")
        assertTrue(resolved.success)
        assertEquals("raw", resolved.alias)
        assertTrue(resolved.exists)
        assertTrue(resolved.isDir)
        assertFalse(resolved.isFile)

        val failed: MemoryImportResolvePathResponseDto = decode("import-resolve-path-failed")
        assertFalse(failed.success)
        assertEquals("路径越界：relative_path 超出白名单目录", failed.message)
        assertEquals("", failed.resolvedPath)
    }

    @Test
    fun bundleListDecodesEnumsAndImageStats() {
        val response: MemoryBundleListResponseDto = decode("bundle-list")

        assertEquals(2, response.count)
        val installed = response.items.first()
        assertEquals("kpi_00000000000000000000000000000001", installed.installationId)
        assertEquals(MemoryBundleContentLevel.Knowledge, installed.contentLevelKind())
        assertEquals(MemoryScopeType.Chat, installed.scopeKind())
        assertEquals(MemoryBundleStatus.Installed, installed.statusKind())
        assertEquals(MemoryBundleRetrievalStatus.Ready, installed.images.retrievalStatusKind())
        assertEquals(3, installed.images.assets)
        assertNotNull(installed.installedInstant())
        val installing = response.items.last()
        assertNull(installing.chatId)
        assertEquals(MemoryBundleStatus.Installing, installing.statusKind())
        assertEquals(MemoryScopeType.Global, installing.scopeKind())
    }

    @Test
    fun bundleExportDecodesManifestAndSize() {
        val response: MemoryBundleExportResponseDto = decode("bundle-export")

        assertTrue(response.success)
        assertFalse(response.preview)
        assertEquals("示例知识包甲-1.0.0.amembundle", response.fileName)
        assertEquals(20480L, response.size)
        val manifest = assertNotNull(response.manifest)
        assertEquals("a-memorix-memory-bundle", manifest.format)
        assertEquals(MemoryBundleFormatVersion.V2, manifest.formatVersionKind())
        assertNotNull(manifest.createdInstant())
        assertEquals(MemoryBundleContentLevel.Full, manifest.contentLevelKind())
        assertEquals("示例知识包甲", manifest.packageInfo.name)
        assertEquals(MemoryBundleSelectorType.Chat, manifest.selector?.typeKind())
        assertEquals(12, manifest.counts["paragraphs"])
        assertEquals(2, manifest.components.size)
        assertNotNull(manifest.embeddingFingerprint)
        assertNull(manifest.imageEmbeddingFingerprint)
        assertTrue(manifest.compatibility.isNotEmpty())
    }

    @Test
    fun bundleExportPreviewHasNoFile() {
        val response: MemoryBundleExportResponseDto = decode("bundle-export-preview")

        assertTrue(response.preview)
        assertEquals("", response.fileName)
        assertNull(response.size)
        assertEquals(8192L, response.uncompressedSize)
        assertEquals(MemoryBundleFormatVersion.V1, response.manifest?.formatVersionKind())
    }

    @Test
    fun bundleExportFailureCarriesError() {
        val response: MemoryBundleExportResponseDto = decode("bundle-export-failed")

        assertFalse(response.success)
        assertEquals("当前选择范围没有可导出的文字或图片记忆", response.message)
        assertNull(response.manifest)
    }

    @Test
    fun bundleImportPreviewDecodesImagesBlock() {
        val response: MemoryBundleImportResponseDto = decode("bundle-import-preview")

        assertTrue(response.success)
        assertFalse(response.alreadyInstalled)
        assertEquals(MemoryBundleContentLevel.Knowledge, response.contentLevelKind())
        assertEquals(8, response.counts["paragraphs"])
        assertNotNull(response.images)
        assertEquals("示例知识包丁", response.packageInfo?.name)
        assertEquals(4096L, response.size)
    }

    @Test
    fun bundleInstalledDecodesInstallResult() {
        val response: MemoryBundleImportResponseDto = decode("bundle-import-installed")

        assertFalse(response.alreadyInstalled)
        assertEquals("kpi_00000000000000000000000000000003", response.installationId)
        assertEquals(MemoryBundleInstallMode.Restore, response.modeKind())
        assertEquals(MemoryScopeType.Chat, response.scopeKind())
        assertEquals(12, response.mappedParagraphs)
        assertEquals(12, response.inserted["paragraphs"])
        assertNotNull(response.vectors)
        assertNotNull(response.graph)
    }

    @Test
    fun bundleAlreadyInstalledIsShortResponse() {
        val response: MemoryBundleImportResponseDto = decode("bundle-import-already-installed")

        assertTrue(response.alreadyInstalled)
        assertNull(response.mode)
        assertEquals(MemoryBundleInstallMode.Unknown, response.modeKind())
        assertEquals(MemoryBundleContentLevel.Knowledge, response.contentLevelKind())
    }

    @Test
    fun bundleImportFailureCarriesError() {
        val response: MemoryBundleImportResponseDto = decode("bundle-import-failed")

        assertFalse(response.success)
        assertEquals("不是 A_Memorix 记忆包", response.message)
    }

    @Test
    fun bundleUninstallKeepsServerMessage() {
        val response: MemoryBundleUninstallResponseDto = decode("bundle-uninstall")

        assertTrue(response.removedMemories)
        assertEquals(2, response.retainedShared["paragraphs"])
        assertEquals(12, response.removedVectors?.paragraphs)
        assertEquals("记忆包已卸载", response.serverMessage)
        assertNull(response.message)
    }

    @Test
    fun bundleUninstallFailureMapsErrorToEnvelope() {
        val response: MemoryBundleUninstallResponseDto = decode("bundle-uninstall-failed")

        assertFalse(response.success)
        assertEquals("知识包安装记录不存在", response.message)
        assertNull(response.serverMessage)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/import", name))
}
