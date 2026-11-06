package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.DataStorePreferencesStore
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * 主题风格的四种组合、切换时页面保持与设置的持久保存
 * （docs/ARCHITECTURE.md §8、§11.4）。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class ThemeSwitchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val temporaryFolder: TemporaryFolder = TemporaryFolder()

    private val appViewModel: AppViewModel = AppViewModel()

    @Test
    fun fourStyleAndDarknessCombinationsProvideTheirTokens() {
        var style: MaiThemeStyle by mutableStateOf(MaiThemeStyle.Original)
        var darkTheme: Boolean by mutableStateOf(false)
        var tokens: MaiThemeTokens? = null
        composeRule.setContent {
            MaiTheme(style = style, darkTheme = darkTheme, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }

        val combinations: List<Triple<MaiThemeStyle, Boolean, Color>> =
            listOf(
                Triple(MaiThemeStyle.Original, false, Color(0xFFF9F9FF)),
                Triple(MaiThemeStyle.Original, true, Color(0xFF111318)),
                Triple(MaiThemeStyle.Millennium, false, Color(0xFFDDD4BF)),
                Triple(MaiThemeStyle.Millennium, true, Color(0xFF2F2C28)),
            )
        combinations.forEach { (combinationStyle, combinationDark, expectedBackground) ->
            composeRule.runOnUiThread {
                style = combinationStyle
                darkTheme = combinationDark
            }
            composeRule.waitForIdle()
            assertEquals(
                "风格 $combinationStyle、深色 $combinationDark 的机壳色",
                expectedBackground,
                checkNotNull(tokens).color.background,
            )
        }
    }

    @Test
    fun styleMappingIsExhaustive() {
        assertEquals(MaiThemeStyle.Original, themeStyleOf(ThemeStyle.Original))
        assertEquals(MaiThemeStyle.Millennium, themeStyleOf(ThemeStyle.Millennium))
    }

    @Test
    fun switchingStyleImmediatelyChangesTokens() {
        var tokens: MaiThemeTokens? = null
        var style: MaiThemeStyle by mutableStateOf(MaiThemeStyle.Original)
        composeRule.setContent {
            MaiTheme(style = style, darkTheme = false, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }
        assertEquals(Color(0xFFF9F9FF), checkNotNull(tokens).color.background)

        composeRule.runOnUiThread { style = MaiThemeStyle.Millennium }
        composeRule.waitForIdle()

        assertEquals(Color(0xFFDDD4BF), checkNotNull(tokens).color.background)
    }

    @Test
    fun switchingStyleKeepsTheCurrentPageAndBackStack() {
        var style: MaiThemeStyle by mutableStateOf(MaiThemeStyle.Original)
        render(styleProvider = { style })
        composeRule.onNodeWithText("home-page").assertIsDisplayed()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertIsDisplayed()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { style = MaiThemeStyle.Millennium }
        composeRule.mainClock.advanceTimeByFrame()

        // 切换那一帧只有一棵应用子树；整树动画会同时组合新旧两棵树，返回记录与副作用会重复。
        val childNodes: Int =
            composeRule.onAllNodesWithText("child-page").fetchSemanticsNodes().size
        assertEquals("切换主题风格时只组合一棵应用子树", 1, childNodes)

        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("child-page").assertIsDisplayed()
        composeRule.onNodeWithText("home-page").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [34])
    fun millenniumHighContrastStrengthensTextContrast() {
        val context =
            androidx.test.core.app.ApplicationProvider
                .getApplicationContext<android.content.Context>()
        val uiModeManager: android.app.UiModeManager =
            checkNotNull(context.getSystemService(android.app.UiModeManager::class.java))
        org.robolectric.Shadows
            .shadowOf(uiModeManager)
            .setContrast(0f)

        var tokens: MaiThemeTokens? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false) {
                tokens = LocalMaiThemeTokens.current
            }
        }
        composeRule.waitForIdle()
        val normal = checkNotNull(tokens).color

        composeRule.runOnUiThread {
            org.robolectric.Shadows
                .shadowOf(uiModeManager)
                .setContrast(0.8f)
        }
        composeRule.runOnUiThread {
            org.robolectric.Shadows
                .shadowOf(android.os.Looper.getMainLooper())
                .idle()
        }
        composeRule.waitForIdle()
        val strong = checkNotNull(tokens).color

        assertEquals(normal.keycap, strong.keycap)
        assertTrue("高对比度下正文颜色更强", strong.content != normal.content)
        assertTrue("高对比度下结构线更强", strong.border != normal.border)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun stylePersistsAcrossStoreReopen() =
        runTest {
            val file: File = settingsFile("theme-style")
            val firstStore: DataStorePreferencesStore = newStore(file)
            firstStore.update { preferences -> preferences.copy(themeStyle = ThemeStyle.Millennium) }
            firstStore.close()
            testScheduler.advanceUntilIdle()

            val reopened: DataStorePreferencesStore = newStore(file)
            val preferences: AppPreferences = reopened.preferences.first()
            reopened.close()

            assertEquals(ThemeStyle.Millennium, preferences.themeStyle)
        }

    private fun render(styleProvider: () -> MaiThemeStyle) {
        composeRule.setContent {
            MaiTheme(style = styleProvider(), darkTheme = false, dynamicColor = false) {
                MainShell(
                    profile = testProfile(),
                    sessionId = "session-1",
                    installers = setOf(probeInstaller()),
                    modules = testModules,
                    navModules = testNavModules,
                    unverified = false,
                    appViewModel = appViewModel,
                    dispatchers = DefaultAppDispatchers,
                    themeStyle = styleProvider(),
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun kotlinx.coroutines.test.TestScope.newStore(file: File): DataStorePreferencesStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return DataStorePreferencesStore(
            file = file,
            dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher),
            logger = RecordingLogger(),
        )
    }

    private fun settingsFile(name: String): File = File(temporaryFolder.newFolder(name), "preferences.json")
}
