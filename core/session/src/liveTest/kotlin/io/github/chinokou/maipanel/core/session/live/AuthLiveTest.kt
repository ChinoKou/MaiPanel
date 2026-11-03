package io.github.chinokou.maipanel.core.session.live

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.RecordingIssuedSecretSink
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.net.URI
import java.net.URISyntaxException
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * 连接真实 MaiBot 实例的只读实机测试（docs/ARCHITECTURE.md §13 第 3 条）。
 *
 * 环境变量 `MAIPANEL_LIVE_ENDPOINT`（形如 `https://192.0.2.10:8000`）与 `MAIPANEL_LIVE_TOKEN`；
 * 缺少时 Gradle 的 `liveTest` 任务在 `onlyIf` 中跳过。只执行不改变实例状态、也不让服务端调用外部
 * 服务的只读方法。不执行 `logout` 与 `verify`：前者改变客户端状态，后者受限流约束。
 *
 * `User-Agent` 固定为 `MaiPanel/liveTest`：这是实机诊断套件对 `ARCHITECTURE.md` §6.4 第 2 条
 * `MaiPanel/<应用版本>` 的唯一例外。liveTest 不读取应用版本，R9 也不允许在这里写版本号；
 * 服务端防爬只要求不含 crawler、spider、bot 等字样，这里的取值满足该要求。
 */
class AuthLiveTest {
    @Test
    fun handshakeReadOnlyMethodsSucceed() {
        val endpoint: ServerEndpoint = parseEndpoint(requireEnvironment(ENDPOINT_VARIABLE))
        val token: Secret = Secret.of(requireEnvironment(TOKEN_VARIABLE))
        val factory: BackendSessionFactory =
            BackendSessionFactory(
                logger = RecordingLogger(),
                clock = SystemClock,
                authEvents = AuthEvents(),
                userAgent = USER_AGENT,
                secretProvider = SecretProvider { token },
                issuedSecretSink = RecordingIssuedSecretSink(),
            )
        val session: BackendSession =
            factory.create(
                endpoint = endpoint,
                trustPolicy = TrustPolicy.System,
                cleartextAcknowledged = endpoint.scheme == Scheme.Http,
            )
        try {
            runBlocking {
                val api: AuthApi = session.api(AuthApi::class)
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
        } finally {
            session.close()
        }
    }

    private fun <T> assertSuccess(result: ApiResult<T>): T =
        when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> fail("请求失败：${result.error}")
        }

    private fun requireEnvironment(name: String): String {
        val value: String? = System.getenv(name)
        return if (value.isNullOrBlank()) fail("缺少环境变量 $name") else value
    }

    private fun parseEndpoint(text: String): ServerEndpoint {
        val uri: URI =
            try {
                URI(text.trim())
            } catch (error: URISyntaxException) {
                fail("$ENDPOINT_VARIABLE 不是合法的地址：$text", error)
            }
        val scheme: Scheme =
            when (uri.scheme?.lowercase()) {
                "http" -> Scheme.Http
                "https" -> Scheme.Https
                else -> fail("$ENDPOINT_VARIABLE 的协议必须是 http 或 https：$text")
            }
        val host: String = uri.host ?: fail("$ENDPOINT_VARIABLE 缺少主机：$text")
        val port: Int =
            when {
                uri.port > 0 -> uri.port
                scheme == Scheme.Http -> HTTP_DEFAULT_PORT
                else -> HTTPS_DEFAULT_PORT
            }
        val basePath: String = uri.rawPath.orEmpty().trimEnd('/')
        return ServerEndpoint(scheme = scheme, host = host, port = port, basePath = basePath)
    }

    private companion object {
        private const val ENDPOINT_VARIABLE: String = "MAIPANEL_LIVE_ENDPOINT"
        private const val TOKEN_VARIABLE: String = "MAIPANEL_LIVE_TOKEN"
        private const val USER_AGENT: String = "MaiPanel/liveTest"
        private const val HTTP_DEFAULT_PORT: Int = 80
        private const val HTTPS_DEFAULT_PORT: Int = 443
    }
}
