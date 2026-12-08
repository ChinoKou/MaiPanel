package io.github.chinokou.maipanel.feature.apps.memory.ui

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.InMemoryAppMemoryConfigStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryExploreRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGovernanceRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphEdgeSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphNodeSummary
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryGraphSnapshot
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImportBundleRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryNavigationTarget
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfilesRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordsRepository
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRuntimeRepository
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.cleanProfileMarkdownBody
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.extractProfilePreviewText
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta
import io.github.chinokou.maipanel.feature.apps.memory.ui.explore.filterForCanvas
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MemoryNavigationAndPollingTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var configStore: InMemoryAppMemoryConfigStore
    private lateinit var viewModel: MemoryShellViewModel

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        configStore = InMemoryAppMemoryConfigStore()
        environment.routeHandshake()

        environment.server.on("GET", "/api/webui/memory/runtime/config") {
            FakeResponse(
                body =
                    """{"success":true,"memory_enabled":true,"runtime_ready":true,""" +
                        """"retrieval_ready":true,"vector_rebuild_required":false}""",
            )
        }
        environment.server.on("GET", "/api/webui/person/stats/summary") {
            FakeResponse(
                body = """{"success":true,"data":{"total":18,"known":12,"unknown":6,"platforms":{"qq":18}}}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/images/status") {
            FakeResponse(
                body =
                    """{"success":true,"status":"ready","stats":{"asset_count":5,"ready_vector_count":5,"observation_count":4}}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/episodes/status") {
            FakeResponse(
                body = """{"success":true,"counts":{"pending":1,"running":0,"done":9,"failed":0}}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/records/search") {
            FakeResponse(
                body =
                    """{"success":true,"query":"","count":1,"counts":{"paragraph":1},""" +
                        """"items":[{"type":"paragraph","id":"p1","title":"初始记录","summary":"测试内容"}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/records/detail") {
            FakeResponse(
                body =
                    """{"success":true,"record":{"type":"paragraph","id":"p1","title":"初始记录","summary":"测试内容"},""" +
                        """"available_actions":["graph"]}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/import/chat-targets") {
            FakeResponse(body = """{"success":true,"data":[{"chat_id":"g1","chat_name":"测试群"}]}""")
        }
        environment.server.on("GET", "/api/webui/memory/profiles") {
            FakeResponse(
                body =
                    """{"success":true,"count":1,"items":[""" +
                        """{"person_id":"person_42","person_name":"小橘","profile_version":2,"profile_text":"爱喝茶"}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/person/person_42") {
            FakeResponse(
                body =
                    """{"success":true,"data":{"id":42,"is_known":true,"person_id":"person_42",""" +
                        """"person_name":"小橘","platform":"qq","user_id":"10086","nickname":"橘子","know_times":7}}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/profiles/query") {
            FakeResponse(
                body = """{"success":true,"person_id":"person_42","person_name":"小橘","profile_version":2,"profile_text":"爱喝茶"}""",
            )
        }
        environment.server.on("GET", "/api/webui/memory/profiles/person_42/aliases") {
            FakeResponse(body = """{"success":true,"person_id":"person_42","primary_name":"小橘"}""")
        }
        environment.server.on("GET", "/api/webui/memory/profiles/person_42/evidence") {
            FakeResponse(body = """{"success":true,"person_id":"person_42","person_name":"小橘","evidence_count":0,"evidence":[]}""")
        }
        environment.server.on("GET", "/api/webui/memory/facts") {
            FakeResponse(body = """{"success":true,"items":[]}""")
        }
        environment.server.on("GET", "/api/webui/memory/graph/paragraph-detail") {
            FakeResponse(body = """{"success":true,"paragraph":{"hash":"ph_7","content":"段落正文","source":"chat:g1"}}""")
        }

        viewModel =
            MemoryShellViewModel(
                recordsRepository = MemoryRecordsRepository(environment.controller),
                profilesRepository = MemoryProfilesRepository(environment.controller),
                exploreRepository = MemoryExploreRepository(environment.controller),
                importBundleRepository = MemoryImportBundleRepository(environment.controller),
                governanceRepository = MemoryGovernanceRepository(environment.controller),
                runtimeRepository = MemoryRuntimeRepository(environment.controller),
                configStore = configStore,
                profileStore = environment.profileStore,
                sessionController = environment.controller,
                alertNotifier = environment.alertNotifier,
                clock = environment.clock,
                dispatchers = environment.dispatchers,
            )
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun loadsWorkbenchSummaryAndNavigatesMultiLevelHistoryAndLaunchArgs(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/graph") {
                FakeResponse(body = """{"success":true,"total_nodes":1,"total_edges":0,"nodes":[{"id":"小明","name":"小明"}],"edges":[]}""")
            }
            environment.server.on("GET", "/api/webui/memory/import/tasks") {
                FakeResponse(
                    body = """{"success":true,"settings":{"poll_interval_ms":1500},"items":[]}""",
                )
            }
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            await("workbench summary loaded") {
                viewModel.state.value.search.personStats
                    .takeIf { it.total == 18 }
            }
            assertEquals(MemorySubPage.None, viewModel.state.value.subPage)
            assertEquals(
                5,
                viewModel.state.value.explore.imageStatus
                    ?.assetCount,
            )
            assertEquals(1, viewModel.state.value.governance.episodeStatus.pending)

            // 从一级工作台进入记忆检索专页 -> 记录详情 -> 人物画像 -> 事实编辑，并验证逐级返回
            viewModel.openRecordsSearch()
            await("records loaded") {
                viewModel.state.value.search.recordsContent as? ContentState.Content
            }
            assertEquals(MemorySubPage.RecordsSearch, viewModel.state.value.subPage)

            viewModel.navigateTo(MemoryNavigationTarget.OpenRecordDetail("paragraph", "p1"))
            await("record detail opened") {
                viewModel.state.value.subPage as? MemorySubPage.RecordDetail
            }

            viewModel.consumeLaunchArgs(mapOf(MemoryConstants.LAUNCH_ARG_PERSON_ID to "person_42"))
            val profileSub =
                await("profile detail opened") {
                    viewModel.state.value.subPage as? MemorySubPage.ProfileDetail
                }
            assertEquals("person_42", profileSub.personId)
            val basicPerson =
                await("basic person info merged into profile detail") {
                    viewModel.state.value.search.profileBasicPerson
                }
            assertEquals("10086", basicPerson.userId)

            viewModel.openNewFactEditor("person", "person_42")
            assertEquals(MemorySubPage.FactEditor, viewModel.state.value.subPage)
            assertFalse(viewModel.state.value.needsLeaveGuard)
            viewModel.updateFactDraft { it.copy(factKey = "hobby", valueText = "喝茶") }
            assertTrue(viewModel.state.value.needsLeaveGuard)

            // 逐级回退验证：FactEditor -> ProfileDetail -> RecordDetail -> RecordsSearch -> None
            viewModel.closeSubPage()
            assertEquals(MemorySubPage.ProfileDetail("person_42"), viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertEquals(MemorySubPage.RecordDetail("paragraph", "p1"), viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertEquals(MemorySubPage.RecordsSearch, viewModel.state.value.subPage)
            viewModel.closeSubPage()
            assertEquals(MemorySubPage.None, viewModel.state.value.subPage)

            // 跨视角路由至全屏图谱并聚焦证据段落；关闭详情弹窗后证据视图与 activeEvidenceGraph 必须继续保留
            viewModel.navigateTo(MemoryNavigationTarget.OpenGraphFocus(paragraphHash = "ph_7"))
            await("graph paragraph inspected") {
                viewModel.state.value.explore.selectedParagraphDetail
                    ?.takeIf { it.hash == "ph_7" }
            }
            assertEquals(MemorySubPage.GraphFull, viewModel.state.value.subPage)
            assertEquals(GraphCanvasViewMode.EvidenceGraph, viewModel.state.value.explore.graphViewMode)

            val fakeEvidence =
                io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryEvidenceGraph(
                    nodes = emptyList(),
                    edges = emptyList(),
                    focusEntities = listOf("小明"),
                )
            viewModel.activateEvidenceGraph(fakeEvidence, "小明")
            viewModel.dismissGraphDetail()
            assertEquals(GraphCanvasViewMode.EvidenceGraph, viewModel.state.value.explore.graphViewMode)
            assertEquals(fakeEvidence, viewModel.state.value.explore.activeEvidenceGraph)
            assertEquals("小明", viewModel.state.value.explore.activeEvidenceLabel)
        }

    @Test
    fun emitsSingleTerminalNotificationForCompletedImportTask(): Unit =
        runBlocking {
            val pollCount = AtomicInteger(0)
            environment.server.on("GET", "/api/webui/memory/graph") {
                FakeResponse(body = """{"success":true,"total_nodes":1,"total_edges":0,"nodes":[{"id":"小明","name":"小明"}],"edges":[]}""")
            }
            environment.server.on("GET", "/api/webui/memory/import/tasks") {
                val n = pollCount.incrementAndGet()
                val status = if (n == 1) "running" else "completed"
                val progress = if (n == 1) 0.5 else 1.0
                val doneChunks = if (n == 1) 1 else 2
                FakeResponse(
                    body =
                        """{"success":true,"settings":{"poll_interval_ms":1500},"items":[""" +
                            """{"task_id":"imp_done_1","source":"paste","status":"$status",""" +
                            """"progress":$progress,"total_chunks":2,"done_chunks":$doneChunks}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/import/settings") {
                FakeResponse(body = """{"success":true,"settings":{"poll_interval_ms":1500}}""")
            }

            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
            await("initial running task loaded") {
                val content = viewModel.state.value.transfer.tasksContent as? ContentState.Content
                content?.takeIf { it.value.firstOrNull()?.status == "running" }
            }

            // 进入导入队列专页并开启前台轮询，触发从 running 到 completed 的状态跃迁
            viewModel.openImportQueue()
            viewModel.setPollingActive(true)

            val alerts =
                await("terminal task alert emitted", timeoutMillis = 6_000L) {
                    environment.alertNotifier.alerts.takeIf { it.isNotEmpty() }
                }
            assertEquals(1, alerts.size)
            assertEquals(MemoryConstants.TASK_NOTIFICATION_CHANNEL_ID, alerts.first().channelId)
            assertTrue(alerts.first().title.contains("结束"))

            // 再次手工刷新同一已终态任务不得重复发出通知
            viewModel.loadImportTasks()
            await("second reload settled") {
                val content = viewModel.state.value.transfer.tasksContent as? ContentState.Content
                content?.takeIf { it.value.firstOrNull()?.status == "completed" }
            }
            assertEquals(1, environment.alertNotifier.alerts.size)
            assertIs<ContentState.Content<*>>(viewModel.state.value.transfer.tasksContent)
        }

    @Test
    fun autoExpandsGraphWhenInitialSliceHasZeroEdgesAndFiltersIsolatedNodes(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/import/tasks") {
                FakeResponse(body = """{"success":true,"items":[]}""")
            }
            val graphCalls = AtomicInteger(0)
            environment.server.on("GET", "/api/webui/memory/graph") {
                if (graphCalls.incrementAndGet() == 1) {
                    FakeResponse(
                        body =
                            """{"success":true,"total_nodes":120,"total_edges":1,""" +
                                """"nodes":[{"id":"孤立节点A","name":"孤立节点A"},{"id":"孤立节点B","name":"孤立节点B"}],"edges":[]}""",
                    )
                } else {
                    FakeResponse(
                        body =
                            """{"success":true,"total_nodes":120,"total_edges":1,""" +
                                """"nodes":[{"id":"孤立节点A","name":"孤立节点A"},{"id":"小明","name":"小明"},{"id":"小红","name":"小红"}],""" +
                                """"edges":[{"source":"小明","target":"小红","label":"合作 +2","weight":1.0,"relation_count":2,"evidence_count":8}]}""",
                    )
                }
            }

            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            viewModel.openGraphFullScreen()
            val graphState =
                await("expanded graph loaded") {
                    (viewModel.state.value.explore.graphContent as? ContentState.Content)?.value?.takeIf { it.edges.isNotEmpty() }
                }
            assertEquals(1, graphState.edges.size)
            assertEquals(3, graphState.nodes.size)

            val connectedOnly = graphState.filterForCanvas(connectedOnly = true)
            assertEquals(setOf("小明", "小红"), connectedOnly.nodes.map { it.id }.toSet())

            val unfiltered =
                MemoryGraphSnapshot(
                    totalNodes = 3,
                    totalEdges = 1,
                    nodes =
                        listOf(
                            MemoryGraphNodeSummary(id = "isolated", name = "isolated", attributesPretty = ""),
                            MemoryGraphNodeSummary(id = "A", name = "A", attributesPretty = ""),
                            MemoryGraphNodeSummary(id = "B", name = "B", attributesPretty = ""),
                        ),
                    edges =
                        listOf(
                            MemoryGraphEdgeSummary(
                                id = "e1",
                                source = "A",
                                target = "B",
                                weight = 1.0,
                                label = "关联",
                                relationCount = 1,
                                evidenceCount = 1,
                                relationHashes = emptyList(),
                                predicates = listOf("关联"),
                            ),
                        ),
                ).filterForCanvas(connectedOnly = false)
            assertEquals(3, unfiltered.nodes.size)
        }

    @Test
    fun formatsProfilePreviewAndStatusLabelsCleanly() {
        val rawMarkdown =
            """
            # 人物画像
            人物ID: 0123456789abcdef0123456789abcdef
            主称呼: 小林
            别名: 林林、小林
            ## 关系设定
            - 暂无
            ## 稳定了解
            - 喜欢喝茶，平时看技术文档。
            """.trimIndent()
        val preview = extractProfilePreviewText(rawMarkdown)
        assertFalse(preview.contains("人物ID"))
        assertFalse(preview.contains("# 人物画像"))
        assertFalse(preview.contains("主称呼"))
        assertFalse(preview.contains("暂无"))
        assertTrue(preview.contains("喜欢喝茶"))

        val cleanedBody = cleanProfileMarkdownBody(rawMarkdown)
        assertFalse(cleanedBody.contains("人物ID"))
        assertTrue(cleanedBody.contains("## 稳定了解"))

        assertEquals("生效中", formatRecordStatusLabel("active"))
        assertEquals("已撤回", formatRecordStatusLabel("retracted"))

        val (runningLabel, runningStatus) = formatTaskStatusMeta("running")
        assertEquals("运行中", runningLabel)
        assertEquals(MaiStatus.Info, runningStatus)
        val (failedLabel, failedStatus) = formatTaskStatusMeta("failed")
        assertEquals("失败", failedLabel)
        assertEquals(MaiStatus.Danger, failedStatus)
    }

    @Test
    fun runSelfCheckUpdatesInlineReportWithoutGlobalFeedback(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/import/tasks") {
                FakeResponse(body = """{"success":true,"items":[]}""")
            }
            environment.server.on("POST", "/api/webui/memory/runtime/self-check/refresh") {
                FakeResponse(
                    body =
                        """{"success":true,"report":{"ok":true,"code":"ok","message":"向量编码与存储维度一致",""" +
                            """"configured_dimension":1536,"encoded_dimension":1536,"vector_store_dimension":1536,"elapsed_ms":18.5}}""",
                )
            }

            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }

            viewModel.runSelfCheck(refresh = true)
            val report =
                await("self check report populated") {
                    viewModel.state.value.runtime.selfCheckReport
                }
            assertTrue(report.ok)
            assertEquals("向量编码与存储维度一致", report.message)
            assertEquals(1536, report.encodedDimension)
            assertFalse(viewModel.state.value.runtime.selfChecking)
            assertEquals(null, viewModel.state.value.runtime.selfCheckError)
            assertEquals(null, viewModel.state.value.feedback)
        }
}
