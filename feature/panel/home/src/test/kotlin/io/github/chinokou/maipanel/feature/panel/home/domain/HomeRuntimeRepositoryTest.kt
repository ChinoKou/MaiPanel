package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.config.FeatureSwitchState
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.ContentState
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 运行信息与功能状态仓库的读取、失败分支与读取间隔。 */
class HomeRuntimeRepositoryTest {
    @Test
    fun refreshReadsStatusAndFeatureSwitches() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/status") {
                    FakeResponse(body = Fixtures.read("system", "system-status"))
                }
                environment.routeBotConfig()
                environment.routeModelConfig()
                val repository = newRepository(environment)

                val state: ContentState<HomeRuntime> = repository.refresh()

                val runtime: HomeRuntime = requireContent(state)
                assertEquals("1.2.4", runtime.status.version)
                assertEquals(FeatureSwitchState.Unknown, runtime.memoryEnabled, "fixture 没有记忆开关")
                assertEquals(FeatureSwitchState.Disabled, runtime.vlmEnabled, "fixture 没有 VLM 任务")
                val paths: List<String> = environment.server.requests().map { request -> request.url.encodedPath }
                assertTrue("/api/webui/config/bot" in paths)
                assertTrue("/api/webui/config/model" in paths)
                assertTrue("/api/webui/system/status" in paths)
            } finally {
                environment.close()
            }
        }

    @Test
    fun refreshWithinTheIntervalReusesTheResult() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/status") {
                    FakeResponse(body = Fixtures.read("system", "system-status"))
                }
                environment.routeBotConfig()
                environment.routeModelConfig()
                val repository = newRepository(environment)

                repository.refresh()
                repository.refresh()

                val statusRequests: Int =
                    environment.server.requests().count { request ->
                        request.url.encodedPath == "/api/webui/system/status"
                    }
                assertEquals(1, statusRequests, "读取间隔内不重复请求")
            } finally {
                environment.close()
            }
        }

    @Test
    fun featureSwitchReadFailureStaysUnknown() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/status") {
                    FakeResponse(body = Fixtures.read("system", "system-status"))
                }
                environment.server.on("GET", "/api/webui/config/bot") {
                    FakeResponse(status = 500, body = """{"detail": "读取配置文件失败: 文件不存在"}""")
                }
                environment.server.on("GET", "/api/webui/config/model") {
                    FakeResponse(status = 404, body = """{"detail": "配置文件不存在"}""")
                }
                val repository = newRepository(environment)

                val runtime: HomeRuntime = requireContent(repository.refresh())

                assertEquals(FeatureSwitchState.Unknown, runtime.memoryEnabled)
                assertEquals(FeatureSwitchState.Unknown, runtime.vlmEnabled)
            } finally {
                environment.close()
            }
        }

    @Test
    fun statusFailureIsReported() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/status") {
                    FakeResponse(status = 500, body = """{"detail": "获取系统状态失败"}""")
                }
                environment.routeBotConfig()
                environment.routeModelConfig()
                val repository = newRepository(environment)

                val state: ContentState<HomeRuntime> = repository.refresh()

                assertTrue(state is ContentState.Failed, "状态失败应进入失败状态：$state")
            } finally {
                environment.close()
            }
        }

    @Test
    fun refreshReplaysCapturedRealSystemStatus() =
        runTest {
            val environment = connectedEnvironment()
            try {
                environment.server.on("GET", "/api/webui/system/status") {
                    FakeResponse(body = Fixtures.read("system", "system-status-real"))
                }
                environment.routeBotConfig()
                environment.routeModelConfig()
                val repository = newRepository(environment)

                val runtime: HomeRuntime = requireContent(repository.refresh())
                assertTrue(runtime.status.running, "真实状态样本 running 应为 true")
                assertTrue(runtime.status.version.isNotBlank(), "真实状态样本 version 不能为空")
            } finally {
                environment.close()
            }
        }

    private suspend fun connectedEnvironment(): TestSessionEnvironment {
        val environment = TestSessionEnvironment()
        environment.routeHandshake()
        environment.seedProfile(accessToken = Secret.of("token-1"))
        environment.controller.connect()
        return environment
    }

    private fun newRepository(environment: TestSessionEnvironment): HomeRuntimeRepository =
        HomeRuntimeRepository(
            sessionController = environment.controller,
            clock = FakeMonotonicClock(Duration.ZERO),
        )

    private fun requireContent(state: ContentState<HomeRuntime>): HomeRuntime =
        when (state) {
            is ContentState.Content -> state.value
            is ContentState.Failed -> error("读取应成功：${state.error}")
            ContentState.Loading, ContentState.Empty -> error("读取应完成：$state")
        }
}
