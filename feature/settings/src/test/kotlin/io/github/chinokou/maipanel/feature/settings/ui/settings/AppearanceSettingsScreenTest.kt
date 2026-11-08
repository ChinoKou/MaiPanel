package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 外观页的主题模式、主题风格与动态色彩（docs/ARCHITECTURE.md §11.7）。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class AppearanceSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themeSelectionWritesMode() {
        val state = setScreen()

        composeRule.onNodeWithText("深色").performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeMode.Dark, state.value.themeMode)
    }

    @Test
    fun themeStyleSelectionWritesStyle() {
        val state = setScreen()

        composeRule.onNodeWithText("千禧").performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeStyle.Millennium, state.value.themeStyle)
    }

    @Test
    fun millenniumDisablesDynamicColorWithHint() {
        setScreen(state = SettingsTestData.state(themeStyle = ThemeStyle.Millennium))

        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH).assertIsNotEnabled()
        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_HINT).assertIsDisplayed()
        composeRule.onNodeWithText("千禧主题使用固定色板，动态色彩不可用。").assertIsDisplayed()
    }

    @Test
    fun originalStyleKeepsDynamicColorAvailable() {
        setScreen()

        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH).assertIsEnabled()
        composeRule.onNodeWithTag(SettingsTestTags.DYNAMIC_COLOR_HINT).assertDoesNotExist()
    }

    @Test
    fun highContrastHintIsShownInBothStyles() {
        val state = setScreen()
        composeRule.onNodeWithTag(SettingsTestTags.HIGH_CONTRAST_HINT).assertIsDisplayed()

        composeRule.onNodeWithText("千禧").performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeStyle.Millennium, state.value.themeStyle)
        composeRule.onNodeWithTag(SettingsTestTags.HIGH_CONTRAST_HINT).assertIsDisplayed()
    }

    private fun setScreen(state: SettingsUiState = SettingsTestData.state()): androidx.compose.runtime.MutableState<SettingsUiState> {
        val screenState = mutableStateOf(state)
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                AppearanceSettingsScreen(
                    state = screenState.value,
                    callbacks =
                        AppearanceSettingsCallbacks(
                            onThemeModeChange = { mode -> screenState.value = screenState.value.copy(themeMode = mode) },
                            onThemeStyleChange = { style -> screenState.value = screenState.value.copy(themeStyle = style) },
                            onDynamicColorChange = { enabled ->
                                screenState.value = screenState.value.copy(dynamicColor = enabled)
                            },
                        ),
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        return screenState
    }
}
