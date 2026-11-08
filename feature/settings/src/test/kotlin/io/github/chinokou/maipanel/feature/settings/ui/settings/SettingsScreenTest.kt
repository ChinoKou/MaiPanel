package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.settings.AppLockSettings
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 设置页的入口与当前取值（docs/ARCHITECTURE.md §11.7、§11.9）。
 *
 * 页面只保留四个应用级入口，每个入口打开一个独立页面；实例管理与关于由应用菜单进入。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var navigated: Destination? = null

    @Test
    fun everyEntryIsShown() {
        setScreen()

        composeRule.onNodeWithTag(SettingsTestTags.APPEARANCE_ROW).assertIsDisplayed()
        composeRule.onNodeWithTag(SettingsTestTags.LANGUAGE_ROW).assertIsDisplayed()
        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_ROW).assertIsDisplayed()
        composeRule.onNodeWithTag(SettingsTestTags.DEVELOPER_TOOLS_ROW).assertIsDisplayed()
    }

    @Test
    fun entriesOpenTheirPages() {
        setScreen()

        composeRule.onNodeWithTag(SettingsTestTags.APPEARANCE_ROW).performClick()
        assertEquals(AppearanceSettings, navigated)

        composeRule.onNodeWithTag(SettingsTestTags.LANGUAGE_ROW).performClick()
        assertEquals(LanguageSettings, navigated)

        composeRule.onNodeWithTag(SettingsTestTags.APP_LOCK_ROW).performClick()
        assertEquals(AppLockSettings, navigated)

        composeRule.onNodeWithTag(SettingsTestTags.DEVELOPER_TOOLS_ROW).performClick()
        assertEquals(DeveloperTools, navigated)
    }

    @Test
    fun entriesShowCurrentValues() {
        setScreen(
            state =
                SettingsTestData.state(
                    appLockEnabled = true,
                    localeTags = listOf("zh-CN"),
                ),
        )

        composeRule.onNodeWithText("跟随系统 · 原版").assertIsDisplayed()
        composeRule.onNodeWithText("简体中文").assertIsDisplayed()
        composeRule.onNodeWithText("已开启").assertIsDisplayed()
    }

    @Test
    fun appearanceAndLockControlsLiveOnTheirPages() {
        setScreen()

        assertEquals(
            0,
            composeRule.onAllNodesWithTag(SettingsTestTags.APP_LOCK_SWITCH).fetchSemanticsNodes().size,
            "应用锁开关在应用锁页",
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithTag(SettingsTestTags.THEME_STYLE_LABEL).fetchSemanticsNodes().size,
            "主题风格在 appearance 页",
        )
        assertTrue(
            composeRule.onAllNodesWithTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH).fetchSemanticsNodes().isEmpty(),
            "动态色彩在外观页",
        )
        composeRule.onNodeWithText("千禧").assertDoesNotExist()
    }

    private fun setScreen(state: SettingsUiState = SettingsTestData.state()) {
        val screenState = mutableStateOf(state)
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    state = screenState.value,
                    callbacks = SettingsCallbacks(onNavigate = { destination -> navigated = destination }),
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
    }
}
