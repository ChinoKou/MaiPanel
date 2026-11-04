package io.github.chinokou.maipanel.feature.connection.ui.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** 首次配置向导页面的显示与事件（docs/ARCHITECTURE.md §10.1、§11.8）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp")
class SetupWizardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tokenStepSubmitsSecret() {
        val submitted = mutableStateOf<Secret?>(null)
        composeRule.setContent {
            ProvideSecureWindow {
                Box(modifier = Modifier.fillMaxSize()) {
                    MaiPreviewSurface {
                        SetupWizardScreen(
                            state =
                                SetupWizardUiState(
                                    customTokenRequired = true,
                                    steps = listOf(SetupStep.Token, SetupStep.Bot),
                                    step = SetupStep.Token,
                                ),
                            callbacks = SetupWizardCallbacks(onTokenSubmit = { secret -> submitted.value = secret }),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_TOKEN_INPUT).performTextInput("Abcdefgh1!")
        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_SKIP).assertDoesNotExist()
        composeRule.onNodeWithText("下一步").performClick()

        assertIs<Secret>(submitted.value)
    }

    @Test
    fun botStepShowsSectionsAndSkips() {
        var skipped: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(
                    state = previewBotState(),
                    callbacks = SetupWizardCallbacks(onBotSkip = { skipped = true }),
                )
            }
        }

        composeRule.onNodeWithText("Bot 资料").assertIsDisplayed()
        composeRule.onNodeWithText("人格").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_SKIP).performClick()

        assertEquals(true, skipped)
    }

    @Test
    fun botValidationMessageIsShown() {
        val state: SetupWizardUiState =
            previewBotState().let { current -> current.copy(bot = current.bot.copy(validationFailed = true)) }
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(state = state)
            }
        }

        composeRule.onNodeWithText("请先修正标红的字段。").assertIsDisplayed()
    }

    @Test
    fun draftPromptKeepsOrDiscards() {
        val keep = mutableStateOf(false)
        val discard = mutableStateOf(false)
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(
                    state =
                        previewBotState().copy(
                            pendingDraft =
                                DraftPromptUiState(
                                    entries =
                                        listOf(
                                            io.github.chinokou.maipanel.core.form.model.FieldDiff(
                                                path =
                                                    io.github.chinokou.maipanel.core.form.model
                                                        .FieldPath(listOf("bot", "nickname")),
                                                label = "机器人昵称",
                                                baseline = kotlinx.serialization.json.JsonPrimitive("麦麦"),
                                                current = kotlinx.serialization.json.JsonPrimitive("草稿昵称"),
                                            ),
                                        ),
                                ),
                        ),
                    callbacks =
                        SetupWizardCallbacks(
                            onKeepDraft = { keep.value = true },
                            onDiscardDraft = { discard.value = true },
                        ),
                )
            }
        }

        composeRule.onNodeWithText("保留草稿").performClick()
        assertEquals(true, keep.value)
        composeRule.onNodeWithText("放弃").performClick()
        assertEquals(true, discard.value)
    }

    @Test
    fun modelsStepShowsTemplateAndFetch() {
        var fetched: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(
                    state = previewModelsState(),
                    callbacks = SetupWizardCallbacks(onFetchModels = { fetched = true }),
                )
            }
        }

        composeRule.onNodeWithText("提供商模板").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_BASE_URL).assertExists()
        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_FETCH_MODELS).performClick()

        assertEquals(true, fetched)
    }

    @Test
    fun savedNotAppliedNeedsConfirmation() {
        var confirmed: Boolean = false
        val state: SetupWizardUiState =
            previewModelsState().let { current -> current.copy(models = current.models.copy(savedNotApplied = true)) }
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(
                    state = state,
                    callbacks = SetupWizardCallbacks(onConfirmSavedNotApplied = { confirmed = true }),
                )
            }
        }

        composeRule.onNodeWithText("模型配置已保存，运行时尚未生效。").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.SETUP_SAVED_NOT_APPLIED_CONFIRM).performClick()
        assertEquals(true, confirmed)
    }

    @Test
    fun modelsFailureAllowsManualInput() {
        val state: SetupWizardUiState =
            previewModelsState().let { current ->
                current.copy(
                    models =
                        current.models.copy(
                            listState = ModelListUiState.Failed(),
                            manualModels = true,
                            modelOptions = emptyList(),
                        ),
                )
            }
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(state = state)
            }
        }

        composeRule.onNodeWithText("无法获取模型列表，请手动填写模型标识符。").assertIsDisplayed()
        composeRule
            .onNodeWithTag(ConnectionTestTags.SETUP_PLANNER_MODEL)
            .assertExists()
            .assert(hasSetTextAction())
    }

    @Test
    fun feedbackFailureIsShown() {
        val state: SetupWizardUiState =
            previewModelsState().copy(
                submitState =
                    SubmitState.Failed(
                        io.github.chinokou.maipanel.core.common.result.ApiError.Http(
                            request =
                                io.github.chinokou.maipanel.core.common.result
                                    .RequestSummary("POST", "/api/webui/config/model"),
                            status = 500,
                            message = "模型配置已保存，但运行时热重载失败，请检查日志",
                        ),
                    ),
            )
        composeRule.setContent {
            MaiPreviewSurface {
                SetupWizardScreen(state = state)
            }
        }

        composeRule.onNodeWithText("请求失败").assertExists()
    }
}
