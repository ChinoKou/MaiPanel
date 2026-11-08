package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 语言页的选项列表与写入（docs/ARCHITECTURE.md §11.7）。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class LanguageSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun everyLanguageIsListed() {
        setScreen()

        LanguageChoices.entries.forEach { choice ->
            composeRule.onNodeWithTag(SettingsTestTags.languageOption(choice.name)).assertIsDisplayed()
        }
    }

    @Test
    fun selectingALanguageWritesItsTags() {
        val state: MutableState<SettingsUiState> = setScreen()

        composeRule.onNodeWithTag(SettingsTestTags.languageOption(LanguageChoices.SimplifiedChinese.name)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("zh-CN"), state.value.localeTags)

        composeRule.onNodeWithTag(SettingsTestTags.languageOption(LanguageChoices.English.name)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("en-US"), state.value.localeTags)

        composeRule.onNodeWithTag(SettingsTestTags.languageOption(LanguageChoices.System.name)).performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), state.value.localeTags)
    }

    private fun setScreen(state: SettingsUiState = SettingsTestData.state(localeTags = listOf("zh-CN"))): MutableState<SettingsUiState> {
        val screenState = mutableStateOf(state)
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                LanguageSettingsScreen(
                    state = screenState.value,
                    callbacks =
                        LanguageSettingsCallbacks(
                            onLocaleChange = { tags -> screenState.value = screenState.value.copy(localeTags = tags) },
                        ),
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        return screenState
    }
}
