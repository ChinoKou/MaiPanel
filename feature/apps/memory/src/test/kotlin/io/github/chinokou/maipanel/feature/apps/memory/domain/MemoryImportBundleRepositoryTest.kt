package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.transfer.TransferDownload
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MemoryImportBundleRepositoryTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryImportBundleRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryImportBundleRepository(sessionController = environment.controller)
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
        }
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun createsTasksUploadsMultipartFilesAndPagesChunks(): Unit =
        runBlocking {
            environment.server.on("POST", "/api/webui/memory/import/resolve-path") {
                FakeResponse(
                    body =
                        """{"success":true,"alias":"raw","relative_path":"notes.txt",""" +
                            """"resolved_path":"/data/raw/notes.txt","exists":true,"is_file":true,"is_dir":false}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/import/paste") {
                FakeResponse(
                    body =
                        """{"success":true,"task":{"task_id":"imp_paste_1","source":"paste",""" +
                            """"status":"queued","total_chunks":3}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/import/upload") {
                FakeResponse(
                    body =
                        """{"success":true,"task":{"task_id":"imp_up_1","source":"upload",""" +
                            """"status":"running","file_count":2}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/import/tasks/imp_up_1/chunks/f1") {
                FakeResponse(
                    body =
                        """{"success":true,"task_id":"imp_up_1","file_id":"f1","offset":0,"limit":50,"total":1,""" +
                            """"items":[{"chunk_id":"c1","index":0,"chunk_type":"narrative","status":"done","content_preview":"示例分段"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/import/tasks/imp_up_1/retry") {
                FakeResponse(
                    body =
                        """{"success":true,"task":{"task_id":"imp_up_2","source":"upload",""" +
                            """"status":"queued","retry_parent_task_id":"imp_up_1"}}""",
                )
            }

            val resolved =
                assertIs<ApiResult.Success<MemoryImportResolvedPath>>(
                    repository.resolvePath(alias = "raw", relativePath = "notes.txt", mustExist = true),
                ).value
            assertTrue(resolved.exists && resolved.isFile)

            val pasted =
                assertIs<ApiResult.Success<MemoryImportTaskSummary?>>(
                    repository.createPasteTask(
                        content = "测试粘贴内容",
                        name = "测试任务",
                        inputMode = "text",
                        scopeType = "global",
                        chatId = null,
                        llmEnabled = true,
                        dedupePolicy = "content_hash",
                        fileConcurrency = null,
                        chunkConcurrency = null,
                        narrativeWindowSize = null,
                        narrativeOverlap = null,
                        factualTargetSize = null,
                    ),
                ).value
            assertEquals("imp_paste_1", pasted?.taskId)

            val uploaded =
                assertIs<ApiResult.Success<MemoryImportTaskSummary?>>(
                    repository.uploadFilesTask(
                        files =
                            listOf(
                                MemoryImportUploadFile("a.txt", "text/plain", "hello".toByteArray()),
                                MemoryImportUploadFile("b.md", "text/markdown", "# title".toByteArray()),
                            ),
                        name = "批量上传",
                        inputMode = "text",
                        scopeType = "global",
                        chatId = null,
                        llmEnabled = true,
                        dedupePolicy = "content_hash",
                        fileConcurrency = 2,
                        chunkConcurrency = 2,
                        narrativeWindowSize = null,
                        narrativeOverlap = null,
                        factualTargetSize = null,
                    ),
                ).value
            assertEquals("imp_up_1", uploaded?.taskId)
            val uploadReq = environment.server.requests().last { it.url.encodedPath == "/api/webui/memory/import/upload" }
            val bodyText = uploadReq.body?.utf8().orEmpty()
            assertTrue(bodyText.contains("payload_json"))
            assertTrue(bodyText.contains("a.txt"))
            assertTrue(bodyText.contains("b.md"))

            val chunks = assertIs<ApiResult.Success<MemoryImportChunksPage>>(repository.taskChunks("imp_up_1", "f1")).value
            assertEquals(1, chunks.items.size)
            assertEquals("示例分段", chunks.items.first().contentPreview)

            val retried = assertIs<ApiResult.Success<MemoryImportTaskSummary?>>(repository.retryTask("imp_up_1", fileConcurrency = 1)).value
            assertEquals("imp_up_1", retried?.retryParentTaskId)
        }

    @Test
    fun exportsDownloadsPreviewsInstallsAndUninstallsBundles(): Unit =
        runBlocking {
            val archiveBytes = "AMEMBUNDLE_BINARY_PAYLOAD".toByteArray()
            environment.server.on("POST", "/api/webui/memory/bundles/export") {
                FakeResponse(
                    body =
                        """{"success":true,"preview":false,"file_name":"pack_1.amembundle","size":25,"counts":{"paragraphs":10}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/bundles/download/pack_1.amembundle") {
                FakeResponse(
                    body = String(archiveBytes),
                    headers = listOf("Content-Type" to "application/octet-stream"),
                )
            }
            environment.server.on("POST", "/api/webui/memory/bundles/import") {
                FakeResponse(
                    body =
                        """{"success":true,"already_installed":false,"installation_id":"inst_1","content_level":"knowledge",""" +
                            """"package":{"name":"知识包","version":"1.0.0"},"inserted":{"paragraphs":10}}""",
                )
            }
            environment.server.on("DELETE", "/api/webui/memory/bundles/inst_1") {
                FakeResponse(
                    body =
                        """{"success":true,"installation_id":"inst_1","removed_memories":true,""" +
                            """"removed":{"paragraphs":10},"removed_images":0}""",
                )
            }

            val export =
                assertIs<ApiResult.Success<MemoryBundleExportResult>>(
                    repository.exportBundle(
                        contentLevel = "knowledge",
                        selectorType = "all",
                        selectorValue = null,
                        packageName = "知识包",
                        packageVersion = "1.0.0",
                        packageId = "pkg_1",
                        packageDescription = "测试",
                        packageAuthor = "tester",
                        includeVectors = false,
                        includeImages = false,
                        includeImageRelated = false,
                        preview = false,
                    ),
                ).value
            assertEquals("pack_1.amembundle", export.fileName)

            val downloadFile = tempFolder.newFile("downloaded.amembundle")
            val dl = assertIs<ApiResult.Success<TransferDownload>>(repository.downloadBundle("pack_1.amembundle", downloadFile)).value
            assertNotNull(dl)
            assertEquals("AMEMBUNDLE_BINARY_PAYLOAD", downloadFile.readText())

            val imported =
                assertIs<ApiResult.Success<MemoryBundleImportResult>>(
                    repository.importBundle(
                        bundleFile = downloadFile,
                        displayName = "pack_1.amembundle",
                        preview = false,
                        scopeType = "global",
                        chatId = null,
                        mode = "merge",
                    ),
                ).value
            assertEquals("inst_1", imported.installationId)
            assertEquals(10, imported.inserted["paragraphs"])

            val uninstalled = assertIs<ApiResult.Success<MemoryBundleUninstallResult>>(repository.uninstallBundle("inst_1")).value
            assertTrue(uninstalled.removedMemories)
            assertEquals(10, uninstalled.removed["paragraphs"])
        }
}
