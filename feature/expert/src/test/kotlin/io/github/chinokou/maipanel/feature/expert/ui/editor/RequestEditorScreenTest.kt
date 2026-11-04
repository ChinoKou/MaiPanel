package io.github.chinokou.maipanel.feature.expert.ui.editor

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.expert.ui.ExpertTestTags
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseBodyUi
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView
import io.github.chinokou.maipanel.feature.expert.ui.response.responseBodyUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * 请求编辑器页（docs/ARCHITECTURE.md §7.4 第 2 条、§9.2 第 2 条、§11.9）。
 *
 * 编辑器的路径参数、查询参数、请求体与发送；响应摘要、截断提示、视图切换与复制；复制一律经敏感剪贴板。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
class RequestEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val executedBodies: MutableList<String> = mutableListOf()

    @Test
    fun copyingFromJsonTreeMarksClipboardSensitive() {
        render(initial = jsonState())
        composeRule.onNodeWithText("{ 3 项 }").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("复制路径 $.token").performClick()
        composeRule.waitForIdle()

        val sensitive: Boolean? =
            clipboard()
                .primaryClip
                ?.description
                ?.extras
                ?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)
        assertTrue("剪贴板内容没有标记为敏感", sensitive == true)
    }

    @Test
    fun responseSummaryTruncationAndViewsAreExposed() {
        render(initial = jsonState(truncated = true))
        composeRule.onNodeWithTag(ExpertTestTags.RESPONSE_SUMMARY).assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.RESPONSE_TRUNCATED).assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.RESPONSE_COPY_TRUNCATED).assertDoesNotExist()

        composeRule.onNodeWithTag(ExpertTestTags.viewToggle(ResponseView.Hex)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("00000000", substring = true).assertExists()

        composeRule.onNodeWithTag(ExpertTestTags.COPY_HEADERS).performClick()
        composeRule.waitForIdle()
        assertEquals("Content-Type: application/json", clipboard().primaryClip?.getItemAt(0)?.text)
    }

    @Test
    fun largeBodiesShowTheCopyLimitNotice() {
        render(initial = jsonState(body = "a".repeat(COPY_LIMIT_PROBE_CHARS)))
        composeRule.onNodeWithTag(ExpertTestTags.RESPONSE_COPY_TRUNCATED).assertIsDisplayed()
    }

    @Test
    fun editorPanesExposePathQueryBodyAndSend() {
        render(
            initial =
                RequestEditorUiState(
                    initialized = true,
                    method = "PUT",
                    pathTemplate = "/api/webui/config/bot/section/{section_name}",
                    pathParameters = listOf(PathParameterUi(name = "section_name", wildcard = false, value = "main")),
                    queryParameters = listOf(QueryParameterUi(name = "force", value = "1")),
                    initialBody = """{"a": 1}""",
                    bodyEnabled = true,
                ),
        )

        composeRule.onNodeWithTag(ExpertTestTags.pathParameter("section_name")).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.queryName(0)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.queryValue(0)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.ADD_QUERY).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ExpertTestTags.queryName(1)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.queryName(1)).performTextInput("dry_run")
        composeRule.onNodeWithTag(ExpertTestTags.removeQuery(1)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ExpertTestTags.queryName(1)).assertDoesNotExist()

        composeRule.onNodeWithTag(ExpertTestTags.EDITOR_BODY).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ExpertTestTags.EDITOR_SEND).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("执行").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("""{"a": 1}"""), executedBodies)
    }

    private fun render(initial: RequestEditorUiState) {
        composeRule.setContent {
            var state: RequestEditorUiState by remember(initial) { mutableStateOf(initial) }
            MaiTheme(darkTheme = false, dynamicColor = false) {
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            RequestEditorScreen(
                                state = state,
                                onOpenEndpoint = {},
                                callbacks =
                                    RequestEditorCallbacks(
                                        onPathParameterChange = { name, value ->
                                            state =
                                                state.copy(
                                                    pathParameters =
                                                        state.pathParameters.map { parameter ->
                                                            if (parameter.name == name) parameter.copy(value = value) else parameter
                                                        },
                                                )
                                        },
                                        onQueryParameterChange = { index, name, value ->
                                            state =
                                                state.copy(
                                                    queryParameters =
                                                        state.queryParameters.mapIndexed { itemIndex, parameter ->
                                                            if (itemIndex ==
                                                                index
                                                            ) {
                                                                parameter.copy(name = name, value = value)
                                                            } else {
                                                                parameter
                                                            }
                                                        },
                                                )
                                        },
                                        onAddQueryParameter = {
                                            state =
                                                state.copy(
                                                    queryParameters = state.queryParameters + QueryParameterUi(name = "", value = ""),
                                                )
                                        },
                                        onRemoveQueryParameter = { index ->
                                            state =
                                                state.copy(
                                                    queryParameters =
                                                        state.queryParameters.filterIndexed { itemIndex, _ -> itemIndex != index },
                                                )
                                        },
                                        onExecute = { body -> executedBodies += body },
                                        onSelectView = { view -> state = state.copy(selectedView = view) },
                                    ),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun jsonState(
        truncated: Boolean = false,
        body: String = """{"status": "ok", "uptime": 42, "token": "masked-value"}""",
    ): RequestEditorUiState {
        val response: ResponseBodyUi =
            responseBodyUi(
                RawResponse(
                    status = 200,
                    headers = listOf("Content-Type" to "application/json"),
                    contentType = "application/json",
                    body = body.encodeToByteArray(),
                    truncated = truncated,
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

    private fun clipboard(): ClipboardManager =
        ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)

    private companion object {
        private const val COPY_LIMIT_PROBE_CHARS: Int = 70_000
    }
}
