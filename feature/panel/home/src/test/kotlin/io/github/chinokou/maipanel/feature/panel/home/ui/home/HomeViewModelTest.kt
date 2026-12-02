package io.github.chinokou.maipanel.feature.panel.home.ui.home

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ConnectionProfileType
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelManager
import io.github.chinokou.maipanel.core.network.bridge.SoftwareBridgeKeyStore
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionCredentialCache
import io.github.chinokou.maipanel.core.testing.FakeBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.testing.FakeBridgeTunnelEngine
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeLocalNetworkGate
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingLogger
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
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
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
    fun capturedRealUpdateNoticeAndStatusReplayCleanly(): Unit =
        runBlocking {
            val sessionEnvironment: TestSessionEnvironment = readyEnvironment()
            sessionEnvironment.routeUpdateNotice(body = Fixtures.read("system", "update-notice-real"))
            sessionEnvironment.server.on("GET", "/api/webui/system/status") {
                FakeResponse(body = Fixtures.read("system", "system-status-real"))
            }
            val noticeRepository: UpdateNoticeRepository = noticeRepository(sessionEnvironment)
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment, noticeRepository = noticeRepository)

            noticeRepository.state.awaitValueBlocking { state ->
                state.notice is io.github.chinokou.maipanel.core.ui.state.ContentState.Content
            }
            val uiState: HomeUiState = viewModel.awaitState { current -> current.moduleOrder.isNotEmpty() }
            assertEquals(1, updateNoticeRequestCount(sessionEnvironment), "真实更新提示样本只应请求一次")
            assertNotNull(uiState.runtime)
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

    @Test
    fun bridgeSessionPublishesEasyTierTunnelTelemetryInHomeUiState() =
        runBlocking {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certFpHex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString("") { byte -> "%02x".format(byte) }

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-authenticated"))
                }
                server.on("GET", "/api/webui/setup/status") {
                    FakeResponse(body = Fixtures.read("auth", "setup-status-done"))
                }
                server.on("GET", "/api/webui/system/update-notice") {
                    FakeResponse(body = Fixtures.read("system", "update-notice-none"))
                }
                server.on("GET", "/api/webui/system/status") {
                    FakeResponse(body = Fixtures.read("system", "system-status"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("home-bridge-alias")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        dispatchers = DefaultAppDispatchers,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val sessionFactory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        dispatchers = DefaultAppDispatchers,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = sessionFactory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(),
                        dispatchers = DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                val store = InMemoryPreferencesStore()
                val rtCoordinator =
                    RealtimeCoordinator(
                        sessionController = controller,
                        preferencesStore = store,
                        backgroundKeepAliveController = FakeBackgroundKeepAliveController(),
                        dispatchers = DefaultAppDispatchers,
                        logger = logger,
                        realtimeTiming = RealtimeTiming(backoffBase = Duration.ofSeconds(20), backoffMax = Duration.ofSeconds(20)),
                    )
                try {
                    val config =
                        BridgeConfig(
                            networkName = "maipanel-home-test",
                            networkSecret = Secret.of("secret"),
                            peers = listOf("tcp://relay-1.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certFpHex,
                            deviceId = "mp-home01",
                            keystoreAlias = "home-bridge-alias",
                        )
                    val profile =
                        BackendProfile(
                            id = ProfileId("bridge-home"),
                            displayName = "隧道麦麦",
                            endpoint =
                                ServerEndpoint(
                                    scheme = Scheme.Https,
                                    host = config.sniHost,
                                    port = config.remotePort,
                                    basePath = "",
                                ),
                            trustPolicy = TrustPolicy.PinnedCertificate(config.pinnedFingerprintBytes()),
                            cleartextAcknowledged = false,
                            accessToken = Secret.of("token-123"),
                            connectionType = ConnectionProfileType.Bridge,
                            bridgeConfig = config,
                        )
                    profileStore.upsert(profile)
                    profileStore.setCurrent(profile.id)
                    controller.connect()

                    val instanceName: String = engine.startedInstances.single().instanceName
                    engine.networkInfosJson =
                        """
                        {
                          "map": {
                            "$instanceName": {
                              "running": true,
                              "my_node_info": {
                                "peer_id": 1,
                                "hostname": "phone-client",
                                "version": "2.7.1",
                                "virtual_ipv4": { "address": { "addr": 176061954 }, "network_length": 24 },
                                "stun_info": {
                                  "udp_nat_type": 3,
                                  "tcp_nat_type": 5
                                }
                              },
                              "peer_route_pairs": [
                                {
                                  "route": {
                                    "peer_id": 100,
                                    "hostname": "maibot-host",
                                    "version": "2.7.1",
                                    "ipv4_addr": { "address": { "addr": 176061953 }, "network_length": 24 },
                                    "cost": 1,
                                    "path_latency": 28,
                                    "stun_info": { "udp_nat_type": 2 }
                                  },
                                  "peer": {
                                    "peer_id": 100,
                                    "conns": [
                                      {
                                        "tunnel": { "tunnel_type": "udp" },
                                        "stats": {
                                          "latency_us": 27400,
                                          "rx_bytes": 4096,
                                          "tx_bytes": 2048
                                        },
                                        "loss_rate": 0.0,
                                        "is_closed": false
                                      }
                                    ]
                                  }
                                },
                                {
                                  "route": {
                                    "peer_id": 200,
                                    "hostname": "PublicServer_hk",
                                    "version": "2.7.1",
                                    "cost": 1,
                                    "path_latency": 45,
                                    "feature_flag": { "is_public_server": true }
                                  },
                                  "peer": {
                                    "peer_id": 200,
                                    "conns": [
                                      {
                                        "tunnel": { "tunnel_type": "wss" },
                                        "stats": {
                                          "latency_us": 44200,
                                          "rx_bytes": 512,
                                          "tx_bytes": 256
                                        },
                                        "loss_rate": 0.01,
                                        "is_closed": false
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          }
                        }
                        """.trimIndent()

                    val layoutRepository =
                        HomeLayoutRepository(
                            preferencesStore = store,
                            controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                            moduleDescriptors = HomeTestModules.four.toSet(),
                            homeCards = testCards.toSet(),
                            dispatchers = DefaultAppDispatchers,
                        )
                    val viewModel =
                        HomeViewModel(
                            layoutRepository = layoutRepository,
                            runtimeRepository = HomeRuntimeRepository(controller, FakeMonotonicClock()),
                            instancePulseRepository = InstancePulseRepository(controller, FakeMonotonicClock()),
                            updateNoticeRepository = UpdateNoticeRepository(HomeRepository(controller), DefaultAppDispatchers),
                            profileStore = profileStore,
                            sessionController = controller,
                            realtimeCoordinator = rtCoordinator,
                        )

                    val state: HomeUiState =
                        viewModel.awaitState { current ->
                            current.bridgeTunnel?.routeMode == HomeBridgeRouteMode.P2p
                        }
                    val tunnel: HomeBridgeTunnelUi = assertNotNull(state.bridgeTunnel)
                    assertEquals(HomeBridgeRouteMode.P2p, tunnel.routeMode)
                    assertEquals(27L, tunnel.latencyMillis)
                    assertEquals("udp", tunnel.tunnelProtocol)
                    assertEquals(0f, tunnel.lossRate)
                    assertEquals("10.126.126.2", tunnel.localVirtualIpv4)
                    assertEquals("phone-client", tunnel.localHostname)
                    assertEquals("2.7.1", tunnel.localVersion)
                    assertEquals(HomeBridgeNatType.FullCone, tunnel.localUdpNatType)
                    assertEquals(HomeBridgeNatType.PortRestricted, tunnel.localTcpNatType)
                    assertEquals("maibot-host", tunnel.remoteHostname)
                    assertEquals(HomeBridgeNatType.NoPat, tunnel.remoteUdpNatType)
                    assertEquals(4096L, tunnel.rxBytes)
                    assertEquals(2048L, tunnel.txBytes)
                    assertEquals(1, tunnel.relayNodes.size)
                    assertEquals("PublicServer_hk", tunnel.relayNodes.single().hostname)
                    assertEquals("wss", tunnel.relayNodes.single().tunnelProtocol)
                    assertEquals(44L, tunnel.relayNodes.single().latencyMillis)
                } finally {
                    rtCoordinator.close()
                    controller.close()
                }
            }
        }

    @Test
    fun refreshRuntimeAndPullRefreshDoNotThrowWithoutActiveSession() =
        runBlocking {
            val sessionEnvironment = TestSessionEnvironment()
            environment = sessionEnvironment
            val viewModel: HomeViewModel = newViewModel(sessionEnvironment)

            viewModel.refreshRuntime()
            viewModel.retryRuntime()
            viewModel.pullRefresh()

            assertFalse(viewModel.state.value.refreshing)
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
