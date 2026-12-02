package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryAppLogStore
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConstants
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/** 实时日志后台采集、快照补拉与严重错误通知节流测试。 */
class LogsCollectorTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var logHistoryStore: InMemoryAppLogStore
    private lateinit var notifier: RecordingRealtimeAlertNotifier
    private val serverSockets: CopyOnWriteArrayList<WebSocket> = CopyOnWriteArrayList()
    private val inboundFrames: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        logHistoryStore = InMemoryAppLogStore(clock = environment.clock)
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
    fun subscribesOnReadySavesSnapshotLiveEntriesAndPullsReplay(): Unit =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }

                val serverWs = serverSockets.last()
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"snapshot","topic":"main","data":{"entries":[""" +
                        """{"id":"s1","timestamp":"2026-11-18 10:00:00","level":"INFO","module":"main","message":"启动完成"},""" +
                        """{"id":"s2","timestamp":"2026-11-18 10:00:01","level":"WARNING","module":"replyer","message":"回复较慢"}""" +
                        """]}}""",
                )
                awaitUntil { runBlocking { logHistoryStore.currentEntries(profile.id).size == 2 } }

                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"e1","timestamp":"2026-11-18 10:00:02","level":"INFO","module":"replyer","message":"新实时消息"}}}""",
                )
                awaitUntil { runBlocking { logHistoryStore.currentEntries(profile.id).size == 3 } }

                // 重复快照合并不会重复写入旧条目，同时补齐新条目。
                inboundFrames.clear()
                var pullResult: Int? = null
                val pullThread =
                    Thread {
                        pullResult = runBlocking { collector.pullLatestReplay(limit = 500) }
                    }.apply { start() }
                awaitUntil {
                    inboundFrames.any { frame ->
                        frame.contains("\"op\":\"subscribe\"") && frame.contains("\"replay\":500")
                    }
                }
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"snapshot","topic":"main","data":{"entries":[""" +
                        """{"id":"x1","timestamp":"2026-11-18 10:00:00","level":"INFO","module":"main","message":"启动完成"},""" +
                        """{"id":"x2","timestamp":"2026-11-18 10:00:01","level":"WARNING","module":"replyer","message":"回复较慢"},""" +
                        """{"id":"x3","timestamp":"2026-11-18 10:00:02","level":"INFO","module":"replyer","message":"新实时消息"},""" +
                        """{"id":"x4","timestamp":"2026-11-18 10:00:03","level":"ERROR","module":"llm_api","message":"补拉新增错误"}""" +
                        """]}}""",
                )
                pullThread.join(5_000)
                assertEquals(1, pullResult)
                assertEquals(4, logHistoryStore.currentEntries(profile.id).size)
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun foregroundAlwaysSubscribesAndBackgroundFollowsThreeLayerPolicy(): Unit =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                // 应用在前台时无需进入日志页面即默认持续订阅（跨页面接收为默认预期行为）。
                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { collector.receivingActive.value }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }

                // 开启底层通道保活但未开启日志后台订阅：退入后台后底层维持连接，日志域取消订阅。
                environment.preferencesStore.update { prefs ->
                    prefs.copy(realtimeBackgroundKeepAlive = true)
                }
                awaitUntil { coordinator.backgroundKeepAliveEffective.value }
                inboundFrames.clear()
                coordinator.setForeground(false)
                awaitUntil { !collector.receivingActive.value }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"unsubscribe\"") } }
                assertEquals(RealtimeConnectionStatus.Connected, coordinator.connectionState.value.status)

                // 返回前台后自动恢复订阅并标记后台接收缺口。
                inboundFrames.clear()
                coordinator.setForeground(true)
                awaitUntil { collector.receivingActive.value }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }
                assertTrue(collector.backgroundSubscriptionGapOccurred.value)
                collector.dismissBackgroundSubscriptionGap()
                assertFalse(collector.backgroundSubscriptionGapOccurred.value)

                // 开启日志后台订阅后退入后台仍持续接收。
                environment.preferencesStore.update { prefs ->
                    prefs.withBackgroundSubscription(LogsConstants.BACKGROUND_SUBSCRIPTION_ID, true)
                }
                awaitUntil { coordinator.isBackgroundSubscriptionConfigured(LogsConstants.BACKGROUND_SUBSCRIPTION_ID) }
                inboundFrames.clear()
                coordinator.setForeground(false)
                Thread.sleep(100)
                assertTrue(collector.receivingActive.value)
                assertTrue(inboundFrames.none { frame -> frame.contains("\"op\":\"unsubscribe\"") })
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun errorNotificationsThrottleBurstsInsideCooldownWindow(): Unit =
        runBlocking {
            environment.preferencesStore.update { prefs ->
                prefs.withNotificationChannel(LogsConstants.ALERT_CHANNEL_ID, enabled = true)
            }
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }
                val serverWs = serverSockets.last()

                // 首次 ERROR 立即发出通知
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"err-1","timestamp":"2026-11-18 11:00:00","level":"ERROR","module":"llm_api","message":"第一次失败"}}}""",
                )
                awaitUntil { notifier.alerts.size == 1 }
                assertEquals(LogsConstants.ALERT_CHANNEL_ID, notifier.alerts.first().channelId)
                assertEquals(ApplicationNotificationTarget(LogsConstants.APP_ID, profile.id.value), notifier.alerts.first().target)
                assertTrue(
                    notifier.alerts
                        .first()
                        .body
                        .contains("第一次失败"),
                )

                // 冷却期内连续触发 ERROR 不立即刷屏
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"err-2","timestamp":"2026-11-18 11:00:01","level":"CRITICAL","module":"main","message":"第二次失败"}}}""",
                )
                awaitUntil { runBlocking { logHistoryStore.currentEntries(profile.id).size == 2 } }
                assertEquals(1, notifier.alerts.size)

                // 推进测试时钟超过 10 秒，后续严重错误触发附带漏发计数的摘要通知
                environment.clock.advanceBy(Duration.ofSeconds(11))
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"err-3","timestamp":"2026-11-18 11:00:12","level":"ERROR","module":"plugin_manager","message":"第三次失败"}}}""",
                )
                awaitUntil { notifier.alerts.size >= 2 }
                val latest = notifier.alerts.last()
                assertTrue(latest.body.contains("第三次失败"))
                assertTrue(latest.body.contains("1"))
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun disabledRetentionKeepsLiveEntriesInMemory(): Unit =
        runBlocking {
            environment.preferencesStore.update { prefs ->
                prefs.withDomainPolicy(LogsConstants.STORAGE_DOMAIN_ID, DomainStoragePolicy(enabled = false))
            }
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()
                awaitUntil { inboundFrames.any { it.contains("\"op\":\"subscribe\"") } }
                serverSockets.last().send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"1","timestamp":"2026-11-18 10:00:00","level":"INFO","module":"main","message":"live"}}}""",
                )
                val visible = withTimeout(5_000) { collector.observeTransient(profile.id).first { it.isNotEmpty() } }
                assertEquals("live", visible.single().message)
                assertTrue(logHistoryStore.currentEntries(profile.id).isEmpty())
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun replaysCapturedSnapshotAndEntryFromRealCore(): Unit =
        runBlocking {
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(accessToken = Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }

                val serverWs = serverSockets.last()
                val snapshotData = Fixtures.read("realtime", "logs-snapshot-real")
                serverWs.send("""{"op":"event","domain":"logs","event":"snapshot","topic":"main","data":$snapshotData}""")
                awaitUntil { runBlocking { logHistoryStore.currentEntries(profile.id).isNotEmpty() } }
                val countAfterSnapshot = logHistoryStore.currentEntries(profile.id).size

                val entryData = Fixtures.read("realtime", "logs-entry-real")
                serverWs.send("""{"op":"event","domain":"logs","event":"entry","topic":"main","data":$entryData}""")
                awaitUntil { runBlocking { logHistoryStore.currentEntries(profile.id).size >= countAfterSnapshot } }

                val entries = logHistoryStore.currentEntries(profile.id)
                assertTrue(entries.isNotEmpty(), "真实日志快照与条目应成功写入历史存储")
                assertTrue(entries.all { it.module.isNotBlank() && it.level.isNotBlank() })
            } finally {
                coordinator.close()
            }
        }

    private fun newCollector(): LogsCollector =
        LogsCollector(
            logHistoryStore = logHistoryStore,
            logsConfigStore = environment.appLogsConfigStore,
            preferencesStore = environment.preferencesStore,
            alertNotifier = notifier,
            logger = environment.logger,
            clock = environment.clock,
            dispatchers = DefaultAppDispatchers,
        )

    private fun newCoordinator(collector: LogsCollector): RealtimeCoordinator =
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
                    readTimeout = Duration.ofSeconds(90),
                    gracePeriod = Duration.ofMillis(50),
                    backoffBase = Duration.ofMillis(50),
                    backoffMax = Duration.ofMillis(200),
                ),
        )

    private fun awaitUntil(
        description: String = "条件成立",
        timeoutMillis: Long = 5_000,
        condition: () -> Boolean,
    ) {
        await(description = description, timeoutMillis = timeoutMillis) {
            if (condition()) Unit else null
        }
    }
}
