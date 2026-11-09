package io.github.chinokou.maipanel.feature.connection.ui.gate

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginCallbacks
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 连接根页在登录页与配置向导之间的切换（docs/ARCHITECTURE.md §10.1）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class ConnectionGateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun setupRequiredShowsSetupContent() {
        composeRule.setContent {
            MaiPreviewSurface {
                ConnectionGateScreen(
                    state = LoginUiState(setupRequired = true),
                    tokenState = TextFieldState(),
                    callbacks = callbacks(),
                    setupRequiredContent = { Marker(text = SETUP_MARKER) },
                )
            }
        }

        composeRule.onNodeWithText(SETUP_MARKER).assertIsDisplayed()
    }

    @Test
    fun unconnectedStateShowsLoginPage() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProvideSecureWindow {
                    ConnectionGateScreen(
                        state = LoginUiState(),
                        tokenState = TextFieldState(),
                        callbacks = callbacks(),
                        setupRequiredContent = { Marker(text = SETUP_MARKER) },
                    )
                }
            }
        }

        composeRule.onNodeWithText("连接到 MaiBot").assertIsDisplayed()
    }

    @Composable
    private fun Marker(text: String) {
        MaiText(text = text)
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

    private companion object {
        private const val SETUP_MARKER: String = "首次配置占位"
    }
}
