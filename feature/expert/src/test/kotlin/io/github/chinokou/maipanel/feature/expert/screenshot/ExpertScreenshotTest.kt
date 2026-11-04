package io.github.chinokou.maipanel.feature.expert.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.expert.ui.catalog.EndpointCatalogScreen
import io.github.chinokou.maipanel.feature.expert.ui.editor.RequestEditorCallbacks
import io.github.chinokou.maipanel.feature.expert.ui.editor.RequestEditorScreen
import io.github.chinokou.maipanel.feature.expert.ui.editor.RequestEditorUiState
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseBodyUi
import io.github.chinokou.maipanel.feature.expert.ui.response.responseBodyUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * 专家模式的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * 端点目录与请求编辑器各覆盖 compact 与 expanded 宽度；请求编辑器带一份 JSON 响应。
 */
@RunWith(AndroidJUnit4::class)
class ExpertScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactCatalog() {
        capture(name = "compact-zh/catalog") {
            EndpointCatalogScreen(onOpenEndpoint = {})
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedCatalog() {
        capture(name = "expanded-zh/catalog") {
            EndpointCatalogScreen(onOpenEndpoint = {})
        }
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactEditor() {
        capture(name = "compact-zh/editor") {
            RequestEditorScreen(
                state = sampleState(),
                onOpenEndpoint = {},
                callbacks = SAMPLE_CALLBACKS,
            )
        }
    }

    @Test
    @Config(qualifiers = EXPANDED_ZH)
    fun expandedEditor() {
        capture(name = "expanded-zh/editor") {
            RequestEditorScreen(
                state = sampleState(),
                onOpenEndpoint = {},
                callbacks = SAMPLE_CALLBACKS,
            )
        }
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                        Box(modifier = Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    private fun sampleState(): RequestEditorUiState {
        val response: ResponseBodyUi =
            responseBodyUi(
                RawResponse(
                    status = 200,
                    headers = listOf("Content-Type" to "application/json"),
                    contentType = "application/json",
                    body =
                        """
                        |{"status": "ok", "uptime": 42, "token": "masked-value"}
                        """.trimMargin().encodeToByteArray(),
                    truncated = false,
                    elapsed = Duration.ofMillis(12),
                ),
            )
        return RequestEditorUiState(
            initialized = true,
            method = "GET",
            pathTemplate = "/api/webui/system/status",
            response = response,
            selectedView = response.defaultView,
        )
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val EXPANDED_ZH: String = "zh-rCN-w1280dp-h900dp-mdpi"

        private val SAMPLE_CALLBACKS: RequestEditorCallbacks =
            RequestEditorCallbacks(
                onPathParameterChange = { _, _ -> },
                onQueryParameterChange = { _, _, _ -> },
                onAddQueryParameter = {},
                onRemoveQueryParameter = {},
                onExecute = {},
                onSelectView = {},
            )
    }
}
