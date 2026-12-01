package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingClient
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingCodec
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelManager
import io.github.chinokou.maipanel.core.network.bridge.SoftwareBridgeKeyStore
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionCredentialCache
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeBridgeTunnelEngine
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeLocalNetworkGate
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.panel.connection.ui.history.ConnectionHistorySelection
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.TokenInputError
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.addressText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Rule
import org.junit.Test
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** 登录一级页 ViewModel 单元测试（docs/ARCHITECTURE.md §6.3 第 2 条、§10.1）。 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun newDirectRejectsMissingTokenAndSupportsSaveOnlyThenLogin() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val viewModel = createViewModel(environment)
                val serverUrl = environment.endpointOf(environment.server).addressText()

                viewModel.state.test {
                    awaitItem()
                    viewModel.openCreateDialog()
                    awaitState { it.createDialogOpen }

                    // 无令牌禁止保存
                    viewModel.onCreateDisplayNameChange("家里实例")
                    viewModel.onCreateAddressChange(serverUrl)
                    viewModel.saveNewDirect(loginAfterSave = false)
                    val tokenRejected = awaitState { it.createTokenError == TokenInputError.Required }
                    assertTrue(tokenRejected.createDialogOpen)
                    assertTrue(
                        environment.profileStore.profiles
                            .first()
                            .isEmpty(),
                        "无令牌不得保存实例",
                    )

                    // 填写令牌后点击「仅保存」：入库并关闭弹窗，不主动登录
                    viewModel.createTokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.saveNewDirect(loginAfterSave = false)
                    val savedOnly = awaitState { !it.createDialogOpen && it.savedInstances.size == 1 }
                    val savedProfile =
                        environment.profileStore.profiles
                            .first()
                            .single()
                    assertEquals("家里实例", savedProfile.displayName)
                    assertEquals(Secret.of(TOKEN), savedProfile.accessToken)
                    assertEquals(SessionState.NoProfile, environment.controller.state.value, "仅保存不应立即发起连接")
                    assertEquals(savedProfile.id.value, savedOnly.otherInstances.single().id)

                    // 在列表卡片上点击「登录」完成登录
                    viewModel.loginProfile(savedProfile.id.value)
                    awaitState { it.setupRequired }
                    assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret())
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun newDirectSaveAndLoginConnectsImmediately() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.openCreateDialog()
                    viewModel.onCreateAddressChange(environment.endpointOf(environment.server).addressText())
                    viewModel.createTokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.saveNewDirect(loginAfterSave = true)

                    awaitState { it.setupRequired && !it.createDialogOpen }
                    assertEquals(
                        1,
                        environment.profileStore.profiles
                            .first()
                            .size,
                    )
                    assertTrue(viewModel.createTokenState.text.isEmpty(), "保存后清空新建令牌输入")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun errorFieldClassifiesTokenAddressAndCardOnlyAccurately() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                var verifyMode = "invalid"
                environment.server.on("POST", "/api/webui/auth/verify") {
                    when (verifyMode) {
                        "rate_limited" -> {
                            FakeResponse(
                                status = 429,
                                headers = listOf("Retry-After" to "30"),
                                body = """{"detail": "登录尝试过多"}""",
                            )
                        }

                        "server_500" -> {
                            FakeResponse(status = 500, body = """{"detail": "服务器内部异常"}""")
                        }

                        else -> {
                            FakeResponse(body = Fixtures.read("auth", "auth-verify-invalid"))
                        }
                    }
                }
                val profile = environment.seedProfile(id = "p1", accessToken = Secret.of(TOKEN))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitState { it.savedInstances.size == 1 }

                    // 1. 令牌校验失败 -> 归类为 Token，输入新令牌后自动清除令牌框高亮但保留卡片红框
                    viewModel.loginProfile(profile.id.value)
                    val failed = awaitState { it.submitState is SubmitState.Failed }
                    assertEquals(profile.id.value, failed.errorProfileId)
                    assertEquals(InstanceErrorField.Token, failed.errorField)
                    val failure = assertIs<SubmitState.Failed>(failed.submitState)
                    assertEquals("Token 无效或已过期", assertIs<ApiError.Business>(failure.error).message)

                    viewModel.onEditTokenChanged()
                    val tokenCleared = awaitState { it.errorField == InstanceErrorField.CardOnly }
                    assertEquals(profile.id.value, tokenCleared.errorProfileId, "修改令牌后整卡错误标识仍在")

                    // 2. 429 限流 -> 归类为 Token 且附带倒计时
                    verifyMode = "rate_limited"
                    viewModel.loginProfile(profile.id.value)
                    val limited = awaitState { it.retryAfter != null && it.errorProfileId == profile.id.value }
                    assertEquals(Duration.ofSeconds(30), limited.retryAfter)
                    assertEquals(InstanceErrorField.Token, limited.errorField)

                    // 3. HTTP 500 无法归类为地址或令牌 -> 归类为 CardOnly
                    verifyMode = "server_500"
                    viewModel.loginProfile(profile.id.value)
                    val httpFailed =
                        awaitState { state ->
                            val submit = state.submitState as? SubmitState.Failed
                            submit?.error is ApiError.Http
                        }
                    assertEquals(profile.id.value, httpFailed.errorProfileId)
                    assertEquals(InstanceErrorField.CardOnly, httpFailed.errorField)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun notMaiBotErrorHighlightsAddressFieldAndClearsOnEdit() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.server.on("GET", "/api/webui/health") {
                    FakeResponse(body = """{"status":"ok","service":"other-service"}""")
                }
                val profile = environment.seedProfile(id = "p1", accessToken = Secret.of(TOKEN))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitState { it.savedInstances.size == 1 }
                    viewModel.loginProfile(profile.id.value)
                    val failed = awaitState { it.notice == ConnectionNoticeUi.NotMaiBot }
                    assertEquals(profile.id.value, failed.errorProfileId)
                    assertEquals(InstanceErrorField.Address, failed.errorField)

                    viewModel.toggleExpandProfile(profile.id.value)
                    awaitState { it.expandedProfileId == profile.id.value }
                    viewModel.onEditAddressChange("https://new.example.invalid:8001")
                    val cleared = awaitState { it.errorField == InstanceErrorField.CardOnly }
                    assertEquals(profile.id.value, cleared.errorProfileId)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun inlineEditReorderAutoLoginAndBatchDeleteWorkEndToEnd() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-done"))
                val p1: BackendProfile = environment.seedProfile(id = "p1", current = false, accessToken = Secret.of(TOKEN))
                val p2: BackendProfile = environment.seedProfile(id = "p2", current = false, accessToken = Secret.of(TOKEN))
                val p3: BackendProfile = environment.seedProfile(id = "p3", current = false, accessToken = Secret.of(TOKEN))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    val initial = awaitState { it.savedInstances.size == 3 }
                    assertEquals(listOf(p1.id.value, p2.id.value, p3.id.value), initial.otherInstances.map { it.id })

                    // 列表内拖拽重排顺序并持久化
                    viewModel.reorderOtherInstances(listOf(p3.id.value, p1.id.value, p2.id.value))
                    val reordered =
                        awaitState { it.otherInstances.map(SavedInstanceUi::id) == listOf(p3.id.value, p1.id.value, p2.id.value) }
                    assertEquals(
                        listOf(p3.id, p1.id, p2.id),
                        environment.profileStore.profiles
                            .first()
                            .map(BackendProfile::id),
                    )

                    // 拖入自动登录槽位：p1 进入上区，p3/p2 留在下区并保持原顺序
                    viewModel.setAutoLoginProfile(p1.id.value)
                    val pinned = awaitState { it.autoLoginInstance?.id == p1.id.value }
                    assertEquals(listOf(p3.id.value, p2.id.value), pinned.otherInstances.map { it.id })

                    // 从自动登录槽位拖回下方列表指定位置（p3 与 p2 中间）
                    viewModel.moveOutOfAutoLogin(p1.id.value, listOf(p3.id.value, p1.id.value, p2.id.value))
                    val movedOut =
                        awaitState {
                            it.autoLoginInstance == null &&
                                it.otherInstances.map(SavedInstanceUi::id) == listOf(p3.id.value, p1.id.value, p2.id.value)
                        }
                    assertEquals(3, movedOut.savedInstances.size)

                    // 原地展开编辑名称并保存
                    viewModel.toggleExpandProfile(p1.id.value)
                    awaitState { it.expandedProfileId == p1.id.value }
                    viewModel.onEditDisplayNameChange("重命名实例")
                    viewModel.saveExpandedProfile(loginAfterSave = false)
                    awaitState { state ->
                        state.expandedProfileId == null &&
                            state.savedInstances.any { item -> item.id == p1.id.value && item.displayName == "重命名实例" }
                    }

                    // 再次展开修改并触发「保存并登录」
                    viewModel.toggleExpandProfile(p1.id.value)
                    awaitState { it.expandedProfileId == p1.id.value }
                    viewModel.onEditDisplayNameChange("保存并登录实例")
                    viewModel.saveExpandedProfile(loginAfterSave = true)
                    awaitState { state ->
                        state.expandedProfileId == null &&
                            state.savedInstances.any { item ->
                                item.id == p1.id.value &&
                                    item.displayName == "保存并登录实例" &&
                                    item.isConnected
                            }
                    }

                    // 批量选择删除 p2 与 p3
                    viewModel.toggleSelectionMode()
                    awaitState { it.selectionMode }
                    viewModel.toggleSelectProfile(p2.id.value)
                    viewModel.toggleSelectProfile(p3.id.value)
                    awaitState { it.selectedProfileIds == setOf(p2.id.value, p3.id.value) }
                    viewModel.requestBatchDelete()
                    awaitState { it.pendingDeleteProfileIds == setOf(p2.id.value, p3.id.value) }
                    viewModel.confirmDeleteProfiles()
                    val afterBatchDelete = awaitState { it.savedInstances.size == 1 && !it.selectionMode }
                    assertEquals(p1.id.value, afterBatchDelete.savedInstances.single().id)
                    assertEquals(3, reordered.savedInstances.size)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun cleartextDetectionUsesDebounceAndFocusLossAndSkipsLoopback() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val viewModel = createViewModel(environment)
                viewModel.state.test {
                    awaitItem()
                    viewModel.openCreateDialog()
                    awaitState { it.createDialogOpen }

                    // 键入远程 HTTP 地址时不会瞬间弹出提醒
                    viewModel.onCreateAddressChange("http://192.168.1.2:8001")
                    val typing = awaitState { it.createAddress == "http://192.168.1.2:8001" }
                    assertFalse(typing.createCleartext, "键入期间不应立即弹出明文 HTTP 提示")

                    // 未满 5 秒不提前弹出提醒
                    advanceTimeBy(4_000L)
                    runCurrent()
                    assertFalse(viewModel.state.value.createCleartext, "停止输入未满 5 秒不应提前触发提示")

                    // 等待满 5 秒后触发提示
                    advanceTimeBy(1_100L)
                    runCurrent()
                    val debounced = awaitState { it.createCleartext }
                    assertTrue(debounced.createCleartext, "停止输入满 5 秒后触发提示")

                    // 改为本地回环地址立即清除提示
                    viewModel.onCreateAddressChange("http://127.0.0.1:8001")
                    val loopback = awaitState { it.createAddress == "http://127.0.0.1:8001" && !it.createCleartext }
                    assertFalse(loopback.createCleartext, "本地回环地址不显示明文警告")

                    // 再次输入远程 HTTP 并在失焦时立即触发（无需等待防抖）
                    viewModel.onCreateAddressChange("http://10.0.0.5:8001")
                    val beforeBlur = awaitState { it.createAddress == "http://10.0.0.5:8001" }
                    assertFalse(beforeBlur.createCleartext)
                    viewModel.onCreateAddressFocusLost()
                    val afterBlur = awaitState { it.createCleartext }
                    assertTrue(afterBlur.createCleartext, "切换输入框失焦后立即检测并提示")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun bridgePairingSupportsSaveOnlyAndZeroRestartSaveAndLogin() =
        runTest(timeout = 15.seconds) {
            val held: HeldCertificate =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs: HandshakeCertificates = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certFpBytes: ByteArray = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)
            val pairingCode: String =
                BridgePairingCodec.encode(
                    netIdBytes = ByteArray(16) { idx -> (idx + 1).toByte() },
                    netSecretBytes = ByteArray(32) { idx -> (idx + 10).toByte() },
                    certFpBytes = certFpBytes,
                    pairTokenBytes = ByteArray(16) { idx -> (0x20 + idx).toByte() },
                    peers = listOf("tcp://relay-1.example.invalid:11010"),
                )

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("POST", "/_bridge/v1/pair/begin") {
                    FakeResponse(
                        body = """{"device_id":"mp-client001","bridge_version":"1","server_name":"家里麦麦","expires_at":1730000480.0}""",
                    )
                }
                var completeCalls = 0
                server.on("POST", "/_bridge/v1/pair/complete") {
                    completeCalls += 1
                    if (completeCalls == 1) {
                        FakeResponse(status = 401, body = """{"valid":false,"message":"令牌无效"}""")
                    } else {
                        FakeResponse(
                            body =
                                """
                                {
                                  "device_id": "mp-client001",
                                  "device_name": "Pixel",
                                  "bridge_version": "1",
                                  "server_name": "家里麦麦",
                                  "session_token": "mpbs1.pair-sealed-01",
                                  "session_expires_at": 1730604800.0
                                }
                                """.trimIndent(),
                        )
                    }
                }
                val cancelSignal = CountDownLatch(1)
                server.on("POST", "/_bridge/v1/pair/cancel") {
                    cancelSignal.countDown()
                    FakeResponse(body = """{"cancelled":true}""")
                }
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
                server.start()

                val dispatchers = DefaultAppDispatchers
                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val preferencesStore = InMemoryPreferencesStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        dispatchers = dispatchers,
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
                        dispatchers = dispatchers,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val sessionController =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = sessionFactory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(),
                        dispatchers = dispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val historySelection = ConnectionHistorySelection()
                    val viewModel =
                        LoginViewModel(
                            sessionController = sessionController,
                            profileRepository = ProfileRepository(profileStore, sessionController),
                            connectionTester =
                                ConnectionTester(
                                    sessionFactory = sessionFactory,
                                    certificateProbe = CertificateProbe(logger = logger, dispatchers = dispatchers),
                                    localNetworkGate = FakeLocalNetworkGate(),
                                ),
                            historySelection = historySelection,
                            bridgePairingClient =
                                BridgePairingClient(
                                    tunnelManager = tunnelManager,
                                    keyStore = keyStore,
                                    userAgent = "MaiPanel/test",
                                    clock = clock,
                                    logger = logger,
                                    dispatchers = dispatchers,
                                    exchangeRetryCount = 1,
                                ),
                            preferencesStore = preferencesStore,
                        )

                    viewModel.state.test {
                        awaitItem()

                        // 阶段 1 取消会通知宿主机且不入库
                        historySelection.deliverPairingCode(pairingCode)
                        val staged = awaitState { it.createDialogOpen && it.pendingPairFingerprintShort != null }
                        assertEquals(LoginMode.Bridge, staged.createMode)

                        viewModel.confirmPairing()
                        awaitState { it.awaitingBridgeLogin }
                        assertTrue(profileStore.profiles.first().isEmpty())

                        viewModel.cancelBridgePairing()
                        awaitState { !it.awaitingBridgeLogin }
                        assertTrue(cancelSignal.await(5, TimeUnit.SECONDS), "取消配对应通知宿主机")

                        // 再次配对：错误令牌拦截 -> 正确令牌点击「保存并登录」-> 零重启隧道直接 Ready
                        val startCallsBeforeSecondPair: Int = engine.startedInstances.size
                        viewModel.pastePairingCode(pairingCode)
                        awaitState { it.pendingPairFingerprintShort != null }
                        viewModel.confirmPairing()
                        awaitState { it.awaitingBridgeLogin }

                        viewModel.createTokenState.setTextAndPlaceCursorAtEnd("WrongToken1!")
                        viewModel.completeBridgePairing(loginAfterSave = true)
                        val rejected = awaitState { it.bridgeLoginTokenError != null }
                        assertEquals("令牌无效", rejected.bridgeLoginTokenError)
                        assertTrue(profileStore.profiles.first().isEmpty())

                        viewModel.createTokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                        viewModel.completeBridgePairing(loginAfterSave = true)
                        val loggedIn =
                            awaitState { state ->
                                !state.createDialogOpen && state.savedInstances.any { it.isConnected }
                            }
                        assertEquals(1, loggedIn.savedInstances.size)
                        val savedProfile = profileStore.profiles.first().single()
                        assertEquals("家里麦麦", savedProfile.displayName)
                        assertTrue(savedProfile.isBridge)
                        assertEquals(Secret.of("mpbs1.pair-sealed-01"), savedProfile.accessToken)
                        assertEquals(Secret.of("mpbs1.pair-sealed-01"), credentialCache.currentSecret())
                        assertTrue(viewModel.createTokenState.text.isEmpty(), "配对完成后应立即清空明文令牌输入")
                        assertEquals(
                            startCallsBeforeSecondPair + 1,
                            engine.startedInstances.size,
                            "配对后点击保存并登录应复用活跃隧道，不得重复重启 EasyTier",
                        )

                        // 原地展开编辑桥接实例：输入明文点击「仅保存」会被拦截，不得把明文写入档案
                        viewModel.toggleExpandProfile(savedProfile.id.value)
                        awaitState { it.expandedProfileId == savedProfile.id.value }
                        viewModel.editTokenState.setTextAndPlaceCursorAtEnd("OfflinePlaintext1!")
                        viewModel.saveExpandedProfile(loginAfterSave = false)
                        val blocked = awaitState { it.editTokenError == TokenInputError.BridgeRequiresOnlineLogin }
                        assertEquals(TokenInputError.BridgeRequiresOnlineLogin, blocked.editTokenError)
                        assertEquals(
                            Secret.of("mpbs1.pair-sealed-01"),
                            profileStore.profiles
                                .first()
                                .single()
                                .accessToken,
                        )

                        // 仅修改显示名称并保存：保留已保存的 mpbs1. 密文不变
                        viewModel.editTokenState.setTextAndPlaceCursorAtEnd("")
                        viewModel.onEditDisplayNameChange("客厅麦麦")
                        viewModel.saveExpandedProfile(loginAfterSave = false)
                        awaitState { state ->
                            state.expandedProfileId == null &&
                                state.savedInstances.single().displayName == "客厅麦麦"
                        }
                        assertEquals(
                            Secret.of("mpbs1.pair-sealed-01"),
                            profileStore.profiles
                                .first()
                                .single()
                                .accessToken,
                        )
                        cancelAndIgnoreRemainingEvents()
                    }
                } finally {
                    sessionController.close()
                }
            }
        }

    @Test
    fun transientLoginFailureAutoDismissesWhilePersistentBlockerRemainsVisible() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.server.on("GET", "/api/webui/health") {
                    FakeResponse(body = """{"service":"other-service"}""")
                }
                val profile = environment.seedProfile(id = "auto-dismiss-1", accessToken = Secret.of(TOKEN))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.loginProfile(profile.id.value)
                    val failed = awaitState { it.notice == ConnectionNoticeUi.NotMaiBot && it.errorProfileId == profile.id.value }
                    assertEquals(profile.id.value, failed.errorProfileId)

                    advanceTimeBy(LoginViewModel.ERROR_FEEDBACK_AUTO_DISMISS_MILLIS - 100L)
                    runCurrent()
                    assertEquals(ConnectionNoticeUi.NotMaiBot, viewModel.state.value.notice)
                    assertEquals(profile.id.value, viewModel.state.value.errorProfileId)

                    advanceTimeBy(200L)
                    runCurrent()
                    val cleared = awaitState { it.notice == null && it.errorProfileId == null }
                    assertNull(cleared.notice)
                    assertNull(cleared.errorProfileId)

                    // 需要用户授权本地网络时不得自动消失
                    environment.localNetworkGate.access = LocalNetworkAccess.PermissionRequired
                    viewModel.loginProfile(profile.id.value)
                    val blocked =
                        awaitState {
                            it.notice == ConnectionNoticeUi.LocalNetworkPermissionRequired &&
                                it.errorProfileId == profile.id.value
                        }
                    assertEquals(ConnectionNoticeUi.LocalNetworkPermissionRequired, blocked.notice)

                    advanceTimeBy(LoginViewModel.ERROR_FEEDBACK_AUTO_DISMISS_MILLIS * 2)
                    runCurrent()
                    assertEquals(ConnectionNoticeUi.LocalNetworkPermissionRequired, viewModel.state.value.notice)
                    assertEquals(profile.id.value, viewModel.state.value.errorProfileId)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun cancelLoginStopsInFlightHandshakeCalmlyWithoutErrorAndAllowsImmediateRetry() =
        runTest {
            val healthEntered = CountDownLatch(1)
            val blockHealth = AtomicBoolean(true)
            val releaseBlockedHealth = CountDownLatch(1)
            val environment = TestSessionEnvironment()
            try {
                environment.server.on("GET", "/api/webui/health") {
                    if (blockHealth.get()) {
                        healthEntered.countDown()
                        releaseBlockedHealth.await(5, TimeUnit.SECONDS)
                    }
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                }
                environment.routeVersion()
                environment.routeAuthCheck()
                environment.routeSetupStatus(body = Fixtures.read("auth", "setup-status-done"))
                val profile = environment.seedProfile(id = "cancel-login-1", accessToken = Secret.of(TOKEN))
                val viewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.loginProfile(profile.id.value)
                    awaitState { it.connectingProfileId == profile.id.value }
                    assertTrue(healthEntered.await(5, TimeUnit.SECONDS), "登录请求应进入 health 握手")

                    viewModel.cancelLogin()
                    val cancelled = awaitState { it.connectingProfileId == null }
                    assertNull(cancelled.errorProfileId)
                    assertNull(cancelled.notice)
                    assertEquals(SubmitState.Idle, cancelled.submitState)
                    assertEquals(SessionState.NoProfile, environment.controller.state.value)

                    // 取消后可立即再次登录成功
                    blockHealth.set(false)
                    releaseBlockedHealth.countDown()
                    viewModel.loginProfile(profile.id.value)
                    val ready =
                        awaitState {
                            it.connectingProfileId == null &&
                                it.savedInstances.single().isConnected
                        }
                    assertTrue(ready.savedInstances.single().isConnected)
                    assertNull(ready.errorProfileId)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                releaseBlockedHealth.countDown()
                environment.close()
            }
        }

    private fun createViewModel(
        environment: TestSessionEnvironment,
        historySelection: ConnectionHistorySelection = ConnectionHistorySelection(),
    ): LoginViewModel {
        val repository =
            ProfileRepository(
                profileStore = environment.profileStore,
                sessionController = environment.controller,
            )
        val tester =
            ConnectionTester(
                sessionFactory = environment.sessionFactory,
                certificateProbe =
                    CertificateProbe(
                        logger = environment.logger,
                        dispatchers =
                            FakeAppDispatchers(
                                io = mainDispatcherRule.testDispatcher,
                                default = mainDispatcherRule.testDispatcher,
                            ),
                    ),
                localNetworkGate = environment.localNetworkGate,
            )
        val pairingClient =
            BridgePairingClient(
                tunnelManager =
                    BridgeTunnelManager(
                        engine = FakeBridgeTunnelEngine(),
                        logger = environment.logger,
                        probeLocalPortReady = false,
                    ),
                keyStore = SoftwareBridgeKeyStore(),
                userAgent = "MaiPanel/test",
                clock = environment.clock,
                logger = environment.logger,
                exchangeRetryCount = 1,
            )
        return LoginViewModel(
            sessionController = environment.controller,
            profileRepository = repository,
            connectionTester = tester,
            historySelection = historySelection,
            bridgePairingClient = pairingClient,
            preferencesStore = environment.preferencesStore,
        )
    }

    private suspend fun ReceiveTurbine<LoginUiState>.awaitState(predicate: (LoginUiState) -> Boolean): LoginUiState {
        var item: LoginUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        private const val TOKEN: String = "Abcdefgh1!"
    }
}
