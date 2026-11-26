package io.github.chinokou.maipanel.feature.panel.home.ui.home

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulseRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.panel.home.testCards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** 首页的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.2）。 */
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private var environment: TestSessionEnvironment? = null
    private var coordinator: RealtimeCoordinator? = null

    @After
    fun tearDown() {
        coordinator?.close()
        environment?.close()
    }

    @Test
    fun layoutFollowsPreferencesAndDefaultOrder() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences(
                        homeModuleIds = listOf("plugins"),
                        hiddenModuleIds = setOf("config"),
                        homeCardIds = listOf("news"),
                        hiddenCardIds = setOf("status"),
                    ),
                )
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, store)

            val state: HomeUiState =
                viewModel.awaitState { current ->
                    current.moduleOrder.map { module -> module.id } == listOf("plugins", "monitor", "system")
                }

            assertEquals(listOf("plugins", "monitor", "system"), state.moduleOrder.map { module -> module.id })
            assertEquals(listOf("news"), state.cards.map { card -> card.id }, "首页只投影可见小组件")
        }

    @Test
    fun updateNoticeIsRequestedOnceAndBadgeFollowsSharedState() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-pending"))
            sessionEnvironment.routeUpdateNoticeAck()
            val noticeRepository: UpdateNoticeRepository = noticeRepository(sessionEnvironment)
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, noticeRepository = noticeRepository)

            viewModel.awaitState { current -> current.hasNoticeBadge }
            assertEquals(1, updateNoticeRequestCount(sessionEnvironment), "首页只发出一次更新提示请求")

            noticeRepository.acknowledge()
            viewModel.awaitState { current -> !current.hasNoticeBadge }
            assertFalse(viewModel.state.value.hasNoticeBadge, "确认成功后角标清除")
        }

    @Test
    fun concurrentRefreshesShareOneRequest() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            val body: String = Fixtures.read("system", "update-notice-pending")
            sessionEnvironment.server.on("GET", "/api/webui/system/update-notice") {
                Thread.sleep(150)
                io.github.chinokou.maipanel.core.testing
                    .FakeResponse(body = body)
            }
            val noticeRepository: UpdateNoticeRepository = noticeRepository(sessionEnvironment)

            noticeRepository.refresh()
            noticeRepository.refresh()

            noticeRepository.state.awaitValueBlocking { state ->
                state.notice is io.github.chinokou.maipanel.core.ui.state.ContentState.Content
            }
            assertEquals(1, updateNoticeRequestCount(sessionEnvironment), "刷新去重只发出一次请求")
        }

    @Test
    fun noPendingNoticeMeansNoBadge() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-none"))
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment)

            val state: HomeUiState =
                viewModel.awaitState { current -> current.moduleOrder.isNotEmpty() && !current.hasNoticeBadge }
            assertFalse(state.hasNoticeBadge)
        }

    @Test
    fun realtimeConnectionStateUpdatesHomeUiStateAndReconnectTriggersImmediateConnect(): Unit =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            var allowWsToken: Boolean = false
            sessionEnvironment.server.on("GET", "/api/webui/ws-token") {
                if (allowWsToken) {
                    FakeResponse(body = """{"success":true,"token":"tok","expires_in":60}""")
                } else {
                    FakeResponse(status = 503, body = """{"detail":"down"}""")
                }
            }
            sessionEnvironment.server.on("GET", "/api/webui/ws") {
                FakeResponse(
                    webSocketListener =
                        object : WebSocketListener() {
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
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment)
            coordinator?.start()

            val reconnecting: HomeUiState =
                viewModel.awaitState { current -> current.realtimeStatus == HomeRealtimeStatus.Reconnecting }
            assertEquals(HomeRealtimeStatus.Reconnecting, reconnecting.realtimeStatus)

            allowWsToken = true
            viewModel.reconnectRealtime()

            val connected: HomeUiState =
                viewModel.awaitState { current -> current.realtimeStatus == HomeRealtimeStatus.Connected }
            assertEquals(HomeRealtimeStatus.Connected, connected.realtimeStatus)
            assertNotNull(connected.realtimeLastInboundEpochMillis)
        }

    @Test
    fun inboxUnreadCountDrivesNotificationBellBadge() =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeSystemStatus()
            sessionEnvironment.routeNews()
            sessionEnvironment.routeUpdateNotice()
            val store = InMemoryPreferencesStore()
            val noticeRepo = noticeRepository(sessionEnvironment)
            val layoutRepository =
                HomeLayoutRepository(
                    preferencesStore = store,
                    controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                    moduleDescriptors = HomeTestModules.four.toSet(),
                    homeCards = testCards.toSet(),
                    dispatchers = DefaultAppDispatchers,
                )
            val rtCoordinator =
                RealtimeCoordinator(
                    sessionController = sessionEnvironment.controller,
                    preferencesStore = store,
                    backgroundKeepAliveController = sessionEnvironment.backgroundKeepAliveController,
                    dispatchers = DefaultAppDispatchers,
                    logger = sessionEnvironment.logger,
                    realtimeTiming = RealtimeTiming(backoffBase = Duration.ofSeconds(20), backoffMax = Duration.ofSeconds(20)),
                ).also { created -> coordinator = created }
            val viewModel =
                HomeViewModel(
                    layoutRepository = layoutRepository,
                    runtimeRepository = HomeRuntimeRepository(sessionEnvironment.controller, FakeMonotonicClock()),
                    instancePulseRepository = InstancePulseRepository(sessionEnvironment.controller, FakeMonotonicClock()),
                    updateNoticeRepository = noticeRepo,
                    profileStore = sessionEnvironment.profileStore,
                    sessionController = sessionEnvironment.controller,
                    realtimeCoordinator = rtCoordinator,
                    notificationInboxStore = sessionEnvironment.notificationInboxStore,
                )

            viewModel.awaitState { current -> !current.hasNoticeBadge && current.unreadInboxCount == 0 }

            sessionEnvironment.notificationInboxStore.record(
                io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry(
                    id = "err-badge",
                    channelId = "logs_error",
                    title = "Error",
                    body = "boom",
                    timestampEpochMillis = 100L,
                ),
            )
            val badged = viewModel.awaitState { current -> current.hasNoticeBadge && current.unreadInboxCount == 1 }
            assertEquals(1, badged.unreadInboxCount)

            sessionEnvironment.notificationInboxStore.markRead("err-badge")
            val cleared = viewModel.awaitState { current -> !current.hasNoticeBadge && current.unreadInboxCount == 0 }
            assertEquals(0, cleared.unreadInboxCount)
        }

    private suspend fun readyEnvironment(): TestSessionEnvironment {
        val created = TestSessionEnvironment()
        environment = created
        created.routeHandshake()
        created.seedProfile()
        created.controller.connect()
        return created
    }

    private fun noticeRepository(environment: TestSessionEnvironment): UpdateNoticeRepository =
        UpdateNoticeRepository(
            repository = HomeRepository(sessionController = environment.controller),
            dispatchers = DefaultAppDispatchers,
        )

    private fun newViewModel(
        environment: TestSessionEnvironment,
        store: InMemoryPreferencesStore = InMemoryPreferencesStore(),
        noticeRepository: UpdateNoticeRepository = noticeRepository(environment),
        modules: List<ModuleDescriptor> = HomeTestModules.four,
        cards: List<HomeCard> = testCards,
    ): HomeViewModel {
        val layoutRepository =
            HomeLayoutRepository(
                preferencesStore = store,
                controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                moduleDescriptors = modules.toSet(),
                homeCards = cards.toSet(),
                dispatchers = DefaultAppDispatchers,
            )
        val rtCoordinator =
            RealtimeCoordinator(
                sessionController = environment.controller,
                preferencesStore = store,
                backgroundKeepAliveController = environment.backgroundKeepAliveController,
                dispatchers = DefaultAppDispatchers,
                logger = environment.logger,
                realtimeTiming = RealtimeTiming(backoffBase = Duration.ofSeconds(20), backoffMax = Duration.ofSeconds(20)),
            ).also { created -> coordinator = created }
        return HomeViewModel(
            layoutRepository = layoutRepository,
            runtimeRepository =
                HomeRuntimeRepository(
                    sessionController = environment.controller,
                    clock = FakeMonotonicClock(),
                ),
            instancePulseRepository = InstancePulseRepository(sessionController = environment.controller, clock = FakeMonotonicClock()),
            updateNoticeRepository = noticeRepository,
            profileStore = environment.profileStore,
            sessionController = environment.controller,
            realtimeCoordinator = rtCoordinator,
        )
    }

    private fun updateNoticeRequestCount(environment: TestSessionEnvironment): Int =
        environment
            .requests()
            .count { request -> request.url.encodedPath == "/api/webui/system/update-notice" }

    private fun HomeViewModel.awaitState(predicate: (HomeUiState) -> Boolean): HomeUiState {
        repeat(WAIT_ATTEMPTS) {
            val current: HomeUiState = state.value
            if (predicate(current)) {
                return current
            }
            Thread.sleep(WAIT_INTERVAL_MILLIS)
        }
        throw AssertionError("等待首页状态超时：${state.value}")
    }

    private fun <T> Flow<T>.awaitValueBlocking(predicate: (T) -> Boolean): T {
        repeat(WAIT_ATTEMPTS) {
            val current: T = runBlocking { first() }
            if (predicate(current)) {
                return current
            }
            Thread.sleep(WAIT_INTERVAL_MILLIS)
        }
        throw AssertionError("等待数据超时")
    }

    private companion object {
        private const val WAIT_ATTEMPTS: Int = 500

        private const val WAIT_INTERVAL_MILLIS: Long = 20L
    }
}
