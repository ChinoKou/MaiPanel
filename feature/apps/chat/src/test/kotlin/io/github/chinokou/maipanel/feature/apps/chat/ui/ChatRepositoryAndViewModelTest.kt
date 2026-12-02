package io.github.chinokou.maipanel.feature.apps.chat.ui

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.chat.ChatSessionListResponseDto
import io.github.chinokou.maipanel.core.contract.files.FileTextPageDto
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatConfigStore
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatMessageStore
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatObserveEventStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.InMemoryChatMediaCacheStore
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatAdapterOverrideAction
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatCollector
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveCollector
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionInfo
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionMatcher
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatRepository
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ChatRepositoryAndViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var messageStore: InMemoryAppChatMessageStore
    private lateinit var observeEventStore: InMemoryAppChatObserveEventStore
    private lateinit var configStore: InMemoryAppChatConfigStore
    private lateinit var mediaCache: InMemoryChatMediaCacheStore
    private lateinit var coordinator: RealtimeCoordinator
    private lateinit var collector: ChatCollector
    private lateinit var observeCollector: ChatObserveCollector
    private lateinit var repository: ChatRepository

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        messageStore = InMemoryAppChatMessageStore(clock = environment.clock)
        observeEventStore = InMemoryAppChatObserveEventStore(clock = environment.clock)
        configStore = InMemoryAppChatConfigStore()
        mediaCache = InMemoryChatMediaCacheStore()
        collector =
            ChatCollector(
                chatMessageStore = messageStore,
                chatConfigStore = configStore,
                preferencesStore = environment.preferencesStore,
                mediaCacheStore = mediaCache,
                alertNotifier = RecordingRealtimeAlertNotifier(),
                logger = environment.logger,
                clock = environment.clock,
                dispatchers = DefaultAppDispatchers,
            )
        observeCollector =
            ChatObserveCollector(
                eventStore = observeEventStore,
                configStore = configStore,
                preferencesStore = environment.preferencesStore,
                alertNotifier = RecordingRealtimeAlertNotifier(),
                logger = environment.logger,
                clock = environment.clock,
                dispatchers = DefaultAppDispatchers,
            )
        coordinator =
            RealtimeCoordinator(
                sessionController = environment.controller,
                preferencesStore = environment.preferencesStore,
                backgroundKeepAliveController = environment.backgroundKeepAliveController,
                dispatchers = DefaultAppDispatchers,
                logger = environment.logger,
                collectors = setOf(collector, observeCollector),
            )
        repository = ChatRepository(sessionController = environment.controller, mediaCacheStore = mediaCache)

        environment.routeHandshake()
        environment.server.on("GET", "/api/chat/info") {
            FakeResponse(body = """{"bot_name":"小麦","platform":"webui","active_sessions":1}""")
        }
        environment.server.on("GET", "/api/webui/config/bot") {
            FakeResponse(body = """{"success":true,"config":{"files":{"enabled":true}}}""")
        }
        environment.server.on("GET", "/api/chat/sessions") {
            FakeResponse(
                body =
                    """{"success":true,"total":1,"sessions":[{""" +
                        """"session_id":"sess-qq-100","display_name":"开发测试群","chat_type":"group",""" +
                        """"platform":"qq","target_id":"100","group_id":"100","message_count":12,""" +
                        """"expression_count":3,"jargon_count":2,"last_active_at":1700000100.0}]}""",
            )
        }
        environment.server.on("POST", "/api/chat/sessions/adapter-status") {
            FakeResponse(
                body =
                    """{"success":true,"statuses":{"sess-qq-100":{"allowed":true,"reason":"全局默认放行"}}}""",
            )
        }
        environment.server.on("GET", "/api/chat/adapters/policy/defaults") {
            FakeResponse(body = """{"success":true,"defaults":{"group":"allow","private":"block"}}""")
        }
        environment.server.on("GET", "/api/chat/sessions/sess-qq-100") {
            FakeResponse(body = sampleStreamDetailResponse(talkFreq = 0.6))
        }
        environment.server.on("PUT", "/api/chat/sessions/sess-qq-100/talk-frequency") {
            FakeResponse(body = sampleStreamDetailResponse(talkFreq = 0.85))
        }
        environment.server.on("PUT", "/api/chat/sessions/sess-qq-100/adapters/policy") {
            FakeResponse(body = sampleStreamDetailResponse(talkFreq = 0.85))
        }
        environment.server.on("DELETE", "/api/chat/sessions/sess-qq-100") {
            FakeResponse(
                body =
                    """{"success":true,"session_id":"sess-qq-100","deleted_total":18,""" +
                        """"jargons":{"deleted":1,"unlinked":2},"items":[{"key":"messages","label":"消息","count":15}]}""",
            )
        }
        environment.server.on("GET", "/api/webui/reasoning-process/active-context") {
            FakeResponse(
                body =
                    """{"runtime_active":true,"memory":["聊到周末郊游"],"expressions":["哈哈"],"jargon":[{"name":"yyds","meaning":"很强"}],"tools":["search"]}""",
            )
        }
    }

    @After
    fun tearDown() {
        coordinator.close()
        environment.close()
    }

    @Test
    fun loadsObservedStreamsUpdatesSettingsAndBuildsReasoningJumpWithReturnTarget() =
        runBlocking {
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await(description = "等待会话就绪") {
                if (environment.controller.activeSession.value != null) Unit else null
            }

            val vm =
                ChatViewModel(
                    profileStore = environment.profileStore,
                    preferencesStore = environment.preferencesStore,
                    chatMessageStore = messageStore,
                    chatConfigStore = configStore,
                    mediaCacheStore = mediaCache,
                    realtimeCoordinator = coordinator,
                    chatCollector = collector,
                    chatObserveCollector = observeCollector,
                    chatRepository = repository,
                    clock = environment.clock,
                    dispatchers = DefaultAppDispatchers,
                )

            await(description = "等待外部聊天流与配置加载完成") {
                if (vm.state.value.observedStreams.size == 1 && vm.state.value.filesFeatureEnabled) Unit else null
            }
            val obs =
                vm.state.value.observedStreams
                    .single()
            assertEquals("开发测试群", obs.stream.displayName)
            assertEquals(true, obs.stream.adapterAllowed)

            // 验证外部聊天流选择与 active-context 拉取
            vm.selectObservedStream("sess-qq-100")
            vm.openObserveAuxPanel(ChatObserveAuxPanel.ActiveContext)
            await(description = "等待活跃上下文拉取完成") {
                vm.state.value.observe.activeContext
                    ?.takeIf { it.runtimeActive && it.tools == listOf("search") }
            }

            // 验证点击「查看推理」构造带返回参数的 reasoning 跳转目标
            val dest = vm.buildReasoningDestination("/api/webui/reasoning/html?path=planner%2Fsess-qq-100%2F2026_r1.html")
            assertEquals(
                AppDestination(
                    appId = ChatConstants.REASONING_APP_ID,
                    args =
                        mapOf(
                            AppLaunchKeys.STAGE to "planner",
                            AppLaunchKeys.SESSION_ID to "sess-qq-100",
                            AppLaunchKeys.STEM to "2026_r1",
                            AppLaunchKeys.RETURN_TO_APP to ChatConstants.APP_ID,
                            AppLaunchKeys.RETURN_SESSION_ID to "sess-qq-100",
                        ),
                ),
                dest,
            )

            // 验证带参启动直达互动会话
            vm.applyLaunchArgs(tabId = "virtual-99")
            await(description = "等待带参启动切换到目标会话") {
                if (
                    vm.state.value.subPage == ChatSubPage.Conversation &&
                    vm.state.value.activeSelection == ChatActiveSelection.InteractiveTab("virtual-99")
                ) {
                    Unit
                } else {
                    null
                }
            }

            // 验证打开单流设置与保存频率规则
            vm.openStreamSettings("sess-qq-100")
            await(description = "等待聊天流详情加载完成") {
                if (vm.state.value.streamSettings.detail != null) Unit else null
            }
            assertEquals("allow", vm.state.value.streamSettings.defaultGroupAction)
            assertEquals("block", vm.state.value.streamSettings.defaultPrivateAction)

            vm.saveTalkFrequencyRule(previousTime = null, time = "09:00-23:00", value = 0.85)
            await(description = "等待发言频率保存回显") {
                if (vm.state.value.streamSettings.detail
                        ?.talkFrequency
                        ?.effectiveValue == 0.85
                ) {
                    Unit
                } else {
                    null
                }
            }

            val adapterRes = repository.updateSessionAdapterPolicy("sess-qq-100", "napcat", ChatAdapterOverrideAction.Block)
            assertTrue(adapterRes is ApiResult.Success)

            vm.deleteCurrentStream()
            await(description = "等待聊天流删除摘要与列表更新") {
                if (
                    vm.state.value.streamSettings.deleteSummary != null &&
                    vm.state.value.observedStreams
                        .isEmpty()
                ) {
                    Unit
                } else {
                    null
                }
            }
            val summary = vm.state.value.streamSettings.deleteSummary
            assertNotNull(summary)
            assertEquals(18, summary.deletedTotal)
            assertEquals(2, summary.jargonUnlinked)
            assertTrue(
                vm.state.value.observedStreams
                    .isEmpty(),
            )
        }

    @Test
    fun matchesInteractiveSessionsByThreeLevelRuleAndInterleavesReactionsBetweenUserAndBot() {
        val sessions =
            mapOf(
                "s-group" to
                    ChatObserveSessionInfo(
                        sessionId = "s-group",
                        sessionName = "虚拟群",
                        isGroupChat = true,
                        groupId = "vg_1",
                        platform = "qq",
                        lastActivityMillis = 500L,
                    ),
                "s-owner" to
                    ChatObserveSessionInfo(
                        sessionId = "s-owner",
                        sessionName = "内置私聊",
                        isGroupChat = false,
                        userId = "webui_owner",
                        platform = "internal",
                        lastActivityMillis = 600L,
                    ),
            )
        assertEquals(
            "s-group",
            ChatObserveSessionMatcher.findMatchingSessionId(
                serverSessionId = null,
                groupId = "vg_1",
                userId = "10086",
                platform = "qq",
                sessions = sessions,
                stageStatuses = emptyMap(),
            ),
        )
        assertEquals(
            "s-owner",
            ChatObserveSessionMatcher.findMatchingSessionId(
                serverSessionId = null,
                groupId = null,
                userId = "webui_owner",
                platform = "internal",
                sessions = sessions,
                stageStatuses = emptyMap(),
            ),
        )

        val userMsg =
            ChatMessageItemUi(
                stableKey = "u1",
                serverMessageId = "m1",
                role = "USER",
                isOutgoing = true,
                isSystem = false,
                isError = false,
                senderName = "我",
                content = "你好",
                segments = emptyList(),
                timeLabel = "10:00",
                timestampMillis = 1_000L,
                avatarSource = null,
            )
        val botMsg =
            ChatMessageItemUi(
                stableKey = "b1",
                serverMessageId = "m2",
                role = "BOT",
                isOutgoing = false,
                isSystem = false,
                isError = false,
                senderName = "麦麦",
                content = "早安",
                segments = emptyList(),
                timeLabel = "10:00",
                timestampMillis = 1_000L,
                avatarSource = null,
            )
        val observeItems =
            listOf(
                ChatObserveTimelineItem.Message(
                    stableId = "dup-msg",
                    sessionId = "s-owner",
                    serverEventId = 1L,
                    timestampMillis = 1_000L,
                    isBot = false,
                    messageId = "m1",
                    speakerName = "我",
                    content = "你好",
                ),
                ChatObserveTimelineItem.PlannerCycle(
                    stableId = "p-1",
                    sessionId = "s-owner",
                    serverEventId = 2L,
                    timestampMillis = 1_000L,
                    runId = "r1",
                    cycleId = 1,
                    finalized = true,
                    interrupted = false,
                    startedAtMillis = 1_000L,
                    endedAtMillis = 1_100L,
                    modelName = "deepseek",
                    reasoning = "想一想",
                    content = "",
                    promptTokens = 10,
                    completionTokens = 5,
                    totalTokens = 15,
                    cacheHitTokens = null,
                    cacheMissTokens = null,
                    durationMs = 100.0,
                    selectedHistoryCount = 1,
                    toolCount = 0,
                    promptHtmlUri = null,
                    activeToolCallId = null,
                    endReason = "completed",
                    endDetail = null,
                    tools = emptyList(),
                    contextSections = emptyList(),
                ),
            )
        val merged = ChatViewModel.mergeInteractiveRoomTimeline(listOf(userMsg, botMsg), observeItems)
        assertEquals(3, merged.size, "观察流中的 Message 必须过滤避免重复，仅内联 Planner 反应")
        assertTrue(merged[0] is ChatRoomTimelineEntry.Message && (merged[0] as ChatRoomTimelineEntry.Message).item.isOutgoing)
        assertTrue(merged[1] is ChatRoomTimelineEntry.Reaction)
        assertTrue(merged[2] is ChatRoomTimelineEntry.Message && !(merged[2] as ChatRoomTimelineEntry.Message).item.isOutgoing)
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
                secondServer.on("GET", "/api/chat/info") {
                    FakeResponse(body = """{"bot_name":"二号小麦","platform":"webui","active_sessions":1}""")
                }
                secondServer.on("GET", "/api/webui/config/bot") {
                    FakeResponse(body = """{"success":true,"config":{"files":{"enabled":true}}}""")
                }
                secondServer.on("GET", "/api/chat/sessions") {
                    FakeResponse(
                        body =
                            """{"success":true,"total":1,"sessions":[{""" +
                                """"session_id":"sess-qq-200","display_name":"二号测试群","chat_type":"group",""" +
                                """"platform":"qq","target_id":"200","group_id":"200","message_count":3,""" +
                                """"expression_count":0,"jargon_count":0,"last_active_at":1700000200.0}]}""",
                    )
                }
                secondServer.on("POST", "/api/chat/sessions/adapter-status") {
                    FakeResponse(
                        body = """{"success":true,"statuses":{"sess-qq-200":{"allowed":true,"reason":"默认放行"}}}""",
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
                await(description = "等待实例 p1 会话就绪") {
                    if (environment.controller.readyProfileId.value
                            ?.value == "p1"
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                val vm =
                    ChatViewModel(
                        profileStore = environment.profileStore,
                        preferencesStore = environment.preferencesStore,
                        chatMessageStore = messageStore,
                        chatConfigStore = configStore,
                        mediaCacheStore = mediaCache,
                        realtimeCoordinator = coordinator,
                        chatCollector = collector,
                        chatObserveCollector = observeCollector,
                        chatRepository = repository,
                        clock = environment.clock,
                        dispatchers = DefaultAppDispatchers,
                    )
                await(description = "等待实例 p1 数据加载完成") {
                    if (vm.state.value.observedStreams.size == 1 && vm.state.value.filesFeatureEnabled) Unit else null
                }

                val switchJob = async(Dispatchers.Default) { environment.controller.selectProfile(secondProfile.id) }
                assertTrue(healthEntered.await(5, TimeUnit.SECONDS), "切换实例握手应进入 health 请求")
                await(description = "等待会话进入 Connecting 且旧会话清空") {
                    if (
                        environment.controller.state.value is SessionState.Connecting &&
                        environment.controller.activeSession.value == null &&
                        vm.state.value.observedStreams
                            .isEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                allowHealthFinish.countDown()
                switchJob.await()
                await(description = "等待实例 p2 就绪并重新加载观察流") {
                    if (
                        environment.controller.readyProfileId.value == secondProfile.id &&
                        vm.state.value.observedStreams
                            .singleOrNull()
                            ?.stream
                            ?.displayName == "二号测试群"
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
            }
        }

    @Test
    fun staleObservedStreamsRefreshDoesNotRestoreDeletedStream() =
        runBlocking {
            FakeMaiBotServer().use { slowServer ->
                slowServer.start()
                val sessionsCalls = AtomicInteger(0)
                val secondRefreshEntered = CountDownLatch(1)
                val allowSecondRefreshFinish = CountDownLatch(1)

                environment.routeHandshake(target = slowServer)
                slowServer.on("GET", "/api/chat/info") {
                    FakeResponse(body = """{"bot_name":"小麦","platform":"webui","active_sessions":1}""")
                }
                slowServer.on("GET", "/api/webui/config/bot") {
                    FakeResponse(body = """{"success":true,"config":{"files":{"enabled":true}}}""")
                }
                slowServer.on("GET", "/api/chat/sessions") {
                    if (sessionsCalls.incrementAndGet() == 2) {
                        secondRefreshEntered.countDown()
                        allowSecondRefreshFinish.await(5, TimeUnit.SECONDS)
                    }
                    FakeResponse(
                        body =
                            """{"success":true,"total":1,"sessions":[{""" +
                                """"session_id":"sess-qq-100","display_name":"开发测试群","chat_type":"group",""" +
                                """"platform":"qq","target_id":"100","group_id":"100","message_count":12,""" +
                                """"expression_count":3,"jargon_count":2,"last_active_at":1700000100.0}]}""",
                    )
                }
                slowServer.on("POST", "/api/chat/sessions/adapter-status") {
                    FakeResponse(
                        body =
                            """{"success":true,"statuses":{"sess-qq-100":{"allowed":true,"reason":"全局默认放行"}}}""",
                    )
                }
                slowServer.on("GET", "/api/chat/adapters/policy/defaults") {
                    FakeResponse(body = """{"success":true,"defaults":{"group":"allow","private":"block"}}""")
                }
                slowServer.on("GET", "/api/chat/sessions/sess-qq-100") {
                    FakeResponse(body = sampleStreamDetailResponse(talkFreq = 0.6))
                }
                slowServer.on("PUT", "/api/chat/sessions/sess-qq-100/talk-frequency") {
                    FakeResponse(body = sampleStreamDetailResponse(talkFreq = 0.85))
                }
                slowServer.on("DELETE", "/api/chat/sessions/sess-qq-100") {
                    FakeResponse(
                        body =
                            """{"success":true,"session_id":"sess-qq-100","deleted_total":18,""" +
                                """"jargons":{"deleted":1,"unlinked":2},"items":[{"key":"messages","label":"消息","count":15}]}""",
                    )
                }

                environment.seedProfile(id = "p-slow", target = slowServer, accessToken = Secret.of("tok-slow"))
                environment.controller.connect()
                await(description = "等待会话就绪") {
                    if (environment.controller.readyProfileId.value
                            ?.value == "p-slow"
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                val vm =
                    ChatViewModel(
                        profileStore = environment.profileStore,
                        preferencesStore = environment.preferencesStore,
                        chatMessageStore = messageStore,
                        chatConfigStore = configStore,
                        mediaCacheStore = mediaCache,
                        realtimeCoordinator = coordinator,
                        chatCollector = collector,
                        chatObserveCollector = observeCollector,
                        chatRepository = repository,
                        clock = environment.clock,
                        dispatchers = DefaultAppDispatchers,
                    )
                await(description = "等待首次外部聊天流加载完成") {
                    if (vm.state.value.observedStreams.size == 1) Unit else null
                }

                vm.openStreamSettings("sess-qq-100")
                await(description = "等待聊天流详情加载完成") {
                    if (vm.state.value.streamSettings.detail != null) Unit else null
                }

                // 保存频率会异步触发一次刷新列表，这里在服务端卡住该刷新，紧接着执行删除。
                vm.saveTalkFrequencyRule(previousTime = null, time = "09:00-23:00", value = 0.85)
                assertTrue(secondRefreshEntered.await(5, TimeUnit.SECONDS), "保存频率后应发起刷新列表请求")

                vm.deleteCurrentStream()
                await(description = "等待聊天流删除完成") {
                    if (
                        vm.state.value.streamSettings.deleteSummary != null &&
                        vm.state.value.observedStreams
                            .isEmpty()
                    ) {
                        Unit
                    } else {
                        null
                    }
                }

                // 放行早先发出的旧刷新响应，不应把已删除的聊天流写回列表。
                allowSecondRefreshFinish.countDown()
                Thread.sleep(150)
                assertTrue(
                    vm.state.value.observedStreams
                        .isEmpty(),
                    "删除前发出的陈旧列表刷新不得恢复已删除的聊天流",
                )
            }
        }

    @Test
    fun replaysCapturedRealChatResponses() =
        runBlocking {
            val realEnv = TestSessionEnvironment()
            val realMsgStore = InMemoryAppChatMessageStore(clock = realEnv.clock)
            val realObsStore = InMemoryAppChatObserveEventStore(clock = realEnv.clock)
            val realCfgStore = InMemoryAppChatConfigStore()
            val realMediaCache = InMemoryChatMediaCacheStore()
            val realCollector =
                ChatCollector(
                    chatMessageStore = realMsgStore,
                    chatConfigStore = realCfgStore,
                    preferencesStore = realEnv.preferencesStore,
                    mediaCacheStore = realMediaCache,
                    alertNotifier = RecordingRealtimeAlertNotifier(),
                    logger = realEnv.logger,
                    clock = realEnv.clock,
                    dispatchers = DefaultAppDispatchers,
                )
            val realObserveCollector =
                ChatObserveCollector(
                    eventStore = realObsStore,
                    configStore = realCfgStore,
                    preferencesStore = realEnv.preferencesStore,
                    alertNotifier = RecordingRealtimeAlertNotifier(),
                    logger = realEnv.logger,
                    clock = realEnv.clock,
                    dispatchers = DefaultAppDispatchers,
                )
            val realCoordinator =
                RealtimeCoordinator(
                    sessionController = realEnv.controller,
                    preferencesStore = realEnv.preferencesStore,
                    backgroundKeepAliveController = realEnv.backgroundKeepAliveController,
                    dispatchers = DefaultAppDispatchers,
                    logger = realEnv.logger,
                    collectors = setOf(realCollector, realObserveCollector),
                )
            val realRepo = ChatRepository(sessionController = realEnv.controller, mediaCacheStore = realMediaCache)
            try {
                val realSessions =
                    ContractJson.decodeFromString<ChatSessionListResponseDto>(Fixtures.read("chat", "sessions-list-real"))
                val realSessionId = realSessions.sessions.first().sessionId
                val realFileText =
                    ContractJson.decodeFromString<FileTextPageDto>(Fixtures.read("files", "file-text-real"))

                realEnv.routeHandshake()
                realEnv.server.on("GET", "/api/webui/config/bot") {
                    FakeResponse(body = """{"success":true,"config":{"capabilities":{"files":true}}}""")
                }
                realEnv.server.on("GET", "/api/chat/info") {
                    FakeResponse(body = Fixtures.read("chat", "info-real"))
                }
                realEnv.server.on("GET", "/api/chat/history") {
                    FakeResponse(body = Fixtures.read("chat", "history-real"))
                }
                realEnv.server.on("GET", "/api/chat/sessions") {
                    FakeResponse(body = Fixtures.read("chat", "sessions-list-real"))
                }
                realEnv.server.on("POST", "/api/chat/sessions/adapter-status") {
                    FakeResponse(body = Fixtures.read("chat", "adapter-status-real"))
                }
                realEnv.server.on("GET", "/api/chat/adapters/policy/defaults") {
                    FakeResponse(body = Fixtures.read("chat", "adapter-policy-defaults-real"))
                }
                realEnv.server.on("GET", "/api/chat/sessions/$realSessionId") {
                    FakeResponse(body = Fixtures.read("chat", "session-detail-real"))
                }
                realEnv.server.on("DELETE", "/api/chat/sessions/$realSessionId") {
                    FakeResponse(body = Fixtures.read("chat", "session-deleted-real"))
                }
                realEnv.server.on("GET", "/api/webui/reasoning-process/active-context") {
                    FakeResponse(body = Fixtures.read("reasoning", "active-context-real"))
                }
                realEnv.server.on("GET", "/api/webui/user-emojis") {
                    FakeResponse(body = Fixtures.read("avatarEmoji", "user-emojis-real"))
                }
                realEnv.server.on("GET", "/api/webui/files/${realFileText.fileRef}/text") {
                    FakeResponse(body = Fixtures.read("files", "file-text-real"))
                }

                val profile = realEnv.seedProfile(accessToken = Secret.of("tok"))
                realEnv.controller.connect()
                await(description = "等待会话就绪") {
                    if (realEnv.controller.activeSession.value != null) Unit else null
                }

                val info = (realRepo.loadInfo() as ApiResult.Success).value
                assertTrue(info.botName.isNotBlank())
                val history = (realRepo.loadHistory(profile.id, ChatConstants.DEFAULT_TAB_ID, null, 50) as ApiResult.Success).value
                assertTrue(history.isNotEmpty(), "真实历史样本应解码出消息")
                val activeContext = (realRepo.loadActiveContext(realSessionId) as ApiResult.Success).value
                assertNotNull(activeContext)
                val emojis = (realRepo.listUserEmojis("webui_owner") as ApiResult.Success).value
                assertTrue(emojis.isNotEmpty(), "真实用户表情样本应非空")
                val filePreview = (realRepo.readFileTextPreview(realFileText.fileRef) as ApiResult.Success).value
                assertTrue(filePreview.isNotBlank(), "真实文本附件样本应返回正文")

                val vm =
                    ChatViewModel(
                        profileStore = realEnv.profileStore,
                        preferencesStore = realEnv.preferencesStore,
                        chatMessageStore = realMsgStore,
                        chatConfigStore = realCfgStore,
                        mediaCacheStore = realMediaCache,
                        realtimeCoordinator = realCoordinator,
                        chatCollector = realCollector,
                        chatObserveCollector = realObserveCollector,
                        chatRepository = realRepo,
                        clock = realEnv.clock,
                        dispatchers = DefaultAppDispatchers,
                    )
                await(description = "等待真实聊天流列表加载") {
                    if (vm.state.value.observedStreams
                            .any { it.stream.sessionId == realSessionId }
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
                vm.openStreamSettings(realSessionId)
                await(description = "等待真实聊天流详情加载") {
                    if (vm.state.value.streamSettings.detail
                            ?.sessionId == realSessionId
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
                vm.deleteCurrentStream()
                await(description = "等待真实聊天流删除摘要") {
                    if (vm.state.value.streamSettings.deleteSummary
                            ?.deletedTotal
                            ?.let { it > 0 } == true
                    ) {
                        Unit
                    } else {
                        null
                    }
                }
            } finally {
                realCoordinator.close()
                realEnv.close()
            }
        }

    private fun sampleStreamDetailResponse(talkFreq: Double): String =
        """{"success":true,"detail":{""" +
            """"session_id":"sess-qq-100","display_name":"开发测试群","chat_type":"group",""" +
            """"platform":"qq","target_id":"100","group_id":"100",""" +
            """"expression":{"use":true,"learn":true,"matched_rule":{"is_default":true,"platform":"*","item_id":"*"}},""" +
            """"jargon":{"use":true,"learn":false,"matched_rule":{"is_default":true,"platform":"*","item_id":"*"}},""" +
            """"talk_frequency":{"enabled":true,"base_value":0.5,"base_value_label":"0.50",""" +
            """"effective_value":$talkFreq,"effective_value_label":"${"%.2f".format(talkFreq)}",""" +
            """"current_time":"12:00","matched_rules":[]},""" +
            """"prompts":{"base_prompt_title":"群聊提示词","base_prompt":"基础内容","chat_prompts":[]},""" +
            """"adapters":[{"adapter_id":"napcat","plugin_id":"napcat","gateway_name":"NapCat","platform":"qq","routed":true,""" +
            """"policy":{"allowed":true,"configured":false,"list_type":"default","source":"global","reason":"默认放行"}}]}}"""
}
