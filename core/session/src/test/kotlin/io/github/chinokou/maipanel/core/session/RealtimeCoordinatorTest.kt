package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.history.LogRetentionPolicy
import io.github.chinokou.maipanel.core.data.history.StoredLogEntry
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import kotlinx.coroutines.awaitCancellation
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
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(profile.credential, Secret.of("session-tok"))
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
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(profile.credential, Secret.of("session-tok"))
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
    fun deleteProfileCleansHistoryWithoutDisturbingOtherInstance() =
        runBlocking {
            environment.routeHandshake()
            environment.routeLogout()
            val current: BackendProfile = environment.seedProfile(id = "p1")
            val other: BackendProfile = environment.seedProfile(id = "p2", current = false)
            environment.logHistoryStore.appendLive(
                current.id,
                StoredLogEntry(id = "1", timestamp = "2026-11-18 10:00:00", level = "INFO", module = "core", message = "one"),
                LogRetentionPolicy(),
            )
            environment.logHistoryStore.appendLive(
                other.id,
                StoredLogEntry(id = "2", timestamp = "2026-11-18 10:00:00", level = "INFO", module = "core", message = "two"),
                LogRetentionPolicy(),
            )
            environment.controller.connect()

            environment.controller.deleteProfile(other.id)
            assertTrue(environment.logHistoryStore.currentEntries(other.id).isEmpty())
            assertEquals(1, environment.logHistoryStore.currentEntries(ProfileId("p1")).size)

            environment.controller.deleteProfile(current.id)
            assertTrue(environment.logHistoryStore.currentEntries(current.id).isEmpty())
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
            profileStore = environment.profileStore,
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
