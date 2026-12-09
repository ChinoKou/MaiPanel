package io.github.chinokou.maipanel.feature.panel.connection.ui.editor

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ConnectionProfileType
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.SoftwareBridgeKeyStore
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.panel.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.DisplayNameError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实例编辑页的 ViewModel（docs/ARCHITECTURE.md §6.1 第 2 条、§6.7）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ProfileEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun plaintextEndpointRequiresConfirmationBeforeTest() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHealth()
                environment.routeVersion()
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel: ProfileEditorViewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.onAddressChange(environment.addressTextOf(environment.server))
                    viewModel.testConnection()
                    val pending: ProfileEditorUiState = awaitState { state -> state.pendingCleartext }

                    assertTrue(pending.pendingCleartext, "明文端点测试前应要求确认")
                    assertTrue(environment.requests().isEmpty(), "确认之前不应发出请求")

                    viewModel.confirmCleartext()
                    val result: ProfileEditorUiState = awaitState { state -> state.testResult != null }

                    assertIs<ConnectionTestUi.Reachable>(result.testResult)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun plaintextEndpointRequiresConfirmationBeforeSave() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel: ProfileEditorViewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.onAddressChange(environment.addressTextOf(environment.server))
                    viewModel.save(connectionToken = null)
                    val pending: ProfileEditorUiState = awaitState { state -> state.pendingCleartext }
                    assertTrue(pending.pendingCleartext, "明文端点保存前应要求确认")
                    assertFalse(
                        environment.profileStore.profiles
                            .first()
                            .first()
                            .cleartextAcknowledged,
                        "确认之前不应写入明文确认",
                    )

                    viewModel.confirmCleartext()
                    val saved: ProfileEditorUiState = awaitState { state -> state.finished }

                    assertTrue(saved.dirty.not(), "保存成功后不再有未保存的修改")
                    assertEquals(
                        1,
                        environment.profileStore.profiles
                            .first()
                            .size,
                        "确认后更新同一个实例档案",
                    )
                    assertTrue(
                        environment.profileStore.profiles
                            .first()
                            .single()
                            .cleartextAcknowledged,
                        "确认后应写入明文确认",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun certificateConfirmationRetestsWithPinnedFingerprint() =
        runTest {
            val environment = TestSessionEnvironment(this)
            val certificate: HeldCertificate = heldCertificate(includeIpAddress = true)
            val tlsServer: FakeMaiBotServer = httpsServer(certificate)
            try {
                tlsServer.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                tlsServer.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version": "${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)
                viewModel.onAddressChange("https://127.0.0.1:${tlsServer.url("/").port}")

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.testConnection()
                    val untrusted: ProfileEditorUiState = awaitState { state -> state.testResult is ConnectionTestUi.UntrustedCertificate }
                    val certificateUi: CertificateUi =
                        assertIs<ConnectionTestUi.UntrustedCertificate>(untrusted.testResult).certificate
                    assertTrue(certificateUi.hostMatches, "SAN 含目标主机时应允许确认")

                    viewModel.confirmCertificate()
                    val reachable: ProfileEditorUiState = awaitState { state -> state.testResult is ConnectionTestUi.Reachable }

                    assertIs<ConnectionTestUi.Reachable>(reachable.testResult)

                    viewModel.save(connectionToken = null)
                    awaitState { state -> state.finished }
                    val savedProfile: BackendProfile =
                        environment.profileStore.profiles
                            .first()
                            .single()
                    assertIs<TrustPolicy.PinnedCertificate>(savedProfile.trustPolicy, "确认后应以固定指纹保存")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                tlsServer.close()
                environment.close()
            }
        }

    @Test
    fun certificateWithoutHostMatchHasNoConfirmation() =
        runTest {
            val environment = TestSessionEnvironment(this)
            val certificate: HeldCertificate = heldCertificate(includeIpAddress = false)
            val tlsServer: FakeMaiBotServer = httpsServer(certificate)
            try {
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)
                viewModel.onAddressChange("https://127.0.0.1:${tlsServer.url("/").port}")

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.testConnection()
                    val untrusted: ProfileEditorUiState = awaitState { state -> state.testResult is ConnectionTestUi.UntrustedCertificate }

                    val certificateUi: CertificateUi =
                        assertIs<ConnectionTestUi.UntrustedCertificate>(untrusted.testResult).certificate
                    assertFalse(certificateUi.hostMatches, "SAN 不含目标主机时应禁止确认")

                    viewModel.confirmCertificate()

                    assertIs<ConnectionTestUi.UntrustedCertificate>(viewModel.state.value.testResult, "目标主机不匹配时确认不改变结论")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                tlsServer.close()
                environment.close()
            }
        }

    @Test
    fun displayNameDefaultsToHostName() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.onAddressChange(environment.addressTextOf(environment.server))
                    viewModel.onDisplayNameChange("")
                    viewModel.save(connectionToken = null)
                    awaitState { state -> state.pendingCleartext }
                    viewModel.confirmCleartext()
                    awaitState { state -> state.finished }

                    assertEquals(
                        environment.server.url("/").host,
                        environment.profileStore.profiles
                            .first()
                            .single()
                            .displayName,
                        "显示名留空时使用主机名",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun tooLongDisplayNameIsRejected() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)
                viewModel.onAddressChange(environment.addressTextOf(environment.server))
                viewModel.onDisplayNameChange("名".repeat(41))

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.save(connectionToken = null)
                    val invalid: ProfileEditorUiState = awaitState { state -> state.displayNameError != null }

                    assertEquals(DisplayNameError.TooLong, invalid.displayNameError)
                    assertEquals(
                        profile.displayName,
                        environment.profileStore.profiles
                            .first()
                            .single()
                            .displayName,
                        "校验失败时不应更新档案",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun editingCurrentProfileSelectsAndHandshakes() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedProfile(id = "existing", accessToken = Secret.of("token-1"))
                val viewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    val loaded: ProfileEditorUiState = awaitState { state -> !state.loading }
                    assertEquals(environment.addressTextOf(environment.server), loaded.address, "编辑页应载入已有地址")
                    assertEquals(profile.displayName, loaded.displayName, "编辑页应载入已有显示名")

                    viewModel.onDisplayNameChange("新的显示名")
                    viewModel.save(connectionToken = null)
                    awaitState { state -> state.finished }

                    assertEquals(
                        "新的显示名",
                        environment.profileStore.profiles
                            .first()
                            .single()
                            .displayName,
                    )
                    assertEquals(
                        SessionState.Ready(compatibility = CoreSupport.Supported, serverVersion = CoreCompatibility.MIN_SUPPORTED),
                        environment.controller.state.value,
                        "编辑当前实例后应重新握手",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun deletingCurrentProfileClosesSession() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.routeLogout()
                val profile: BackendProfile = environment.seedProfile(id = "existing", accessToken = Secret.of("token-1"))
                val viewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.requestDelete()
                    val confirming: ProfileEditorUiState = awaitState { state -> state.showDeleteConfirmation }
                    assertTrue(confirming.showDeleteConfirmation)

                    viewModel.confirmDelete()
                    awaitState { state -> state.finished }

                    assertEquals(SessionState.NoProfile, environment.controller.state.value, "删除当前实例后应发布 NoProfile")
                    assertTrue(
                        environment.profileStore.profiles
                            .first()
                            .isEmpty(),
                        "档案应被删除",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun saveFailureKeepsInput() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.onAddressChange(environment.addressTextOf(environment.server))
                    environment.profileStore.upsertFailure = IOException("档案文件无法写入")
                    viewModel.save(connectionToken = null)
                    awaitState { state -> state.pendingCleartext }
                    viewModel.confirmCleartext()
                    val failed: ProfileEditorUiState = awaitState { state -> state.localWriteFailed }

                    assertTrue(failed.localWriteFailed, "本机写入失败时应显示提示")
                    assertEquals(
                        environment.addressTextOf(environment.server),
                        failed.address,
                        "写入失败时保留页面上的输入",
                    )
                    assertFalse(failed.finished, "写入失败时不应离开页面")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun testFailureIsShownAsSubmitFailure() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.server.on("GET", "/api/webui/health") { FakeResponse(status = 500, body = """{"detail": "内部错误"}""") }
                val profile: BackendProfile = environment.seedEditingProfile()
                val viewModel = newViewModel(environment, profileId = profile.id.value)

                viewModel.state.test {
                    awaitState { state -> !state.loading }
                    viewModel.onAddressChange(environment.addressTextOf(environment.server))
                    viewModel.testConnection()
                    awaitState { state -> state.pendingCleartext }
                    viewModel.confirmCleartext()
                    val failed: ProfileEditorUiState = awaitState { state -> state.testState is SubmitState.Failed }

                    assertIs<SubmitState.Failed>(failed.testState)
                    assertNull(failed.testResult, "请求失败时没有连接结论")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun editingBridgeProfileNeverOverwritesSealedSessionWithOfflineToken() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val bridgeConfig =
                    BridgeConfig(
                        networkName = "mpb-edit-bridge",
                        networkSecret = Secret.of("secret-edit"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                        remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                        remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                        sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                        pinnedCertSha256 = "ab".repeat(32),
                        deviceId = "dev-edit-1",
                        keystoreAlias = "alias-edit-1",
                    )
                val bridgeProfile =
                    BackendProfile(
                        id = ProfileId("bridge-existing"),
                        displayName = "原桥接名",
                        endpoint = ServerEndpoint(Scheme.Https, bridgeConfig.sniHost, bridgeConfig.remotePort, ""),
                        trustPolicy = TrustPolicy.PinnedCertificate(bridgeConfig.pinnedFingerprintBytes()),
                        cleartextAcknowledged = false,
                        accessToken = Secret.of("mpbs1.sealed-keep"),
                        autoLogin = false,
                        connectionType = ConnectionProfileType.Bridge,
                        bridgeConfig = bridgeConfig,
                    )
                environment.profileStore.upsert(bridgeProfile)
                val viewModel = newViewModel(environment, profileId = bridgeProfile.id.value)

                viewModel.state.test {
                    val loaded = awaitState { state -> !state.loading }
                    assertTrue(loaded.isBridge)
                    viewModel.onDisplayNameChange("新桥接名")
                    viewModel.save(connectionToken = Secret.of("PlaintextToken1!"))
                    awaitState { state -> state.finished }

                    val saved =
                        environment.profileStore.profiles
                            .first()
                            .single()
                    assertEquals("新桥接名", saved.displayName)
                    assertEquals(Secret.of("mpbs1.sealed-keep"), saved.accessToken)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    private fun newViewModel(
        environment: TestSessionEnvironment,
        profileId: String,
    ): ProfileEditorViewModel =
        ProfileEditorViewModel(
            profileRepository =
                ProfileRepository(
                    profileStore = environment.profileStore,
                    sessionController = environment.controller,
                ),
            connectionTester =
                ConnectionTester(
                    sessionFactory = environment.sessionFactory,
                    certificateProbe = CertificateProbe(environment.logger, DefaultAppDispatchers),
                    localNetworkGate = environment.localNetworkGate,
                ),
            bridgeKeyStore = SoftwareBridgeKeyStore(),
            destination = ConnectionDestination.ProfileEditor(profileId),
        )

    /** 写入一个带令牌、未确认明文连接的已有实例，编辑页从它载入地址与名称。 */
    private suspend fun TestSessionEnvironment.seedEditingProfile(): BackendProfile {
        val seeded: BackendProfile = seedProfile(id = "existing", current = false, accessToken = Secret.of("token-1"))
        val profile: BackendProfile = seeded.copy(cleartextAcknowledged = false)
        profileStore.upsert(profile)
        profileStore.setCurrent(profile.id)
        return profile
    }

    private suspend fun ReceiveTurbine<ProfileEditorUiState>.awaitState(
        predicate: (ProfileEditorUiState) -> Boolean,
    ): ProfileEditorUiState {
        var item: ProfileEditorUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private fun TestSessionEnvironment.addressTextOf(target: FakeMaiBotServer): String {
        val endpoint: ServerEndpoint = endpointOf(target)
        return "http://${endpoint.host}:${endpoint.port}"
    }

    private fun endpointOf(target: FakeMaiBotServer): ServerEndpoint {
        val url = target.url("/")
        return ServerEndpoint(Scheme.Http, url.host, url.port, "")
    }

    private fun heldCertificate(includeIpAddress: Boolean): HeldCertificate {
        val builder: HeldCertificate.Builder =
            HeldCertificate
                .Builder()
                .commonName("localhost")
                .addSubjectAlternativeName("localhost")
        if (includeIpAddress) {
            builder.addSubjectAlternativeName("127.0.0.1")
        }
        return builder.signedBy(null).build()
    }

    private fun httpsServer(certificate: HeldCertificate): FakeMaiBotServer {
        val server = FakeMaiBotServer()
        server.useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build())
        server.start()
        return server
    }
}
