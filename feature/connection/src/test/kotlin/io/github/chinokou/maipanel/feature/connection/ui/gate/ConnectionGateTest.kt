package io.github.chinokou.maipanel.feature.connection.ui.gate

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.connection.ui.model.CoreSupportUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 连接状态页的状态显示与回调（docs/ARCHITECTURE.md §10.1）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class ConnectionGateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun noProfileWithoutProfilesOpensEditor() {
        var editedProfileId: String? = "unset"
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.NoProfile,
                        hasProfiles = false,
                        currentProfileId = null,
                    ),
                onOpenProfileEditor = { profileId -> editedProfileId = profileId },
            )
        }

        composeRule.onNodeWithText("还没有实例").assertIsDisplayed()
        composeRule.onNodeWithText("添加实例").assertHasClickAction().performClick()

        assertEquals(null, editedProfileId, "没有档案时应打开新建实例页")
    }

    @Test
    fun noProfileWithProfilesOpensProfileList() {
        var openedList: Boolean = false
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.NoProfile,
                        hasProfiles = true,
                        currentProfileId = null,
                    ),
                onOpenProfileList = { openedList = true },
            )
        }

        composeRule.onNodeWithText("没有当前实例").assertIsDisplayed()
        composeRule.onNodeWithText("打开实例列表").assertHasClickAction().performClick()

        assertTrue(openedList, "仍有其他档案时应能打开实例列表")
    }

    @Test
    fun connectingShowsLoading() {
        composeRule.setContent { GateHost(state = ConnectionGateUiState(state = GateState.Connecting, hasProfiles = true)) }

        composeRule.onNodeWithText("正在连接实例").assertIsDisplayed()
    }

    @Test
    fun localNetworkPermissionShowsActions() {
        var requestedPermission: Boolean = false
        var switchedProfile: Boolean = false
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.LocalNetworkPermissionRequired,
                        hasProfiles = true,
                    ),
                onRequestLocalNetworkPermission = { requestedPermission = true },
                onOpenProfileSwitcher = { switchedProfile = true },
            )
        }

        composeRule.onNodeWithText("需要本地网络授权").assertIsDisplayed()
        composeRule.onNodeWithText("授权").performClick()
        composeRule.onNodeWithText("切换实例").performClick()

        assertTrue(requestedPermission, "授权操作应请求系统权限")
        assertTrue(switchedProfile, "应能切换实例")
    }

    @Test
    fun unreachableTimeoutExplainsAndRetries() {
        var retried: Boolean = false
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.Unreachable(failure = NetworkFailureUi.Timeout),
                        hasProfiles = true,
                    ),
                onRetry = { retried = true },
            )
        }

        composeRule.onNodeWithText("无法连接实例").assertIsDisplayed()
        composeRule.onNodeWithText("连接超时。检查实例地址、端口与网络后重试。").assertIsDisplayed()
        composeRule.onNodeWithText("重试").performClick()

        assertTrue(retried, "重试应重新握手")
    }

    @Test
    fun unreachableCertificateOpensCertificateView() {
        var editedProfileId: String? = "unset"
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.Unreachable(failure = NetworkFailureUi.UntrustedCertificate),
                        hasProfiles = true,
                        currentProfileId = "profile-1",
                    ),
                onOpenProfileEditor = { profileId -> editedProfileId = profileId },
            )
        }

        composeRule.onNodeWithText("查看证书").performClick()

        assertEquals("profile-1", editedProfileId, "查看证书应打开当前实例的编辑页")
    }

    @Test
    fun notMaiBotOpensEditorOfCurrentProfile() {
        var editedProfileId: String? = "unset"
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.NotMaiBot,
                        hasProfiles = true,
                        currentProfileId = "profile-2",
                    ),
                onOpenProfileEditor = { profileId -> editedProfileId = profileId },
            )
        }

        composeRule.onNodeWithText("目标不是 MaiBot WebUI").assertIsDisplayed()
        composeRule.onNodeWithText("编辑实例").performClick()

        assertEquals("profile-2", editedProfileId, "编辑实例应带上当前实例 id")
    }

    @Test
    fun incompatibleShowsVersions() {
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state =
                            GateState.Incompatible(
                                serverVersion = "0.0.9",
                                minSupported = "1.0.0",
                                maxSupported = "1.2.0",
                            ),
                        hasProfiles = true,
                    ),
            )
        }

        composeRule.onNodeWithText("服务端版本不受支持").assertIsDisplayed()
        composeRule.onNodeWithText("服务端版本 0.0.9 低于支持的最低版本 1.0.0。客户端已验证到 1.2.0。").assertIsDisplayed()
    }

    @Test
    fun needsLoginShowsLoginSlot() {
        composeRule.setContent {
            GateHost(
                state = ConnectionGateUiState(state = GateState.NeedsLogin, hasProfiles = true),
                loginContent = { Marker(text = LOGIN_MARKER) },
            )
        }

        composeRule.onNodeWithText(LOGIN_MARKER).assertIsDisplayed()
    }

    @Test
    fun setupRequiredShowsPlaceholderSlot() {
        composeRule.setContent {
            GateHost(
                state = ConnectionGateUiState(state = GateState.SetupRequired, hasProfiles = true),
                setupContent = { Marker(text = SETUP_MARKER) },
            )
        }

        composeRule.onNodeWithText(SETUP_MARKER).assertIsDisplayed()
    }

    @Test
    fun readyShowsPlaceholderPage() {
        composeRule.setContent {
            GateHost(
                state =
                    ConnectionGateUiState(
                        state = GateState.Ready(compatibility = CoreSupportUi.Supported),
                        hasProfiles = true,
                    ),
            )
        }

        composeRule.onNodeWithText("实例已连接").assertIsDisplayed()
    }

    @Test
    fun uiStateMappingCarriesTextsOnly() {
        val ready: ConnectionGateUiState =
            SessionState
                .Ready(compatibility = CoreSupport.Supported)
                .toGateUiState(hasProfiles = true, currentProfileId = "profile-1")
        val serverVersion: CoreVersion =
            checkNotNull(CoreVersion.parse("0.0.9")) { "测试版本号应可解析" }
        val incompatible: ConnectionGateUiState =
            SessionState
                .Incompatible(
                    serverVersion = serverVersion,
                    minSupported = CoreCompatibility.MIN_SUPPORTED,
                    maxSupported = CoreCompatibility.MAX_SUPPORTED,
                ).toGateUiState(hasProfiles = true, currentProfileId = "profile-1")

        assertEquals(GateState.Ready(compatibility = CoreSupportUi.Supported), ready.state)
        assertEquals("0.0.9", assertIs<GateState.Incompatible>(incompatible.state).serverVersion)
        assertEquals("profile-1", ready.currentProfileId)
    }

    @Composable
    private fun GateHost(
        state: ConnectionGateUiState,
        onOpenProfileEditor: (String?) -> Unit = {},
        onOpenProfileList: () -> Unit = {},
        onOpenProfileSwitcher: () -> Unit = {},
        onRetry: () -> Unit = {},
        onRequestLocalNetworkPermission: () -> Unit = {},
        loginContent: @Composable () -> Unit = {},
        setupContent: @Composable () -> Unit = {},
    ) {
        MaiPreviewSurface {
            ConnectionGateScreen(
                state = state,
                onRetry = onRetry,
                onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                onOpenProfileEditor = onOpenProfileEditor,
                onOpenProfileList = onOpenProfileList,
                onOpenProfileSwitcher = onOpenProfileSwitcher,
                loginContent = loginContent,
                setupRequiredContent = setupContent,
            )
        }
    }

    @Composable
    private fun Marker(text: String) {
        MaiText(text = text)
    }

    private companion object {
        private const val LOGIN_MARKER: String = "登录页占位"
        private const val SETUP_MARKER: String = "首次配置占位"
    }
}
