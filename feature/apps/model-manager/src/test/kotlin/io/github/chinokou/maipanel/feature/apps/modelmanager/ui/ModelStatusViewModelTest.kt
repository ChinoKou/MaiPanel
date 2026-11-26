package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelStatusRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 任务用量与向量构建进度的只读读取（docs/ARCHITECTURE.md §7.1）。 */
class ModelStatusViewModelTest {
    @Test
    fun readsTaskUsageAndBothVectorProgresses() =
        statusTest { environment, viewModel ->
            environment.routeTaskUsage()
            environment.routeExpressionVectorProgress()
            environment.routeMemoryRuntimeConfig(body = Fixtures.read("memory", "graph/runtime-config"))

            val state: ModelStatusUiState = viewModel.load(taskNames = listOf("replyer"), includeEmbedding = true)

            val usage: TaskUsageUi = assertNotNull(state.usages["replyer"])
            assertTrue(usage.requestCount > 0)
            assertTrue(usage.models.isNotEmpty())
            val expression: VectorProgressUi = assertNotNull(state.expression)
            assertTrue(expression.percent in 0.0..100.0)
            assertNotNull(state.memory)
            assertFalse(state.expressionFailed)
            assertFalse(state.memoryFailed)
        }

    @Test
    fun failuresShowUnknown() =
        statusTest { environment, viewModel ->
            environment.server.on("GET", "/api/webui/statistics/task-usage") {
                FakeResponse(status = 500, body = """{"detail": "统计失败"}""")
            }
            environment.server.on("GET", "/api/webui/expression/vector-build-progress") {
                FakeResponse(status = 500, body = """{"detail": "读取失败"}""")
            }
            environment.routeMemoryRuntimeConfig(body = """{"success": false, "error": "组件失败"}""")

            val state: ModelStatusUiState = viewModel.load(taskNames = listOf("planner"), includeEmbedding = true)

            assertTrue("planner" !in state.usages, "读取失败不伪装成 0")
            assertTrue(state.expressionFailed)
            assertTrue(state.memoryFailed)
        }

    private fun statusTest(block: suspend (TestSessionEnvironment, ModelStatusViewModel) -> Unit) =
        runBlocking {
            val environment = TestSessionEnvironment()
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                block(environment, ModelStatusViewModel(ModelStatusRepository(environment.controller)))
            } finally {
                environment.close()
            }
        }
}
