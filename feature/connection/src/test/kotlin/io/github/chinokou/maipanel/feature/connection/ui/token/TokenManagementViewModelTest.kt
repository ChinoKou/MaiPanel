package io.github.chinokou.maipanel.feature.connection.ui.token

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryDraftStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.domain.TokenRejection
import io.github.chinokou.maipanel.feature.connection.domain.TokenRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** 访问令牌管理页的 ViewModel（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class TokenManagementViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun changeTokenUpdatesVault() =
        runTest {
            readyEnvironment { environment, viewModel, profile ->
                environment.routeUpdateToken()

                viewModel.state.test {
                    awaitItem()
                    viewModel.changeToken(NEW_TOKEN)
                    awaitTokenState { state -> state.lastOperation == TokenOperationUi.ChangeToken }

                    assertEquals(Secret.of(NEW_TOKEN), environment.tokenVault.read(profile.credential), "新令牌应写入 vault")
                    assertEquals(Secret.of(NEW_TOKEN), environment.credentialCache.currentSecret(), "新令牌应立即生效")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun changeTokenShowsServerBusinessFailure() =
        runTest {
            readyEnvironment { environment, viewModel, _ ->
                environment.routeUpdateToken(body = Fixtures.read("auth", "auth-update-rejected"))

                viewModel.state.test {
                    awaitItem()
                    viewModel.changeToken(NEW_TOKEN)
                    val state: TokenManagementUiState = awaitTokenState { current -> current.submitState is SubmitState.Failed }

                    val failure: SubmitState.Failed = assertIs<SubmitState.Failed>(state.submitState)
                    assertEquals("Token 必须包含大写字母", assertIs<ApiError.Business>(failure.error).message)
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun semicolonIsRejectedLocallyWithoutRequest() =
        runTest {
            readyEnvironment { environment, viewModel, _ ->
                val requestsBefore: Int = environment.requests().count { request -> request.url.encodedPath == AUTH_UPDATE_PATH }

                viewModel.state.test {
                    awaitItem()
                    viewModel.changeToken("Abcdefgh1!;")
                    val state: TokenManagementUiState = awaitTokenState { current -> current.newTokenError != null }

                    assertEquals(TokenRejection.NotCookieSafe, state.newTokenError, "分号无法放进 Cookie 头，应在本地拒绝")
                    assertEquals(
                        requestsBefore,
                        environment.requests().count { request -> request.url.encodedPath == AUTH_UPDATE_PATH },
                        "本地拒绝时不应调用 auth/update",
                    )
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun leadingSpaceIsRejectedLocally() =
        runTest {
            readyEnvironment { _, viewModel, _ ->
                viewModel.state.test {
                    awaitItem()
                    viewModel.changeToken(" Abcdefgh1!")
                    val state: TokenManagementUiState = awaitTokenState { current -> current.newTokenError != null }

                    assertEquals(TokenRejection.NotCookieSafe, state.newTokenError, "空格无法放进 Cookie 头，应在本地拒绝")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun regenerateTokenShowsCredentialOnce() =
        runTest {
            readyEnvironment { environment, viewModel, profile ->
                environment.routeRegenerateToken()

                viewModel.state.test {
                    awaitItem()
                    viewModel.regenerateToken()
                    awaitTokenState { state -> state.lastOperation == TokenOperationUi.Regenerate }

                    assertEquals(
                        Secret.of(REGENERATED_TOKEN),
                        environment.controller.issuedCredential.value,
                        "凭证展示页应能取得新令牌",
                    )
                    assertEquals(Secret.of(REGENERATED_TOKEN), environment.tokenVault.read(profile.credential))

                    viewModel.onCredentialSaved()

                    assertNull(environment.controller.issuedCredential.value, "确认保存后应清除展示值")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun regenerateTokenVaultWriteFailureKeepsCredential() =
        runTest {
            readyEnvironment { environment, viewModel, _ ->
                environment.routeRegenerateToken()
                environment.tokenVault.writeFailure = IOException("vault 无法写入")

                viewModel.state.test {
                    awaitItem()
                    viewModel.regenerateToken()
                    val state: TokenManagementUiState = awaitTokenState { current -> current.submitState is SubmitState.Failed }

                    assertIs<ApiError.Business>(assertIs<SubmitState.Failed>(state.submitState).error)
                    assertNotNull(environment.controller.issuedCredential.value, "本地写入失败时仍应显示凭证")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    @Test
    fun resetSetupSucceeds() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.routeResetSetup(issuedToken = ISSUED_TOKEN)
                environment.seedProfile()
                environment.controller.connect()
                assertIs<SessionState.SetupRequired>(
                    environment.controller.state.value,
                    "前置状态应为 SetupRequired",
                )
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.onResetTokenChange(true)
                    viewModel.resetSetup()
                    val state: TokenManagementUiState = awaitTokenState { current -> current.lastOperation == TokenOperationUi.ResetSetup }

                    assertEquals(true, state.resetToken, "应保留用户选择的重置方式")
                    assertEquals(Secret.of(ISSUED_TOKEN), environment.credentialCache.currentSecret(), "签发的令牌应立即生效")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun resetSetupShowsServerFailure() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
                environment.routeResetSetup(body = Fixtures.read("auth", "setup-reset-failed"))
                environment.seedProfile()
                environment.controller.connect()
                val viewModel = newViewModel(environment)

                viewModel.state.test {
                    awaitItem()
                    viewModel.resetSetup()
                    val state: TokenManagementUiState = awaitTokenState { current -> current.submitState is SubmitState.Failed }

                    assertEquals("重置失败", assertIs<ApiError.Business>(assertIs<SubmitState.Failed>(state.submitState).error).message)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun uiStateCarriesNoTokenText() =
        runTest {
            readyEnvironment { environment, viewModel, _ ->
                environment.routeUpdateToken()
                viewModel.state.test {
                    awaitItem()
                    viewModel.changeToken(NEW_TOKEN)
                    val state: TokenManagementUiState = awaitTokenState { current -> current.lastOperation == TokenOperationUi.ChangeToken }

                    assertFalse(state.toString().contains(NEW_TOKEN), "界面状态不包含令牌文本")
                    cancelAndIgnoreRemainingEvents()
                }
            }
        }

    /** 建好 Ready 状态的测试环境并执行 [block]。 */
    private suspend fun TestScope.readyEnvironment(
        block: suspend (TestSessionEnvironment, TokenManagementViewModel, BackendProfile) -> Unit,
    ) {
        val environment = TestSessionEnvironment(this)
        try {
            environment.routeHandshake()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "前置状态应为 Ready",
            )
            block(environment, newViewModel(environment), profile)
        } finally {
            environment.close()
        }
    }

    private fun newViewModel(environment: TestSessionEnvironment): TokenManagementViewModel =
        TokenManagementViewModel(
            tokenRepository = TokenRepository(environment.controller),
            profileRepository =
                ProfileRepository(
                    profileStore = environment.profileStore,
                    sessionController = environment.controller,
                    draftStore = InMemoryDraftStore(),
                    logger = environment.logger,
                ),
        )

    private suspend fun ReceiveTurbine<TokenManagementUiState>.awaitTokenState(
        predicate: (TokenManagementUiState) -> Boolean,
    ): TokenManagementUiState {
        var item: TokenManagementUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        private const val TOKEN: String = "live-test-token"
        private const val NEW_TOKEN: String = "Abcdefgh1!"
        private const val ISSUED_TOKEN: String = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        private const val REGENERATED_TOKEN: String =
            "3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"
        private const val AUTH_UPDATE_PATH: String = "/api/webui/auth/update"
    }
}
