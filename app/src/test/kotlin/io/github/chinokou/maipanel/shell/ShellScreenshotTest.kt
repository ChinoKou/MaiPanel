package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 外壳的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖 compact、medium、expanded 三种宽度的导航形态，以及锁定页与启动页，共 5 张。
 */
@RunWith(AndroidJUnit4::class)
class ShellScreenshotTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appViewModel: AppViewModel = AppViewModel()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactShell() {
        capture(name = "compact-zh/shell-compact") {
            MainShell(
                profile = testProfile(),
                sessionId = "session-1",
                installers = setOf(probeInstaller()),
                modules = testModules,
                unverified = false,
                appViewModel = appViewModel,
                dispatchers = DefaultAppDispatchers,
            )
        }
    }

    @Test
    @Config(qualifiers = MEDIUM_ZH)
    fun mediumShell() {
        capture(name = "medium-zh/shell-medium") {
            MainShell(
                profile = testProfile(),
                sessionId = "session-1",
                installers = setOf(probeInstaller()),
                modules = testModules,
                unverified = false,
                appViewModel = appViewModel,
                dispatchers = DefaultAppDispatchers,
            )
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedShell() {
        capture(name = "expanded-zh/shell-expanded") {
            MainShell(
                profile = testProfile(),
                sessionId = "session-1",
                installers = setOf(probeInstaller()),
                modules = testModules,
                unverified = true,
                appViewModel = appViewModel,
                dispatchers = DefaultAppDispatchers,
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun lockedPage() {
        capture(name = "compact-zh/shell-locked") {
            ShellLayout(
                overlay = ShellOverlay.Locked,
                availability = LockAvailability.Available,
                startupFailed = false,
                onRetryStartup = {},
                onDisableLock = {},
            ) {
                Text(text = "内容标记")
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun startupPage() {
        capture(name = "compact-zh/shell-startup") {
            ShellLayout(
                overlay = ShellOverlay.Startup,
                availability = LockAvailability.Available,
                startupFailed = false,
                onRetryStartup = {},
                onDisableLock = {},
            ) {
                Text(text = "内容标记")
            }
        }
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            Host { content() }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalUnlockGate provides FakeUnlockGate(result = true),
            LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
        ) {
            MaiTheme(dynamicColor = false) {
                content()
            }
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val MEDIUM_ZH: String = "zh-rCN-w700dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"
    }
}
