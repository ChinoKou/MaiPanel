package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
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
 * 覆盖 compact、medium、expanded 三种宽度的导航形态：compact 是底栏、medium 是侧栏、expanded 是
 * 抽屉。底栏样本有三项、五项、2.0 字号、英文与长标签；另有锁定页与启动页。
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
            shell(navModules = testNavModules)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactShellFiveItems() {
        capture(name = "compact-zh/shell-compact-five-items") {
            shell(navModules = testFiveNavModules)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun compactShellEnglish() {
        capture(name = "compact-en/shell-compact") {
            shell(navModules = testNavModules)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactShellFontScale() {
        capture(name = "compact-zh/shell-compact-font-scale") {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                shell(navModules = testFiveNavModules)
            }
        }
    }

    @Test
    @Config(qualifiers = MEDIUM_ZH)
    fun mediumShell() {
        capture(name = "medium-zh/shell-medium") {
            shell(navModules = testNavModules)
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedShell() {
        capture(name = "expanded-zh/shell-expanded") {
            shell(navModules = testNavModules, unverified = true)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactShellWithoutNavigationSuite() {
        capture(name = "compact-zh/shell-compact-single-top-level") {
            shell(navModules = emptyList())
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

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactShell() {
        capture(name = "millennium-compact-zh/shell-compact", style = MaiThemeStyle.Millennium) {
            shell(navModules = testNavModules, themeStyle = MaiThemeStyle.Millennium)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactShellDark() {
        capture(
            name = "millennium-compact-dark/shell-compact",
            style = MaiThemeStyle.Millennium,
            darkTheme = true,
        ) {
            shell(navModules = testNavModules, themeStyle = MaiThemeStyle.Millennium)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun millenniumCompactShellEnglish() {
        capture(name = "millennium-compact-en/shell-compact", style = MaiThemeStyle.Millennium) {
            shell(navModules = testNavModules, themeStyle = MaiThemeStyle.Millennium)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactShellFiveItems() {
        capture(
            name = "millennium-compact-zh/shell-compact-five-items",
            style = MaiThemeStyle.Millennium,
        ) {
            shell(navModules = testFiveNavModules, themeStyle = MaiThemeStyle.Millennium)
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactShellFontScale() {
        capture(
            name = "millennium-compact-zh/shell-compact-font-scale",
            style = MaiThemeStyle.Millennium,
        ) {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                shell(navModules = testFiveNavModules, themeStyle = MaiThemeStyle.Millennium)
            }
        }
    }

    @Test
    @Config(qualifiers = MEDIUM_ZH)
    fun millenniumMediumShell() {
        capture(name = "millennium-medium-zh/shell-medium", style = MaiThemeStyle.Millennium) {
            shell(navModules = testNavModules, themeStyle = MaiThemeStyle.Millennium)
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun millenniumExpandedShell() {
        capture(
            name = "millennium-expanded-zh/shell-expanded",
            style = MaiThemeStyle.Millennium,
        ) {
            shell(
                navModules = testNavModules,
                unverified = true,
                themeStyle = MaiThemeStyle.Millennium,
            )
        }
    }

    @Composable
    private fun shell(
        navModules: List<ModuleDescriptor>,
        unverified: Boolean = false,
        themeStyle: MaiThemeStyle = MaiThemeStyle.Original,
    ) {
        MainShell(
            profile = testProfile(),
            sessionId = "session-1",
            installers = setOf(probeInstaller()),
            modules = testModules,
            navModules = navModules,
            unverified = unverified,
            appViewModel = appViewModel,
            dispatchers = DefaultAppDispatchers,
            themeStyle = themeStyle,
        )
    }

    private fun capture(
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
        darkTheme: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            Host(style = style, darkTheme = darkTheme) { content() }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        style: MaiThemeStyle,
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(
            LocalUnlockGate provides FakeUnlockGate(result = true),
            LocalLinkOpener provides FakeLinkOpener(result = LinkResult.Opened),
        ) {
            MaiTheme(style = style, darkTheme = darkTheme, dynamicColor = false) {
                content()
            }
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val COMPACT_EN: String = "en-rUS-w360dp-h900dp-mdpi"
        private const val MEDIUM_ZH: String = "zh-rCN-w700dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"
    }
}
