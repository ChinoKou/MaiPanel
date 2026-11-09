package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 登录页的输入、自动登录、历史连接与页面内确认（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条、§10.1）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class LoginScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyAddressDisablesSubmit() {
        var submitted: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onConnect = { submitted = true }),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_SUBMIT)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).performClick()

        assertFalse(submitted, "地址为空时不应发起连接")
    }

    @Test
    fun addressAndTokenEnableSubmit() {
        var submitted: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onConnect = { submitted = true }),
                )
            }
        }

        enterAddress("http://192.168.1.2:8001")
        enterToken("Abcdefgh1!")
        scrollToTag(ConnectionTestTags.LOGIN_SUBMIT)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsEnabled().performClick()

        assertTrue(submitted, "填写地址与令牌后应能提交")
    }

    @Test
    fun savedInstanceWithoutTokenEnablesSubmit() {
        var submitted: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            savedInstances =
                                listOf(
                                    SavedInstanceUi(
                                        id = "profile-1",
                                        displayName = "家里的 MaiBot",
                                        address = "http://192.168.1.2:8001",
                                    ),
                                ),
                            currentProfileId = "profile-1",
                            selectedProfileId = "profile-1",
                            displayName = "家里的 MaiBot",
                            address = "http://192.168.1.2:8001",
                            hasSavedToken = true,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onConnect = { submitted = true }),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_SUBMIT)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsEnabled().performClick()

        assertTrue(submitted, "已保存令牌的实例不填令牌也能连接")
    }

    @Test
    fun firstLoginShowsTokenRevealToggle() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial = LoginUiState(address = "http://192.168.1.2:8001"),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_TOKEN)
        composeRule.onNodeWithContentDescription("显示").assertIsDisplayed()
    }

    @Test
    fun savedButNotPrefilledTokenKeepsRevealToggle() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            currentProfileId = "profile-1",
                            selectedProfileId = "profile-1",
                            displayName = "家里的 MaiBot",
                            address = "http://192.168.1.2:8001",
                            hasSavedToken = true,
                            tokenPrefilled = false,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_TOKEN)
        composeRule.onNodeWithContentDescription("显示").assertIsDisplayed()
    }

    @Test
    fun rememberedTokenHidesTokenRevealToggle() {
        val tokenState = TextFieldState("saved-token")
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            currentProfileId = "profile-1",
                            selectedProfileId = "profile-1",
                            displayName = "家里的 MaiBot",
                            address = "http://192.168.1.2:8001",
                            hasSavedToken = true,
                            tokenPrefilled = true,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_TOKEN)
        composeRule.onNodeWithContentDescription("显示").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("隐藏").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h1400dp")
    fun rateLimitedDisablesSubmitAndShowsCountdown() {
        composeRule.mainClock.autoAdvance = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            savedInstances =
                                listOf(
                                    SavedInstanceUi(
                                        id = "profile-1",
                                        displayName = "家里的 MaiBot",
                                        address = "http://192.168.1.2:8001",
                                    ),
                                ),
                            currentProfileId = "profile-1",
                            selectedProfileId = "profile-1",
                            displayName = "家里的 MaiBot",
                            address = "http://192.168.1.2:8001",
                            hasSavedToken = true,
                            retryAfter = Duration.ofSeconds(30),
                            attempt = 1L,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText("尝试次数过多，请等待 30 秒后重试。").assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun businessFailureIsShownOnce() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            sessionMessage = "Token 无效或已过期",
                            submitState =
                                SubmitState.Failed(
                                    ApiError.Business(
                                        RequestSummary("POST", "/api/webui/auth/verify"),
                                        "Token 无效或已过期",
                                    ),
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToText("Token 无效或已过期")
        composeRule.onNodeWithText("Token 无效或已过期").assertIsDisplayed()
        composeRule.onNodeWithText("操作未完成").assertDoesNotExist()
    }

    @Test
    fun unauthorizedFailureIsShownUnderTokenField() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            needsLogin = true,
                            submitState =
                                SubmitState.Failed(
                                    ApiError.Unauthorized(RequestSummary("POST", "/api/webui/auth/verify")),
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToText("访问令牌无效，请重新输入。")
        composeRule.onNodeWithText("访问令牌无效，请重新输入。").assertIsDisplayed()
        composeRule.onNodeWithText("操作未完成").assertDoesNotExist()
    }

    @Test
    fun sessionMessageIsShownWithoutSubmitFailure() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            needsLogin = true,
                            sessionMessage = "Token 已失效，请重新登录",
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToText("Token 已失效，请重新登录")
        composeRule.onNodeWithText("Token 已失效，请重新登录").assertIsDisplayed()
    }

    @Test
    fun cleartextAddressShowsWarning() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            cleartext = true,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToText("非本地 HTTP 连接可能暴露访问令牌和配置内容")
        composeRule.onNodeWithText("非本地 HTTP 连接可能暴露访问令牌和配置内容").assertIsDisplayed()
        composeRule.onNodeWithText("确认使用明文连接").assertDoesNotExist()
    }

    @Test
    fun certificateConfirmationIsDialog() {
        var confirmed: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "https://192.168.1.2:8001",
                            certificate =
                                CertificateUi(
                                    fingerprint = "3F:9C:1D:7A:52:B8:4E:60:A1:C9:D3:F7:0B:26:E8:5C",
                                    subject = "CN=maibot.local",
                                    issuer = "CN=maibot.local",
                                    notAfterText = "2027-06-30 12:00:00",
                                    subjectAltNames = listOf("maibot.local", "192.168.1.2"),
                                    hostMatches = true,
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onConfirmCertificate = { confirmed = true }),
                )
            }
        }

        composeRule.onNodeWithText("确认服务端证书").assertIsDisplayed()
        composeRule
            .onNodeWithText("3F:9C:1D:7A:52:B8:4E:60:A1:C9:D3:F7:0B:26:E8:5C")
            .assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_CERTIFICATE_CONFIRM).performClick()

        assertTrue(confirmed, "确认证书后应继续连接")
    }

    @Test
    fun unreachableNoticeIsInlineAndKeepsCertificateAction() {
        var viewed: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "https://192.168.1.2:8001",
                            notice = ConnectionNoticeUi.Unreachable(failure = NetworkFailureUi.UntrustedCertificate),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onShowCertificate = { viewed = true }),
                )
            }
        }

        scrollToText("服务端证书不受信任。查看证书指纹并确认后再连接。")
        composeRule.onNodeWithText("服务端证书不受信任。查看证书指纹并确认后再连接。").assertIsDisplayed()
        composeRule.onNodeWithText("无法连接实例").assertDoesNotExist()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_VIEW_CERTIFICATE).performClick()

        assertTrue(viewed, "证书不受信任时应能查看指纹")
    }

    @Test
    fun httpRejectionIsShownUnderTokenField() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            needsLogin = true,
                            submitState =
                                SubmitState.Failed(
                                    ApiError.Http(
                                        RequestSummary("POST", "/api/webui/auth/verify"),
                                        status = 403,
                                        message = "登录失败次数过多",
                                    ),
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        scrollToText("登录失败次数过多")
        composeRule.onNodeWithText("登录失败次数过多").assertIsDisplayed()
        composeRule.onNodeWithText("操作未完成").assertDoesNotExist()
    }

    @Test
    fun rateLimitedWithoutWaitShowsFeedback() {
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            submitState =
                                SubmitState.Failed(
                                    ApiError.RateLimited(
                                        RequestSummary("POST", "/api/webui/auth/verify"),
                                        retryAfter = null,
                                    ),
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks(),
                )
            }
        }

        composeRule.onNodeWithText("请求过于频繁").assertIsDisplayed()
    }

    @Test
    fun localNetworkNoticeRequestsPermission() {
        var requested: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            address = "http://192.168.1.2:8001",
                            notice = ConnectionNoticeUi.LocalNetworkPermissionRequired,
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onRequestLocalNetworkPermission = { requested = true }),
                )
            }
        }

        composeRule.onNodeWithText("需要本地网络授权").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_LOCAL_NETWORK_ACTION).performClick()

        assertTrue(requested, "本地网络说明应能请求系统授权")
    }

    @Test
    fun autoLoginForcesRememberToken() {
        var autoLogin: Boolean = false
        var rememberToken: Boolean = true
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial = LoginUiState(address = "http://192.168.1.2:8001", rememberToken = false),
                    tokenState = tokenState,
                    callbacks =
                        callbacks().copy(
                            onAutoLoginChange = { enabled -> autoLogin = enabled },
                            onRememberTokenChange = { enabled -> rememberToken = enabled },
                        ),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_REMEMBER_TOKEN)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_REMEMBER_TOKEN).assertIsOff()
        scrollToTag(ConnectionTestTags.LOGIN_AUTO_LOGIN)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_AUTO_LOGIN).performClick()

        assertTrue(autoLogin, "点击自动登录开关应交给回调")
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_REMEMBER_TOKEN).assertIsOn()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_REMEMBER_TOKEN).assertIsNotEnabled()
        assertTrue(rememberToken, "勾选自动登录时同时勾选记住令牌")
    }

    @Test
    fun historyButtonRequestsHistory() {
        var opened: Boolean = false
        val tokenState = TextFieldState()
        composeRule.setContent {
            Host {
                StatefulLogin(
                    initial =
                        LoginUiState(
                            savedInstances =
                                listOf(
                                    SavedInstanceUi(
                                        id = "profile-1",
                                        displayName = "家里的 MaiBot",
                                        address = "http://192.168.1.2:8001",
                                    ),
                                    SavedInstanceUi(
                                        id = "profile-2",
                                        displayName = "办公室的 MaiBot",
                                        address = "https://maibot.example.com",
                                    ),
                                ),
                        ),
                    tokenState = tokenState,
                    callbacks = callbacks().copy(onOpenHistory = { opened = true }),
                )
            }
        }

        scrollToTag(ConnectionTestTags.LOGIN_HISTORY)
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_HISTORY).performClick()

        assertTrue(opened, "历史连接入口应打开底部面板")
    }

    private fun enterAddress(address: String) {
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_ADDRESS).performScrollTo()
        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_ADDRESS).performTextInput(address)
        composeRule.waitForIdle()
    }

    private fun enterToken(token: String) {
        composeRule.onNodeWithContentDescription("访问令牌").performScrollTo()
        composeRule.onNodeWithContentDescription("访问令牌").performTextInput(token)
        composeRule.waitForIdle()
    }

    private fun scrollToText(text: String) {
        composeRule.onNodeWithText(text).performScrollTo()
        composeRule.waitForIdle()
    }

    private fun scrollToTag(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo()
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

    /** 把输入回写到状态，模拟 ViewModel 的数据流；其余字段由初始状态给出。 */
    @Composable
    private fun StatefulLogin(
        initial: LoginUiState = LoginUiState(),
        tokenState: TextFieldState,
        callbacks: LoginCallbacks,
    ) {
        var state: LoginUiState by remember { mutableStateOf(initial) }
        LoginScreen(
            state = state,
            tokenState = tokenState,
            callbacks =
                callbacks.copy(
                    onAddressChange = { text ->
                        state = state.copy(address = text)
                        callbacks.onAddressChange(text)
                    },
                    onDisplayNameChange = { text ->
                        state = state.copy(displayName = text)
                        callbacks.onDisplayNameChange(text)
                    },
                    onAutoLoginChange = { enabled ->
                        state = state.copy(autoLogin = enabled, rememberToken = if (enabled) true else state.rememberToken)
                        callbacks.onAutoLoginChange(enabled)
                    },
                    onRememberTokenChange = { enabled ->
                        state = state.copy(rememberToken = enabled, autoLogin = if (enabled) state.autoLogin else false)
                        callbacks.onRememberTokenChange(enabled)
                    },
                ),
        )
    }

    private fun callbacks(): LoginCallbacks =
        LoginCallbacks(
            onOpenHistory = {},
            onDisplayNameChange = {},
            onAddressChange = {},
            onAutoLoginChange = {},
            onRememberTokenChange = {},
            onConnect = {},
            onShowCertificate = {},
            onConfirmCertificate = {},
            onDismissCertificate = {},
            onRequestLocalNetworkPermission = {},
            onDismissNotice = {},
            onDismissFeedback = {},
        )
}
