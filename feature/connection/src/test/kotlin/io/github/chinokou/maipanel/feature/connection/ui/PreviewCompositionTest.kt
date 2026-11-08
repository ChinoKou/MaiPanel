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
import io.github.chinokou.maipanel.feature.connection.ui.editor.MaintenanceCallbacks
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorScreen
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateScreen
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.GateState
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginScreen
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginUiState
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListScreen
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListUiState
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileStatusUi
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherScreen
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherUiState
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
                CredentialReveal(
                    secret = Secret.of("0123456789abcdef"),
                    profileName = "家里的 MaiBot",
                    onSaved = {},
                    onDismiss = {},
                )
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
                    callbacks = maintenanceCallbacks(),
                    onAddressChange = {},
                    onDisplayNameChange = {},
                    onTest = {},
                    onSave = {},
                    onDiscard = {},
                    onRetryCredentialSave = {},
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
    fun editorMaintenanceAreaComposesWithoutShell() {
        composeRule.setContent {
            PreviewHost {
                ProfileEditorScreen(
                    state =
                        ProfileEditorUiState(
                            isNew = false,
                            address = "https://192.168.1.2:8001",
                            displayName = "家里的 MaiBot",
                            hasSavedToken = true,
                            editingCurrentProfile = true,
                            maintenance = ConnectionMaintenanceState(),
                        ),
                    callbacks = maintenanceCallbacks(),
                    onAddressChange = {},
                    onDisplayNameChange = {},
                    onTest = {},
                    onSave = {},
                    onDiscard = {},
                    onRetryCredentialSave = {},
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

        composeRule.onNodeWithTag(ConnectionTestTags.MAINTENANCE_UPDATE).assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.MAINTENANCE_REGENERATE).assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.MAINTENANCE_RESET).assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.EDITOR_DELETE).assertExists()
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
                    state = ProfileSwitcherUiState(items = listOf(item())),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageProfiles = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_MANAGE_PROFILES).assertExists()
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

    private fun maintenanceCallbacks(): MaintenanceCallbacks =
        MaintenanceCallbacks(
            onUpdateServerToken = {},
            onRegenerateServerToken = {},
            onResetSetupWizard = {},
            onRetryLocalSave = {},
            onReconnect = {},
            onDismiss = {},
            onContinueWizard = {},
        )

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
