package io.github.chinokou.maipanel.feature.connection.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.setup.DiffPromptUiState
import io.github.chinokou.maipanel.feature.connection.ui.setup.SetupStep
import io.github.chinokou.maipanel.feature.connection.ui.setup.SetupWizardScreen
import io.github.chinokou.maipanel.feature.connection.ui.setup.SetupWizardUiState
import io.github.chinokou.maipanel.feature.connection.ui.setup.previewBotErrorState
import io.github.chinokou.maipanel.feature.connection.ui.setup.previewBotState
import io.github.chinokou.maipanel.feature.connection.ui.setup.previewModelsState
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 首次配置向导的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 覆盖令牌、Bot 资料与模型三个步骤、字段错误与基线差异页面，在 compact 与 expanded 宽度、浅色与深色主题下共 12 张。
 */
@RunWith(AndroidJUnit4::class)
class SetupWizardScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val unlockGate: FakeUnlockGate = FakeUnlockGate(result = true)

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightBot() {
        capture(darkTheme = false, name = "compact-light/setup-bot", state = previewBotState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkBot() {
        capture(darkTheme = true, name = "compact-dark/setup-bot", state = previewBotState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightModels() {
        capture(darkTheme = false, name = "compact-light/setup-models", state = previewModelsState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactDarkModels() {
        capture(darkTheme = true, name = "compact-dark/setup-models", state = previewModelsState())
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightBot() {
        capture(darkTheme = false, name = "expanded-light/setup-bot", state = previewBotState())
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkBot() {
        capture(darkTheme = true, name = "expanded-dark/setup-bot", state = previewBotState())
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedLightModels() {
        capture(darkTheme = false, name = "expanded-light/setup-models", state = previewModelsState())
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkModels() {
        capture(darkTheme = true, name = "expanded-dark/setup-models", state = previewModelsState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightBotError() {
        capture(darkTheme = false, name = "compact-light/setup-bot-error", state = previewBotErrorState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightDiff() {
        capture(darkTheme = false, name = "compact-light/setup-diff", state = diffState())
    }

    @Test
    @Config(qualifiers = COMPACT_QUALIFIERS)
    fun compactLightToken() {
        capture(darkTheme = false, name = "compact-light/setup-token", state = tokenState())
    }

    @Test
    @Config(qualifiers = EXPANDED_QUALIFIERS)
    fun expandedDarkToken() {
        capture(darkTheme = true, name = "expanded-dark/setup-token", state = tokenState())
    }

    private fun tokenState(): SetupWizardUiState =
        SetupWizardUiState(
            customTokenRequired = true,
            firstSetup = true,
            steps = listOf(SetupStep.Token, SetupStep.Bot, SetupStep.Models),
            step = SetupStep.Token,
        )

    private fun diffState(): SetupWizardUiState =
        previewModelsState().copy(
            pendingDiff =
                DiffPromptUiState(
                    entries =
                        listOf(
                            FieldDiff(
                                path = FieldPath(listOf("api_providers", "0", "name")),
                                label = "",
                                labelRes = R.string.connection_setup_diff_label_provider_name,
                                baseline = JsonPrimitive("DeepSeek"),
                                current = JsonPrimitive("本地推理"),
                                server = JsonPrimitive("DeepSeek"),
                            ),
                            FieldDiff(
                                path = FieldPath(listOf("api_providers", "0", "base_url")),
                                label = "",
                                labelRes = R.string.connection_setup_diff_label_base_url,
                                baseline = JsonPrimitive("https://api.deepseek.com"),
                                current = JsonPrimitive("http://127.0.0.1:11434/v1"),
                                server = JsonPrimitive("https://api.deepseek.com"),
                            ),
                        ),
                ),
        )

    private fun capture(
        darkTheme: Boolean,
        name: String,
        state: SetupWizardUiState,
    ) {
        composeRule.setContent {
            Host(darkTheme = darkTheme) {
                SetupWizardScreen(state = state)
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        MaiTheme(darkTheme = darkTheme, dynamicColor = false) {
            MaiScaffold { padding ->
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides unlockGate) {
                        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                            content()
                        }
                    }
                }
            }
        }
    }

    private companion object {
        private const val COMPACT_QUALIFIERS: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val EXPANDED_QUALIFIERS: String = "zh-rCN-w1280dp-h900dp-mdpi"
    }
}
