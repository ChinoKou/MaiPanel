package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertChannel
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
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

/** 实时日志后台采集、快照补拉与严重错误通知节流测试。 */
class LogsCollectorTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var notifier: RecordingRealtimeAlertNotifier
    private val serverSockets: CopyOnWriteArrayList<WebSocket> = CopyOnWriteArrayList()
    private val inboundFrames: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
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
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(profile.credential, Secret.of("tok"))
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
                awaitUntil { environment.logHistoryStore.currentSnapshot(profile.id).size == 2 }

                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"e1","timestamp":"2026-11-18 10:00:02","level":"INFO","module":"replyer","message":"新实时消息"}}}""",
                )
                awaitUntil { environment.logHistoryStore.currentSnapshot(profile.id).size == 3 }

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
                assertEquals(4, environment.logHistoryStore.currentEntries(profile.id).size)
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun offPageSubscriptionFollowsKeepReceivingSwitchAndPagePresence(): Unit =
        runBlocking {
            environment.preferencesStore.update { prefs ->
                prefs.copy(logsKeepReceivingOutsidePage = false)
            }
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(profile.credential, Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                assertFalse(collector.receivingActive.value)
                assertTrue(inboundFrames.none { frame -> frame.contains("\"op\":\"subscribe\"") })

                // 打开日志页面触发订阅
                collector.acquirePageSession()
                awaitUntil { collector.receivingActive.value }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }

                // 离开日志页面立即取消订阅
                collector.releasePageSession()
                awaitUntil { !collector.receivingActive.value }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"unsubscribe\"") } }
            } finally {
                coordinator.close()
            }
        }

    @Test
    fun errorNotificationsThrottleBurstsInsideCooldownWindow(): Unit =
        runBlocking {
            environment.preferencesStore.update { prefs ->
                prefs.copy(logsErrorNotificationEnabled = true)
            }
            val collector = newCollector()
            val coordinator = newCoordinator(collector)
            try {
                coordinator.start()
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(profile.credential, Secret.of("tok"))
                environment.controller.connect()

                awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
                awaitUntil { inboundFrames.any { frame -> frame.contains("\"op\":\"subscribe\"") } }
                val serverWs = serverSockets.last()

                // 首次 ERROR 立即发出通知
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"err-1","timestamp":"2026-11-18 11:00:00","level":"ERROR","module":"llm_api","message":"第一次失败"}}}""",
                )
                awaitUntil { notifier.alerts.size == 1 }
                assertEquals(RealtimeAlertChannel.LogsError, notifier.alerts.first().channel)
                assertTrue(
                    notifier.alerts
                        .first()
                        .body
                        .contains("第一次失败"),
                )

                // 冷却期内连续触发 ERROR 不立即轰炸
                serverWs.send(
                    """{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":{"id":"err-2","timestamp":"2026-11-18 11:00:01","level":"CRITICAL","module":"main","message":"第二次失败"}}}""",
                )
                awaitUntil { environment.logHistoryStore.currentSnapshot(profile.id).size == 2 }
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

    private fun newCollector(): LogsCollector =
        LogsCollector(
            logHistoryStore = environment.logHistoryStore,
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
            profileStore = environment.profileStore,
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

    private fun io.github.chinokou.maipanel.core.testing.InMemoryLogHistoryStore.currentSnapshot(
        profileId: io.github.chinokou.maipanel.core.data.profile.ProfileId,
    ) = runBlocking { currentEntries(profileId) }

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
