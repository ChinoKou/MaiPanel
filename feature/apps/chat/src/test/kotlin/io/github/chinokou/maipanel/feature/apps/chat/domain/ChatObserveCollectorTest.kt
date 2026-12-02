package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatConfigStore
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatObserveEventStore
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatObserveCollectorTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var eventStore: InMemoryAppChatObserveEventStore
    private lateinit var configStore: InMemoryAppChatConfigStore
    private lateinit var notifier: RecordingRealtimeAlertNotifier
    private val serverSockets: CopyOnWriteArrayList<WebSocket> = CopyOnWriteArrayList()
    private val inboundFrames: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        eventStore = InMemoryAppChatObserveEventStore(clock = environment.clock)
        configStore = InMemoryAppChatConfigStore()
        notifier = RecordingRealtimeAlertNotifier()

        environment.server.on("GET", "/api/webui/ws-token") {
            FakeResponse(body = """{"success":true,"token":"ws-obs","expires_in":60}""")
        }
        environment.server.on("GET", "/api/webui/ws") {
            FakeResponse(
                webSocketListener =
                    object : WebSocketListener() {
                        override fun onOpen(
                            webSocket: WebSocket,
                            response: okhttp3.Response,
                        ) {
                            serverSockets += webSocket
                        }

                        override fun onMessage(
                            webSocket: WebSocket,
                            text: String,
                        ) {
                            inboundFrames += text
                            if (text.contains("\"op\":\"subscribe\"")) {
                                val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "sub-1"
                                webSocket.send("""{"op":"response","id":"$id","ok":true,"data":{}}""")
                            } else if (text.contains("\"op\":\"call\"") && text.contains("\"method\":\"history.load\"")) {
                                val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "call-1"
                                webSocket.send(
                                    """{"op":"response","id":"$id","ok":true,"data":{"session_id":"sess-1","count":2,"has_more":false,"oldest_event_id":10}}""",
                                )
                            }
                        }

                        override fun onClosing(
                            webSocket: WebSocket,
                            code: Int,
                            reason: String,
                        ) {
                            webSocket.close(code, null)
                        }
                    },
            )
        }
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun subscribesPagedHandlesCoreEventsOrphansPlannerOrderingSubagentsAndAlerts() =
        runBlocking {
            environment.preferencesStore.update { prefs ->
                prefs
                    .withNotificationChannel(ChatConstants.ALERT_CHANNEL_LLM_ERROR, true)
                    .withNotificationChannel(ChatConstants.ALERT_CHANNEL_SUBAGENT, true)
            }
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil {
                    collector.receivingActive.value &&
                        serverSockets.isNotEmpty() &&
                        inboundFrames.any { it.contains("\"domain\":\"maisaka_monitor\"") && it.contains("\"mode\":\"paged\"") }
                }

                val ws = serverSockets.last()
                val nowSec =
                    environment.clock
                        .now()
                        .epochSecond
                        .toDouble()

                // 1. stage.status 写入实时快照，stage.removed 移除
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"stage.status","data":{""" +
                        """"session_id":"sess-1","session_name":"核心开发群","stage":"thinking","detail":"整理上下文",""" +
                        """"updated_at":$nowSec,"timestamp":$nowSec,"event_id":10}}""",
                )
                awaitUntil {
                    collector.liveSnapshot.value.stageStatuses["sess-1"]
                        ?.stage == "thinking"
                }
                assertEquals(profile.id, collector.liveSnapshot.value.profileId)

                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"stage.removed","data":{"session_id":"sess-1"}}""",
                )
                awaitUntil { collector.liveSnapshot.value.stageStatuses["sess-1"] == null }

                // 2. 孤儿 message.updated 先到达，随后 message.ingested 到达时回填新文本并更新最新预览
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"message.updated","data":{""" +
                        """"session_id":"sess-1","message_id":"msg-42","content":"补充识别后的正文","event_id":21,"timestamp":${nowSec + 1}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"message.ingested","data":{""" +
                        """"session_id":"sess-1","message_id":"msg-42","speaker_name":"张三","content":"原始占位","event_id":20,"timestamp":$nowSec}}""",
                )
                awaitUntil {
                    collector.liveSnapshot.value.timelinesBySession["sess-1"]
                        ?.filterIsInstance<ChatObserveTimelineItem.Message>()
                        ?.any { it.messageId == "msg-42" && it.content == "补充识别后的正文" } == true
                }
                assertEquals(
                    "补充识别后的正文",
                    collector.liveSnapshot.value.latestMessagesBySession["sess-1"]
                        ?.content,
                )

                // 3. planner.progress -> planner.finalized 原地更新，旧进度不回滚
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"planner.progress","data":{""" +
                        """"session_id":"sess-1","run_id":"run-1","cycle_id":1,"event_id":30,"timestamp":${nowSec + 2},""" +
                        """"planner":{"model_name":"deepseek-chat","reasoning":"第一步思考",""" +
                        """"prompt_tokens":100,"completion_tokens":20,"total_tokens":120}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"planner.finalized","data":{""" +
                        """"session_id":"sess-1","run_id":"run-1","cycle_id":1,"event_id":32,"timestamp":${nowSec + 3},""" +
                        """"planner":{"model_name":"deepseek-chat","reasoning":"完整思考","content":"决定回复",""" +
                        """"prompt_tokens":100,"completion_tokens":50,"total_tokens":150},""" +
                        """"final_state":{"end_reason":"completed"}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"planner.progress","data":{""" +
                        """"session_id":"sess-1","run_id":"run-1","cycle_id":1,"event_id":31,"timestamp":${nowSec + 2.5},""" +
                        """"planner":{"model_name":"deepseek-chat","reasoning":"过期进度"}}}""",
                )
                awaitUntil {
                    val cycles =
                        collector.liveSnapshot.value.timelinesBySession["sess-1"]
                            ?.filterIsInstance<ChatObserveTimelineItem.PlannerCycle>()
                            .orEmpty()
                    cycles.size == 1 && cycles.single().finalized && cycles.single().reasoning == "完整思考"
                }

                // 4. 子代理乱序到达且按 task_id 去重，通知指向 chat 应用
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"subagent.round","data":{""" +
                        """"session_id":"sess-1","task_id":"task-1","round_index":1,"content":"正在检索","event_id":41,"timestamp":${nowSec + 5}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"subagent.started","data":{""" +
                        """"session_id":"sess-1","task_id":"task-1","call_id":"call-sub","description":"检索日志","event_id":40,"timestamp":${nowSec + 4}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"subagent.finished","data":{""" +
                        """"session_id":"sess-1","task_id":"task-1","status":"completed","conclusion":"找到 3 条相关记录","event_id":42,"timestamp":${nowSec + 6}}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"subagent.finished","data":{""" +
                        """"session_id":"sess-1","task_id":"task-1","status":"completed","conclusion":"重复帧","event_id":43,"timestamp":${nowSec + 7}}}""",
                )
                awaitUntil {
                    val task =
                        collector.liveSnapshot.value.subagentTasksBySession["sess-1"]
                            ?.firstOrNull { it.taskId == "task-1" }
                    task != null && task.status == "completed" && task.rounds.size == 1
                }
                awaitUntil { notifier.alerts.any { it.channelId == ChatConstants.ALERT_CHANNEL_SUBAGENT } }
                assertEquals(1, notifier.alerts.count { it.channelId == ChatConstants.ALERT_CHANNEL_SUBAGENT })
                val subTarget =
                    notifier.alerts
                        .first {
                            it.channelId == ChatConstants.ALERT_CHANNEL_SUBAGENT
                        }.target as ApplicationNotificationTarget
                assertEquals(ChatConstants.APP_ID, subTarget.appId)
                assertEquals("subagents", subTarget.args[AppLaunchKeys.PANEL])

                // 5. llm.error 10 秒冷却限流
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"llm.error","data":{""" +
                        """"session_id":"sess-1","model_name":"deepseek-chat","message":"连接超时","event_id":60,"timestamp":${nowSec + 10}}}""",
                )
                awaitUntil { notifier.alerts.count { it.channelId == ChatConstants.ALERT_CHANNEL_LLM_ERROR } == 1 }
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"llm.error","data":{""" +
                        """"session_id":"sess-1","model_name":"deepseek-chat","message":"冷却内错误","event_id":61,"timestamp":${nowSec + 11}}}""",
                )
                awaitUntil {
                    collector.liveSnapshot.value.timelinesBySession["sess-1"]
                        ?.filterIsInstance<ChatObserveTimelineItem.LlmError>()
                        ?.size == 2
                }
                assertEquals(1, notifier.alerts.count { it.channelId == ChatConstants.ALERT_CHANNEL_LLM_ERROR })

                environment.clock.advanceBy(Duration.ofSeconds(11))
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"llm.error","data":{""" +
                        """"session_id":"sess-1","model_name":"deepseek-chat","message":"冷却后再次错误","event_id":62,"timestamp":${nowSec + 22}}}""",
                )
                awaitUntil { notifier.alerts.count { it.channelId == ChatConstants.ALERT_CHANNEL_LLM_ERROR } == 2 }

                // 6. history.load 与清屏边界过滤
                val loadRes = collector.loadSessionHistory(sessionId = "sess-1", loadOlder = false)
                assertTrue(loadRes is ApiResult.Success)

                collector.clearScreen()
                assertTrue(
                    collector.liveSnapshot.value.timelinesBySession["sess-1"]
                        .isNullOrEmpty(),
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"message.sent","data":{""" +
                        """"session_id":"sess-1","message_id":"old-msg","content":"应被忽略","event_id":60,"timestamp":$nowSec}}""",
                )
                ws.send(
                    """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"message.sent","data":{""" +
                        """"session_id":"sess-1","message_id":"new-msg","content":"清屏后的新消息","event_id":70,"timestamp":${nowSec + 25}}}""",
                )
                awaitUntil {
                    collector.liveSnapshot.value.timelinesBySession["sess-1"]
                        ?.filterIsInstance<ChatObserveTimelineItem.Message>()
                        ?.map { it.messageId } == listOf("new-msg")
                }
                assertNull(
                    collector.liveSnapshot.value.timelinesBySession["sess-1"]
                        ?.filterIsInstance<ChatObserveTimelineItem.Message>()
                        ?.firstOrNull { it.messageId == "old-msg" },
                )

                // 7. 后台保活未开启 app_chat_observe 订阅时，退后台暂停，回前台标出缺口
                environment.preferencesStore.update { it.copy(realtimeBackgroundKeepAlive = true) }
                awaitUntil { coordinator.backgroundKeepAliveEffective.value }
                coordinator.setForeground(false)
                awaitUntil { !collector.receivingActive.value }
                coordinator.setForeground(true)
                awaitUntil { collector.receivingActive.value }
                assertTrue(collector.backgroundGapOccurred.value)
                collector.dismissBackgroundGap()
                assertFalse(collector.backgroundGapOccurred.value)
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun replaysCapturedRealMonitorSnapshotsAndPlannerDeltaSequence() =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil {
                    collector.receivingActive.value &&
                        serverSockets.isNotEmpty() &&
                        inboundFrames.any { it.contains("\"domain\":\"maisaka_monitor\"") }
                }
                val ws = serverSockets.last()

                val sessionsData = Fixtures.read("realtime", "monitor-sessions-snapshot-real")
                val stageData = Fixtures.read("realtime", "monitor-stage-snapshot-real")
                ws.send("""{"op":"event","domain":"maisaka_monitor","topic":"main","event":"sessions.snapshot","data":$sessionsData}""")
                ws.send("""{"op":"event","domain":"maisaka_monitor","topic":"main","event":"stage.snapshot","data":$stageData}""")

                val sequenceRoot =
                    ContractJson.parseToJsonElement(Fixtures.read("realtime", "monitor-planner-sequence-real")).jsonObject
                val frames = sequenceRoot.getValue("frames").jsonArray
                var sessionId = ""
                frames.forEach { elem ->
                    val frameObj = elem.jsonObject
                    val event = frameObj.getValue("event").jsonPrimitive.content
                    val dataObj = frameObj.getValue("data").jsonObject
                    if (sessionId.isEmpty()) {
                        sessionId = dataObj["session_id"]?.jsonPrimitive?.content.orEmpty()
                    }
                    ws.send(
                        """{"op":"event","domain":"maisaka_monitor","topic":"main","event":"$event","data":$dataObj}""",
                    )
                }
                assertTrue(sessionId.isNotBlank(), "真实规划帧序列应携带 session_id")

                awaitUntil {
                    val cycles =
                        collector.liveSnapshot.value.timelinesBySession[sessionId]
                            ?.filterIsInstance<ChatObserveTimelineItem.PlannerCycle>()
                            .orEmpty()
                    cycles.any { it.finalized && it.tools.isNotEmpty() }
                }

                val finalizedCycle =
                    collector.liveSnapshot.value.timelinesBySession[sessionId]
                        ?.filterIsInstance<ChatObserveTimelineItem.PlannerCycle>()
                        ?.first { it.finalized && it.tools.isNotEmpty() }
                assertTrue(finalizedCycle != null, "应通过真实 planner.delta 序列还原出完整 PlannerCycle")
                assertTrue(finalizedCycle.modelName.isNotBlank())
                assertTrue(finalizedCycle.tools.any { it.toolName == "reply" && it.success })
                awaitUntil { runBlocking { eventStore.currentEvents(profile.id).isNotEmpty() } }
            } finally {
                coordinator.close()
            }
        }

    private fun newCollector(): ChatObserveCollector =
        ChatObserveCollector(
            eventStore = eventStore,
            configStore = configStore,
            preferencesStore = environment.preferencesStore,
            alertNotifier = notifier,
            logger = environment.logger,
            clock = environment.clock,
            dispatchers = DefaultAppDispatchers,
        )

    private fun newCoordinator(collector: ChatObserveCollector): RealtimeCoordinator =
        RealtimeCoordinator(
            sessionController = environment.controller,
            preferencesStore = environment.preferencesStore,
            backgroundKeepAliveController = environment.backgroundKeepAliveController,
            dispatchers = DefaultAppDispatchers,
            logger = environment.logger,
            collectors = setOf(collector),
            realtimeTiming =
                RealtimeTiming(
                    pingInterval = Duration.ofSeconds(30),
                    callTimeout = Duration.ofSeconds(5),
                ),
        )

    private fun awaitUntil(
        timeoutMillis: Long = 5_000L,
        predicate: () -> Boolean,
    ) {
        await(description = "等待聊天流观察采集器状态满足条件", timeoutMillis = timeoutMillis) {
            if (predicate()) Unit else null
        }
    }
}
