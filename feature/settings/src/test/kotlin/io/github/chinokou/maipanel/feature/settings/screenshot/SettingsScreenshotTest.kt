package io.github.chinokou.maipanel.feature.settings.screenshot

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.testing.FakeLinkOpener
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import io.github.chinokou.maipanel.feature.settings.ui.about.AboutScreen
import io.github.chinokou.maipanel.feature.settings.ui.legal.LicenseScreen
import io.github.chinokou.maipanel.feature.settings.ui.legal.LicenseTextScreen
import io.github.chinokou.maipanel.feature.settings.ui.legal.LicenseTextUiState
import io.github.chinokou.maipanel.feature.settings.ui.legal.loadLicenseState
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsCallbacks
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsScreen
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 设置与关于的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖 compact 与 expanded 宽度的中英文设置页、深色主题下没有可用凭据的开关说明、关于页与字号放大，
 * 共 7 张。
 */
@RunWith(AndroidJUnit4::class)
class SettingsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChineseSettings() {
        capture(darkTheme = false, name = "compact-zh/settings") { SettingsSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun compactEnglishSettings() {
        capture(darkTheme = false, name = "compact-en/settings") { SettingsSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedChineseSettings() {
        capture(darkTheme = false, name = "expanded-zh/settings") { SettingsSample() }
    }

    @Test
    @Config(qualifiers = EXPANDED_EN)
    fun expandedEnglishSettings() {
        capture(darkTheme = false, name = "expanded-en/settings") { SettingsSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactDarkNoCredentialSettings() {
        capture(darkTheme = true, name = "compact-dark/settings-no-credential") {
            SettingsSample(
                state =
                    SettingsTestData.state(
                        appLockEnabled = false,
                        lockAvailability = LockAvailability.NoCredential,
                    ),
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChineseAbout() {
        capture(darkTheme = false, name = "compact-zh/about") { AboutSample() }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChineseFontScale() {
        capture(darkTheme = false, name = "compact-zh/settings-font-scale") {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                SettingsSample()
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChineseLicense() {
        val context: Context = ApplicationProvider.getApplicationContext()
        capture(darkTheme = false, name = "compact-zh/license") {
            LicenseScreen(
                state = loadLicenseState(context, SAMPLE_ARTIFACTS),
                onBack = {},
                onOpenLicenseText = {},
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChineseLicenseText() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val text: String =
            context.assets
                .open("licenses/apache-2.0.txt")
                .bufferedReader()
                .use { reader -> reader.readText() }
        capture(darkTheme = false, name = "compact-zh/license-text") {
            LicenseTextScreen(
                state = LicenseTextUiState.Content(text),
                onBack = {},
                onRetry = {},
            )
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumChineseSettings() {
        capture(darkTheme = false, name = "millennium-compact-zh/settings", style = MaiThemeStyle.Millennium) {
            SettingsSample(state = SettingsTestData.state(themeStyle = ThemeStyle.Millennium))
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumDarkSettings() {
        capture(darkTheme = true, name = "millennium-compact-dark/settings", style = MaiThemeStyle.Millennium) {
            SettingsSample(state = SettingsTestData.state(themeStyle = ThemeStyle.Millennium))
        }
    }

    @Test
    @Config(qualifiers = COMPACT_EN)
    fun millenniumEnglishSettings() {
        capture(darkTheme = false, name = "millennium-compact-en/settings", style = MaiThemeStyle.Millennium) {
            SettingsSample(state = SettingsTestData.state(themeStyle = ThemeStyle.Millennium))
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumFontScaleSettings() {
        capture(
            darkTheme = false,
            name = "millennium-compact-zh/settings-font-scale",
            style = MaiThemeStyle.Millennium,
        ) {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                SettingsSample(state = SettingsTestData.state(themeStyle = ThemeStyle.Millennium))
            }
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumAbout() {
        capture(darkTheme = false, name = "millennium-compact-zh/about", style = MaiThemeStyle.Millennium) {
            AboutSample()
        }
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            Host(darkTheme = darkTheme, style = style) { content() }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        darkTheme: Boolean,
        style: MaiThemeStyle = MaiThemeStyle.Original,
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

    @Composable
    private fun SettingsSample(state: SettingsUiState = SettingsTestData.state()) {
        SettingsScreen(state = state, callbacks = SAMPLE_CALLBACKS, onBack = {}, modifier = Modifier)
    }

    @Composable
    private fun AboutSample() {
        val state: SettingsUiState = SettingsTestData.state()
        AboutScreen(
            versionText = state.versionText,
            coreRangeText = state.coreRangeText,
            onBack = {},
            onOpenLicense = {},
            modifier = Modifier,
        )
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val COMPACT_EN: String = "en-rUS-w360dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"
        private const val EXPANDED_EN: String = "en-rUS-w1280dp-h900dp-mdpi"

        private val SAMPLE_ARTIFACTS: List<String> =
            listOf(
                "androidx.core:core",
                "io.github.huarangmeng:codehighlight-parser-android",
                "org.commonmark:commonmark",
            )

        private val SAMPLE_CALLBACKS: SettingsCallbacks =
            SettingsCallbacks(
                onThemeModeChange = {},
                onThemeStyleChange = {},
                onDynamicColorChange = {},
                onLocaleChange = {},
                onEnableLock = {},
                onDisableLock = {},
                onLockTimeoutChange = {},
                onNavigate = {},
            )
    }
}
