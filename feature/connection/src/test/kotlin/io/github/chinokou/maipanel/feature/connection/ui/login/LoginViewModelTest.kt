package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryDraftStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.ui.history.ConnectionHistorySelection
import io.github.chinokou.maipanel.feature.connection.ui.model.addressText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 登录页的 ViewModel（docs/ARCHITECTURE.md §6.3 第 2 条、§10.1）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与测试调度器是协程库的实验 API。
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun newInstanceConnectsWithTokenAfterCleartextConfirmation() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onAddressChange(environment.endpointOf(environment.server).addressText())
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.connect()
                    val connected: LoginUiState = awaitState { state -> state.setupRequired }

                    val profiles = environment.profileStore.profiles.first()
                    assertEquals(1, profiles.size, "首次连接应保存一个实例")
                    val saved = profiles.single()
                    assertEquals(saved.id.value, connected.selectedProfileId, "保存后表单应指向新实例")
                    assertTrue(connected.hasSavedToken, "令牌已保存到本机")
                    assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret())
                    assertTrue(viewModel.tokenState.text.isEmpty(), "成功后不再保留令牌输入")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun businessFailureIsShownAndTokenIsKept() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                environment.routeVerify(body = Fixtures.read("auth", "auth-verify-invalid"))
                val profile = environment.seedProfile()
                environment.controller.connect()
                assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitState { state -> state.selectedProfileId == profile.id.value }
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.connect()
                    val failed: LoginUiState = awaitState { state -> state.submitState is SubmitState.Failed }

                    val failure = assertIs<SubmitState.Failed>(failed.submitState)
                    assertEquals("Token 无效或已过期", assertIs<ApiError.Business>(failure.error).message)
                    assertEquals(TOKEN, viewModel.tokenState.text.toString(), "失败后保留令牌输入便于修改")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun rateLimitedAttemptCarriesCountdown() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                environment.server.on("POST", "/api/webui/auth/verify") {
                    FakeResponse(
                        status = 429,
                        headers = listOf("Retry-After" to "30"),
                        body = """{"detail": "登录尝试过多"}""",
                    )
                }
                val profile = environment.seedProfile()
                environment.controller.connect()
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitState { state -> state.selectedProfileId == profile.id.value }
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.connect()
                    val limited: LoginUiState = awaitState { state -> state.attempt == 1L && state.retryAfter != null }

                    assertEquals(Duration.ofSeconds(30), limited.retryAfter, "应携带 Retry-After 给出的等待时长")
                    assertTrue(limited.needsLogin, "限流后仍需登录")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun selectingSavedInstanceFillsFieldsAndReusesSavedToken() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val first = environment.seedProfile(id = "profile-1", current = true)
                val second = environment.seedProfile(id = "profile-2", current = false)
                environment.tokenVault.write(CredentialRef("credential-profile-2"), Secret.of("saved-token"))
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitState { state -> state.selectedProfileId == first.id.value }
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd("typed-token")

                    viewModel.selectInstance(second.id.value)
                    val selected: LoginUiState =
                        awaitState { state -> state.selectedProfileId == second.id.value && state.hasSavedToken }

                    assertEquals(second.displayName, selected.displayName)
                    assertEquals(second.endpoint.addressText(), selected.address)
                    assertEquals("saved-token", viewModel.tokenState.text.toString(), "切换实例后回填该实例保存的令牌")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun savedTokenIsPrefilledOnStartup() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val profile: BackendProfile = environment.seedProfile()
                environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    val initial: LoginUiState = awaitState { state -> state.selectedProfileId == profile.id.value }

                    assertEquals(TOKEN, viewModel.tokenState.text.toString(), "启动时回填当前实例保存的令牌")
                    assertTrue(initial.hasSavedToken, "回填的令牌同时标记为已保存")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun handshakeFailureIsShownOnThePage() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.server.on("GET", "/api/webui/health") { FakeResponse(status = 500) }
                environment.seedProfile()
                environment.controller.connect()
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    val failed: LoginUiState = awaitState { state -> state.notice is ConnectionNoticeUi.Unreachable }
                    assertIs<ConnectionNoticeUi.Unreachable>(failed.notice)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun uncheckedRememberTokenDoesNotWriteCredential() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onAddressChange(environment.endpointOf(environment.server).addressText())
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.onRememberTokenChange(false)
                    viewModel.connect()
                    val connected: LoginUiState = awaitState { state -> state.setupRequired }

                    assertFalse(connected.hasSavedToken, "关闭记住令牌后不应显示已保存令牌")
                    assertFalse(connected.rememberToken)
                    val saved =
                        environment.profileStore.profiles
                            .first()
                            .single()
                    assertNull(environment.tokenVault.read(saved.credential), "令牌不应写入本机存储")
                    assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "本次会话仍使用输入的令牌")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun autoLoginIsSavedOnTheProfile() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onAddressChange(environment.endpointOf(environment.server).addressText())
                    viewModel.tokenState.setTextAndPlaceCursorAtEnd(TOKEN)
                    viewModel.onAutoLoginChange(true)
                    val enabled: LoginUiState = awaitState { state -> state.autoLogin && state.rememberToken }
                    assertTrue(enabled.autoLogin, "打开自动登录后状态应记录这个设置")

                    viewModel.connect()
                    awaitState { state -> state.setupRequired }

                    val saved =
                        environment.profileStore.profiles
                            .first()
                            .single()
                    assertTrue(saved.autoLogin, "自动登录随实例档案一起保存")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun turningOffRememberTokenTurnsOffAutoLogin() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onAutoLoginChange(true)
                    awaitState { state -> state.autoLogin }

                    viewModel.onRememberTokenChange(false)
                    val off: LoginUiState = awaitState { state -> !state.rememberToken }

                    assertFalse(off.autoLogin, "不记住令牌时自动登录没有可用凭证")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun historySelectionFillsTheForm() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val first: BackendProfile = environment.seedProfile(id = "first")
                environment.tokenVault.write(ref = first.credential, secret = Secret.of(TOKEN))
                val second: BackendProfile = environment.seedProfile(id = "second")
                environment.tokenVault.write(ref = second.credential, secret = Secret.of(TOKEN))
                val selection = ConnectionHistorySelection()
                val viewModel: LoginViewModel = createViewModel(environment, selection)

                viewModel.state.test {
                    awaitItem()
                    selection.select(first.id.value)
                    val selected: LoginUiState = awaitState { state -> state.selectedProfileId == first.id.value }

                    assertEquals(first.displayName, selected.displayName, "历史连接应替换名称")
                    assertTrue(selected.hasSavedToken, "历史连接应沿用已保存的令牌")
                    assertEquals(TOKEN, viewModel.tokenState.text.toString(), "历史连接应回填保存的令牌")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun cleartextWarningSkipsLoopbackHosts() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onAddressChange("http://127.0.0.1:8001")
                    val loopback: LoginUiState = awaitState { state -> state.address == "http://127.0.0.1:8001" }
                    assertFalse(loopback.cleartext, "本地回环地址不显示明文警告")

                    viewModel.onAddressChange("http://192.168.1.2:8001")
                    val remote: LoginUiState = awaitState { state -> state.address == "http://192.168.1.2:8001" }
                    assertTrue(remote.cleartext, "非本地 HTTP 地址显示明文警告")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun currentProfileSwitchReloadsForm() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                val first: BackendProfile = environment.seedProfile(id = "first")
                environment.seedProfile(id = "second")
                val viewModel: LoginViewModel = createViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    environment.profileStore.setCurrent(first.id)
                    val followed: LoginUiState = awaitState { state -> state.selectedProfileId == first.id.value }

                    assertEquals(first.displayName, followed.displayName, "当前实例变化后登录表单应跟随")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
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
                tokenVault = environment.tokenVault,
                draftStore = InMemoryDraftStore(),
                logger = environment.logger,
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
        return LoginViewModel(
            sessionController = environment.controller,
            profileRepository = repository,
            connectionTester = tester,
            historySelection = historySelection,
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
