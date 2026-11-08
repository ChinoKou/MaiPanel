package io.github.chinokou.maipanel.feature.connection.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.connection.ui.editor.MaintenanceCallbacks
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorScreen
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateScreen
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateUiState
import io.github.chinokou.maipanel.feature.connection.ui.gate.GateState
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginScreen
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginUiState
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceAction
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceFeedback
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * 实例连接区域的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖实例编辑、登录（含限流倒计时）、本地网络授权、无法连接、不是 MaiBot、版本不受支持与访问令牌
 * 管理七个页面；每个页面在 compact 与 expanded 宽度、浅色与深色主题下各一张，共 28 张。
 */
@RunWith(AndroidJUnit4::class)
class ConnectionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val unlockGate: FakeUnlockGate = FakeUnlockGate(result = true)

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightEditor() {
        capture(darkTheme = false, name = "compact-light/editor") { EditorSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightLogin() {
        capture(darkTheme = false, name = "compact-light/login", freezeClock = true) { LoginSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightLocalNetwork() {
        capture(darkTheme = false, name = "compact-light/local-network") {
            GateSample(GateState.LocalNetworkPermissionRequired)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightUnreachable() {
        capture(darkTheme = false, name = "compact-light/unreachable") {
            GateSample(GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate))
        }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightNotMaiBot() {
        capture(darkTheme = false, name = "compact-light/not-maibot") { GateSample(GateState.NotMaiBot) }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightIncompatible() {
        capture(darkTheme = false, name = "compact-light/incompatible") { GateSample(INCOMPATIBLE_STATE) }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightToken() {
        capture(darkTheme = false, name = "compact-light/maintenance") { MaintenanceSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkEditor() {
        capture(darkTheme = true, name = "compact-dark/editor") { EditorSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkLogin() {
        capture(darkTheme = true, name = "compact-dark/login", freezeClock = true) { LoginSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkLocalNetwork() {
        capture(darkTheme = true, name = "compact-dark/local-network") {
            GateSample(GateState.LocalNetworkPermissionRequired)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkUnreachable() {
        capture(darkTheme = true, name = "compact-dark/unreachable") {
            GateSample(GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate))
        }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkNotMaiBot() {
        capture(darkTheme = true, name = "compact-dark/not-maibot") { GateSample(GateState.NotMaiBot) }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkIncompatible() {
        capture(darkTheme = true, name = "compact-dark/incompatible") { GateSample(INCOMPATIBLE_STATE) }
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkToken() {
        capture(darkTheme = true, name = "compact-dark/maintenance") { MaintenanceSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightEditor() {
        capture(darkTheme = false, name = "expanded-light/editor") { EditorSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightLogin() {
        capture(darkTheme = false, name = "expanded-light/login", freezeClock = true) { LoginSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightLocalNetwork() {
        capture(darkTheme = false, name = "expanded-light/local-network") {
            GateSample(GateState.LocalNetworkPermissionRequired)
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightUnreachable() {
        capture(darkTheme = false, name = "expanded-light/unreachable") {
            GateSample(GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate))
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightNotMaiBot() {
        capture(darkTheme = false, name = "expanded-light/not-maibot") { GateSample(GateState.NotMaiBot) }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightIncompatible() {
        capture(darkTheme = false, name = "expanded-light/incompatible") { GateSample(INCOMPATIBLE_STATE) }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightToken() {
        capture(darkTheme = false, name = "expanded-light/maintenance") { MaintenanceSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkEditor() {
        capture(darkTheme = true, name = "expanded-dark/editor") { EditorSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkLogin() {
        capture(darkTheme = true, name = "expanded-dark/login", freezeClock = true) { LoginSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkLocalNetwork() {
        capture(darkTheme = true, name = "expanded-dark/local-network") {
            GateSample(GateState.LocalNetworkPermissionRequired)
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkUnreachable() {
        capture(darkTheme = true, name = "expanded-dark/unreachable") {
            GateSample(GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate))
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkNotMaiBot() {
        capture(darkTheme = true, name = "expanded-dark/not-maibot") { GateSample(GateState.NotMaiBot) }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkIncompatible() {
        capture(darkTheme = true, name = "expanded-dark/incompatible") { GateSample(INCOMPATIBLE_STATE) }
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkToken() {
        capture(darkTheme = true, name = "expanded-dark/maintenance") { MaintenanceSample() }
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        freezeClock: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        if (freezeClock) {
            // 限流倒计时按帧推进，关闭自动推进以截到倒计时进行中的一帧。
            composeRule.mainClock.autoAdvance = false
        }
        composeRule.setContent {
            Host(darkTheme = darkTheme) { content() }
        }
        if (freezeClock) {
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        MaiTheme(darkTheme = darkTheme, dynamicColor = false) {
            MaiScaffold { padding ->
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides unlockGate) {
                        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                            content()
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun EditorSample() {
        ProfileEditorScreen(
            state =
                ProfileEditorUiState(
                    isNew = false,
                    address = "https://192.168.1.2:8001/maibot",
                    displayName = "家里的 MaiBot",
                    testResult =
                        ConnectionTestUi.UntrustedCertificate(
                            CertificateUi(
                                fingerprint = "3F:9C:1D:7A:52:B8:4E:60:A1:C9:D3:F7:0B:26:E8:5C",
                                subject = "CN=maibot.local",
                                issuer = "CN=maibot.local",
                                notAfterText = "2027-06-30 12:00:00",
                                subjectAltNames = listOf("maibot.local", "192.168.1.2"),
                                hostMatches = true,
                            ),
                        ),
                ),
            callbacks = sampleMaintenanceCallbacks(),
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

    @Composable
    private fun LoginSample() {
        LoginScreen(
            state = LoginUiState(retryAfter = Duration.ofSeconds(30), attempt = 1L),
            onSubmit = {},
            onRetry = {},
            onDismissFeedback = {},
        )
    }

    @Composable
    private fun GateSample(state: GateState) {
        ConnectionGateScreen(
            state = ConnectionGateUiState(state = state, hasProfiles = true, currentProfileId = "profile-1"),
            onRetry = {},
            onRequestLocalNetworkPermission = {},
            onOpenProfileEditor = {},
            onOpenProfileList = {},
            onOpenProfileSwitcher = {},
            loginContent = {},
            setupRequiredContent = {},
        )
    }

    /** 实例编辑页的服务器维护区：三项动作与结果提示。 */
    @Composable
    private fun MaintenanceSample() {
        ProfileEditorScreen(
            state =
                ProfileEditorUiState(
                    isNew = false,
                    address = "https://192.168.1.2:8001/maibot",
                    displayName = "家里的 MaiBot",
                    hasSavedToken = true,
                    editingCurrentProfile = true,
                    maintenance =
                        ConnectionMaintenanceState(
                            targetProfileId = "profile-1",
                            targetName = "家里的 MaiBot",
                            action = MaintenanceAction.RegenerateServerToken,
                            feedback =
                                MaintenanceFeedback.Succeeded(
                                    action = MaintenanceAction.RegenerateServerToken,
                                    localSaveFailed = false,
                                    reconnectFailed = false,
                                ),
                        ),
                ),
            callbacks = sampleMaintenanceCallbacks(),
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

    private fun sampleMaintenanceCallbacks(): MaintenanceCallbacks =
        MaintenanceCallbacks(
            onUpdateServerToken = {},
            onRegenerateServerToken = {},
            onResetSetupWizard = {},
            onRetryLocalSave = {},
            onReconnect = {},
            onDismiss = {},
            onContinueWizard = {},
        )

    private companion object {
        private const val COMPACT_QUALIFIERS: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val EXPANDED_QUALIFIERS: String = "zh-rCN-w1280dp-h900dp-mdpi"

        private val INCOMPATIBLE_STATE: GateState =
            GateState.Incompatible(
                serverVersion = "0.0.9",
                minSupported = "1.0.0",
                maxSupported = "1.2.0",
            )
    }
}
