package io.github.chinokou.maipanel.shell

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.expert.RequestEditor
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertIs

/**
 * 全局搜索的端点候选（docs/ARCHITECTURE.md §7.4 第 2、4 条、§10.2）。
 *
 * 搜索能搜到端点的方法与路径，选中后打开预填的请求编辑器；Websocket 端点不进入候选。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class RawDataEntryTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun endpointCandidateOpensPrefilledEditor() {
        var selected: Destination? = null
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                GlobalSearchOverlay(
                    modules = testModules,
                    dispatchers = FakeAppDispatchers(io = Dispatchers.Unconfined, default = Dispatchers.Unconfined),
                    onDismiss = {},
                    onSelect = { destination -> selected = destination },
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("auth/check")
        composeRule.waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(ENDPOINT_TITLE).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(ENDPOINT_TITLE).performClick()

        val editor: RequestEditor = assertIs<RequestEditor>(selected)
        assertEquals("GET", editor.prefill?.method)
        assertEquals("/api/webui/auth/check", editor.prefill?.pathTemplate)
    }

    @Test
    fun endpointCandidatesExcludeWebsocketAndAreSearchable() {
        val candidates: List<GlobalSearchCandidate> = endpointSearchCandidates()

        assertTrue(candidates.isNotEmpty())
        assertFalse(candidates.any { candidate -> candidate.title.startsWith("WEBSOCKET ") })
        assertTrue(candidates.any { candidate -> candidate.title == ENDPOINT_TITLE })
        assertEquals(
            listOf(ENDPOINT_TITLE),
            filterSearchCandidates(candidates = candidates, query = "auth/check").map { candidate -> candidate.title },
        )
    }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 10_000L
        private const val ENDPOINT_TITLE: String = "GET /api/webui/auth/check"
    }
}
