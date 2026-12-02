package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatConfigStore
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatMessageStore
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.InMemoryChatMediaCacheStore
import kotlinx.coroutines.runBlocking
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatCollectorTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var messageStore: InMemoryAppChatMessageStore
    private lateinit var configStore: InMemoryAppChatConfigStore
    private lateinit var mediaCache: InMemoryChatMediaCacheStore
    private lateinit var notifier: RecordingRealtimeAlertNotifier
    private val serverSockets: CopyOnWriteArrayList<WebSocket> = CopyOnWriteArrayList()
    private val inboundFrames: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        messageStore = InMemoryAppChatMessageStore(clock = environment.clock)
        configStore = InMemoryAppChatConfigStore()
        mediaCache = InMemoryChatMediaCacheStore()
        notifier = RecordingRealtimeAlertNotifier()

        environment.server.on("GET", "/api/webui/ws-token") {
            FakeResponse(body = """{"success":true,"token":"ws-tok","expires_in":60}""")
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
                            if (text.contains("\"op\":\"call\"") && text.contains("\"method\":\"session.open\"")) {
                                val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "1"
                                webSocket.send(
                                    """{"op":"response","id":"$id","ok":true,"data":{"session":"webui-default","session_id":"srv-sess-1"}}""",
                                )
                            } else if (text.contains("\"op\":\"call\"") && text.contains("\"method\":\"message.send\"")) {
                                val id = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "2"
                                webSocket.send(
                                    """{"op":"response","id":"$id","ok":true,"data":{"accepted":true,"session":"webui-default"}}""",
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
    fun opensDefaultSessionSendsMessagesReceivesBotReplyAndAggregatesAlerts() =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { collector.tabRuntimes.value[ChatConstants.DEFAULT_TAB_ID]?.opened == true }

                val sendRes = collector.sendMessage(tabId = ChatConstants.DEFAULT_TAB_ID, content = "你好麦麦")
                assertTrue(sendRes is io.github.chinokou.maipanel.core.common.result.ApiResult.Success)
                awaitUntil { runBlocking { messageStore.currentMessages(profile.id).size == 1 } }

                val nowSec =
                    environment.clock
                        .now()
                        .epochSecond
                        .toDouble()
                val serverWs = serverSockets.last()
                serverWs.send(
                    """{"op":"event","domain":"chat","event":"bot_message","session":"webui-default","data":{""" +
                        """"content":"我在呀！","sender":{"name":"麦麦","user_id":"bot"},"timestamp":${nowSec + 1.0}}}""",
                )
                serverWs.send(
                    """{"op":"event","domain":"chat","event":"bot_message","session":"webui-default","data":{""" +
                        """"content":"今天想聊什么？","sender":{"name":"麦麦","user_id":"bot"},"timestamp":${nowSec + 2.0}}}""",
                )
                awaitUntil { runBlocking { messageStore.currentMessages(profile.id).size == 3 } }

                // 3 秒聚合窗口结束后应合并为 1 条系统提醒并携带 tabId 直达参数。
                awaitUntil(timeoutMillis = 6_000L) { notifier.alerts.isNotEmpty() }
                assertEquals(1, notifier.alerts.size)
                val alert = notifier.alerts.single()
                assertTrue(alert.body.contains("今天想聊什么？"))
                assertTrue(alert.body.contains("另有 1 条新消息"))
                val target = alert.target as ApplicationNotificationTarget
                assertEquals(ChatConstants.APP_ID, target.appId)
                assertEquals(ChatConstants.DEFAULT_TAB_ID, target.args[AppLaunchKeys.TAB_ID])
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun suppressesAlertsWhenTabVisibleAndRespectsBackgroundPolicy() =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { collector.receivingActive.value && serverSockets.isNotEmpty() }
                collector.setVisibleTab(profile.id, ChatConstants.DEFAULT_TAB_ID)

                val nowSec =
                    environment.clock
                        .now()
                        .epochSecond
                        .toDouble()
                val serverWs = serverSockets.last()
                serverWs.send(
                    """{"op":"event","domain":"chat","event":"bot_message","session":"webui-default","data":{""" +
                        """"content":"当前界面可见不弹窗","sender":{"name":"麦麦","user_id":"bot"},"timestamp":${nowSec + 5.0}}}""",
                )
                awaitUntil { runBlocking { messageStore.currentMessages(profile.id).size == 1 } }
                assertTrue(notifier.alerts.isEmpty())

                // 开启通道保活但未开启聊天后台订阅：退后台暂停聊天采集，回前台标出缺口。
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
    fun replaysCapturedSessionInfoAndBotMessageFromRealCore() =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { collector.tabRuntimes.value[ChatConstants.DEFAULT_TAB_ID]?.opened == true }

                val serverWs = serverSockets.last()
                val sessionInfoData = Fixtures.read("realtime", "chat-session-info-real")
                val botMessageData = Fixtures.read("realtime", "chat-bot-message-real")
                serverWs.send(
                    """{"op":"event","domain":"chat","event":"session_info","session":"webui-default","data":$sessionInfoData}""",
                )
                serverWs.send(
                    """{"op":"event","domain":"chat","event":"bot_message","session":"webui-default","data":$botMessageData}""",
                )

                awaitUntil {
                    runBlocking { messageStore.currentMessages(profile.id).isNotEmpty() } &&
                        collector.tabRuntimes.value[ChatConstants.DEFAULT_TAB_ID]
                            ?.botName
                            ?.isNotBlank() == true
                }
                val saved = messageStore.currentMessages(profile.id).last()
                assertTrue(saved.content.isNotBlank(), "真实 bot_message 样本应写入非空正文")
                assertTrue(
                    collector.tabRuntimes.value[ChatConstants.DEFAULT_TAB_ID]
                        ?.botName
                        ?.isNotBlank() == true,
                )
            } finally {
                coordinator.close()
            }
        }

    private fun newCollector(): ChatCollector =
        ChatCollector(
            chatMessageStore = messageStore,
            chatConfigStore = configStore,
            preferencesStore = environment.preferencesStore,
            mediaCacheStore = mediaCache,
            alertNotifier = notifier,
            logger = environment.logger,
            clock = environment.clock,
            dispatchers = DefaultAppDispatchers,
        )

    private fun newCoordinator(collector: ChatCollector): RealtimeCoordinator =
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
        await(description = "等待测试状态满足条件", timeoutMillis = timeoutMillis) {
            if (predicate()) Unit else null
        }
    }
}
