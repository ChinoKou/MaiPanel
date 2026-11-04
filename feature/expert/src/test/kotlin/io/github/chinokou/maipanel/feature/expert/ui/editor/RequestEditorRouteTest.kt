package io.github.chinokou.maipanel.feature.expert.ui.editor

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.expert.RequestPrefill
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.domain.catalogEntries
import io.github.chinokou.maipanel.feature.expert.ui.ExpertTestTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertNotNull

/**
 * 请求编辑器 Route 的响应清理接线（docs/ARCHITECTURE.md §11.1）。
 *
 * 打开另一个端点前清空当前响应；配置变化导致的组合重建不清空响应（ViewModel 在重建后继续存活）。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
class RequestEditorRouteTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var environment: TestSessionEnvironment

    private lateinit var viewModel: RequestEditorViewModel

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        environment.routeHandshake()
        runBlocking {
            environment.seedProfile()
            environment.controller.connect()
        }
        viewModel =
            RequestEditorViewModel(
                repository = ExpertRepository(environment.controller),
                dispatchers = FakeAppDispatchers(io = Dispatchers.Unconfined, default = Dispatchers.Unconfined),
            )
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun openingAnotherEndpointClearsTheCurrentResponse() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(body = "[]") }
        var opened: EndpointCatalogEntry? = null
        render(prefill = NEWS_PREFILL, onOpenEndpoint = { entry -> opened = entry })
        awaitInitialized()
        viewModel.execute(body = "")
        awaitResponse()
        assertNotNull(viewModel.state.value.response)

        val entry: EndpointCatalogEntry = catalogEntries().first { candidate -> candidate.title == AUTH_ENDPOINT_TITLE }
        composeRule.onNodeWithTag(ExpertTestTags.CATALOG_SEARCH).performTextInput("auth/check")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ExpertTestTags.catalogRow(entry)).performClick()
        composeRule.waitForIdle()

        assertEquals(entry, opened)
        assertNull(viewModel.state.value.response)
        assertNull(viewModel.state.value.selectedView)
    }

    @Test
    fun compositionRebuildKeepsTheResponse() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(body = "[]") }
        var visible: Boolean by mutableStateOf(true)
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                        if (visible) {
                            RequestEditorRoute(
                                prefill = NEWS_PREFILL,
                                onOpenEndpoint = {},
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }
        awaitInitialized()
        viewModel.execute(body = "")
        awaitResponse()
        assertNotNull(viewModel.state.value.response)

        // 配置变化会销毁并重建组合，ViewModel 由导航条目持有而继续存活。
        visible = false
        composeRule.waitForIdle()
        visible = true
        composeRule.waitForIdle()

        assertNotNull(viewModel.state.value.response)
    }

    /** 等待预填完成。 */
    private fun awaitInitialized() {
        composeRule.waitUntil(timeoutMillis = STATE_TIMEOUT_MILLIS) { viewModel.state.value.initialized }
    }

    /** 等待响应进入 UiState；不依赖组合空闲与网络回调的先后顺序。 */
    private fun awaitResponse() {
        composeRule.waitUntil(timeoutMillis = RESPONSE_TIMEOUT_MILLIS) {
            viewModel.state.value.response != null || viewModel.state.value.error != null
        }
    }

    private fun render(
        prefill: RequestPrefill,
        onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
    ) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                ProvideSecureWindow {
                    CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
                        RequestEditorRoute(
                            prefill = prefill,
                            onOpenEndpoint = onOpenEndpoint,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        private val NEWS_PREFILL: RequestPrefill = RequestPrefill(method = "GET", pathTemplate = "/api/webui/news")
        private const val AUTH_ENDPOINT_TITLE: String = "GET /api/webui/auth/check"
        private const val STATE_TIMEOUT_MILLIS: Long = 5_000L
        private const val RESPONSE_TIMEOUT_MILLIS: Long = 5_000L
    }
}
