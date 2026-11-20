package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.isCredentialRejection
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.AuthCheckDto
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.RegenerateTokenResponseDto
import io.github.chinokou.maipanel.core.contract.auth.ResetSetupRequestDto
import io.github.chinokou.maipanel.core.contract.auth.SetupStatusDto
import io.github.chinokou.maipanel.core.contract.auth.UpdateTokenRequestDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyRequestDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyResponseDto
import io.github.chinokou.maipanel.core.contract.auth.VersionCompatibilityDto
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.auth.isCustomTokenRequired
import io.github.chinokou.maipanel.core.contract.auth.isMaiBotWebUi
import io.github.chinokou.maipanel.core.contract.auth.isSetupRequired
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.compat.classify
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.data.history.ProfileHistoryCleanup
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * 当前凭证的内存缓存（docs/ARCHITECTURE.md §6.1 第 1 条、§9.1）。
 *
 * `SessionController` 是唯一的写者；请求管线经 [SecretProvider] 在每次请求时读取它。缓存与
 * `TokenVault` 是凭证仅有的保存处，凭证不进入日志与状态。
 *
 * 装配方把它同时交给 `BackendSessionFactory`（作为 `SecretProvider` 与 [IssuedSecretSink]）与
 * `SessionController`（作为缓存），两者因此引用同一份凭证。平时 [accept] 忽略服务端签发的值；
 * 重置首次配置并换新令牌的请求期间进入接收状态，请求结束后由控制器取出收到的值。
 */
public class SessionCredentialCache :
    SecretProvider,
    IssuedSecretSink {
    private val reference: AtomicReference<Secret?> = AtomicReference<Secret?>(null)

    /** 是否在接收签发凭证；只有重置首次配置的请求期间为 true。 */
    private val receiving: AtomicBoolean = AtomicBoolean(false)

    private val issued: AtomicReference<Secret?> = AtomicReference<Secret?>(null)

    override fun currentSecret(): Secret? = reference.get()

    override fun accept(secret: Secret) {
        if (receiving.get()) {
            issued.set(secret)
        }
    }

    internal fun replace(secret: Secret?) {
        reference.set(secret)
    }

    /** 进入接收状态，丢弃之前可能残留的值。 */
    internal fun beginReceiving() {
        issued.set(null)
        receiving.set(true)
    }

    /** 退出接收状态并取出收到的值；没有收到时为 null。 */
    internal fun endReceiving(): Secret? {
        receiving.set(false)
        return issued.getAndSet(null)
    }
}

/**
 * 会话状态机与握手、登录、登出、实例切换与令牌管理的唯一执行者（docs/ARCHITECTURE.md §6.2、§6.3）。
 *
 * 状态与活动会话的存在性一致：[SessionState.NeedsLogin]、[SessionState.Ready] 与
 * [SessionState.SetupRequired] 有会话，其余状态没有会话，由状态转移统一维护。握手期间
 * （[SessionState.Connecting]）不发布新会话，请求结束后才按结果发布。
 *
 * `connect`、`retry`、`login`、`logout`、`selectProfile`、`saveProfile` 与令牌管理方法经内部互斥量串行
 * 执行，避免并发握手交叉关闭会话。[login] 要求状态为 [SessionState.NeedsLogin] 且存在活动会话，[logout]
 * 要求存在活动会话，[changeToken]、[regenerateToken] 与 [resetSetup] 要求状态为 [SessionState.Ready]
 * 或 [SessionState.SetupRequired]；不满足前置条件属于调用方违约，就地抛出编程错误。
 *
 * 服务器维护方法绑定目标实例 id，取得互斥量后再次核对当前实例：[MaintenanceOutcome.TargetChanged] 表示
 * 排队期间用户切换了实例，请求不会发向另一个实例。本机档案、凭证与当前项的写入在同一个互斥量中完成，
 * 新建失败重试沿用同一组实例 id 与凭证引用（docs/ARCHITECTURE.md §6.1、§6.2）。
 *
 * 401 与 429 只在 [SessionState.Ready] 与 [SessionState.SetupRequired] 时经 [AuthEvents] 进入
 * [SessionState.NeedsLogin]（docs/ARCHITECTURE.md R7）；握手请求自身的失败由握手失败映射统一
 * 处理，避免事件与握手同时写状态。
 *
 * `close()` 之后控制器终止：进行中的握手不再建立会话、不再发布状态，鉴权事件与登出不再改变状态，
 * 握手也不会把关闭前读取到的凭证写回缓存；之后调用公开方法属于调用方违约。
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
    private val profileHistoryCleanup: ProfileHistoryCleanup = ProfileHistoryCleanup { },
) : AutoCloseable {
    private val mutex: Mutex = Mutex()

    /** 终止标志：置位后握手不再建立会话、状态转移不再发布（`close` 之后控制器不再可用）。 */
    @Volatile
    private var closed: Boolean = false

    private val mutableState: MutableStateFlow<SessionState> = MutableStateFlow<SessionState>(SessionState.NoProfile)

    /** 会话状态；状态转移只由本类执行（docs/ARCHITECTURE.md §6.2 第 4 条）。 */
    public val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private val mutableActiveSession: MutableStateFlow<BackendSession?> = MutableStateFlow<BackendSession?>(null)

    /** 当前活动会话；存在性与 [state] 一致，[SessionState.Ready] 与 [SessionState.SetupRequired] 时供功能页面使用。 */
    public val activeSession: StateFlow<BackendSession?> = mutableActiveSession.asStateFlow()

    private val mutableIssuedCredential: MutableStateFlow<Secret?> = MutableStateFlow<Secret?>(null)

    /**
     * 最近一次重新生成的令牌（docs/ARCHITECTURE.md §9.2）。
     *
     * 重新生成成功后写入，由凭证展示页显示一次；本地写入失败时该值仍然保留，界面提示重试保存。
     * 页面在用户确认已保存或离开时调用 [clearIssuedCredential]。
     */
    public val issuedCredential: StateFlow<Secret?> = mutableIssuedCredential.asStateFlow()

    /** 清除 [issuedCredential]；凭证展示页保存确认与页面结束时调用。 */
    public fun clearIssuedCredential() {
        mutableIssuedCredential.value = null
    }

    /**
     * 不写入本机存储的令牌所属实例（docs/ARCHITECTURE.md §6.1、§9.2）。
     *
     * 这个实例的令牌只存在于内存缓存；握手保留缓存，切换实例或替换凭证后清除。
     */
    private var ephemeralCredentialProfile: ProfileId? = null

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
     * [rememberToken] 为 false 时令牌只留在内存缓存，不写入本机存储。记住令牌时本机写入失败返回
     * 业务失败并保留内存缓存，会话停在 [SessionState.NeedsLogin]，登录页提示重试。
     */
    public suspend fun login(
        token: Secret,
        rememberToken: Boolean = true,
    ): ApiResult<Unit> =
        mutex.withLock {
            val session: BackendSession = activeSessionForLogin()
            val api: AuthApi = session.api(AuthApi::class)
            when (val result: ApiResult<VerifyResponseDto> = api.verify(VerifyRequestDto(token = token))) {
                is ApiResult.Success -> {
                    acceptToken(token = token, rememberToken = rememberToken)
                }

                is ApiResult.Failure -> {
                    rejectToken(result.error)
                }
            }
        }

    /**
     * 登出：调用 auth/logout，清空内存缓存，发布 [SessionState.NeedsLogin]；本地凭证保留。
     *
     * 前置条件：存在活动会话；不满足时抛出 [IllegalStateException]。会话保留给登录页使用：
     * `auth/verify` 与 `auth/logout` 都不要求有效 Cookie。服务端只清 Cookie，Token 仍然有效，本地凭证
     * 保留供登录页回填（docs/ARCHITECTURE.md §6.3 第 4 条）。请求结果记入日志，不返回给调用方。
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
            ephemeralCredentialProfile = ephemeralCredentialProfile?.takeIf { current -> current == id }
            handshake()
        }
    }

    /**
     * 在会话作用域内切换当前实例，握手不会随发起切换的页面或面板关闭而取消。
     *
     * [onFailure] 收到切换过程中的本机读写失败，在 [dispatchers] 的默认调度器上调用；其他编程错误照常抛出。
     */
    public fun selectProfileInBackground(
        id: ProfileId,
        onFailure: (IOException) -> Unit = {},
    ) {
        scope.launch {
            try {
                selectProfile(id)
            } catch (error: IOException) {
                logger.error("切换实例失败", error)
                onFailure(error)
            }
        }
    }

    /**
     * 保存实例档案，并在同一个互斥量中协调本地凭证与当前项（docs/ARCHITECTURE.md §6.1、§6.2、§6.3）。
     *
     * [profileId] 为 null 时新建：生成实例 id 与凭证引用，写入当前项并连接，即"保存并连接"。[connectionToken]
     * 非空时替换该实例的本地连接凭证，这一步不发送服务器令牌变更请求。
     *
     * 新增实例、当前实例的连接参数变化与凭证更换会重新握手；只改名称只更新显示。保存其他实例不改变
     * 当前连接。档案写入失败（`IOException`）原样抛出，此时当前项不变；凭证写入失败只记日志，由
     * [ProfileSaveOutcome.credentialSaveFailed] 表达，内存缓存保留新凭证供重试保存（新建的实例 id 与
     * 凭证引用因此已经固定，重试沿用它们）。
     */
    public suspend fun saveProfile(
        profileId: ProfileId?,
        displayName: String,
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
        connectionToken: Secret?,
        autoLogin: Boolean = false,
        rememberToken: Boolean = true,
    ): ProfileSaveOutcome =
        mutex.withLock {
            check(!closed) { "控制器已关闭，不能保存实例档案" }
            val existing: BackendProfile? =
                profileId?.let { id -> profileStore.profiles.first().firstOrNull { profile -> profile.id == id } }
            require(profileId == null || existing != null) { "编辑的实例不存在：${profileId?.value}" }
            val id: ProfileId = existing?.id ?: ProfileId(UUID.randomUUID().toString())
            val credential: CredentialRef = existing?.credential ?: CredentialRef("credential-" + id.value)
            val profile: BackendProfile =
                BackendProfile(
                    id = id,
                    displayName = displayName,
                    endpoint = endpoint,
                    trustPolicy = trustPolicy,
                    cleartextAcknowledged = cleartextAcknowledged,
                    credential = credential,
                    autoLogin = autoLogin,
                )
            profileStore.upsert(profile)
            var credentialSaveFailed: Boolean = false
            if (connectionToken != null) {
                credentialCache.replace(connectionToken)
                if (rememberToken) {
                    credentialSaveFailed = !writeStoredCredential(ref = credential, secret = connectionToken)
                    ephemeralCredentialProfile = null
                } else {
                    deleteStoredCredential(credential)
                    ephemeralCredentialProfile = id
                }
            }
            var sessionState: SessionState? = null
            when {
                existing == null -> {
                    profileStore.setCurrent(id)
                    handshake()
                    sessionState = mutableState.value
                }

                isCurrentProfile(id) -> {
                    // 连接参数变化、换了凭证或当前会话尚未就绪时重新握手；只改名称只更新显示。
                    val reconnect: Boolean =
                        connectionChanged(existing = existing, profile = profile, token = connectionToken) ||
                            mutableState.value !is SessionState.Ready
                    if (reconnect) {
                        handshake()
                        sessionState = mutableState.value
                    }
                }

                else -> {}
            }
            if (connectionToken != null && credentialSaveFailed) {
                // 握手会按 vault 重置内存凭证；本机保存失败时重新放回用户输入的令牌，供重试保存。
                credentialCache.replace(connectionToken)
            }
            ProfileSaveOutcome(
                profile = profile,
                credentialSaveFailed = credentialSaveFailed,
                sessionState = sessionState,
            )
        }

    /**
     * 修改访问令牌（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 目标实例是 [targetProfileId]：取得互斥量后与当前实例不一致时返回
     * [MaintenanceOutcome.TargetChanged]，不发送请求。前置条件仍为 [SessionState.Ready] 或
     * [SessionState.SetupRequired] 且有活动会话；调用前状态已改变时按业务失败返回。
     *
     * 成功后服务端立即清除 Cookie 并让旧令牌失效，因此先写内存缓存（新令牌立即生效）再写 `TokenVault`，
     * 随后重新握手。本机写入失败只记日志并作为 [MaintenanceOutcome.Completed.localSaveFailed] 返回，缓存
     * 保留新值供重试保存；握手失败只改变 [state]。
     */
    public suspend fun changeToken(
        targetProfileId: ProfileId,
        newToken: Secret,
    ): MaintenanceOutcome<Unit> =
        mutex.withLock {
            check(!closed) { "控制器已关闭，不能修改访问令牌" }
            if (!isCurrentProfile(targetProfileId)) {
                return@withLock MaintenanceOutcome.TargetChanged
            }
            val api: AuthApi = maintenanceApi()
            when (val result: ApiResult<MessageResponseDto> = api.updateToken(UpdateTokenRequestDto(newToken = newToken))) {
                is ApiResult.Success -> {
                    credentialCache.replace(newToken)
                    ephemeralCredentialProfile = null
                    val saved: Boolean = saveStoredCredential(newToken)
                    handshake(preserveCachedCredential = !saved)
                    MaintenanceOutcome.Completed(
                        value = Unit,
                        localSaveFailed = !saved,
                        sessionState = mutableState.value,
                    )
                }

                is ApiResult.Failure -> {
                    MaintenanceOutcome.Failed(result.error)
                }
            }
        }

    /**
     * 重新生成访问令牌（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 目标与前置条件同 [changeToken]。新令牌只出现在响应体中：写入内存缓存后交给 [issuedCredential] 供
     * 凭证展示，再写 `TokenVault` 并重新握手。
     */
    public suspend fun regenerateToken(targetProfileId: ProfileId): MaintenanceOutcome<Secret> =
        mutex.withLock {
            check(!closed) { "控制器已关闭，不能重新生成访问令牌" }
            if (!isCurrentProfile(targetProfileId)) {
                return@withLock MaintenanceOutcome.TargetChanged
            }
            val api: AuthApi = maintenanceApi()
            when (val result: ApiResult<RegenerateTokenResponseDto> = api.regenerateToken()) {
                is ApiResult.Success -> {
                    val newToken: Secret = result.value.token
                    credentialCache.replace(newToken)
                    ephemeralCredentialProfile = null
                    mutableIssuedCredential.value = newToken
                    val saved: Boolean = saveStoredCredential(newToken)
                    handshake(preserveCachedCredential = !saved)
                    MaintenanceOutcome.Completed(
                        value = newToken,
                        localSaveFailed = !saved,
                        sessionState = mutableState.value,
                    )
                }

                is ApiResult.Failure -> {
                    MaintenanceOutcome.Failed(result.error)
                }
            }
        }

    /**
     * 只把内存中已经生效的凭证写入本机存储，不发送服务器请求（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 服务器已改令牌而本机保存失败后，界面用这个动作重试保存。没有内存凭证时按业务失败返回。
     */
    public suspend fun saveCachedCredential(targetProfileId: ProfileId): ApiResult<Unit> =
        mutex.withLock {
            check(!closed) { "控制器已关闭，不能保存凭证" }
            if (!isCurrentProfile(targetProfileId)) {
                return@withLock ApiResult.Failure(
                    ApiError.Business(CREDENTIAL_STORE_SUMMARY, TARGET_CHANGED_MESSAGE),
                )
            }
            val cached: Secret? = credentialCache.currentSecret()
            if (cached == null) {
                return@withLock ApiResult.Failure(
                    ApiError.Business(CREDENTIAL_STORE_SUMMARY, "内存中没有待保存的凭证"),
                )
            }
            if (saveStoredCredential(cached)) {
                ephemeralCredentialProfile = null
                ApiResult.Success(Unit)
            } else {
                ApiResult.Failure(ApiError.Business(CREDENTIAL_STORE_SUMMARY, "凭证写入本机存储失败"))
            }
        }

    /**
     * 标记首次配置已完成（docs/ARCHITECTURE.md §6.2、§6.3）。
     *
     * 前置条件：状态为 [SessionState.SetupRequired] 且 `customTokenRequired` 为 false；不满足时抛出
     * [IllegalStateException]。成功后重新握手：首次配置已完成而令牌仍是临时值时进入
     * `customTokenRequired = true` 的 [SessionState.SetupRequired]，仍是临时令牌的实例不能进入 `Ready`。
     */
    public suspend fun completeSetup(): ApiResult<Unit> =
        mutex.withLock {
            val current: SessionState = mutableState.value
            check(
                current is SessionState.SetupRequired && !current.customTokenRequired,
            ) {
                "完成首次配置要求状态为 SetupRequired 且不需要自定义令牌：当前状态 $current"
            }
            val api: AuthApi = maintenanceApi()
            when (val result: ApiResult<MessageResponseDto> = api.completeSetup()) {
                is ApiResult.Success -> {
                    handshake()
                    ApiResult.Success(Unit)
                }

                is ApiResult.Failure -> {
                    result
                }
            }
        }

    /**
     * 重置首次配置状态（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 目标与前置条件同 [changeToken]。[resetToken] 为 true 时服务端同时换新临时令牌，新令牌只在响应的
     * `Set-Cookie` 中下发：请求期间进入接收状态，请求结束后取出并先写内存缓存再写 `TokenVault`，
     * 随后重新握手（进入 [SessionState.SetupRequired]）。返回值只反映重置请求、凭证接收与本地写入。
     */
    public suspend fun resetSetup(
        targetProfileId: ProfileId,
        resetToken: Boolean,
    ): MaintenanceOutcome<Unit> =
        mutex.withLock {
            check(!closed) { "控制器已关闭，不能重置首次配置" }
            if (!isCurrentProfile(targetProfileId)) {
                return@withLock MaintenanceOutcome.TargetChanged
            }
            val api: AuthApi = maintenanceApi()
            if (resetToken) {
                credentialCache.beginReceiving()
            }
            // 请求结束就退出接收状态：其他请求（含 auth/verify 成功时下发的同值 Cookie）不再被记录。
            var received: Secret? = null
            val result: ApiResult<MessageResponseDto> =
                try {
                    api.resetSetup(ResetSetupRequestDto(resetPassword = resetToken))
                } finally {
                    if (resetToken) {
                        received = credentialCache.endReceiving()
                    }
                }
            if (result is ApiResult.Failure) {
                return@withLock MaintenanceOutcome.Failed(result.error)
            }
            val issued: Secret? = received
            if (resetToken && issued == null) {
                // 服务端已换新令牌但没有下发凭证：本地无法继续使用该实例。
                transitionTo(SessionState.NeedsLogin())
                return@withLock MaintenanceOutcome.Failed(
                    ApiError.Contract(RESET_SETUP_SUMMARY, "重置成功但响应没有下发新令牌"),
                )
            }
            val saved: Boolean = issued == null || saveStoredCredential(issued)
            if (saved) {
                ephemeralCredentialProfile = null
            }
            handshake(preserveCachedCredential = !saved)
            MaintenanceOutcome.Completed(
                value = Unit,
                localSaveFailed = !saved,
                sessionState = mutableState.value,
            )
        }

    /**
     * 删除实例档案（docs/ARCHITECTURE.md §8 第 4 条、§6.2 的状态转移）。
     *
     * 删除当前实例时有活动会话则先做不发状态事件的内部登出（`auth/logout` 与清凭证），随后删除凭证与
     * 档案，再由 [handshake] 发布 [SessionState.NoProfile] 并关闭会话：`NoProfile` 不要求会话，避免经过
     * [SessionState.NeedsLogin] 产生非法中间状态。删除其他实例只删除凭证与档案，状态不变。
     * 凭证删除失败只记日志；[ProfileStore] 的 `IOException` 原样抛出，此时状态仍是删除前的值。
     */
    public suspend fun deleteProfile(id: ProfileId) {
        mutex.withLock {
            val current: BackendProfile? = profileStore.currentProfile()
            if (current != null && current.id == id) {
                deleteCurrentProfile(current)
            } else {
                deleteOtherProfile(id)
            }
        }
    }

    /** 取消内部 scope、关闭会话并清空内存缓存；重复调用不报错，之后控制器不再可用。 */
    override fun close() {
        closed = true
        scope.cancel()
        closeSession()
        credentialCache.replace(null)
        ephemeralCredentialProfile = null
    }

    /**
     * 执行一次握手。
     *
     * [preserveCachedCredential] 为 true 时保留内存缓存中已有的凭证：令牌刚更换而本机写入失败时，
     * 缓存中的新令牌是唯一可用的凭证，不能被 vault 里的旧值覆盖（docs/ARCHITECTURE.md §6.3 第 5 条）。
     */
    private suspend fun handshake(preserveCachedCredential: Boolean = false) {
        // 调用方必须持有 mutex。
        if (closed) {
            return
        }
        val startedAt: Instant = clock.now()
        try {
            runHandshake(preserveCachedCredential)
        } finally {
            val elapsedMillis: Long = Duration.between(startedAt, clock.now()).toMillis()
            logger.debug("握手处理结束，用时 $elapsedMillis 毫秒")
        }
    }

    private suspend fun runHandshake(preserveCachedCredential: Boolean) {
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
        if (!preserveCachedCredential && ephemeralCredentialProfile != profile.id) {
            val storedCredential: Secret? =
                try {
                    tokenVault.read(profile.credential)
                } catch (error: IOException) {
                    logger.error("读取本机凭证失败，按无凭证继续", error)
                    null
                } catch (error: GeneralSecurityException) {
                    logger.error("读取本机凭证失败，按无凭证继续", error)
                    null
                }
            // 读取期间可能已关闭：关闭会清空缓存，读取结果不能再写回。
            if (closed) {
                return
            }
            credentialCache.replace(storedCredential)
            // 写入与关闭并发时，关闭的清空可能先于这里的写入；关闭后再清一次，避免留下过期凭证。
            if (closed) {
                credentialCache.replace(null)
            }
        }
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
                    val error: ApiError = authCheck.error
                    val rejected: Boolean = error.isCredentialRejection()
                    if (rejected) {
                        // auth/check 明确拒绝凭证时保留会话，让登录页用 /auth/verify 的结果展示访问令牌错误。
                        val message: String? =
                            (error as? ApiError.Business)?.message ?: (error as? ApiError.Http)?.message
                        adoptSession(session)
                        transitionTo(SessionState.NeedsLogin(message = message))
                    } else {
                        failHandshake(profile = profile, session = session, error = error)
                    }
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

        val setupStatus: SetupStatusDto =
            when (val result: ApiResult<SetupStatusDto> = api.setupStatus()) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = result.error)
                    return
                }

                is ApiResult.Success -> {
                    result.value
                }
            }
        adoptSession(session)
        if (setupStatus.isSetupRequired()) {
            transitionTo(
                SessionState.SetupRequired(
                    customTokenRequired = setupStatus.isCustomTokenRequired(),
                    firstSetup = setupStatus.isFirstSetup,
                ),
            )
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
                        SessionState.Unreachable(failure = error.failure)
                    }
                }

                else -> {
                    SessionState.Unreachable(failure = null)
                }
            }
        if (next.requiresSession()) {
            adoptSession(session)
        }
        transitionTo(next)
    }

    private suspend fun acceptToken(
        token: Secret,
        rememberToken: Boolean,
    ): ApiResult<Unit> {
        val profile: BackendProfile = profileStore.currentProfile() ?: error("没有当前实例档案，不能保存凭证")
        if (rememberToken) {
            val stored: Boolean = writeStoredCredential(ref = profile.credential, secret = token)
            if (!stored) {
                ephemeralCredentialProfile = profile.id
                credentialCache.replace(token)
                return ApiResult.Failure(ApiError.Business(CREDENTIAL_STORE_SUMMARY, "凭证写入本机存储失败"))
            }
            ephemeralCredentialProfile = null
        } else {
            deleteStoredCredential(profile.credential)
            ephemeralCredentialProfile = profile.id
        }
        credentialCache.replace(token)
        // 登录成功后重新握手：新会话在请求时才能带上 Cookie（docs/ARCHITECTURE.md §6.3 第 2 条）。
        handshake(preserveCachedCredential = !rememberToken)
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
        // 关闭与登出并发时不再访问已关闭的会话，也不发布状态。
        if (closed) {
            return
        }
        val session: BackendSession =
            mutableActiveSession.value ?: error("登出要求存在活动会话：当前状态 ${mutableState.value}")
        when (val result: ApiResult<MessageResponseDto> = session.api(AuthApi::class).logout()) {
            is ApiResult.Success -> logger.info("登出请求完成")
            is ApiResult.Failure -> logger.warn("登出请求失败：${result.error}")
        }
        credentialCache.replace(null)
        ephemeralCredentialProfile = null
        transitionTo(SessionState.NeedsLogin())
    }

    /**
     * 删除本地凭证。删除失败只记日志：实例删除已经完成，不能因为 vault 故障而中止
     * （`TokenVault.delete` 的可靠性约定见该接口的 KDoc）。
     */
    private suspend fun deleteStoredCredential(ref: CredentialRef) {
        try {
            tokenVault.delete(ref)
        } catch (error: IOException) {
            logger.error("删除本地凭证失败", error)
        } catch (error: GeneralSecurityException) {
            logger.error("删除本地凭证失败", error)
        }
    }

    /** 令牌管理与首次配置完成共用前置条件：状态为 Ready 或 SetupRequired 且存在活动会话。 */
    private fun maintenanceApi(): AuthApi {
        check(!closed) { "控制器已关闭，不能管理访问令牌" }
        val current: SessionState = mutableState.value
        check(current is SessionState.Ready || current is SessionState.SetupRequired) {
            "令牌管理要求状态为 Ready 或 SetupRequired：当前状态 $current"
        }
        val session: BackendSession = mutableActiveSession.value ?: error("令牌管理要求存在活动会话")
        return session.api(AuthApi::class)
    }

    /** [id] 是否仍是当前实例；维护动作在取得互斥量之后用它核对目标。 */
    private suspend fun isCurrentProfile(id: ProfileId): Boolean = profileStore.currentProfile()?.id == id

    /** 连接参数是否变化到需要重新握手；只改显示名称时为 false。 */
    private fun connectionChanged(
        existing: BackendProfile,
        profile: BackendProfile,
        token: Secret?,
    ): Boolean =
        token != null ||
            existing.endpoint != profile.endpoint ||
            existing.trustPolicy != profile.trustPolicy ||
            existing.cleartextAcknowledged != profile.cleartextAcknowledged

    /**
     * 把已经生效的令牌写入 `TokenVault`（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 写入失败只记日志并返回 false，调用方保留内存缓存中的新令牌并提示重试保存：服务端已让旧令牌失效，
     * 清掉新令牌会让本机彻底失去访问权限。
     */
    private suspend fun saveStoredCredential(secret: Secret): Boolean {
        val profile: BackendProfile = profileStore.currentProfile() ?: error("保存凭证要求存在当前实例档案")
        return writeStoredCredential(ref = profile.credential, secret = secret)
    }

    /** 按凭证引用写入本机存储；写入失败只记日志并返回 false。 */
    private suspend fun writeStoredCredential(
        ref: CredentialRef,
        secret: Secret,
    ): Boolean =
        try {
            tokenVault.write(ref = ref, secret = secret)
            true
        } catch (error: IOException) {
            logger.error("保存凭证失败", error)
            false
        } catch (error: GeneralSecurityException) {
            logger.error("保存凭证失败", error)
            false
        }

    /**
     * 删除当前实例：有活动会话先做不发状态事件的内部登出，随后删除凭证与档案，由 [handshake] 发布
     * [SessionState.NoProfile]（docs/ARCHITECTURE.md §6.2 第 6 条）。
     */
    private suspend fun deleteCurrentProfile(profile: BackendProfile) {
        val session: BackendSession? = mutableActiveSession.value
        if (session != null) {
            when (val result: ApiResult<MessageResponseDto> = session.api(AuthApi::class).logout()) {
                is ApiResult.Success -> logger.info("删除实例前的登出请求完成")
                is ApiResult.Failure -> logger.warn("删除实例前的登出请求失败：${result.error}")
            }
            credentialCache.replace(null)
        }
        ephemeralCredentialProfile = null
        deleteStoredCredential(profile.credential)
        profileStore.delete(profile.id)
        profileHistoryCleanup.deleteProfileHistory(profile.id)
        handshake()
    }

    /** 删除其他实例：只删除凭证、档案与本地历史记录，当前会话与状态不变。 */
    private suspend fun deleteOtherProfile(id: ProfileId) {
        if (ephemeralCredentialProfile == id) {
            ephemeralCredentialProfile = null
        }
        val profile: BackendProfile? =
            profileStore
                .profiles
                .first()
                .firstOrNull { candidate -> candidate.id == id }
        if (profile == null) {
            logger.warn("要删除的实例不在档案列表中：${id.value}")
            return
        }
        deleteStoredCredential(profile.credential)
        profileStore.delete(id)
        profileHistoryCleanup.deleteProfileHistory(id)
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
        // 关闭后到达的鉴权事件不再发布状态（事件处理函数可能在 close 之前已开始执行）。
        if (closed) {
            return
        }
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
            is SessionState.NeedsLogin, is SessionState.Ready, is SessionState.SetupRequired -> true

            SessionState.NoProfile,
            SessionState.Connecting,
            SessionState.LocalNetworkPermissionRequired,
            SessionState.NotMaiBot,
            is SessionState.Unreachable,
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

/** 维护请求的摘要；只在由客户端构造的失败（凭证未下发、本机写入失败、目标变化）中使用（§9.1 第 3 条）。 */
private val AUTH_UPDATE_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/update")

private val AUTH_REGENERATE_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/regenerate")

private val RESET_SETUP_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/setup/reset")

/** 本机凭证存储的摘要：这个动作没有请求，摘要只表达失败发生的环节。 */
private val CREDENTIAL_STORE_SUMMARY: RequestSummary = RequestSummary(method = "LOCAL", pathTemplate = "token-vault")

/** 目标实例已经切换时的业务失败说明。 */
private const val TARGET_CHANGED_MESSAGE: String = "目标实例已切换，本次操作没有发送"
