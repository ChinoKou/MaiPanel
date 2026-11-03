package io.github.chinokou.maipanel.feature.connection.ui.token

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.connection.domain.TokenRejection
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** 访问令牌管理页的输入、风险确认与凭证展示（docs/ARCHITECTURE.md §9.2、§11.7）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class TokenManagementScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyTokenKeepsChangeDisabled() {
        composeRule.setContent {
            Host {
                Screen(onChangeToken = {})
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.TOKEN_CHANGE).assertIsNotEnabled()
    }

    @Test
    fun newTokenIsNotKeptAcrossProcessRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            Host {
                Screen(onChangeToken = {})
            }
        }
        composeRule.onNodeWithContentDescription("新访问令牌").performTextInput("Abcdefgh1!")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag(ConnectionTestTags.TOKEN_CHANGE).assertIsNotEnabled()
    }

    @Test
    fun localValidationMessageIsShown() {
        composeRule.setContent {
            Host {
                Screen(
                    state =
                        TokenManagementUiState(
                            displayName = "家里的 MaiBot",
                            newTokenError = TokenRejection.TooShort,
                        ),
                    onChangeToken = {},
                )
            }
        }

        composeRule.onNodeWithText("长度至少 10 个字符").assertIsDisplayed()
    }

    @Test
    fun destructiveOperationAsksForUnlockBeforeConfirmation() {
        val gate = FakeUnlockGate(result = false)
        var regenerated: Boolean = false
        composeRule.setContent {
            Host(gate = gate) {
                Screen(
                    state = TokenManagementUiState(displayName = "家里的 MaiBot"),
                    onRegenerateToken = { regenerated = true },
                )
            }
        }
        composeRule.onAllNodesWithText("重新生成访问令牌").assertCountEquals(1)

        composeRule.onNodeWithTag(ConnectionTestTags.TOKEN_REGENERATE).performClick()

        assertEquals(1, gate.calls, "破坏性操作应先请求解锁")
        assertEquals(false, regenerated, "解锁前不应执行操作")
        composeRule.onAllNodesWithText("重新生成访问令牌").assertCountEquals(1)
    }

    @Test
    fun irreversibleChangeTokenConfirmsAndExecutes() {
        val gate = FakeUnlockGate(result = false)
        var changed: String? = null
        composeRule.setContent {
            Host(gate = gate) {
                Screen(
                    state = TokenManagementUiState(displayName = "家里的 MaiBot"),
                    onChangeToken = { token -> changed = token },
                )
            }
        }
        composeRule.onNodeWithContentDescription("新访问令牌").performTextInput("Abcdefgh1!")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(ConnectionTestTags.TOKEN_CHANGE).performClick()
        composeRule.waitForIdle()

        assertEquals(0, gate.calls, "不可撤销写入只显示确认面板，不要求解锁")
        assertEquals(null, changed, "确认前不执行操作")
        composeRule.onNode(hasClickAction() and hasText("修改") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()

        assertEquals("Abcdefgh1!", changed, "确认后把输入交给操作")
    }

    @Composable
    private fun Host(
        gate: FakeUnlockGate = FakeUnlockGate(result = true),
        content: @Composable () -> Unit,
    ) {
        MaiTheme(dynamicColor = false) {
            CompositionLocalProvider(LocalUnlockGate provides gate) {
                ProvideSecureWindow {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }

    @Composable
    private fun Screen(
        state: TokenManagementUiState = TokenManagementUiState(displayName = "家里的 MaiBot"),
        onChangeToken: (String) -> Unit = {},
        onRegenerateToken: () -> Unit = {},
    ) {
        TokenManagementScreen(
            state = state,
            issuedCredential = null,
            onNewTokenEdited = {},
            onChangeToken = onChangeToken,
            onRegenerateToken = onRegenerateToken,
            onResetTokenChange = {},
            onResetSetup = {},
            onCredentialSaved = {},
            onDismissFeedback = {},
            onBack = {},
        )
    }
}
