package io.github.chinokou.maipanel.feature.connection.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.PreviewUnlockGate
import io.github.chinokou.maipanel.feature.connection.ui.credential.CredentialReveal
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorScreen
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateScreen
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.GateState
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginScreen
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginUiState
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListScreen
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListUiState
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileStatusUi
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherScreen
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherUiState
import io.github.chinokou.maipanel.feature.connection.ui.token.TokenManagementScreen
import io.github.chinokou.maipanel.feature.connection.ui.token.TokenManagementUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 页面预览在没有应用外壳与平台实现时的组合（docs/ARCHITECTURE.md §11.10 第 1 条）。
 *
 * 预览环境由 `LocalInspectionMode` 表示：`SecureWindow` 只显示内容、确认流程用预览解锁入口；
 * 测试按预览的组成方式提供这两点，不提供应用外壳、Activity 与平台实现。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class PreviewCompositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                LoginScreen(
                    state = LoginUiState(),
                    onSubmit = {},
                    onRetry = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.LOGIN_SUBMIT).assertExists()
    }

    @Test
    fun credentialComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                CredentialReveal(secret = Secret.of("0123456789abcdef"), onSaved = {})
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.CREDENTIAL_SAVED).assertExists()
    }

    @Test
    fun editorComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                ProfileEditorScreen(
                    state = ProfileEditorUiState(isNew = true),
                    onAddressChange = {},
                    onDisplayNameChange = {},
                    onTest = {},
                    onSave = {},
                    onDiscard = {},
                    onDelete = {},
                    onConfirmCleartext = {},
                    onDismissCleartext = {},
                    onConfirmCertificate = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.EDITOR_ADDRESS).assertExists()
    }

    @Test
    fun profileListComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item())),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_ADD).assertExists()
    }

    @Test
    fun switcherComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = listOf(item()), canManageToken = true),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageToken = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_MANAGE_TOKEN).assertExists()
    }

    @Test
    fun tokenManagementComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                TokenManagementScreen(
                    state = TokenManagementUiState(displayName = "家里的 MaiBot"),
                    issuedCredential = null,
                    onNewTokenEdited = {},
                    onChangeToken = {},
                    onRegenerateToken = {},
                    onResetTokenChange = {},
                    onResetSetup = {},
                    onCredentialSaved = {},
                    onDismissFeedback = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.TOKEN_REGENERATE).assertExists()
    }

    @Test
    fun gateStatusPagesComposeWithoutShell() {
        var page: Int by mutableIntStateOf(0)
        composeRule.setContent {
            PreviewHost {
                ConnectionGateScreen(
                    state = ConnectionGateUiState(state = gateStates()[page], hasProfiles = false),
                    onRetry = {},
                    onRequestLocalNetworkPermission = {},
                    onOpenProfileEditor = {},
                    onOpenProfileList = {},
                    onOpenProfileSwitcher = {},
                    loginContent = {},
                    setupRequiredContent = {},
                )
            }
        }

        gateStates().indices.forEach { index ->
            page = index
            composeRule.waitForIdle()
        }
    }

    @Composable
    private fun PreviewHost(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalUnlockGate provides PreviewUnlockGate,
        ) {
            MaiPreviewSurface {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    }

    private fun gateStates(): List<GateState> =
        listOf(
            GateState.NoProfile,
            GateState.Connecting,
            GateState.LocalNetworkPermissionRequired,
            GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate),
            GateState.NotMaiBot,
            GateState.Incompatible(serverVersion = "0.0.9", minSupported = "1.0.0", maxSupported = "1.2.0"),
        )

    private fun item(): ProfileListItem =
        ProfileListItem(
            id = "profile-1",
            displayName = "家里的 MaiBot",
            address = "http://192.168.1.2:8001",
            isCurrent = true,
            status = ProfileStatusUi.Ready,
        )
}
