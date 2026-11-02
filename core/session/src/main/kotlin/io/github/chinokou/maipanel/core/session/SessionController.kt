package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.AuthCheckDto
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.MessageResponseDto
import io.github.chinokou.maipanel.core.contract.auth.SetupStatusDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyRequestDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyResponseDto
import io.github.chinokou.maipanel.core.contract.auth.VersionCompatibilityDto
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.auth.isMaiBotWebUi
import io.github.chinokou.maipanel.core.contract.auth.isSetupRequired
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.compat.classify
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference

/**
 * 当前凭证的内存缓存（docs/ARCHITECTURE.md §6.1 第 1 条、§9.1）。
 *
 * `SessionController` 是唯一的写者；请求管线经 [SecretProvider] 在每次请求时读取它。缓存与
 * `TokenVault` 是凭证仅有的保存处，凭证不进入日志与状态。
 *
 * 装配方把它同时交给 `BackendSessionFactory`（作为 `SecretProvider`）与 `SessionController`
 * （作为缓存），两者因此引用同一份凭证。
 */
public class SessionCredentialCache : SecretProvider {
    private val reference: AtomicReference<Secret?> = AtomicReference<Secret?>(null)

    override fun currentSecret(): Secret? = reference.get()

    internal fun replace(secret: Secret?) {
        reference.set(secret)
    }
}

/**
 * 会话状态机与握手、登录、登出、实例切换的唯一执行者（docs/ARCHITECTURE.md §6.2、§6.3）。
 *
 * 状态与活动会话的存在性一致：[SessionState.NeedsLogin]、[SessionState.Ready] 与
 * [SessionState.SetupRequired] 有会话，其余状态没有会话，由状态转移统一维护。握手期间
 * （[SessionState.Connecting]）不发布新会话，请求结束后才按结果发布。
 *
 * `connect`、`retry`、`login`、`logout`、`selectProfile` 经内部互斥量串行执行，避免并发握手
 * 交叉关闭会话。[login] 要求状态为 [SessionState.NeedsLogin] 且存在活动会话，[logout] 要求
 * 存在活动会话；不满足前置条件属于调用方违约，就地抛出编程错误。
 *
 * 401 与 429 只在 [SessionState.Ready] 与 [SessionState.SetupRequired] 时经 [AuthEvents] 进入
 * [SessionState.NeedsLogin]（docs/ARCHITECTURE.md R7）；握手请求自身的失败由握手失败映射统一
 * 处理，避免事件与握手同时写状态。
 *
 * `close()` 之后控制器终止：进行中的握手不再建立会话、不再发布状态，之后调用公开方法属于
 * 调用方违约。
 */
public class SessionController(
    private val profileStore: ProfileStore,
    private val tokenVault: TokenVault,
    private val credentialCache: SessionCredentialCache,
    private val sessionFactory: BackendSessionFactory,
    private val authEvents: AuthEvents,
    private val localNetworkGate: LocalNetworkGate,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val clock: Clock,
) : AutoCloseable {
    private val mutex: Mutex = Mutex()

    /** 终止标志：置位后握手不再建立会话、状态转移不再发布（`close` 之后控制器不再可用）。 */
    @Volatile
    private var closed: Boolean = false

    private val mutableState: MutableStateFlow<SessionState> = MutableStateFlow<SessionState>(SessionState.NoProfile)

    /** 会话状态；状态转移只由本类执行（docs/ARCHITECTURE.md §6.2 第 3 条）。 */
    public val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private val mutableActiveSession: MutableStateFlow<BackendSession?> = MutableStateFlow<BackendSession?>(null)

    /** 当前活动会话；存在性与 [state] 一致，[SessionState.Ready] 与 [SessionState.SetupRequired] 时供功能页面使用。 */
    public val activeSession: StateFlow<BackendSession?> = mutableActiveSession.asStateFlow()

    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    init {
        // 订阅在构造期间建立（UNDISPATCHED）：构造之后立刻发生的鉴权事件不会因为调度延迟而丢失。
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            authEvents.events.collect { event -> handleAuthEvent(event) }
        }
    }

    /** 按当前档案执行握手并发布状态。 */
    public suspend fun connect() {
        mutex.withLock { handshake() }
    }

    /** 重新执行握手；用于本地网络授权后的重试、网络恢复后的重连与首次配置向导完成之后。 */
    public suspend fun retry() {
        mutex.withLock { handshake() }
    }

    /**
     * 提交用户输入的原始 Token（docs/ARCHITECTURE.md §6.3 第 2 条）。
     *
     * 前置条件：状态为 [SessionState.NeedsLogin] 且存在活动会话；不满足时抛出 [IllegalStateException]。
     * 成功后把凭证写入 `TokenVault` 并重新握手：`setup/status` 需要 Cookie，只有新会话才带上凭证。
     */
    public suspend fun login(token: Secret): ApiResult<Unit> =
        mutex.withLock {
            val session: BackendSession = activeSessionForLogin()
            val api: AuthApi = session.api(AuthApi::class)
            when (val result: ApiResult<VerifyResponseDto> = api.verify(VerifyRequestDto(token = token))) {
                is ApiResult.Success -> {
                    acceptToken(token)
                }

                is ApiResult.Failure -> {
                    rejectToken(result.error)
                }
            }
        }

    /**
     * 登出：调用 auth/logout，清空内存缓存，发布 [SessionState.NeedsLogin]，删除本地凭证。
     *
     * 前置条件：存在活动会话；不满足时抛出 [IllegalStateException]。会话保留给登录页使用：
     * `auth/verify` 与 `auth/logout` 都不要求有效 Cookie。服务端只清 Cookie，Token 仍然有效，
     * 因此本地凭证必须删除（docs/ARCHITECTURE.md §6.3 第 4 条）；凭证删除失败只记日志，不中止
     * 状态转移。请求结果记入日志，不返回给调用方。
     */
    public suspend fun logout() {
        mutex.withLock {
            logoutLocked()
        }
    }

    /** 切换当前实例：先写入当前项，再关闭旧会话并执行握手；不存在的 id 在关闭任何会话之前抛出。 */
    public suspend fun selectProfile(id: ProfileId) {
        mutex.withLock {
            profileStore.setCurrent(id)
            handshake()
        }
    }

    /** 取消内部 scope、关闭会话并清空内存缓存；重复调用不报错，之后控制器不再可用。 */
    override fun close() {
        closed = true
        scope.cancel()
        closeSession()
        credentialCache.replace(null)
    }

    private suspend fun handshake() {
        // 调用方必须持有 mutex。
        if (closed) {
            return
        }
        val startedAt: Instant = clock.now()
        try {
            runHandshake()
        } finally {
            val elapsedMillis: Long = Duration.between(startedAt, clock.now()).toMillis()
            logger.debug("握手处理结束，用时 $elapsedMillis 毫秒")
        }
    }

    private suspend fun runHandshake() {
        val profile: BackendProfile? = profileStore.currentProfile()
        if (profile == null) {
            transitionTo(SessionState.NoProfile)
            return
        }
        // 进入 Connecting 时关闭旧会话：门禁拦截、握手失败与就绪分支由状态转移统一维护会话存在性。
        transitionTo(SessionState.Connecting)
        if (isLocalNetworkBlocked(profile)) {
            transitionTo(SessionState.LocalNetworkPermissionRequired)
            return
        }
        credentialCache.replace(tokenVault.read(profile.credential))
        // 关闭之后不再建立新会话，进行中的握手到此结束。
        if (closed) {
            return
        }
        val session: BackendSession =
            sessionFactory.create(
                endpoint = profile.endpoint,
                trustPolicy = profile.trustPolicy,
                cleartextAcknowledged = profile.cleartextAcknowledged,
            )
        try {
            runHandshakeRequests(profile = profile, session = session)
        } finally {
            // 没有转为活动会话的会话（失败分支）在这里释放。
            if (mutableActiveSession.value !== session) {
                session.close()
            }
        }
    }

    private suspend fun runHandshakeRequests(
        profile: BackendProfile,
        session: BackendSession,
    ) {
        val api: AuthApi = session.api(AuthApi::class)

        val serviceIsMaiBot: Boolean =
            when (val health: ApiResult<HealthDto> = api.health()) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = health.error)
                    return
                }

                is ApiResult.Success -> {
                    health.value.isMaiBotWebUi()
                }
            }
        if (!serviceIsMaiBot) {
            logger.warn("health 的服务身份不是 MaiBot WebUI")
            transitionTo(SessionState.NotMaiBot)
            return
        }

        val coreVersion: CoreVersion? =
            when (val compatibility: ApiResult<VersionCompatibilityDto> = api.versionCompatibility(WEBUI_VERSION_QUERY)) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = compatibility.error)
                    return
                }

                is ApiResult.Success -> {
                    compatibility.value.coreVersion()
                }
            }
        val support: CoreSupport =
            when {
                coreVersion == null -> {
                    CoreSupport.Unverified
                }

                else -> {
                    val classified: CoreSupport = CoreCompatibility.classify(coreVersion)
                    if (classified == CoreSupport.BelowMinimum) {
                        logger.warn("服务端版本 $coreVersion 低于支持下限 ${CoreCompatibility.MIN_SUPPORTED}")
                        transitionTo(
                            SessionState.Incompatible(
                                serverVersion = coreVersion,
                                minSupported = CoreCompatibility.MIN_SUPPORTED,
                                maxSupported = CoreCompatibility.MAX_SUPPORTED,
                            ),
                        )
                        return
                    }
                    classified
                }
            }

        val authenticated: Boolean =
            when (val authCheck: ApiResult<AuthCheckDto> = api.authCheck()) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = authCheck.error)
                    return
                }

                is ApiResult.Success -> {
                    authCheck.value.authenticated
                }
            }
        if (!authenticated) {
            adoptSession(session)
            transitionTo(SessionState.NeedsLogin())
            return
        }

        val setupRequired: Boolean =
            when (val setupStatus: ApiResult<SetupStatusDto> = api.setupStatus()) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = setupStatus.error)
                    return
                }

                is ApiResult.Success -> {
                    setupStatus.value.isSetupRequired()
                }
            }
        adoptSession(session)
        if (setupRequired) {
            transitionTo(SessionState.SetupRequired)
        } else {
            transitionTo(SessionState.Ready(compatibility = support))
        }
    }

    /**
     * 握手请求失败的统一映射（docs/ARCHITECTURE.md §6.4 第 7 条）。
     *
     * `Unauthorized` 与 `RateLimited` 发布 `NeedsLogin` 并保留刚建立的会话：凭证无效或被限流时
     * 登录页仍需要会话来提交输入。其余失败关闭会话，`Network` 失败先重新检查本地网络授权。
     */
    private suspend fun failHandshake(
        profile: BackendProfile,
        session: BackendSession,
        error: ApiError,
    ) {
        logger.error("握手失败：$error")
        val next: SessionState =
            when (error) {
                is ApiError.Unauthorized -> {
                    SessionState.NeedsLogin()
                }

                is ApiError.RateLimited -> {
                    SessionState.NeedsLogin(retryAfter = error.retryAfter)
                }

                is ApiError.Network -> {
                    if (isLocalNetworkBlocked(profile)) {
                        SessionState.LocalNetworkPermissionRequired
                    } else {
                        SessionState.Unreachable
                    }
                }

                else -> {
                    SessionState.Unreachable
                }
            }
        if (next.requiresSession()) {
            adoptSession(session)
        }
        transitionTo(next)
    }

    private suspend fun acceptToken(token: Secret): ApiResult<Unit> {
        val profile: BackendProfile = profileStore.currentProfile() ?: error("没有当前实例档案，不能保存凭证")
        tokenVault.write(ref = profile.credential, secret = token)
        // 登录成功后重新握手：新会话在请求时才能带上 Cookie（docs/ARCHITECTURE.md §6.3 第 2 条）。
        handshake()
        return ApiResult.Success(Unit)
    }

    private fun rejectToken(error: ApiError): ApiResult<Unit> =
        when (error) {
            is ApiError.Business -> {
                // auth/verify 以 200 + valid:false 表示 Token 无效，由请求管线转成业务失败。
                transitionTo(SessionState.NeedsLogin(message = error.message))
                ApiResult.Failure(error)
            }

            is ApiError.RateLimited -> {
                transitionTo(SessionState.NeedsLogin(retryAfter = error.retryAfter))
                ApiResult.Failure(error)
            }

            is ApiError.Unauthorized -> {
                transitionTo(SessionState.NeedsLogin())
                ApiResult.Failure(error)
            }

            else -> {
                ApiResult.Failure(error)
            }
        }

    private suspend fun logoutLocked() {
        val session: BackendSession =
            mutableActiveSession.value ?: error("登出要求存在活动会话：当前状态 ${mutableState.value}")
        when (val result: ApiResult<MessageResponseDto> = session.api(AuthApi::class).logout()) {
            is ApiResult.Success -> logger.info("登出请求完成")
            is ApiResult.Failure -> logger.warn("登出请求失败：${result.error}")
        }
        credentialCache.replace(null)
        transitionTo(SessionState.NeedsLogin())
        deleteStoredCredential()
    }

    /**
     * 删除本地凭证。删除失败只记日志：状态转移已经完成，本地登出不能因为 vault 故障而中止
     * （`TokenVault.delete` 的可靠性约定见该接口的 KDoc）。
     */
    private suspend fun deleteStoredCredential() {
        val profile: BackendProfile = profileStore.currentProfile() ?: error("登出要求存在当前实例档案")
        try {
            tokenVault.delete(profile.credential)
        } catch (error: IOException) {
            logger.error("删除本地凭证失败", error)
        } catch (error: GeneralSecurityException) {
            logger.error("删除本地凭证失败", error)
        }
    }

    private fun handleAuthEvent(event: AuthEvent) {
        val next: SessionState =
            when (event) {
                AuthEvent.Unauthorized -> {
                    SessionState.NeedsLogin()
                }

                is AuthEvent.RateLimited -> {
                    SessionState.NeedsLogin(retryAfter = event.retryAfter)
                }
            }
        transitionFromAuthenticatedSession(next)
    }

    /**
     * 只从 [SessionState.Ready] 与 [SessionState.SetupRequired] 转移：握手请求的失败由握手失败映射
     * 负责，`NeedsLogin` 期间重复的事件不产生新的转移。比较并交换保证事件与握手并发时状态不会
     * 回退到旧值。
     */
    private fun transitionFromAuthenticatedSession(next: SessionState) {
        while (true) {
            val current: SessionState = mutableState.value
            if (!current.holdsAuthenticatedSession()) {
                return
            }
            if (mutableState.compareAndSet(current, next)) {
                return
            }
        }
    }

    private fun activeSessionForLogin(): BackendSession {
        check(!closed) { "控制器已关闭，不能提交登录" }
        check(mutableState.value is SessionState.NeedsLogin) {
            "登录要求状态为 NeedsLogin：当前状态 ${mutableState.value}"
        }
        return mutableActiveSession.value ?: error("登录要求存在活动会话")
    }

    /** 把 [session] 设为活动会话；控制器已关闭时不接受新会话，由握手结束的释放逻辑关闭它。 */
    private fun adoptSession(session: BackendSession) {
        if (closed) {
            return
        }
        mutableActiveSession.value = session
    }

    /**
     * 状态转移的唯一入口：目标状态要求会话时校验会话存在，不要求会话时先关闭会话。
     *
     * 控制器已关闭时不再发布状态：已有会话直接关闭，避免关闭之后进行中的握手继续改状态。
     */
    private fun transitionTo(next: SessionState) {
        if (closed) {
            closeSession()
            return
        }
        if (next.requiresSession()) {
            check(mutableActiveSession.value != null) { "状态 $next 要求存在活动会话" }
        } else {
            closeSession()
        }
        mutableState.value = next
    }

    private fun SessionState.requiresSession(): Boolean =
        when (this) {
            is SessionState.NeedsLogin, is SessionState.Ready, SessionState.SetupRequired -> true

            SessionState.NoProfile,
            SessionState.Connecting,
            SessionState.LocalNetworkPermissionRequired,
            SessionState.Unreachable,
            SessionState.NotMaiBot,
            is SessionState.Incompatible,
            -> false
        }

    private fun SessionState.holdsAuthenticatedSession(): Boolean = this is SessionState.Ready || this is SessionState.SetupRequired

    private suspend fun isLocalNetworkBlocked(profile: BackendProfile): Boolean =
        localNetworkGate.check(profile.endpoint) == LocalNetworkAccess.PermissionRequired

    private fun closeSession() {
        val session: BackendSession? = mutableActiveSession.value
        if (session != null) {
            mutableActiveSession.compareAndSet(session, null)
            session.close()
        }
    }
}
