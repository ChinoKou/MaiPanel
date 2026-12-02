package io.github.chinokou.maipanel.feature.apps.reasoning.ui

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryAppReasoningConfigStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.reasoning.data.ReasoningConstants
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRepository
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayToolMode
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.formatContextItemTimestamp
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.formatShortRecordTime
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.resolveDetailHeaderTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReasoningViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var configStore: InMemoryAppReasoningConfigStore
    private lateinit var repository: ReasoningRepository
    private val replayCalls: AtomicInteger = AtomicInteger(0)

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        configStore = InMemoryAppReasoningConfigStore()
        repository = ReasoningRepository(sessionController = environment.controller)

        environment.routeHandshake()
        environment.server.on("GET", "/api/webui/reasoning-process/stages") {
            FakeResponse(
                body =
                    """{"stages":["planner","replyer"],"stage_infos":[""" +
                        """{"name":"planner","session_count":2,"latest_modified_at":1730000000.0},""" +
                        """{"name":"replyer","session_count":1,"latest_modified_at":1729999900.0}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/reasoning-process/files") {
            val latestPageSize: Int =
                environment.server
                    .requests()
                    .lastOrNull { it.url.encodedPath == "/api/webui/reasoning-process/files" }
                    ?.url
                    ?.queryParameter("page_size")
                    ?.toIntOrNull()
                    ?: 50
            FakeResponse(
                body =
                    """{"total":1,"page":1,"page_size":$latestPageSize,"selected_session":"qq_group_100",""" +
                        """"session_infos":[{"name":"qq_group_100","platform":"qq",""" +
                        """"chat_type":"group","target_id":"100","display_name":"开发群"}],""" +
                        """"items":[{"stage":"planner","session_id":"qq_group_100",""" +
                        """"session_display_name":"开发群","stem":"1730000000000",""" +
                        """"timestamp":1730000000000,"model_name":"deepseek-chat","duration_ms":350.0,"total_tokens":512,""" +
                        """"selected_expressions":[{"situation":"打招呼","style":"元气问候"}],""" +
                        """"json_path":"planner/qq_group_100/1730000000000.json","text_path":"planner/qq_group_100/1730000000000.txt",""" +
                        """"html_path":"planner/qq_group_100/1730000000000.html"}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/reasoning-process/file") {
            val contentJson =
                """{"request":{"kind":"planner","selection_reason":"调用ID: parent-call-1\n规则匹配","call_id":"parent-call-1"},""" +
                    """"metadata":{"model_name":"deepseek-chat","duration_ms":350.0,"prompt_tokens":400,""" +
                    """"completion_tokens":112,"total_tokens":512,"prompt_cache_hit_tokens":300,"prompt_cache_miss_tokens":100},""" +
                    """"request_items":[{"item_type":"UserMessageItem","meta":{"item_id":"u1"},""" +
                    """"parts":[{"type":"text","text":"<message user=\"小红\">你好</message>"}]}],""" +
                    """"output_items":[{"item_type":"FunctionCallItem","meta":{"item_id":"fc1"},""" +
                    """"tool_call":{"call_id":"tc-99","func_name":"reply","args":{"text":"嗨"}}}]}"""
            val escaped = contentJson.replace("\\", "\\\\").replace("\"", "\\\"")
            FakeResponse(
                body = """{"path":"planner/qq_group_100/1730000000000.json","content":"$escaped","model_name":"deepseek-chat"}""",
            )
        }
        environment.server.on("GET", "/api/webui/reasoning-process/tool-call-records") {
            FakeResponse(
                body = """{"records":[{"call_id":"tc-99","stage":"replyer","session":"qq_group_100","stem":"1730000000100"}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/reasoning-process/tool-call-source") {
            FakeResponse(
                body = """{"record":{"call_id":"parent-call-1","stage":"planner","session":"qq_group_100","stem":"1729999999000"}}""",
            )
        }
        environment.server.on("GET", "/api/webui/config/model") {
            FakeResponse(
                body = """{"success":true,"config":{"models":[{"name":"deepseek-chat"},{"name":"gpt-4o"}]}}""",
            )
        }
        environment.server.on("POST", "/api/webui/reasoning-process/replay") {
            val idx = replayCalls.incrementAndGet()
            FakeResponse(
                body =
                    """{"success":true,"model_name":"gpt-4o","duration_ms":210.0,""" +
                        """"prompt_tokens":100,"completion_tokens":30,"total_tokens":130,""" +
                        """"output_items":[{"item_type":"AssistantMessageItem","meta":{"item_id":"o-$idx"},""" +
                        """"parts":[{"type":"text","text":"重放回复#$idx"}]}]}""",
            )
        }
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun loadsStagesOpensLaunchTargetTracksToolCallsExportsAnonymizedAndReplaysBatch() =
        runBlocking {
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await(description = "等待会话连接就绪") {
                if (environment.controller.activeSession.value != null) Unit else null
            }

            val vm =
                ReasoningViewModel(
                    profileStore = environment.profileStore,
                    configStore = configStore,
                    reasoningRepository = repository,
                    dispatchers = DefaultAppDispatchers,
                )

            await(description = "等待推理阶段目录自动加载完成") {
                if (vm.state.value.records.stageGroups
                        .isNotEmpty()
                ) {
                    Unit
                } else {
                    null
                }
            }
            assertEquals(
                "core",
                vm.state.value.records.stageGroups[0]
                    .key,
            )

            vm.applyLaunchArgs(
                stage = "planner",
                sessionId = "qq_group_100",
                stem = "1730000000000",
                returnToApp = ReasoningConstants.CHAT_APP_ID,
                returnSessionId = "qq_group_100",
                returnTabId = null,
            )
            await(description = "等待推理详情与工具调用双向追踪加载完成") {
                val rec = vm.state.value.records
                if (
                    rec.subPage == ReasoningSubPage.FileDetail &&
                    rec.parsedPrompt != null &&
                    rec.toolCallTargets.containsKey("tc-99") &&
                    rec.sourceRecordTarget != null
                ) {
                    Unit
                } else {
                    null
                }
            }
            val loadedRecords = vm.state.value.records
            assertEquals("replyer", loadedRecords.toolCallTargets["tc-99"]?.stage)
            assertEquals("1729999999000", loadedRecords.sourceRecordTarget?.stem)
            assertEquals(400, loadedRecords.detailPromptTokens)
            assertEquals(112, loadedRecords.detailCompletionTokens)
            assertEquals(512, loadedRecords.detailTotalTokens)
            assertEquals(300, loadedRecords.detailCacheHitTokens)
            assertEquals(100, loadedRecords.detailCacheMissTokens)
            assertEquals(
                1,
                loadedRecords.records
                    .first()
                    .selectedExpressions.size,
            )
            assertEquals(
                "打招呼",
                loadedRecords.records
                    .first()
                    .selectedExpressions
                    .first()
                    .situation,
            )

            val exportPair = vm.buildExportJsonContent()
            assertNotNull(exportPair)
            assertTrue(exportPair.first.endsWith("_anon.json"))
            assertFalse(exportPair.second.contains("小红"))
            assertTrue(exportPair.second.contains("用户A"))

            val copyAnonymized = vm.buildCopyJsonText()
            assertNotNull(copyAnonymized)
            assertFalse(copyAnonymized.contains("小红"))
            vm.updateEraseNicknameOnExport(false)
            await(description = "等待脱敏开关关闭生效") {
                if (!vm.state.value.config.eraseNicknameOnExport) Unit else null
            }
            val copyRaw = vm.buildCopyJsonText()
            assertNotNull(copyRaw)
            assertTrue(copyRaw.contains("小红"))

            vm.updatePageSize(20)
            await(description = "等待更新每页条数触发列表重载") {
                val latestReq =
                    environment.server
                        .requests()
                        .lastOrNull { it.url.encodedPath == "/api/webui/reasoning-process/files" }
                val matched =
                    latestReq?.url?.queryParameter("page_size") == "20" &&
                        latestReq.url.queryParameter("page") == "1" &&
                        vm.state.value.records.pageSize == 20
                if (matched) Unit else null
            }
            assertEquals(1, vm.state.value.records.page)

            vm.updateRecordFilters(session = "auto")
            await(description = "等待自动会话筛选生效且保留选择器状态") {
                val latestReq =
                    environment.server
                        .requests()
                        .lastOrNull {
                            it.url.encodedPath == "/api/webui/reasoning-process/files" &&
                                it.url.queryParameter("session") == "auto"
                        }
                val rec = vm.state.value.records
                if (latestReq != null && rec.selectedSession == "auto" && rec.resolvedSession == "qq_group_100") {
                    Unit
                } else {
                    null
                }
            }
            assertEquals("auto", vm.state.value.records.selectedSession)
            assertEquals("qq_group_100", vm.state.value.records.resolvedSession)

            vm.openReplayWorkbench()
            await(description = "等待重放工作台与模型清单加载完成") {
                if (
                    vm.state.value.records.subPage == ReasoningSubPage.ReplayWorkbench &&
                    vm.state.value.replay.activeTab == ReplayWorkbenchTab.Overview &&
                    vm.state.value.replay.availableModels
                        .contains("gpt-4o")
                ) {
                    Unit
                } else {
                    null
                }
            }
            vm.switchReplayTab(ReplayWorkbenchTab.Compose)
            await(description = "等待进入重放编排二级页") {
                if (vm.state.value.replay.activeTab == ReplayWorkbenchTab.Compose) Unit else null
            }
            assertTrue(vm.navigateBackInRecords())
            await(description = "等待从重放二级页返回工作台一级页") {
                if (
                    vm.state.value.records.subPage == ReasoningSubPage.ReplayWorkbench &&
                    vm.state.value.replay.activeTab == ReplayWorkbenchTab.Overview
                ) {
                    Unit
                } else {
                    null
                }
            }
            val addedItem = vm.insertReplayItem("UserMessageItem")
            await(description = "等待插入重放条目") {
                if (vm.state.value.replay.items.size == 2) Unit else null
            }
            val prependedTemplate = ReasoningSchemaParser.createTemplateReplayItem("SystemMessageItem", "sys-top")
            vm.insertReplayItemAt(prependedTemplate, 0)
            await(description = "等待指定位置插入重放条目") {
                if (vm.state.value.replay.items
                        .firstOrNull()
                        ?.id == "sys-top"
                ) {
                    Unit
                } else {
                    null
                }
            }
            assertEquals(
                listOf("sys-top", "u1", addedItem.id),
                vm.state.value.replay.items
                    .map { it.id },
            )
            vm.removeReplayItem("sys-top")
            await(description = "等待移除临时顶部条目") {
                if (vm.state.value.replay.items.size == 2) Unit else null
            }
            assertEquals(
                listOf("u1", addedItem.id),
                vm.state.value.replay.items
                    .map { it.id },
            )
            vm.moveReplayItem(addedItem.id, -1)
            await(description = "等待上移重放条目") {
                if (vm.state.value.replay.items
                        .firstOrNull()
                        ?.id == addedItem.id
                ) {
                    Unit
                } else {
                    null
                }
            }
            assertEquals(
                listOf(addedItem.id, "u1"),
                vm.state.value.replay.items
                    .map { it.id },
            )
            vm.reorderReplayItems(listOf("u1", addedItem.id))
            await(description = "等待重新排序重放条目") {
                if (vm.state.value.replay.items
                        .firstOrNull()
                        ?.id == "u1"
                ) {
                    Unit
                } else {
                    null
                }
            }
            assertEquals(
                listOf("u1", addedItem.id),
                vm.state.value.replay.items
                    .map { it.id },
            )
            vm.toggleReplayItemEnabled(addedItem.id)
            await(description = "等待切换重放条目启用状态") {
                if (!vm.state.value.replay.items
                        .last()
                        .enabled
                ) {
                    Unit
                } else {
                    null
                }
            }
            assertFalse(
                vm.state.value.replay.items
                    .last()
                    .enabled,
            )

            vm.updateReplayToolMode(ReplayToolMode.Disabled)
            vm.updateReplayModel("gpt-4o")
            vm.updateReplayRepeatCount(2)
            await(description = "等待重放参数更新") {
                val replay = vm.state.value.replay
                if (replay.repeatCount == 2 && replay.items.size == 2 && replay.toolMode == ReplayToolMode.Disabled) Unit else null
            }
            vm.runReplayBatch()
            await(description = "等待 2 次批量重放完成") {
                if (!vm.state.value.replay.running && vm.state.value.replay.outcomes.size == 2) Unit else null
            }
            assertEquals(2, replayCalls.get())
            assertTrue(
                vm.state.value.replay.outcomes
                    .all { it.success },
            )
            val disabledReplayBody =
                environment.server
                    .requests()
                    .last { it.url.encodedPath == "/api/webui/reasoning-process/replay" }
                    .body
                    ?.utf8()
                    .orEmpty()
            assertTrue(disabledReplayBody.contains("\"tool_definitions\":[]"))
            assertFalse(disabledReplayBody.contains(addedItem.id))
            assertTrue(disabledReplayBody.contains("u1"))

            val addedTool = vm.addBlankReplayTool()
            await(description = "等待新增自定义工具生效") {
                val replay = vm.state.value.replay
                if (replay.toolMode == ReplayToolMode.Custom && replay.tools.any { it.id == addedTool.id }) Unit else null
            }
            assertEquals(ReplayToolMode.Custom, vm.state.value.replay.toolMode)
            vm.updateReplayRepeatCount(1)
            vm.runReplayBatch()
            await(description = "等待自定义工具重放完成") {
                if (
                    !vm.state.value.replay.running &&
                    replayCalls.get() == 3 &&
                    vm.state.value.replay.outcomes.size == 1
                ) {
                    Unit
                } else {
                    null
                }
            }
            val customReplayBody =
                environment.server
                    .requests()
                    .last { it.url.encodedPath == "/api/webui/reasoning-process/replay" }
                    .body
                    ?.utf8()
                    .orEmpty()
            assertTrue(customReplayBody.contains(addedTool.name))

            vm.appendOutcomeOutputsToReplay(1)
            await(description = "等待重放输出追加到编排") {
                val replay = vm.state.value.replay
                if (replay.activeTab == ReplayWorkbenchTab.Compose && replay.items.size == 3) Unit else null
            }
            assertEquals(ReplayWorkbenchTab.Compose, vm.state.value.replay.activeTab)
            assertEquals(3, vm.state.value.replay.items.size)
            assertEquals(
                "重放回复#3",
                vm.state.value.replay.items
                    .last()
                    .textContent,
            )

            val returnDest = vm.buildReturnDestination()
            assertEquals(
                AppDestination(
                    appId = ReasoningConstants.CHAT_APP_ID,
                    args = mapOf(AppLaunchKeys.SESSION_ID to "qq_group_100"),
                ),
                returnDest,
            )
            assertNull(vm.buildReturnDestination())
        }

    @Test
    fun contextTimestampAndDetailTabsCalculateExpectedMobileGroups() {
        assertEquals("12:00:00", formatContextItemTimestamp("2025-11-08T12:00:00.123456+08:00"))
        assertEquals("09:05", formatContextItemTimestamp("09:05"))
        assertEquals("", formatContextItemTimestamp("1970-01-01T00:00:00Z"))
        assertEquals("", formatContextItemTimestamp("  "))

        val summaryWithTextHtml =
            ReasoningRecordSummary(
                stage = "planner",
                sessionId = "s1",
                sessionDisplayName = "群聊",
                stem = "1",
                timestampMillis = 1_000L,
                displayTitle = "",
                actionPreview = "",
                outputPreview = "",
                modelName = "m1",
                durationMs = null,
                promptTokens = null,
                completionTokens = null,
                totalTokens = null,
                textPath = "a.txt",
                htmlPath = "a.html",
                jsonPath = "a.json",
                relatedJsonPaths = emptyList(),
            )
        val fullPrompt =
            ReasoningSchemaParser.parseStructuredPrompt(
                """
                {
                  "request": {"kind": "planner"},
                  "metadata": {"model_name": "m1", "created_at": "2025-11-08T12:00:00+08:00"},
                  "request_items": [{"item_type":"UserMessageItem","meta":{"item_id":"u1"},"parts":[{"type":"text","text":"hi"}]}],
                  "output_items": [],
                  "tool_definitions": [{"type":"function","function":{"name":"stop","description":"end"}}],
                  "generation_attempts": [{"attempt_id":"a1","status":"succeeded","duration_ms":100.0}]
                }
                """.trimIndent(),
            )
        assertNotNull(fullPrompt)
        assertEquals("12:00:00", resolveDetailHeaderTime(fullPrompt, 1_730_000_000_000L))
        val outputFallbackPrompt =
            ReasoningSchemaParser.parseStructuredPrompt(
                """
                {
                  "request": {"kind": "planner"},
                  "metadata": {"model_name": "m1"},
                  "request_items": [],
                  "output_items": [{"item_type":"AssistantMessageItem","meta":{"item_id":"o1","timestamp":"2025-11-08T12:01:05+08:00"},"parts":[]}]
                }
                """.trimIndent(),
            )
        assertEquals("12:01:05", resolveDetailHeaderTime(outputFallbackPrompt, 1_730_000_000_000L))
        assertEquals(formatShortRecordTime(1_730_000_000_000L), resolveDetailHeaderTime(null, 1_730_000_000_000L))

        val fullTabs =
            availableReasoningDetailTabs(
                ReasoningRecordsUiState(selectedRecord = summaryWithTextHtml, parsedPrompt = fullPrompt),
            )
        assertEquals(
            listOf(
                ReasoningDetailTab.Overview,
                ReasoningDetailTab.Context,
                ReasoningDetailTab.Tools,
                ReasoningDetailTab.PlainText,
                ReasoningDetailTab.HtmlSnapshot,
            ),
            fullTabs,
        )

        val plainOnly =
            availableReasoningDetailTabs(
                ReasoningRecordsUiState(
                    selectedRecord = summaryWithTextHtml.copy(htmlPath = null, jsonPath = null),
                    parsedPrompt = null,
                ),
            )
        assertEquals(listOf(ReasoningDetailTab.PlainText), plainOnly)
    }

    @Test
    fun switchingProfileDuringConnectingDoesNotCrashAndReloadsAfterReady() =
        runBlocking {
            FakeMaiBotServer().apply { start() }.use { secondServer ->
                val healthEntered = CountDownLatch(1)
                val allowHealthFinish = CountDownLatch(1)
                secondServer.on("GET", "/api/webui/health") {
                    healthEntered.countDown()
                    allowHealthFinish.await(5, TimeUnit.SECONDS)
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                }
                environment.routeVersion(target = secondServer)
                environment.routeAuthCheck(target = secondServer)
                environment.routeSetupStatus(target = secondServer)
                secondServer.on("GET", "/api/webui/reasoning-process/stages") {
                    FakeResponse(
                        body =
                            """{"stages":["planner"],"stage_infos":[""" +
                                """{"name":"planner","session_count":5,"latest_modified_at":1730000100.0}]}""",
                    )
                }

                environment.seedProfile(id = "p1", accessToken = Secret.of("tok-1"))
                val secondProfile =
                    environment.seedProfile(
                        id = "p2",
                        target = secondServer,
                        current = false,
                        accessToken = Secret.of("tok-2"),
                    )
                environment.controller.connect()
                await(description = "等待实例 p1 就绪") {
                    if (environment.controller.readyProfileId.value
                            ?.value == "p1"
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                val vm =
                    ReasoningViewModel(
                        profileStore = environment.profileStore,
                        configStore = configStore,
                        reasoningRepository = repository,
                        dispatchers = DefaultAppDispatchers,
                    )
                await(description = "等待实例 p1 阶段列表加载完成") {
                    if (vm.state.value.records.stageGroups
                            .isNotEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                val switchJob = async(Dispatchers.Default) { environment.controller.selectProfile(secondProfile.id) }
                assertTrue(healthEntered.await(5, TimeUnit.SECONDS), "切换实例握手应进入 health 请求")
                await(description = "等待会话进入 Connecting 且旧阶段数据清空") {
                    if (
                        environment.controller.state.value is SessionState.Connecting &&
                        environment.controller.activeSession.value == null &&
                        vm.state.value.records.stageGroups
                            .isEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                allowHealthFinish.countDown()
                switchJob.await()
                await(description = "等待实例 p2 就绪并重新加载阶段列表") {
                    if (
                        environment.controller.readyProfileId.value == secondProfile.id &&
                        vm.state.value.records.stageGroups
                            .firstOrNull()
                            ?.stages
                            ?.singleOrNull()
                            ?.sessionCount == 5
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
            }
        }

    @Test
    fun loadsCapturedRealReasoningFlow() =
        runBlocking {
            val realEnv = TestSessionEnvironment()
            try {
                val realConfigStore = InMemoryAppReasoningConfigStore()
                val realRepo = ReasoningRepository(sessionController = realEnv.controller)
                realEnv.routeHandshake()
                realEnv.server.on("GET", "/api/webui/reasoning-process/stages") {
                    FakeResponse(body = Fixtures.read("reasoning", "stages-real"))
                }
                realEnv.server.on("GET", "/api/webui/reasoning-process/files") {
                    FakeResponse(body = Fixtures.read("reasoning", "files-real"))
                }
                realEnv.server.on("GET", "/api/webui/reasoning-process/file") {
                    FakeResponse(body = Fixtures.read("reasoning", "file-real"))
                }
                realEnv.server.on("GET", "/api/webui/reasoning-process/tool-call-records") {
                    FakeResponse(body = Fixtures.read("reasoning", "tool-call-records-real"))
                }
                realEnv.server.on("GET", "/api/webui/reasoning-process/tool-call-source") {
                    FakeResponse(body = Fixtures.read("reasoning", "tool-call-source-real"))
                }
                realEnv.server.on("GET", "/api/webui/config/model") {
                    FakeResponse(body = """{"success":true,"config":{"models":[{"name":"maipanel-mock-chat"}]}}""")
                }
                realEnv.server.on("POST", "/api/webui/reasoning-process/replay") {
                    FakeResponse(body = Fixtures.read("reasoning", "replay-real"))
                }

                realEnv.seedProfile(accessToken = Secret.of("tok"))
                realEnv.controller.connect()
                await(description = "等待会话连接就绪") {
                    if (realEnv.controller.activeSession.value != null) Unit else null
                }

                val vm =
                    ReasoningViewModel(
                        profileStore = realEnv.profileStore,
                        configStore = realConfigStore,
                        reasoningRepository = realRepo,
                        dispatchers = DefaultAppDispatchers,
                    )

                await(description = "等待真实阶段列表加载完成") {
                    val stages =
                        vm.state.value.records.stageGroups
                            .flatMap { it.stages }
                    if (stages.any { it.name == "planner" }) Unit else null
                }

                vm.openStageFiles("planner")
                await(description = "等待真实 planner 文件列表加载完成") {
                    if (vm.state.value.records.records
                            .isNotEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
                val firstRecord =
                    vm.state.value.records.records
                        .first()
                vm.selectRecord(firstRecord, openDetailPage = true)
                await(description = "等待真实推理详情与工具追踪加载完成") {
                    val rec = vm.state.value.records
                    if (
                        rec.subPage == ReasoningSubPage.FileDetail &&
                        rec.parsedPrompt != null &&
                        rec.toolCallTargets.isNotEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
                val parsed = assertNotNull(vm.state.value.records.parsedPrompt)
                assertTrue(parsed.requestItems.isNotEmpty())
                assertTrue(parsed.outputItems.isNotEmpty())

                vm.openReplayWorkbench()
                await(description = "等待真实重放工作台就绪") {
                    if (
                        vm.state.value.records.subPage == ReasoningSubPage.ReplayWorkbench &&
                        vm.state.value.replay.items
                            .isNotEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
                vm.updateReplayRepeatCount(1)
                vm.runReplayBatch()
                await(description = "等待真实重放样本返回结果") {
                    val replay = vm.state.value.replay
                    if (!replay.running && replay.outcomes.size == 1) Unit else null
                }
                val outcome =
                    vm.state.value.replay.outcomes
                        .single()
                assertTrue(outcome.success, "真实重放样本应标记为成功")
                assertTrue(outcome.outputItems.isNotEmpty(), "真实重放样本应解析出 output_items")
            } finally {
                realEnv.close()
            }
        }
}
