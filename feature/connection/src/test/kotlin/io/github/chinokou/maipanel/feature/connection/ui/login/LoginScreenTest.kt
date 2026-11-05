package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.assertFalse

/** 登录页的输入与限流限制（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class LoginScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyInputDoesNotSubmit() {
        var submitted: Boolean = false
        composeRule.setContent {
            Host {
                LoginScreen(
                    state = LoginUiState(),
                    onSubmit = { submitted = true },
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).performClick()

        assertFalse(submitted, "空输入不构造 Secret，也不发起请求")
    }

    @Test
    fun nonEmptyInputEnablesSubmit() {
        composeRule.setContent {
            Host {
                LoginScreen(
                    state = LoginUiState(),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        enterToken("Abcdefgh1!")
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsEnabled()
    }

    @Test
    fun rateLimitedDisablesSubmit() {
        // 倒计时按帧推进，关闭自动推进以便读到进行中的一帧。
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Host {
                LoginScreen(
                    state = LoginUiState(retryAfter = Duration.ofSeconds(30), attempt = 1L),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        enterToken("Abcdefgh1!")

        composeRule.onNodeWithText("尝试次数过多，请等待 30 秒后重试。").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun tokenIsNotKeptAcrossProcessRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            Host {
                LoginScreen(
                    state = LoginUiState(),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }
        enterToken("Abcdefgh1!")

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun businessFailureDisplaysServerMessageOnce() {
        composeRule.setContent {
            Host {
                LoginScreen(
                    state =
                        LoginUiState(
                            message = "Token 无效或已过期",
                            submitState =
                                SubmitState.Failed(
                                    ApiError.Business(
                                        RequestSummary("POST", "/api/webui/auth/verify"),
                                        "Token 无效或已过期",
                                    ),
                                ),
                        ),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("Token 无效或已过期").assertIsDisplayed()
    }

    @Test
    fun sessionMessageIsShownWithoutSubmitFailure() {
        composeRule.setContent {
            Host {
                LoginScreen(
                    state = LoginUiState(message = "Token 已失效，请重新登录"),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("Token 已失效，请重新登录").assertIsDisplayed()
    }

    private fun enterToken(token: String) {
        composeRule.onNodeWithContentDescription("访问令牌").performTextInput(token)
        composeRule.waitForIdle()
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        MaiTheme(dynamicColor = false) {
            ProvideSecureWindow {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    }
}
