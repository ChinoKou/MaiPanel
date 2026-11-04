package io.github.chinokou.maipanel.feature.expert.ui.editor

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.navigation.expert.RequestPrefill
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.domain.RequestConfirmation
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 请求编辑器的 ViewModel（docs/ARCHITECTURE.md §7.4、§11.1）。
 *
 * 预填写入编辑器；三类方法的确认形式；请求内容与响应解析进入 UiState。视图测试使用真实服务器与真实
 * IO 调度器，等待响应的轮询有上限。
 */
class RequestEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var environment: TestSessionEnvironment

    @Before
    fun setUp() {
        environment = TestSessionEnvironment()
        environment.routeHandshake()
        runBlocking {
            environment.seedProfile()
            environment.controller.connect()
        }
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun prefillFillsMethodPathParametersAndQuery() {
        val viewModel: RequestEditorViewModel =
            newViewModel()
        viewModel.initialize(
            RequestPrefill(
                method = "PUT",
                pathTemplate = "/api/webui/config/bot/section/{section_name}",
                pathParams = mapOf("section_name" to "main"),
                query = listOf("force" to "1"),
                body = """{"a": 1}""",
            ),
        )

        val state: RequestEditorUiState = viewModel.state.value
        assertEquals("PUT", state.method)
        assertEquals("/api/webui/config/bot/section/{section_name}", state.pathTemplate)
        assertEquals(listOf(PathParameterUi(name = "section_name", wildcard = false, value = "main")), state.pathParameters)
        assertEquals(listOf(QueryParameterUi(name = "force", value = "1")), state.queryParameters)
        assertEquals("""{"a": 1}""", state.initialBody)
        assertTrue(state.bodyEnabled)
        assertEquals("/api/webui/config/bot/section/main", viewModel.resolvedPath().display)
    }

    @Test
    fun getRequestIsSentAndJsonParsedIntoState() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(body = """{"service": "MaiBot WebUI"}""") }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(RequestPrefill(method = "GET", pathTemplate = "/api/webui/news"))

        viewModel.execute(body = "")
        val state: RequestEditorUiState = awaitResponse(viewModel)

        val recorded = environment.requests().last { request -> request.method == "GET" && request.url.encodedPath == "/api/webui/news" }
        assertEquals("GET", recorded.method)
        assertEquals("/api/webui/news", recorded.url.encodedPath)
        val response = assertNotNull(state.response)
        assertEquals(200, response.status)
        assertNotNull(response.jsonRoot)
        assertNull(response.jsonError)
        assertEquals(ResponseView.Json, state.selectedView)
    }

    @Test
    fun putRequestCarriesBodyAndQuery() {
        environment.server.on("PUT", "/api/webui/config/bot/section/main") { FakeResponse(body = """{"ok": true}""") }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(
            RequestPrefill(
                method = "PUT",
                pathTemplate = "/api/webui/config/bot/section/{section_name}",
                pathParams = mapOf("section_name" to "main"),
                query = listOf("force" to "1"),
            ),
        )

        viewModel.execute(body = """{"a": 1}""")
        awaitResponse(viewModel)

        val recorded = environment.requests().last { request -> request.method == "PUT" }
        assertEquals("PUT", recorded.method)
        assertEquals("1", recorded.url.queryParameter("force"))
        assertEquals("""{"a": 1}""", recorded.body?.utf8())
        assertEquals("application/json", recorded.headers["Content-Type"])
    }

    @Test
    fun confirmationDependsOnMethod() {
        val getViewModel: RequestEditorViewModel = newViewModel()
        getViewModel.initialize(RequestPrefill(method = "GET", pathTemplate = "/api/webui/health"))
        assertEquals(RequestConfirmation.None, getViewModel.executionPlan().confirmation)

        val putViewModel: RequestEditorViewModel = newViewModel()
        putViewModel.initialize(RequestPrefill(method = "POST", pathTemplate = "/api/webui/auth/verify"))
        assertEquals(RequestConfirmation.Irreversible, putViewModel.executionPlan().confirmation)

        val deleteViewModel: RequestEditorViewModel = newViewModel()
        deleteViewModel.initialize(
            RequestPrefill(
                method = "DELETE",
                pathTemplate = "/api/webui/config/bot/section/{section_name}",
                pathParams = mapOf("section_name" to "main"),
            ),
        )
        val plan = deleteViewModel.executionPlan()
        assertEquals(RequestConfirmation.Destructive, plan.confirmation)
        assertEquals("/api/webui/config/bot/section/main", plan.confirmText)
    }

    @Test
    fun networkFailureIsKeptAsError() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(dropConnection = true) }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(RequestPrefill(method = "GET", pathTemplate = "/api/webui/news"))

        viewModel.execute(body = "")
        val state: RequestEditorUiState = awaitResponse(viewModel)

        assertIs<ApiError.Network>(state.error)
        assertNull(state.response)
    }

    @Test
    fun invalidJsonKeepsTextWithErrorOffset() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(body = """{"a": }""") }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(RequestPrefill(method = "GET", pathTemplate = "/api/webui/news"))

        viewModel.execute(body = "")
        val state: RequestEditorUiState = awaitResponse(viewModel)

        val response = assertNotNull(state.response)
        assertNull(response.jsonRoot)
        assertNotNull(response.jsonError)
        assertEquals(ResponseView.Text, state.selectedView)
    }

    @Test
    fun parameterUpdatesDriveTheExecutedRequest() {
        environment.server.on("PUT", "/api/webui/config/bot/section/main") { FakeResponse(body = "{}") }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(
            RequestPrefill(
                method = "PUT",
                pathTemplate = "/api/webui/config/bot/section/{section_name}",
            ),
        )

        viewModel.updatePathParameter(name = "section_name", value = "main")
        assertEquals(
            "main",
            viewModel.state.value.pathParameters
                .single()
                .value,
        )
        assertEquals("/api/webui/config/bot/section/main", viewModel.resolvedPath().display)

        viewModel.addQueryParameter()
        viewModel.updateQueryParameter(index = 0, name = "force", value = "1")
        viewModel.addQueryParameter()
        viewModel.updateQueryParameter(index = 1, name = "dry_run", value = "true")
        viewModel.removeQueryParameter(index = 1)
        assertEquals(listOf(QueryParameterUi(name = "force", value = "1")), viewModel.state.value.queryParameters)

        viewModel.execute(body = """{"a": 1}""")
        awaitResponse(viewModel)

        val recorded = environment.requests().last { request -> request.method == "PUT" }
        assertEquals("/api/webui/config/bot/section/main", recorded.url.encodedPath)
        assertEquals("1", recorded.url.queryParameter("force"))
        assertNull(recorded.url.queryParameter("dry_run"))
    }

    @Test
    fun leavingTheEditorClearsTheResponse() {
        environment.server.on("GET", "/api/webui/news") { FakeResponse(body = "[]") }
        val viewModel: RequestEditorViewModel = newViewModel()
        viewModel.initialize(RequestPrefill(method = "GET", pathTemplate = "/api/webui/news"))
        viewModel.execute(body = "")
        assertNotNull(awaitResponse(viewModel).response)

        viewModel.clearResponse()

        assertNull(viewModel.state.value.response)
        assertNull(viewModel.state.value.selectedView)
        assertEquals("GET", viewModel.state.value.method)
    }

    private fun newViewModel(): RequestEditorViewModel = RequestEditorViewModel(ExpertRepository(environment.controller), testDispatchers)

    private val testDispatchers: AppDispatchers =
        FakeAppDispatchers(io = mainDispatcherRule.testDispatcher, default = mainDispatcherRule.testDispatcher)

    private fun awaitResponse(viewModel: RequestEditorViewModel): RequestEditorUiState =
        runBlocking {
            withTimeout(WAIT_TIMEOUT_MILLIS) {
                while (viewModel.state.value.response == null && viewModel.state.value.error == null) {
                    delay(POLL_INTERVAL_MILLIS)
                }
            }
            viewModel.state.value
        }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 10_000L
        private const val POLL_INTERVAL_MILLIS: Long = 10L
    }
}
