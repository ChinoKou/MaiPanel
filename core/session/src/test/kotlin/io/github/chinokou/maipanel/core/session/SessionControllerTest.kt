package io.github.chinokou.maipanel.core.session

import app.cash.turbine.test
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** [SessionController] 的握手、登录、登出、实例切换与令牌管理（docs/ARCHITECTURE.md §6.2、§6.3）。 */
@OptIn(ExperimentalCoroutinesApi::class) // 测试作用域与调度器是协程库的实验 API。
class SessionControllerTest {
    @Test
    fun noProfile() =
        sessionTest { environment ->
            environment.controller.connect()

            assertEquals(SessionState.NoProfile, environment.controller.state.value, "没有实例档案时应发布 NoProfile")
            assertNull(environment.controller.activeSession.value, "没有实例档案时不应有会话")
            assertTrue(environment.requests().isEmpty(), "没有实例档案时不应发出请求")
        }

    @Test
    fun ready() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "握手全部成功且版本在支持范围内时应就绪",
            )
            assertNotNull(environment.controller.activeSession.value, "Ready 状态必须有活动会话")
        }

    @Test
    fun unverifiedVersion() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion(version = "${CoreCompatibility.MAX_SUPPORTED}.1")
            environment.routeAuthCheck()
            environment.routeSetupStatus()
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Unverified),
                environment.controller.state.value,
                "主程序版本高于已验证上限时应就绪并标记未经验证",
            )
        }

    @Test
    fun localPermissionRequired() =
        sessionTest { environment ->
            environment.seedProfile()
            environment.localNetworkGate.access = LocalNetworkAccess.PermissionRequired

            environment.controller.connect()

            assertEquals(
                SessionState.LocalNetworkPermissionRequired,
                environment.controller.state.value,
                "本地网络未授权时应发布对应状态",
            )
            assertNull(environment.controller.activeSession.value, "本地网络未授权时不应有会话")
            assertTrue(environment.requests().isEmpty(), "本地网络未授权时不应发出请求")
        }

    @Test
    fun unreachable() =
        sessionTest { environment ->
            environment.server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(
                SessionState.Unreachable(failure = NetworkFailure.Unreachable),
                environment.controller.state.value,
                "网络失败时应发布带类别的 Unreachable",
            )
            assertNull(environment.controller.activeSession.value, "Unreachable 状态不应有会话")
        }

    @Test
    fun unreachableByHttpFailureHasNoNetworkCategory() =
        sessionTest { environment ->
            environment.server.on("GET", "/api/webui/health") {
                FakeResponse(status = 500, body = """{"detail": "内部错误"}""")
            }
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(
                SessionState.Unreachable(failure = null),
                environment.controller.state.value,
                "HTTP 失败没有网络类别",
            )
        }

    @Test
    fun notMaiBot() =
        sessionTest { environment ->
            environment.routeHealth(body = Fixtures.read("auth", "health-other-service"))
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(SessionState.NotMaiBot, environment.controller.state.value, "服务身份不符时应发布 NotMaiBot")
            assertNull(environment.controller.activeSession.value, "NotMaiBot 状态不应有会话")
        }

    @Test
    fun incompatible() =
        sessionTest { environment ->
            val tooOld: String = "0.${CoreCompatibility.MIN_SUPPORTED}"
            environment.routeHealth()
            environment.routeVersion(version = tooOld)
            environment.seedProfile()

            environment.controller.connect()

            val state: SessionState.Incompatible = assertIs<SessionState.Incompatible>(environment.controller.state.value)
            assertEquals(CoreVersion.parse(tooOld), state.serverVersion, "应携带服务端版本")
            assertEquals(CoreCompatibility.MIN_SUPPORTED, state.minSupported, "应携带支持下限")
            assertEquals(CoreCompatibility.MAX_SUPPORTED, state.maxSupported, "应携带支持上限")
            assertNull(environment.controller.activeSession.value, "Incompatible 状态不应有会话")
        }

    @Test
    fun needsLoginWithoutCredential() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "没有凭证时应发布 NeedsLogin")
        }

    @Test
    fun setupRequired() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.seedProfile()

            environment.controller.connect()

            val state: SessionState.SetupRequired =
                assertIs<SessionState.SetupRequired>(
                    environment.controller.state.value,
                    "首次配置未完成时应发布 SetupRequired",
                )
            assertTrue(state.customTokenRequired, "临时令牌需要设置自定义令牌")
            assertTrue(state.firstSetup, "首次配置尚未完成")
        }

    @Test
    fun needsLoginKeepsSession() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            environment.seedProfile()

            environment.controller.connect()

            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "没有凭证时应发布 NeedsLogin")
            assertNotNull(environment.controller.activeSession.value, "NeedsLogin 状态必须有活动会话供登录页使用")
        }

    @Test
    fun setupRequiredKeepsSession() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.seedProfile()

            environment.controller.connect()

            assertIs<SessionState.SetupRequired>(
                environment.controller.state.value,
                "首次配置未完成时应发布 SetupRequired",
            )
            assertNotNull(environment.controller.activeSession.value, "SetupRequired 状态必须有活动会话供配置向导使用")
        }

    @Test
    fun loginSuccess() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheckSequence(
                bodies =
                    listOf(
                        Fixtures.read("auth", "auth-check-anonymous"),
                        Fixtures.read("auth", "auth-check-authenticated"),
                    ),
            )
            environment.routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
            environment.routeVerify(body = Fixtures.read("auth", "auth-verify-success"))
            val profile: BackendProfile = environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = environment.controller.login(Secret.of(TOKEN))

            assertIs<ApiResult.Success<Unit>>(result)
            assertEquals(mapOf(profile.credential to Secret.of(TOKEN)), environment.tokenVault.entries(), "登录成功后凭证应写入 vault")
            assertTrue(
                environment.controller.state.value is SessionState.SetupRequired ||
                    environment.controller.state.value is SessionState.Ready,
                "登录成功并重新握手后应发布 SetupRequired 或 Ready",
            )
        }

    @Test
    fun loginWithoutRememberTokenKeepsCache() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheckSequence(
                bodies =
                    listOf(
                        Fixtures.read("auth", "auth-check-anonymous"),
                        Fixtures.read("auth", "auth-check-authenticated"),
                    ),
            )
            environment.routeSetupStatus(body = Fixtures.read("auth", "setup-status-first"))
            environment.routeVerify(body = Fixtures.read("auth", "auth-verify-success"))
            environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = environment.controller.login(Secret.of(TOKEN), rememberToken = false)

            assertIs<ApiResult.Success<Unit>>(result)
            assertTrue(environment.tokenVault.entries().isEmpty(), "关闭记住令牌时不应写入 vault")
            assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "内存缓存应保留令牌")
            assertTrue(
                environment.controller.state.value is SessionState.SetupRequired ||
                    environment.controller.state.value is SessionState.Ready,
                "登录成功并重新握手后应发布 SetupRequired 或 Ready",
            )
        }

    @Test
    fun loginCredentialWriteFailureKeepsCacheAndReturnsFailure() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            environment.routeVerify(body = Fixtures.read("auth", "auth-verify-success"))
            environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")
            environment.tokenVault.writeFailure = IOException("vault 无法写入")

            val result: ApiResult<Unit> = environment.controller.login(Secret.of(TOKEN))

            val failure: ApiResult.Failure = assertIs<ApiResult.Failure>(result)
            assertEquals("凭证写入本机存储失败", assertIs<ApiError.Business>(failure.error).message)
            assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "写入失败时缓存保留令牌")
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "写入失败不应进入主界面")
        }

    @Test
    fun loginInvalid() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            environment.routeVerify(body = Fixtures.read("auth", "auth-verify-invalid"))
            environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = environment.controller.login(Secret.of(TOKEN))

            val failure: ApiResult.Failure = assertIs<ApiResult.Failure>(result)
            val business: ApiError.Business = assertIs<ApiError.Business>(failure.error)
            assertEquals("Token 无效或已过期", business.message, "失败消息应来自响应")
            assertEquals(
                SessionState.NeedsLogin(message = "Token 无效或已过期"),
                environment.controller.state.value,
                "凭证无效时应发布带说明的 NeedsLogin",
            )
            assertNotNull(environment.controller.activeSession.value, "凭证无效时仍要保留会话供再次登录")
            assertTrue(environment.tokenVault.entries().isEmpty(), "凭证无效时不应写入 vault")
        }

    @Test
    fun loginRateLimited() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            environment.server.on("POST", "/api/webui/auth/verify") {
                FakeResponse(status = 429, headers = listOf("Retry-After" to "30"), body = """{"detail": "登录尝试过多"}""")
            }
            environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")

            val result: ApiResult<Unit> = environment.controller.login(Secret.of(TOKEN))

            val failure: ApiResult.Failure = assertIs<ApiResult.Failure>(result)
            assertEquals(Duration.ofSeconds(30), assertIs<ApiError.RateLimited>(failure.error).retryAfter, "应携带 Retry-After")
            assertEquals(
                SessionState.NeedsLogin(retryAfter = Duration.ofSeconds(30)),
                environment.controller.state.value,
                "被限流时应发布带等待时间的 NeedsLogin",
            )
            assertTrue(environment.tokenVault.entries().isEmpty(), "被限流时不应写入 vault")
        }

    @Test
    fun loginRequiresSession() =
        sessionTest { environment ->
            environment.server.on("GET", "/api/webui/health") { FakeResponse(dropConnection = true) }
            environment.seedProfile()
            environment.controller.connect()
            assertIs<SessionState.Unreachable>(environment.controller.state.value, "前置状态应为 Unreachable")
            assertNull(environment.controller.activeSession.value, "Unreachable 状态不应有会话")

            assertFailsWith<IllegalStateException> {
                environment.controller.login(Secret.of(TOKEN))
            }
        }

    @Test
    fun logoutKeepsStoredCredential() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeLogout()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), environment.controller.state.value, "前置状态应为 Ready")

            environment.controller.logout()

            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "登出后应保留本地凭证")
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "登出后应发布 NeedsLogin")
            assertNotNull(environment.controller.activeSession.value, "登出后应保留会话供登录页使用")
            assertTrue(
                environment.requests().any { request ->
                    request.method == "POST" && request.url.encodedPath == "/api/webui/auth/logout"
                },
                "服务端应收到 auth/logout",
            )
        }

    @Test
    fun logoutClearsCredentialCache() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeLogout()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "握手后缓存应有凭证")

            environment.controller.logout()

            assertNull(environment.credentialCache.currentSecret(), "登出后缓存应为空")
        }

    @Test
    fun closeIsIdempotentAndClearsCache() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "握手后缓存应有凭证")

            environment.controller.close()
            environment.controller.close()

            assertNull(environment.credentialCache.currentSecret(), "关闭后缓存应为空")
            assertNull(environment.controller.activeSession.value, "关闭后不应有活动会话")
        }

    /**
     * 终止语义：握手已经进入网络请求之后调用 `close()`，推进调度后握手不得再发布会话或状态。
     */
    @Test
    fun closeDuringHandshakeDoesNotPublishSession() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.seedProfile()

            val handshake = launch { environment.controller.connect() }
            testScheduler.runCurrent()
            environment.controller.close()
            handshake.join()
            testScheduler.advanceUntilIdle()

            assertNull(environment.controller.activeSession.value, "关闭后握手不应发布会话")
            assertTrue(environment.controller.state.value !is SessionState.Ready, "关闭后握手不应发布 Ready")
        }

    /** 终止语义：握手读取凭证期间关闭，读取结果不得写回已清空的缓存。 */
    @Test
    fun closeDuringCredentialReadDoesNotWriteCache() =
        sessionTest { environment ->
            environment.routeHandshake()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            val readGate: CompletableDeferred<Unit> = CompletableDeferred()
            var readStarted: Boolean = false
            environment.tokenVault.readBeforeReturn = {
                readStarted = true
                readGate.await()
            }

            val connect = launch { environment.controller.connect() }
            testScheduler.runCurrent()
            assertTrue(readStarted, "握手应停在读取凭证处")
            environment.controller.close()
            readGate.complete(Unit)
            testScheduler.advanceUntilIdle()
            connect.join()

            assertNull(environment.credentialCache.currentSecret(), "关闭后读取到的凭证不应写回缓存")
        }

    /** 终止语义：关闭后调用登出属于调用方违约的防御分支，不访问已关闭的会话。 */
    @Test
    fun logoutAfterCloseDoesNotTouchTheSession() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeLogout()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            environment.controller.close()

            environment.controller.logout()

            assertNull(environment.controller.activeSession.value, "关闭后不应有活动会话")
            assertNull(environment.credentialCache.currentSecret(), "关闭后缓存应为空")
        }

    @Test
    fun unauthorizedEventMovesToNeedsLogin() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheckSequence(
                bodies =
                    listOf(
                        Fixtures.read("auth", "auth-check-authenticated"),
                        null,
                    ),
            )
            environment.routeSetupStatus()
            environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), environment.controller.state.value, "前置状态应为 Ready")

            val session: BackendSession = environment.controller.activeSession.value ?: error("就绪后应有活动会话")
            session.api(AuthApi::class).authCheck()
            testScheduler.advanceUntilIdle()

            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "401 应经 AuthEvents 进入 NeedsLogin")
            assertNotNull(environment.controller.activeSession.value, "进入 NeedsLogin 后应保留会话")
        }

    @Test
    fun authCheckUnauthorizedDuringHandshake() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.server.on("GET", "/api/webui/auth/check") {
                FakeResponse(status = 401, body = """{"detail": "Token 无效或已过期"}""")
            }
            environment.seedProfile()

            environment.controller.connect()
            testScheduler.advanceUntilIdle()

            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "握手中 401 应发布 NeedsLogin")
            assertNotNull(environment.controller.activeSession.value, "握手中 401 应保留会话")
        }

    @Test
    fun authCheckRejectionDuringHandshake() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.server.on("GET", "/api/webui/auth/check") {
                FakeResponse(status = 403, body = """{"detail": "登录失败次数过多"}""")
            }
            environment.seedProfile()

            environment.controller.connect()
            testScheduler.advanceUntilIdle()

            assertEquals(
                SessionState.NeedsLogin(message = "登录失败次数过多"),
                environment.controller.state.value,
                "auth/check 拒绝凭证时应保留会话并等待登录验证",
            )
            assertNotNull(environment.controller.activeSession.value, "凭证被拒绝时应保留会话供登录页提交")
        }

    @Test
    fun versionRateLimitedDuringHandshake() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.server.on("GET", "/api/webui/version-compatibility") {
                FakeResponse(status = 429, headers = listOf("Retry-After" to "15"), body = """{"detail": "限流"}""")
            }
            environment.seedProfile()

            environment.controller.connect()
            testScheduler.advanceUntilIdle()

            assertEquals(
                SessionState.NeedsLogin(retryAfter = Duration.ofSeconds(15)),
                environment.controller.state.value,
                "握手中 429 应发布带等待时间的 NeedsLogin",
            )
            assertNotNull(environment.controller.activeSession.value, "握手中 429 应保留会话")
        }

    @Test
    fun localPermissionRevokedClosesSession() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.seedProfile()
            environment.controller.connect()
            val oldSession: BackendSession = environment.controller.activeSession.value ?: error("就绪后应有活动会话")

            environment.localNetworkGate.access = LocalNetworkAccess.PermissionRequired
            environment.controller.retry()

            assertEquals(
                SessionState.LocalNetworkPermissionRequired,
                environment.controller.state.value,
                "重试时本地网络未授权应发布对应状态",
            )
            assertNull(environment.controller.activeSession.value, "本地网络未授权时不应保留旧会话")
            assertFailsWith<IllegalStateException> {
                oldSession.api(AuthApi::class)
            }
        }

    @Test
    fun selectProfileSwitches() =
        sessionTest { environment ->
            val otherServer: FakeMaiBotServer = FakeMaiBotServer()
            otherServer.start()
            try {
                environment.routeHandshake()
                environment.routeHandshake(target = otherServer)
                val first: BackendProfile = environment.seedProfile(id = "first")
                val second: BackendProfile = environment.seedProfile(id = "second", target = otherServer, current = false)
                environment.controller.connect()
                val oldSession: BackendSession = environment.controller.activeSession.value ?: error("就绪后应有活动会话")
                assertEquals(first.endpoint, oldSession.endpoint, "旧会话应指向第一个实例")

                environment.controller.selectProfile(second.id)

                assertEquals(
                    second.endpoint,
                    environment.controller.activeSession.value
                        ?.endpoint,
                    "切换后活动会话应指向新实例",
                )
                assertEquals(
                    SessionState.Ready(compatibility = CoreSupport.Supported),
                    environment.controller.state.value,
                    "切换后应重新握手就绪",
                )
                val requestsBefore: Int = environment.requests().size
                val reachedOldEndpoint: Boolean =
                    try {
                        oldSession.api(AuthApi::class).health()
                        true
                    } catch (_: IllegalStateException) {
                        false
                    }
                assertFalse(reachedOldEndpoint, "旧会话关闭后不应再发出请求")
                assertEquals(requestsBefore, environment.requests().size, "旧地址不应再收到请求")
            } finally {
                otherServer.close()
            }
        }

    @Test
    fun selectProfileRejectsUnknownWithoutClosingSession() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.seedProfile()
            environment.controller.connect()
            val session: BackendSession = environment.controller.activeSession.value ?: error("就绪后应有活动会话")

            assertFailsWith<IllegalArgumentException> {
                environment.controller.selectProfile(ProfileId("missing"))
            }

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "非法 id 不应改变状态",
            )
            assertSame(session, environment.controller.activeSession.value, "非法 id 不应关闭当前会话")
        }

    @Test
    fun requestCarriesStoredSecret() =
        sessionTest { environment ->
            environment.routeHandshake()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))

            environment.controller.connect()

            val healthRequest =
                environment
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

    @Test
    fun changeTokenUpdatesCacheAndVault() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            var cacheAtVaultWrite: Secret? = null
            environment.tokenVault.onWrite = { cacheAtVaultWrite = environment.credentialCache.currentSecret() }

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result, "修改成功应返回完成")
            assertEquals(false, completed.localSaveFailed, "本机保存应成功")
            assertEquals(
                Secret.of(NEW_TOKEN),
                cacheAtVaultWrite,
                "写本机存储时内存缓存应已是新令牌（先内存后存储）",
            )
            assertEquals(Secret.of(NEW_TOKEN), environment.tokenVault.read(profile.credential), "新令牌应写入 vault")
            assertEquals(Secret.of(NEW_TOKEN), environment.credentialCache.currentSecret(), "新令牌应立即生效")
            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                completed.sessionState,
                "修改后应重新握手就绪",
            )
        }

    @Test
    fun changeTokenReportsValidationFailure() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken(
                body = Fixtures.read("auth", "auth-update-too-short"),
                status = 422,
            )
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of("short"),
                )

            val failure: MaintenanceOutcome.Failed = assertIs<MaintenanceOutcome.Failed>(result)
            assertEquals(1, assertIs<ApiError.Validation>(failure.error).fieldErrors.size, "长度不足应为字段错误")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "失败时不应改动 vault")
        }

    @Test
    fun changeTokenReportsBusinessFailure() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken(body = Fixtures.read("auth", "auth-update-rejected"))
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            val failure: MaintenanceOutcome.Failed = assertIs<MaintenanceOutcome.Failed>(result)
            assertEquals("Token 必须包含大写字母", assertIs<ApiError.Business>(failure.error).message)
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "失败时不应改动 vault")
        }

    @Test
    fun changeTokenHandshakeFailureKeepsSuccess() =
        sessionTest { environment ->
            var healthCalls: Int = 0
            environment.server.on("GET", "/api/webui/health") {
                healthCalls += 1
                if (healthCalls == 1) {
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                } else {
                    FakeResponse(dropConnection = true)
                }
            }
            environment.routeVersion()
            environment.routeAuthCheck()
            environment.routeSetupStatus()
            environment.routeUpdateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(Secret.of(TOKEN), environment.credentialCache.currentSecret(), "前置缓存应为旧令牌")

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result, "握手失败不改变服务器结果")
            assertEquals(false, completed.localSaveFailed, "握手失败时本机保存已成功")
            assertEquals(Secret.of(NEW_TOKEN), environment.tokenVault.read(profile.credential), "握手失败时新令牌已写入 vault")
            assertEquals(
                SessionState.Unreachable(failure = NetworkFailure.Unreachable),
                completed.sessionState,
                "握手失败只改变状态",
            )
        }

    @Test
    fun changeTokenVaultWriteFailureKeepsNewTokenInCache() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            environment.tokenVault.writeFailure = IOException("vault 无法写入")

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result)
            assertEquals(true, completed.localSaveFailed, "本地写入失败按本机保存失败返回")
            assertEquals(Secret.of(NEW_TOKEN), environment.credentialCache.currentSecret(), "缓存应保留新令牌")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "vault 应保留旧值")
        }

    @Test
    fun changeTokenVaultSecurityFailureKeepsNewTokenInCache() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            environment.tokenVault.writeSecurityFailure = GeneralSecurityException("密钥失效")

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = profile.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result)
            assertEquals(true, completed.localSaveFailed, "密钥失效的本地写入失败按本机保存失败返回")
            assertEquals(Secret.of(NEW_TOKEN), environment.credentialCache.currentSecret(), "缓存应保留新令牌")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "vault 应保留旧值")
        }

    @Test
    fun changeTokenRejectsChangedTarget() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeUpdateToken()
            val current: BackendProfile = environment.seedProfile(id = "current")
            val other: BackendProfile = environment.seedProfile(id = "other", current = false)
            environment.tokenVault.write(ref = current.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Unit> =
                environment.controller.changeToken(
                    targetProfileId = other.id,
                    newToken = Secret.of(NEW_TOKEN),
                )

            assertIs<MaintenanceOutcome.TargetChanged>(result, "目标不是当前实例时不发送请求")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(current.credential), "目标变化不改动当前凭证")
            assertTrue(
                environment.requests().none { request -> request.url.encodedPath == "/api/webui/auth/update" },
                "目标变化时不应发送 auth/update",
            )
        }

    @Test
    fun regenerateTokenReturnsNewSecret() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeRegenerateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Secret> = environment.controller.regenerateToken(targetProfileId = profile.id)

            val completed: MaintenanceOutcome.Completed<Secret> = assertIs<MaintenanceOutcome.Completed<Secret>>(result)
            assertEquals(Secret.of(REGENERATED_TOKEN), completed.value, "应返回新令牌")
            assertEquals(false, completed.localSaveFailed, "本机保存应成功")
            assertEquals(Secret.of(REGENERATED_TOKEN), environment.tokenVault.read(profile.credential), "新令牌应写入 vault")
            assertEquals(Secret.of(REGENERATED_TOKEN), environment.controller.issuedCredential.value, "凭证展示页应能取得新令牌")

            environment.controller.clearIssuedCredential()

            assertNull(environment.controller.issuedCredential.value, "确认保存后应清除展示值")
        }

    @Test
    fun regenerateTokenHandshakeFailureKeepsSuccess() =
        sessionTest { environment ->
            var healthCalls: Int = 0
            environment.server.on("GET", "/api/webui/health") {
                healthCalls += 1
                if (healthCalls == 1) {
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                } else {
                    FakeResponse(dropConnection = true)
                }
            }
            environment.routeVersion()
            environment.routeAuthCheck()
            environment.routeSetupStatus()
            environment.routeRegenerateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Secret> = environment.controller.regenerateToken(targetProfileId = profile.id)

            val completed: MaintenanceOutcome.Completed<Secret> = assertIs<MaintenanceOutcome.Completed<Secret>>(result, "握手失败不改变服务器结果")
            assertEquals(Secret.of(REGENERATED_TOKEN), completed.value, "应返回新令牌")
            assertEquals(Secret.of(REGENERATED_TOKEN), environment.tokenVault.read(profile.credential), "新令牌已写入 vault")
            assertIs<SessionState.Unreachable>(completed.sessionState, "握手失败只改变状态")
        }

    @Test
    fun regenerateTokenVaultWriteFailureStillShowsCredential() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeRegenerateToken()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            environment.tokenVault.writeFailure = IOException("vault 无法写入")

            val result: MaintenanceOutcome<Secret> = environment.controller.regenerateToken(targetProfileId = profile.id)

            val completed: MaintenanceOutcome.Completed<Secret> = assertIs<MaintenanceOutcome.Completed<Secret>>(result)
            assertEquals(true, completed.localSaveFailed, "本地写入失败按本机保存失败返回")
            assertEquals(
                Secret.of(REGENERATED_TOKEN),
                environment.controller.issuedCredential.value,
                "本地写入失败时凭证展示照常显示",
            )
        }

    @Test
    fun resetSetupWithoutTokenReceivesIssuedCredential() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.routeResetSetup(issuedToken = ISSUED_TOKEN)
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertIs<SessionState.SetupRequired>(environment.controller.state.value, "前置状态应为 SetupRequired")

            val result: MaintenanceOutcome<Unit> =
                environment.controller.resetSetup(targetProfileId = profile.id, resetToken = true)

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result, "重置成功且收到新令牌")
            assertEquals(false, completed.localSaveFailed, "本机保存应成功")
            assertEquals(Secret.of(ISSUED_TOKEN), environment.tokenVault.read(profile.credential), "签发的令牌应写入 vault")
            assertEquals(Secret.of(ISSUED_TOKEN), environment.credentialCache.currentSecret(), "签发的令牌应立即生效")
            assertIs<SessionState.SetupRequired>(completed.sessionState, "重置后应重新进入首次配置")
        }

    @Test
    fun resetSetupWithoutIssuedCredentialFails() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.routeResetSetup()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Unit> =
                environment.controller.resetSetup(targetProfileId = profile.id, resetToken = true)

            val failure: MaintenanceOutcome.Failed = assertIs<MaintenanceOutcome.Failed>(result)
            assertEquals("重置成功但响应没有下发新令牌", assertIs<ApiError.Contract>(failure.error).reason)
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "没有收到新令牌时应回到登录")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "没有收到新令牌时不应改动 vault")
        }

    @Test
    fun resetSetupWithoutTokenChangeKeepsCredential() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.routeResetSetup()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()

            val result: MaintenanceOutcome<Unit> =
                environment.controller.resetSetup(targetProfileId = profile.id, resetToken = false)

            val completed: MaintenanceOutcome.Completed<Unit> = assertIs<MaintenanceOutcome.Completed<Unit>>(result, "只重置配置状态应成功")
            assertEquals(false, completed.localSaveFailed, "不换令牌时没有本机写入失败")
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "不换令牌时凭证不变")
            assertIs<SessionState.SetupRequired>(completed.sessionState, "重置后应重新进入首次配置")
        }

    @Test
    fun issuedCookieOutsideResetIsIgnored() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = Fixtures.read("auth", "setup-status-first"))
            environment.server.on("GET", "/api/webui/auth/check") {
                FakeResponse(
                    body = Fixtures.read("auth", "auth-check-authenticated"),
                    headers = listOf("Set-Cookie" to "maibot_session=$ISSUED_TOKEN; Max-Age=604800"),
                )
            }
            environment.routeResetSetup()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            val session: BackendSession = environment.controller.activeSession.value ?: error("SetupRequired 状态应有活动会话")

            session.api(AuthApi::class).authCheck()
            val result: MaintenanceOutcome<Unit> =
                environment.controller.resetSetup(targetProfileId = profile.id, resetToken = true)

            val failure: MaintenanceOutcome.Failed = assertIs<MaintenanceOutcome.Failed>(result, "非重置请求下发的值不应被接收")
            assertIs<ApiError.Contract>(failure.error)
            assertEquals(Secret.of(TOKEN), environment.tokenVault.read(profile.credential), "非重置请求不应改动 vault")
        }

    @Test
    fun deleteCurrentProfileClosesSession() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeLogout()
            val profile: BackendProfile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of(TOKEN))
            environment.controller.connect()
            assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), environment.controller.state.value, "前置状态应为 Ready")
            val seen: MutableList<SessionState> = mutableListOf()

            environment.controller.state.test {
                assertEquals(SessionState.Ready(compatibility = CoreSupport.Supported), awaitItem(), "收集从 Ready 开始")
                environment.controller.deleteProfile(profile.id)
                while (true) {
                    val item: SessionState = awaitItem()
                    seen += item
                    if (item == SessionState.NoProfile) {
                        break
                    }
                }
                cancelAndIgnoreRemainingEvents()
            }

            assertTrue(
                seen.none { state -> state is SessionState.NeedsLogin },
                "删除当前实例不应经过 NeedsLogin：$seen",
            )
            assertEquals(SessionState.NoProfile, environment.controller.state.value, "删除当前实例后应发布 NoProfile")
            assertNull(environment.controller.activeSession.value, "删除后应关闭会话")
            assertTrue(environment.tokenVault.entries().isEmpty(), "删除后应移除凭证")
            assertNull(environment.credentialCache.currentSecret(), "删除后缓存应为空")
            assertEquals(emptyList(), environment.profileStore.profiles.first(), "档案列表应为空")
            assertTrue(
                environment.requests().any { request ->
                    request.method == "POST" && request.url.encodedPath == "/api/webui/auth/logout"
                },
                "删除当前实例前应发出 auth/logout",
            )
        }

    @Test
    fun deleteCurrentProfileKeepsStateWhenStoreFails() =
        sessionTest { environment ->
            environment.routeHandshake()
            environment.routeLogout()
            val profile: BackendProfile = environment.seedProfile()
            environment.controller.connect()
            environment.profileStore.deleteFailure = IOException("档案文件无法写入")

            assertFailsWith<IOException> {
                environment.controller.deleteProfile(profile.id)
            }

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "删除失败时状态应保持原值",
            )
            assertNotNull(environment.controller.activeSession.value, "删除失败时应保留会话")
        }

    @Test
    fun deleteOtherProfileKeepsState() =
        sessionTest { environment ->
            environment.routeHandshake()
            val current: BackendProfile = environment.seedProfile(id = "current")
            val other: BackendProfile = environment.seedProfile(id = "other", current = false)
            environment.tokenVault.write(ref = other.credential, secret = Secret.of(OTHER_TOKEN))
            environment.controller.connect()

            environment.controller.deleteProfile(other.id)

            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "删除其他实例不应改变状态",
            )
            assertEquals(listOf(current), environment.profileStore.profiles.first(), "档案列表应只剩当前实例")
            assertTrue(
                environment.tokenVault
                    .entries()
                    .keys
                    .none { ref -> ref == other.credential },
                "其他实例的凭证应被删除",
            )
        }

    @Test
    fun tokenMethodsRequireAuthenticatedSession() =
        sessionTest { environment ->
            environment.routeHandshakeWithAnonymousAuth()
            val profile: BackendProfile = environment.seedProfile()
            environment.controller.connect()
            assertEquals(SessionState.NeedsLogin(), environment.controller.state.value, "前置状态应为 NeedsLogin")

            assertFailsWith<IllegalStateException> {
                environment.controller.changeToken(targetProfileId = profile.id, newToken = Secret.of(NEW_TOKEN))
            }
            assertFailsWith<IllegalStateException> { environment.controller.regenerateToken(targetProfileId = profile.id) }
            assertFailsWith<IllegalStateException> {
                environment.controller.resetSetup(targetProfileId = profile.id, resetToken = false)
            }
        }

    @Test
    fun completeSetupRequiresCustomToken() =
        sessionTest { environment ->
            environment.routeHandshake(setupStatus = SETUP_STATUS_CUSTOM_TOKEN)
            environment.seedProfile()
            environment.controller.connect()
            assertIs<SessionState.SetupRequired>(environment.controller.state.value, "前置状态应为 SetupRequired")

            assertFailsWith<IllegalStateException> { environment.controller.completeSetup() }

            assertTrue(
                environment.requests().none { request -> request.url.encodedPath == "/api/webui/setup/complete" },
                "前置条件不满足时不应发出 setup/complete",
            )
        }

    @Test
    fun completeSetupReachesReadyWhenTokenConfigured() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheck()
            environment.routeSetupStatusSequence(
                bodies = listOf(SETUP_STATUS_FIRST_CONFIGURED, Fixtures.read("auth", "setup-status-done")),
            )
            environment.routeCompleteSetup()
            environment.seedProfile()
            environment.controller.connect()
            assertIs<SessionState.SetupRequired>(environment.controller.state.value, "前置状态应为 SetupRequired")

            val result: ApiResult<Unit> = environment.controller.completeSetup()

            assertIs<ApiResult.Success<Unit>>(result, "完成首次配置后应返回成功")
            assertEquals(
                SessionState.Ready(compatibility = CoreSupport.Supported),
                environment.controller.state.value,
                "令牌已配置时完成首次配置应进入 Ready",
            )
            assertTrue(
                environment.requests().any { request ->
                    request.method == "POST" && request.url.encodedPath == "/api/webui/setup/complete"
                },
                "完成首次配置应发出 setup/complete",
            )
        }

    @Test
    fun completeSetupStaysSetupRequiredWhenTokenTemporary() =
        sessionTest { environment ->
            environment.routeHealth()
            environment.routeVersion()
            environment.routeAuthCheck()
            environment.routeSetupStatusSequence(
                bodies = listOf(SETUP_STATUS_FIRST_CONFIGURED, SETUP_STATUS_DONE_CUSTOM_TOKEN),
            )
            environment.routeCompleteSetup()
            environment.seedProfile()
            environment.controller.connect()

            assertIs<ApiResult.Success<Unit>>(environment.controller.completeSetup())

            val state: SessionState.SetupRequired =
                assertIs<SessionState.SetupRequired>(
                    environment.controller.state.value,
                    "临时令牌未更换时完成首次配置不改变状态",
                )
            assertTrue(state.customTokenRequired, "临时令牌仍需要设置自定义令牌")
            assertFalse(state.firstSetup, "首次配置已标记完成")
        }

    private fun sessionTest(block: suspend TestScope.(TestSessionEnvironment) -> Unit) =
        runTest {
            val environment: TestSessionEnvironment = TestSessionEnvironment(this)
            try {
                block(environment)
            } finally {
                environment.close()
            }
        }

    private companion object {
        private const val TOKEN: String = "live-test-token"
        private const val NEW_TOKEN: String = "Abcdefgh1!"
        private const val OTHER_TOKEN: String = "other-token-01"
        private const val ISSUED_TOKEN: String = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        private const val REGENERATED_TOKEN: String =
            "3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"

        private const val SETUP_STATUS_CUSTOM_TOKEN: String =
            """{"is_first_setup": true, "token_source": "temporary", "requires_custom_token": true}"""
        private const val SETUP_STATUS_FIRST_CONFIGURED: String =
            """{"is_first_setup": true, "token_source": "configured", "requires_custom_token": false}"""
        private const val SETUP_STATUS_DONE_CUSTOM_TOKEN: String =
            """{"is_first_setup": false, "token_source": "temporary", "requires_custom_token": true}"""
    }
}
