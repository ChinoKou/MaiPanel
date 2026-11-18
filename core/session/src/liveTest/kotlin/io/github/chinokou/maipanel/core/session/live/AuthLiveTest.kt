package io.github.chinokou.maipanel.core.session.live

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.liveinstance.openLiveMaiBot
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * 连接真实 MaiBot 实例的只读实机测试（docs/ARCHITECTURE.md §13 第 3 条）。
 *
 * 实例由 `startLiveInstance` 启动；实例目录与凭证由 `LiveMaiBot` 统一读取，端点、会话与凭证装配
 * 都不在测试里重复。`local.properties` 缺少实例键时 Gradle 的 `liveTest` 任务在 `onlyIf` 中跳过。
 * 只执行不改变实例状态、也不让服务端调用外部服务的只读方法。不执行 `logout` 与 `verify`：前者改变
 * 客户端状态，后者受限流约束。
 */
class AuthLiveTest {
    @Test
    fun handshakeReadOnlyMethodsSucceed() {
        openLiveMaiBot().use { bot ->
            runBlocking {
                val api: AuthApi = bot.api(AuthApi::class)
                assertSuccess(api.health())
                val serverVersion: CoreVersion? =
                    assertSuccess(api.versionCompatibility(WEBUI_VERSION_QUERY)).coreVersion()
                assertEquals(
                    CoreCompatibility.LIVE_TEST_TARGET,
                    serverVersion,
                    "实例版本与 LIVE_TEST_TARGET 不一致：服务端 ${serverVersion ?: "无法解析"}，" +
                        "目标 ${CoreCompatibility.LIVE_TEST_TARGET}",
                )
                assertSuccess(api.authCheck())
                assertSuccess(api.setupStatus())
            }
        }
    }

    private fun <T> assertSuccess(result: ApiResult<T>): T =
        when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> fail("请求失败：${result.error}")
        }
}
