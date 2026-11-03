package io.github.chinokou.maipanel.feature.connection.ui.login

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 登录页的 ViewModel（docs/ARCHITECTURE.md §6.3 第 2 条）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun submitSuccessLeavesSubmittingState() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHealth()
                environment.routeVersion()
                environment.routeAuthCheckSequence(
                    bodies =
                        listOf(
                            Fixtures.read("auth", "auth-check-anonymous"),
                            Fixtures.read("auth", "auth-check-authenticated"),
                        ),
                )
                environment.routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
                environment.routeVerify(body = Fixtures.read("auth", "auth-verify-success"))
                environment.seedProfile()
                environment.controller.connect()
                assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")
                val viewModel = LoginViewModel(environment.controller)

                environment.controller.state.test {
                    awaitItem()
                    viewModel.submit(Secret.of(TOKEN))
                    awaitControllerState { state -> state is SessionState.SetupRequired || state is SessionState.Ready }
                    cancelAndIgnoreRemainingEvents()
                }

                assertEquals(
                    SessionState.SetupRequired,
                    environment.controller.state.value,
                    "登录成功并重新握手后进入首次配置：${environment.requests().map { request -> request.method + " " + request.url.encodedPath }}",
                )
                assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "登录成功后凭证应生效")
            } finally {
                environment.close()
            }
        }

    @Test
    fun businessFailureIsShownAsSubmitFailure() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                environment.routeVerify(body = Fixtures.read("auth", "auth-verify-invalid"))
                environment.seedProfile()
                environment.controller.connect()
                val viewModel = LoginViewModel(environment.controller)

                viewModel.state.test {
                    awaitItem()
                    viewModel.submit(Secret.of(TOKEN))
                    val finalState: LoginUiState =
                        awaitLoginState { state -> state.attempt == 1L && state.submitState is SubmitState.Failed }

                    val failure: SubmitState.Failed = assertIs<SubmitState.Failed>(finalState.submitState)
                    assertEquals("Token 无效或已过期", assertIs<ApiError.Business>(failure.error).message)
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun rateLimitedTwiceRestartsCountdownWithSameDuration() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                environment.server.on("POST", "/api/webui/auth/verify") {
                    FakeResponse(status = 429, headers = listOf("Retry-After" to "30"), body = """{"detail": "登录尝试过多"}""")
                }
                environment.seedProfile()
                environment.controller.connect()
                val viewModel = LoginViewModel(environment.controller)

                viewModel.state.test {
                    awaitItem()
                    viewModel.submit(Secret.of(TOKEN))
                    val first: LoginUiState = awaitLoginState { state -> state.attempt == 1L && state.retryAfter != null }
                    assertEquals(Duration.ofSeconds(30), first.retryAfter, "应携带 Retry-After 给出的等待时长")

                    viewModel.submit(Secret.of(TOKEN))
                    val second: LoginUiState = awaitLoginState { state -> state.attempt == 2L && state.retryAfter != null }
                    assertEquals(Duration.ofSeconds(30), second.retryAfter, "第二次限流的等待时长相同")
                    assertTrue(second.attempt > first.attempt, "倒计时以提交计数为重新开始的依据")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    @Test
    fun dismissFeedbackReturnsToIdle() =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                environment.routeHandshakeWithAnonymousAuth()
                environment.routeVerify(body = Fixtures.read("auth", "auth-verify-invalid"))
                environment.seedProfile()
                environment.controller.connect()
                val viewModel = LoginViewModel(environment.controller)

                viewModel.state.test {
                    awaitItem()
                    viewModel.submit(Secret.of(TOKEN))
                    awaitLoginState { state -> state.submitState is SubmitState.Failed }
                    viewModel.dismissFeedback()
                    val dismissed: LoginUiState = awaitLoginState { state -> state.submitState == SubmitState.Idle }
                    assertTrue(dismissed.attempt == 1L, "关闭提示不改变提交计数")
                    cancelAndIgnoreRemainingEvents()
                }
            } finally {
                environment.close()
            }
        }

    private suspend fun ReceiveTurbine<LoginUiState>.awaitLoginState(predicate: (LoginUiState) -> Boolean): LoginUiState {
        var item: LoginUiState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private suspend fun ReceiveTurbine<SessionState>.awaitControllerState(predicate: (SessionState) -> Boolean): SessionState {
        var item: SessionState = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    private companion object {
        private const val TOKEN: String = "live-test-token"
    }
}
