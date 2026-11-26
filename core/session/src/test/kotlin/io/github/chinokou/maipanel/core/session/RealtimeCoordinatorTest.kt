package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 统一实时连接与后台保活协调器测试（docs/ARCHITECTURE.md §6.2、§6.5）。 */
class RealtimeCoordinatorTest {
    private lateinit var environment: TestSessionEnvironment
    private val wsConnections: CopyOnWriteArrayList<WebSocket> = CopyOnWriteArrayList()

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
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
                            wsConnections += webSocket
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
    fun readySessionConnectsWebsocketAndManagesCollectorLifecycle() =
        runBlocking {
            val started = AtomicInteger(0)
            val cancelled = AtomicInteger(0)
            val collector =
                object : SessionBackgroundCollector {
                    override val id: String = "test"

                    override suspend fun run(
                        profile: BackendProfile,
                        session: BackendSession,
                        channel: RealtimeChannel,
                        backgroundPolicy: RealtimeBackgroundPolicy,
                    ) {
                        started.incrementAndGet()
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled.incrementAndGet()
                        }
                    }
                }
            val coordinator = newCoordinator(collectors = setOf(collector))
            coordinator.start()

            environment.routeHandshake()
            environment.routeLogout()
            environment.seedProfile(accessToken = Secret.of("session-tok"))
            environment.controller.connect()

            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
            awaitUntil { started.get() == 1 }

            environment.controller.logout()
            awaitUntil { cancelled.get() == 1 }
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Idle }
            coordinator.close()
        }

    @Test
    fun backgroundSuspendsWhenKeepAliveDisabledAndKeepsAliveWhenEnabled() =
        runBlocking {
            val coordinator = newCoordinator()
            coordinator.start()
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("session-tok"))
            environment.controller.connect()

            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
            assertFalse(environment.backgroundKeepAliveController.foregroundServiceRunning.value)

            coordinator.setForeground(false)
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Paused }
            assertFalse(coordinator.backgroundGapOccurred.value)

            coordinator.setForeground(true)
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
            assertTrue(coordinator.backgroundGapOccurred.value)
            coordinator.dismissBackgroundGap()
            assertFalse(coordinator.backgroundGapOccurred.value)

            environment.preferencesStore.update { prefs -> prefs.copy(realtimeBackgroundKeepAlive = true) }
            awaitUntil { environment.backgroundKeepAliveController.foregroundServiceRunning.value }

            coordinator.setForeground(false)
            Thread.sleep(100)
            assertEquals(RealtimeConnectionStatus.Connected, coordinator.connectionState.value.status)

            environment.preferencesStore.update { prefs -> prefs.copy(realtimeBackgroundKeepAlive = false) }
            awaitUntil { !environment.backgroundKeepAliveController.foregroundServiceRunning.value }
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Paused }

            coordinator.close()
        }

    @Test
    fun systemReadinessGatesKeepAliveAndSubscriptionPolicy() =
        runBlocking {
            environment.backgroundKeepAliveController.setReadiness(
                BackgroundReadinessStatus(
                    notificationPermissionGranted = true,
                    ignoringBatteryOptimizations = false,
                    backgroundRestricted = false,
                ),
            )
            val coordinator = newCoordinator()
            coordinator.start()
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("session-tok"))
            environment.controller.connect()
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }

            // 前台期间未开后台保活与后台订阅也默认保持活跃（跨页面接收为默认预期行为）。
            assertTrue(coordinator.observeSubscriptionActive("app_logs").first())

            // 系统未就绪时即使保活偏好为 true 也不拉起前台服务，退入后台仍挂起连接。
            environment.preferencesStore.update { prefs ->
                prefs
                    .copy(realtimeBackgroundKeepAlive = true)
                    .withBackgroundSubscription("app_logs", true)
            }
            coordinator.setForeground(false)
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Paused }
            assertFalse(environment.backgroundKeepAliveController.foregroundServiceRunning.value)
            assertFalse(coordinator.observeSubscriptionActive("app_logs").first())

            // 完成系统就绪后自动拉起前台服务并恢复连接与模块后台订阅。
            environment.backgroundKeepAliveController.setReadiness(
                BackgroundReadinessStatus(
                    notificationPermissionGranted = true,
                    ignoringBatteryOptimizations = true,
                    backgroundRestricted = false,
                ),
            )
            awaitUntil { environment.backgroundKeepAliveController.foregroundServiceRunning.value }
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Connected }
            awaitUntil { runBlocking { coordinator.observeSubscriptionActive("app_logs").first() } }

            // 关闭该模块后台订阅后，底层通道保持连接，但模块订阅在后台停止；未勾选项也受限于此。
            environment.preferencesStore.update { prefs ->
                prefs.withBackgroundSubscription("app_logs", false)
            }
            awaitUntil { runBlocking { !coordinator.observeSubscriptionActive("app_logs").first() } }
            assertEquals(RealtimeConnectionStatus.Connected, coordinator.connectionState.value.status)

            // 系统将后台设为受限后立即停止保活服务并挂起连接。
            environment.backgroundKeepAliveController.setReadiness(
                BackgroundReadinessStatus(
                    notificationPermissionGranted = true,
                    ignoringBatteryOptimizations = true,
                    backgroundRestricted = true,
                ),
            )
            awaitUntil { !environment.backgroundKeepAliveController.foregroundServiceRunning.value }
            awaitUntil { coordinator.connectionState.value.status == RealtimeConnectionStatus.Paused }

            coordinator.close()
        }

    private fun awaitUntil(
        description: String = "条件满足",
        condition: () -> Boolean,
    ) {
        await(description = description) { if (condition()) Unit else null }
    }

    private fun newCoordinator(collectors: Set<SessionBackgroundCollector> = emptySet()): RealtimeCoordinator =
        RealtimeCoordinator(
            sessionController = environment.controller,
            preferencesStore = environment.preferencesStore,
            backgroundKeepAliveController = environment.backgroundKeepAliveController,
            dispatchers = DefaultAppDispatchers,
            logger = environment.logger,
            collectors = collectors,
            realtimeTiming =
                RealtimeTiming(
                    pingInterval = Duration.ofSeconds(30),
                    readTimeout = Duration.ofSeconds(30),
                    backoffBase = Duration.ofSeconds(10),
                    backoffMax = Duration.ofSeconds(10),
                ),
        )
}
