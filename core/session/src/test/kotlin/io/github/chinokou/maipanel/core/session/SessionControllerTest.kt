package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeLocalNetworkGate
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.FakeTokenVault
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** [SessionController] 的握手、登录、登出与实例切换（docs/ARCHITECTURE.md §6.2、§6.3）。 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
class SessionControllerTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var profileStore: InMemoryProfileStore
    private lateinit var tokenVault: FakeTokenVault
    private lateinit var localNetworkGate: FakeLocalNetworkGate
    private lateinit var logger: RecordingLogger
    private lateinit var clock: FakeClock
    private lateinit var authEvents: AuthEvents
    private lateinit var credentialCache: SessionCredentialCache
    private lateinit var sessionFactory: BackendSessionFactory
    private val controllers: MutableList<SessionController> = mutableListOf()

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        profileStore = InMemoryProfileStore()
        tokenVault = FakeTokenVault()
        localNetworkGate = FakeLocalNetworkGate()
        logger = RecordingLogger()
        clock = FakeClock(NOW)
        authEvents = AuthEvents()
        credentialCache = SessionCredentialCache()
        sessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = clock,
                authEvents = authEvents,
                userAgent = USER_AGENT,
                secretProvider = credentialCache,
            )
    }

    @After
    fun tearDown() {
        controllers.forEach { controller -> controller.close() }
        server.close()
    }

    @Test
    fun noProfile() =
        runTest {
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.NoProfile, controller.state.value, "没有实例档案时应发布 NoProfile")
            assertNull(controller.activeSession.value, "没有实例档案时不应有会话")
            assertTrue(server.requests().isEmpty(), "没有实例档案时不应发出请求")
        }

    @Test
    fun ready() =
        runTest {
            routeHandshake()
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                controller.state.value,
                "握手全部成功且版本在支持范围内时应就绪",
            )
            assertNotNull(controller.activeSession.value, "Ready 状态必须有活动会话")
        }

    @Test
    fun unverifiedVersion() =
        runTest {
            routeHealth()
            routeVersion(version = "${CoreCompatibility.MAX_SUPPORTED}.1")
            routeAuthCheck()
            routeSetupStatus()
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Unverified),
                controller.state.value,
                "主程序版本高于已验证上限时应就绪并标记未经验证",
            )
        }

    @Test
    fun localPermissionRequired() =
        runTest {
            seedProfile()
            localNetworkGate.access = LocalNetworkAccess.PermissionRequired
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(
                SessionState.LocalNetworkPermissionRequired,
                controller.state.value,
                "本地网络未授权时应发布对应状态",
            )
            assertNull(controller.activeSession.value, "本地网络未授权时不应有会话")
            assertTrue(server.requests().isEmpty(), "本地网络未授权时不应发出请求")
        }

    @Test
    fun unreachable() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.Unreachable, controller.state.value, "网络失败时应发布 Unreachable")
            assertNull(controller.activeSession.value, "Unreachable 状态不应有会话")
        }

    @Test
    fun notMaiBot() =
        runTest {
            routeHealth(body = Fixtures.read("auth", "health-other-service"))
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.NotMaiBot, controller.state.value, "服务身份不符时应发布 NotMaiBot")
            assertNull(controller.activeSession.value, "NotMaiBot 状态不应有会话")
        }

    @Test
    fun incompatible() =
        runTest {
            val tooOld: String = "0.${CoreCompatibility.MIN_SUPPORTED}"
            routeHealth()
            routeVersion(version = tooOld)
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            val state: SessionState.Incompatible = assertIs<SessionState.Incompatible>(controller.state.value)
            assertEquals(CoreVersion.parse(tooOld), state.serverVersion, "应携带服务端版本")
            assertEquals(CoreCompatibility.MIN_SUPPORTED, state.minSupported, "应携带支持下限")
            assertEquals(CoreCompatibility.MAX_SUPPORTED, state.maxSupported, "应携带支持上限")
            assertNull(controller.activeSession.value, "Incompatible 状态不应有会话")
        }

    @Test
    fun needsLoginWithoutCredential() =
        runTest {
            routeHandshakeWithAnonymousAuth()
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.NeedsLogin(), controller.state.value, "没有凭证时应发布 NeedsLogin")
        }

    @Test
    fun setupRequired() =
        runTest {
            routeHealth()
            routeVersion()
            routeAuthCheck()
            routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.SetupRequired, controller.state.value, "首次配置未完成时应发布 SetupRequired")
        }

    @Test
    fun needsLoginKeepsSession() =
        runTest {
            routeHandshakeWithAnonymousAuth()
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.NeedsLogin(), controller.state.value, "没有凭证时应发布 NeedsLogin")
            assertNotNull(controller.activeSession.value, "NeedsLogin 状态必须有活动会话供登录页使用")
        }

    @Test
    fun setupRequiredKeepsSession() =
        runTest {
            routeHealth()
            routeVersion()
            routeAuthCheck()
            routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()

            assertEquals(SessionState.SetupRequired, controller.state.value, "首次配置未完成时应发布 SetupRequired")
            assertNotNull(controller.activeSession.value, "SetupRequired 状态必须有活动会话供配置向导使用")
        }

    @Test
    fun loginSuccess() =
        runTest {
            routeHealth()
            routeVersion()
            routeAuthCheckSequence(
                bodies =
                    listOf(
                        Fixtures.read("auth", "auth-check-anonymous"),
                        Fixtures.read("auth", "auth-check-authenticated"),
                    ),
            )
            routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
            routeVerify(body = Fixtures.read("auth", "auth-verify-success"))
            val profile: BackendProfile = seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.NeedsLogin(), controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = controller.login(Secret.of(TOKEN))

            assertIs<ApiResult.Success<Unit>>(result)
            assertEquals(mapOf(profile.credential to Secret.of(TOKEN)), tokenVault.entries(), "登录成功后凭证应写入 vault")
            assertTrue(
                controller.state.value is SessionState.SetupRequired || controller.state.value is SessionState.Ready,
                "登录成功并重新握手后应发布 SetupRequired 或 Ready",
            )
        }

    @Test
    fun loginInvalid() =
        runTest {
            routeHandshakeWithAnonymousAuth()
            routeVerify(body = Fixtures.read("auth", "auth-verify-invalid"))
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.NeedsLogin(), controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = controller.login(Secret.of(TOKEN))

            val failure: ApiResult.Failure = assertIs<ApiResult.Failure>(result)
            val business: ApiError.Business = assertIs<ApiError.Business>(failure.error)
            assertEquals("Token 无效或已过期", business.message, "失败消息应来自响应")
            assertEquals(
                SessionState.NeedsLogin(message = "Token 无效或已过期"),
                controller.state.value,
                "凭证无效时应发布带说明的 NeedsLogin",
            )
            assertNotNull(controller.activeSession.value, "凭证无效时仍要保留会话供再次登录")
            assertTrue(tokenVault.entries().isEmpty(), "凭证无效时不应写入 vault")
        }

    @Test
    fun loginRateLimited() =
        runTest {
            routeHandshakeWithAnonymousAuth()
            server.on("POST", "/api/webui/auth/verify") {
                FakeResponse(status = 429, headers = listOf("Retry-After" to "30"), body = """{"detail": "登录尝试过多"}""")
            }
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.NeedsLogin(), controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = controller.login(Secret.of(TOKEN))

            val failure: ApiResult.Failure = assertIs<ApiResult.Failure>(result)
            assertEquals(Duration.ofSeconds(30), assertIs<ApiError.RateLimited>(failure.error).retryAfter, "应携带 Retry-After")
            assertEquals(
                SessionState.NeedsLogin(retryAfter = Duration.ofSeconds(30)),
                controller.state.value,
                "被限流时应发布带等待时间的 NeedsLogin",
            )
            assertTrue(tokenVault.entries().isEmpty(), "被限流时不应写入 vault")
        }

    @Test
    fun loginRequiresSession() =
        runTest {
            server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.Unreachable, controller.state.value, "前置状态应为 Unreachable")
            assertNull(controller.activeSession.value, "Unreachable 状态不应有会话")

            assertFailsWith<IllegalStateException> {
                controller.login(Secret.of(TOKEN))
            }
        }

    @Test
    fun logoutClears() =
        runTest {
            routeHandshake()
            routeLogout()
            val profile: BackendProfile = seedProfile()
            tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), controller.state.value, "前置状态应为 Ready")

            controller.logout()

            assertTrue(tokenVault.entries().isEmpty(), "登出后 vault 不应有条目")
            assertEquals(SessionState.NeedsLogin(), controller.state.value, "登出后应发布 NeedsLogin")
            assertNotNull(controller.activeSession.value, "登出后应保留会话供登录页使用")
            assertTrue(
                server.requests().any { request ->
                    request.method == "POST" && request.url.encodedPath == "/api/webui/auth/logout"
                },
                "服务端应收到 auth/logout",
            )
        }

    @Test
    fun logoutClearsCredentialCache() =
        runTest {
            routeHandshake()
            routeLogout()
            val profile: BackendProfile = seedProfile()
            tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(Secret.of(TOKEN), credentialCache.currentSecret(), "握手后缓存应有凭证")

            controller.logout()

            assertNull(credentialCache.currentSecret(), "登出后缓存应为空")
        }

    @Test
    fun logoutPublishesNeedsLoginWhenVaultDeleteFails() =
        runTest {
            routeHandshake()
            routeLogout()
            val profile: BackendProfile = seedProfile()
            tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val controller: SessionController = newController()
            controller.connect()
            tokenVault.deleteFailure = IOException("vault 无法写入")

            controller.logout()

            assertEquals(SessionState.NeedsLogin(), controller.state.value, "凭证删除失败不应中止状态转移")
            assertNotNull(controller.activeSession.value, "登出后应保留会话")
            assertNull(credentialCache.currentSecret(), "登出后缓存应为空")
            assertTrue(
                logger.entries.any { entry ->
                    entry.level == RecordingLogger.Level.Error && entry.message == "删除本地凭证失败"
                },
                "凭证删除失败应记一条错误日志",
            )
        }

    @Test
    fun closeIsIdempotentAndClearsCache() =
        runTest {
            routeHandshakeWithAnonymousAuth()
            val profile: BackendProfile = seedProfile()
            tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(Secret.of(TOKEN), credentialCache.currentSecret(), "握手后缓存应有凭证")

            controller.close()
            controller.close()

            assertNull(credentialCache.currentSecret(), "关闭后缓存应为空")
            assertNull(controller.activeSession.value, "关闭后不应有活动会话")
        }

    /**
     * 终止语义：握手已经进入网络请求之后调用 `close()`，推进调度后握手不得再发布会话或状态。
     *
     * 握手在 `Connecting` 状态暂停于 `health` 的网络调用，`close()` 置位终止标志；响应回来之后
     * 握手继续执行请求序列，但活动会话赋值与状态转移都被拒绝，`finally` 释放临时会话。
     */
    @Test
    fun closeDuringHandshakeDoesNotPublishSession() =
        runTest {
            routeHandshake()
            seedProfile()
            val controller: SessionController = newController()

            val handshake = launch { controller.connect() }
            testScheduler.runCurrent()
            controller.close()
            handshake.join()
            testScheduler.advanceUntilIdle()

            assertNull(controller.activeSession.value, "关闭后握手不应发布会话")
            assertTrue(controller.state.value !is SessionState.Ready, "关闭后握手不应发布 Ready")
        }

    @Test
    fun unauthorizedEventMovesToNeedsLogin() =
        runTest {
            routeHealth()
            routeVersion()
            routeAuthCheckSequence(
                bodies =
                    listOf(
                        Fixtures.read("auth", "auth-check-authenticated"),
                        null,
                    ),
            )
            routeSetupStatus()
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), controller.state.value, "前置状态应为 Ready")

            val session: BackendSession = controller.activeSession.value ?: error("就绪后应有活动会话")
            session.api(AuthApi::class).authCheck()
            testScheduler.advanceUntilIdle()

            assertEquals(SessionState.NeedsLogin(), controller.state.value, "401 应经 AuthEvents 进入 NeedsLogin")
            assertNotNull(controller.activeSession.value, "进入 NeedsLogin 后应保留会话")
        }

    @Test
    fun authCheckUnauthorizedDuringHandshake() =
        runTest {
            routeHealth()
            routeVersion()
            server.on("GET", "/api/webui/auth/check") {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            }
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()
            testScheduler.advanceUntilIdle()

            assertEquals(SessionState.NeedsLogin(), controller.state.value, "握手中 401 应发布 NeedsLogin")
            assertNotNull(controller.activeSession.value, "握手中 401 应保留会话")
        }

    @Test
    fun versionRateLimitedDuringHandshake() =
        runTest {
            routeHealth()
            server.on("GET", "/api/webui/version-compatibility") {
                FakeResponse(status = 429, headers = listOf("Retry-After" to "15"), body = """{"detail": "限流"}""")
            }
            seedProfile()
            val controller: SessionController = newController()

            controller.connect()
            testScheduler.advanceUntilIdle()

            assertEquals(
                SessionState.NeedsLogin(retryAfter = Duration.ofSeconds(15)),
                controller.state.value,
                "握手中 429 应发布带等待时间的 NeedsLogin",
            )
            assertNotNull(controller.activeSession.value, "握手中 429 应保留会话")
        }

    @Test
    fun localPermissionRevokedClosesSession() =
        runTest {
            routeHandshake()
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            val oldSession: BackendSession = controller.activeSession.value ?: error("就绪后应有活动会话")

            localNetworkGate.access = LocalNetworkAccess.PermissionRequired
            controller.retry()

            assertEquals(
                SessionState.LocalNetworkPermissionRequired,
                controller.state.value,
                "重试时本地网络未授权应发布对应状态",
            )
            assertNull(controller.activeSession.value, "本地网络未授权时不应保留旧会话")
            assertFailsWith<IllegalStateException> {
                oldSession.api(AuthApi::class)
            }
        }

    @Test
    fun selectProfileSwitches() =
        runTest {
            val otherServer: FakeMaiBotServer = FakeMaiBotServer()
            otherServer.start()
            try {
                routeHandshake()
                routeHandshake(target = otherServer)
                val first: BackendProfile = seedProfile(id = "first", target = server)
                val second: BackendProfile = seedProfile(id = "second", target = otherServer, current = false)
                val controller: SessionController = newController()
                controller.connect()
                val oldSession: BackendSession = controller.activeSession.value ?: error("就绪后应有活动会话")
                assertEquals(first.endpoint, oldSession.endpoint, "旧会话应指向第一个实例")

                controller.selectProfile(second.id)

                assertEquals(
                    second.endpoint,
                    controller.activeSession.value?.endpoint,
                    "切换后活动会话应指向新实例",
                )
                assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), controller.state.value, "切换后应重新握手就绪")
                val requestsBefore: Int = server.requests().size
                val reachedOldEndpoint: Boolean =
                    try {
                        oldSession.api(AuthApi::class).health()
                        true
                    } catch (_: IllegalStateException) {
                        false
                    }
                assertFalse(reachedOldEndpoint, "旧会话关闭后不应再发出请求")
                assertEquals(requestsBefore, server.requests().size, "旧地址不应再收到请求")
            } finally {
                otherServer.close()
            }
        }

    @Test
    fun selectProfileRejectsUnknownWithoutClosingSession() =
        runTest {
            routeHandshake()
            seedProfile()
            val controller: SessionController = newController()
            controller.connect()
            val session: BackendSession = controller.activeSession.value ?: error("就绪后应有活动会话")

            assertFailsWith<IllegalArgumentException> {
                controller.selectProfile(ProfileId("missing"))
            }

            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), controller.state.value, "非法 id 不应改变状态")
            assertSame(session, controller.activeSession.value, "非法 id 不应关闭当前会话")
        }

    @Test
    fun requestCarriesStoredSecret() =
        runTest {
            routeHandshake()
            val profile: BackendProfile = seedProfile()
            tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val controller: SessionController = newController()

            controller.connect()

            val healthRequest =
                server
                    .requests()
                    .firstOrNull { request -> request.url.encodedPath == "/api/webui/health" }
                    ?: error("服务端没有收到 health 请求")
            val cookie: String? = healthRequest.headers["Cookie"]
            assertTrue(cookie == "maibot_session=$TOKEN", "请求应带上 vault 中的凭证")
        }

    @Test
    fun readyRejectsBelowMinimum() {
        assertFailsWith<IllegalStateException> {
            SessionState.Ready(compatibility = CoreSupport.BelowMinimum)
        }
    }

    private fun TestScope.newController(): SessionController {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller: SessionController =
            SessionController(
                profileStore = profileStore,
                tokenVault = tokenVault,
                credentialCache = credentialCache,
                sessionFactory = sessionFactory,
                authEvents = authEvents,
                localNetworkGate = localNetworkGate,
                dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher),
                logger = logger,
                clock = clock,
            )
        controllers += controller
        return controller
    }

    private fun routeHandshake(target: FakeMaiBotServer = server) {
        routeHealth(target = target)
        routeVersion(target = target)
        routeAuthCheck(target = target)
        routeSetupStatus(target = target)
    }

    private fun routeHandshakeWithAnonymousAuth() {
        routeHealth()
        routeVersion()
        routeAuthCheck(body = Fixtures.read("auth", "auth-check-anonymous"))
        routeSetupStatus()
    }

    private fun routeHealth(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "health-ok"),
    ) {
        target.on("GET", "/api/webui/health") { FakeResponse(body = body) }
    }

    private fun routeVersion(
        target: FakeMaiBotServer = server,
        version: String = CoreCompatibility.MIN_SUPPORTED.toString(),
    ) {
        target.on("GET", "/api/webui/version-compatibility") { FakeResponse(body = versionBody(version)) }
    }

    private fun routeAuthCheck(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "auth-check-authenticated"),
    ) {
        target.on("GET", "/api/webui/auth/check") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的 auth/check 响应，用尽后重复最后一项；`null` 项返回 401。 */
    private fun routeAuthCheckSequence(
        target: FakeMaiBotServer = server,
        bodies: List<String?>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/auth/check") {
            val body: String? = bodies[minOf(index, bodies.lastIndex)]
            index += 1
            if (body == null) {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            } else {
                FakeResponse(body = body)
            }
        }
    }

    private fun routeSetupStatus(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "setup-status-done"),
    ) {
        target.on("GET", "/api/webui/setup/status") { FakeResponse(body = body) }
    }

    private fun routeVerify(
        target: FakeMaiBotServer = server,
        body: String,
    ) {
        target.on("POST", "/api/webui/auth/verify") { FakeResponse(body = body) }
    }

    private fun routeLogout(target: FakeMaiBotServer = server) {
        target.on("POST", "/api/webui/auth/logout") { FakeResponse(body = Fixtures.read("auth", "auth-logout")) }
    }

    private suspend fun seedProfile(
        id: String = "profile-1",
        target: FakeMaiBotServer = server,
        current: Boolean = true,
    ): BackendProfile {
        val profile: BackendProfile =
            BackendProfile(
                id = ProfileId(id),
                displayName = "实例 $id",
                endpoint = endpointOf(target),
                trustPolicy = TrustPolicy.System,
                cleartextAcknowledged = true,
                credential = CredentialRef("credential-$id"),
            )
        profileStore.upsert(profile)
        if (current) {
            profileStore.setCurrent(profile.id)
        }
        return profile
    }

    private fun endpointOf(target: FakeMaiBotServer): ServerEndpoint {
        val url = target.url("/")
        return ServerEndpoint(scheme = Scheme.Http, host = url.host, port = url.port, basePath = "")
    }

    private fun versionBody(version: String): String = """{"main_program_version": "$version"}"""

    private companion object {
        private val NOW: Instant = Instant.parse("2026-11-03T00:00:00Z")
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val TOKEN: String = "live-test-token"
    }
}
