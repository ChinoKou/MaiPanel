package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 外壳的显示规则（docs/ARCHITECTURE.md §10.1、§9.2）。
 *
 * 覆盖层的选择与内容区的选择各自是纯函数，逐项穷举；覆盖层的语义与返回键行为在组合中验证。
 */
@RunWith(AndroidJUnit4::class)
class ShellStateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overlayFollowsLockState() {
        assertEquals(ShellOverlay.Startup, shellOverlayFor(LockState.Initializing))
        assertEquals(ShellOverlay.Locked, shellOverlayFor(LockState.Locked))
        assertEquals(ShellOverlay.None, shellOverlayFor(LockState.Unlocked))
    }

    @Test
    fun contentFollowsSessionState() {
        val sessionStates: List<SessionState> =
            listOf(
                SessionState.NoProfile,
                SessionState.Connecting,
                SessionState.LocalNetworkPermissionRequired,
                SessionState.Unreachable(failure = null),
                SessionState.NotMaiBot,
                SessionState.Incompatible(
                    serverVersion = CoreCompatibility.MIN_SUPPORTED,
                    minSupported = CoreCompatibility.MIN_SUPPORTED,
                    maxSupported = CoreCompatibility.MAX_SUPPORTED,
                ),
                SessionState.NeedsLogin(),
                SessionState.SetupRequired(customTokenRequired = false, firstSetup = true),
            )
        sessionStates.forEach { state ->
            assertEquals(
                "非 Ready 状态应显示连接与登录流程：$state",
                ShellContent.ConnectionGate,
                shellContentFor(sessionState = state, hasSignedInProfile = true),
            )
        }
        assertEquals(
            ShellContent.MainShell,
            shellContentFor(
                sessionState = SessionState.Ready(compatibility = CoreSupport.Supported),
                hasSignedInProfile = true,
            ),
        )
        assertEquals(
            ShellContent.MainShell,
            shellContentFor(
                sessionState = SessionState.Ready(compatibility = CoreSupport.Unverified),
                hasSignedInProfile = true,
            ),
        )
        assertEquals(
            "Ready 但没有登录档案时仍显示连接流程",
            ShellContent.ConnectionGate,
            shellContentFor(
                sessionState = SessionState.Ready(compatibility = CoreSupport.Supported),
                hasSignedInProfile = false,
            ),
        )
    }

    @Test
    fun startupOverlayCoversContent() {
        setContent(overlay = ShellOverlay.Startup, contentText = "内容标记")
        composeRule.onNodeWithText("内容标记").assertDoesNotExist()
        composeRule.onNodeWithText(textOf(R.string.app_name)).assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_startup_message)).assertIsDisplayed()
    }

    @Test
    fun lockedOverlayCoversContent() {
        setContent(overlay = ShellOverlay.Locked, contentText = "内容标记")
        composeRule.onNodeWithText("内容标记").assertDoesNotExist()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_unlock)).assertIsDisplayed()
    }

    @Test
    fun unlockedOverlayShowsContent() {
        setContent(overlay = ShellOverlay.None, contentText = "内容标记")
        composeRule.onNodeWithText("内容标记").assertIsDisplayed()
        composeRule.onNodeWithText(textOf(R.string.shell_lock_title)).assertDoesNotExist()
    }

    @Test
    fun unverifiedBannerShowsTitleAndSupportedRange() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                UnverifiedBanner()
            }
        }
        composeRule.onNodeWithText(textOf(R.string.shell_unverified_title)).assertIsDisplayed()
        composeRule
            .onNodeWithText(
                textOf(
                    R.string.shell_unverified_message,
                    CoreCompatibility.MIN_SUPPORTED.toString(),
                    CoreCompatibility.MAX_SUPPORTED.toString(),
                ),
            ).assertIsDisplayed()
    }

    private fun setContent(
        overlay: ShellOverlay,
        contentText: String,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                MaiTheme(dynamicColor = false) {
                    ShellLayout(
                        overlay = overlay,
                        availability = LockAvailability.Available,
                        startupFailed = false,
                        onRetryStartup = {},
                        onDisableLock = {},
                    ) {
                        Text(text = contentText)
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun textOf(
        resourceId: Int,
        vararg arguments: String,
    ): String = composeRule.activity.getString(resourceId, *arguments)
}
