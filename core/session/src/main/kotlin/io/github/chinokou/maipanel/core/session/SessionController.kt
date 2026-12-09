package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.isCredentialRejection
import io.github.chinokou.maipanel.core.common.security.Secret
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
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryReportDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryResponseDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeRuntimeProfileDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeTopologyGraphDto
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.compat.classify
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ConnectionProfileType
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyStore
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelFlags
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelHandle
import io.github.chinokou.maipanel.core.network.bridge.normalizeBridgePeerUri
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * 当前凭证的内存缓存（docs/ARCHITECTURE.md §6.1 第 1 条、§9.1）。
 *
 * `SessionController` 是唯一的写者；请求管线经 [SecretProvider] 在每次请求时读取它。内存缓存与
 * `profiles` 表是凭证仅有的保存处，凭证不进入日志与界面状态。
 *
 * 装配方把它同时交给 `BackendSessionFactory`（作为 `SecretProvider` 与 [IssuedSecretSink]）与
 * `SessionController`（作为缓存），两者因此引用同一份凭证。平时 [accept] 忽略服务端签发的值；
 * 重置首次配置并换新令牌、以及隧道桥接签发 `mpbs1.` 设备会话凭证的请求期间进入接收状态，请求结束后由控制器取出收到的值。
 */
public class SessionCredentialCache :
    SecretProvider,
    IssuedSecretSink {
    private val reference: AtomicReference<Secret?> = AtomicReference<Secret?>(null)

    /** 是否在接收签发凭证；重置首次配置或桥接会话换发凭证的请求期间为 true。 */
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
    private val credentialCache: SessionCredentialCache,
    private val sessionFactory: BackendSessionFactory,
    private val authEvents: AuthEvents,
    private val localNetworkGate: LocalNetworkGate,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val clock: Clock,
    private val bridgeKeyStore: BridgeKeyStore? = null,
    private val bridgeTelemetryIntervalMillis: Long = BRIDGE_TELEMETRY_REPORT_INTERVAL_MS,
) : AutoCloseable {
    private val mutex: Mutex = Mutex()

    /** 终止标志：置位后握手不再建立会话、状态转移不再发布（`close` 之后控制器不再可用）。 */
    @Volatile
    private var closed: Boolean = false

    /** 当前持有互斥量且正在执行握手或登录的协程任务，用于响应用户主动取消。 */
    private val activeOperationJob: AtomicReference<Job?> = AtomicReference<Job?>(null)

    private val mutableState: MutableStateFlow<SessionState> = MutableStateFlow<SessionState>(SessionState.NoProfile)

    /** 会话状态；状态转移只由本类执行（docs/ARCHITECTURE.md §6.2 第 4 条）。 */
    public val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private val mutableReadyTarget = MutableStateFlow<ReadyTarget?>(null)
    internal val readyTarget: StateFlow<ReadyTarget?> = mutableReadyTarget.asStateFlow()

    private val mutableReadyProfileId: MutableStateFlow<ProfileId?> = MutableStateFlow(null)

    /** 宿主机经 `POST /_bridge/v1/telemetry` 回传的全网 EasyTier 拓扑图；非桥接会话或未取得时为 `null`。 */
    private val mutableBridgeTopology: MutableStateFlow<BridgeTopologyGraphDto?> = MutableStateFlow(null)
    public val bridgeTopology: StateFlow<BridgeTopologyGraphDto?> = mutableBridgeTopology.asStateFlow()

    /** 当前已就绪会话所属的实例 id；仅在 [SessionState.Ready] 时非空，切换实例写入新当前项时不提前变化。 */
    public val readyProfileId: StateFlow<ProfileId?> = mutableReadyProfileId.asStateFlow()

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
        if (bridgeTelemetryIntervalMillis > 0L) {
            scope.launch(dispatchers.io) {
                mutableReadyTarget.collectLatest { target ->
                    if (target != null && target.profile.isBridge) {
                        runBridgeTelemetryReportLoop(target.session)
                    } else {
                        mutableBridgeTopology.value = null
                    }
                }
            }
        }
    }

    /** 立即向宿主机上报一次客户端遥测并更新全网拓扑快照（供界面主动刷新调用）。 */
    public suspend fun refreshBridgeTelemetryNow() {
        val target: ReadyTarget = mutableReadyTarget.value ?: return
        if (!target.profile.isBridge || closed) {
            return
        }
        withContext(dispatchers.io) {
            reportBridgeTelemetryOnce(target.session)
        }
    }

    private suspend fun runBridgeTelemetryReportLoop(session: BackendSession) {
        while (!closed) {
            reportBridgeTelemetryOnce(session)
            delay(bridgeTelemetryIntervalMillis)
        }
    }

    private suspend fun reportBridgeTelemetryOnce(session: BackendSession) {
        val report: BridgeClientTelemetryReportDto =
            session.readBridgeTunnelTelemetry()?.toClientReportDto() ?: return
        when (val result: ApiResult<BridgeClientTelemetryResponseDto>? = session.reportBridgeTelemetry(report)) {
            is ApiResult.Success -> {
                val topology: BridgeTopologyGraphDto? = result.value.topology?.takeIf { it.available }
                if (topology != null && mutableActiveSession.value === session) {
                    mutableBridgeTopology.value = topology
                }
            }

            is ApiResult.Failure -> {
                logger.debug("远程隧道遥测上报跳过：${result.error}")
            }

            null -> {}
        }
    }

    /** 按当前档案执行握手并发布状态。 */
    public suspend fun connect() {
        withContext(dispatchers.io) {
            mutex.withLock { handshake() }
        }
    }

    /** 重新执行握手；用于本地网络授权后的重试、网络恢复后的重连与首次配置向导完成之后。 */
    public suspend fun retry() {
        withContext(dispatchers.io) {
            mutex.withLock { handshake() }
        }
    }

    /**
     * 主动取消正在进行的握手或登录请求。
     *
     * 中止在途网络调用与远程隧道等待，退出连接状态并平静回到空闲态，不发布错误状态；
     * 当前没有进行中的连接操作时为空操作。
     */
    public fun cancelConnection() {
        val job: Job? = activeOperationJob.get()
        if (job != null) {
            logger.info("用户取消当前连接或登录流程")
            job.cancel(CancellationException("用户取消连接"))
        }
    }

    /**
     * 提交用户输入的访问令牌或待续签的桥接会话凭证（docs/ARCHITECTURE.md §6.3 第 2 条）。
     *
     * 前置条件：状态为 [SessionState.NeedsLogin] 且存在活动会话；不满足时抛出 [IllegalStateException]。
     * 直连档案成功后把提交的令牌写入档案并重新握手；隧道桥接档案必须采用响应 `Set-Cookie` 下发的
     * `mpbs1.` 设备会话凭证入库，绝不持久化明文令牌。
     * [rememberToken] 为 false 时凭证只留在内存缓存，不写入档案。
     */
    public suspend fun login(
        token: Secret,
        rememberToken: Boolean = true,
    ): ApiResult<Unit> =
        withContext(dispatchers.io) {
            mutex.withLock {
                withCancellableOperation {
                    val session: BackendSession = activeSessionForLogin()
                    val profile: BackendProfile = profileStore.currentProfile() ?: error("没有当前实例档案，不能提交登录")
                    val api: AuthApi = session.api(AuthApi::class)
                    val (result: ApiResult<VerifyResponseDto>, received: Secret?) =
                        executeWithCredentialReceiving(enabled = profile.isBridge) {
                            api.verify(VerifyRequestDto(token = token))
                        }
                    when (result) {
                        is ApiResult.Success -> {
                            if (profile.isBridge) {
                                val issued: Secret =
                                    received
                                        ?: return@withCancellableOperation ApiResult.Failure(
                                            ApiError.Contract(VERIFY_SUMMARY, "桥接登录成功但响应缺少设备会话凭证"),
                                        )
                                acceptToken(token = issued, rememberToken = rememberToken)
                            } else {
                                acceptToken(token = token, rememberToken = rememberToken)
                            }
                        }

                        is ApiResult.Failure -> {
                            rejectToken(result.error)
                        }
                    }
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
        withContext(dispatchers.io) {
            mutex.withLock {
                logoutLocked()
            }
        }
    }

    /** 切换当前实例：先写入当前项，再关闭旧会话并执行握手；不存在的 id 在关闭任何会话之前抛出。 */
    public suspend fun selectProfile(id: ProfileId) {
        withContext(dispatchers.io) {
            mutex.withLock {
                profileStore.setCurrent(id)
                ephemeralCredentialProfile = ephemeralCredentialProfile?.takeIf { current -> current == id }
                handshake()
            }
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
        connectImmediately: Boolean = true,
    ): ProfileSaveOutcome =
        withContext(dispatchers.io) {
            mutex.withLock {
                check(!closed) { "控制器已关闭，不能保存实例档案" }
                val existing: BackendProfile? =
                    profileId?.let { id -> profileStore.profiles.first().firstOrNull { profile -> profile.id == id } }
                require(profileId == null || existing != null) { "编辑的实例不存在：${profileId?.value}" }
                val id: ProfileId = existing?.id ?: ProfileId(UUID.randomUUID().toString())
                val storedToken: Secret? =
                    when {
                        !rememberToken -> null
                        connectionToken != null -> connectionToken
                        else -> existing?.accessToken
                    }
                val profile: BackendProfile =
                    BackendProfile(
                        id = id,
                        displayName = displayName,
                        endpoint = endpoint,
                        trustPolicy = trustPolicy,
                        cleartextAcknowledged = cleartextAcknowledged,
                        accessToken = storedToken,
                        autoLogin = autoLogin,
                    )
                profileStore.upsert(profile)
                var sessionState: SessionState? = null
                if (connectImmediately) {
                    if (connectionToken != null) {
                        credentialCache.replace(connectionToken)
                        ephemeralCredentialProfile = if (rememberToken) null else id
                    } else if (!rememberToken) {
                        ephemeralCredentialProfile = id
                    }
                    when {
                        existing == null -> {
                            profileStore.setCurrent(id)
                            handshake()
                            sessionState = mutableState.value
                        }

                        isCurrentProfile(id) -> {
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
                }
                ProfileSaveOutcome(
                    profile = profile,
                    sessionState = sessionState,
                )
            }
        }

    /**
     * 保存远程接入桥实例档案；[connectImmediately] 为 true 时在同一互斥量内切换当前项并建立会话，
     * 若传入了配对阶段移交的 [reuseTunnelHandle] 则免重启直接复用同一 EasyTier 隧道。
     */
    public suspend fun saveBridgeProfile(
        profileId: ProfileId?,
        displayName: String,
        bridgeConfig: BridgeConfig,
        connectionToken: Secret? = null,
        autoLogin: Boolean = false,
        rememberToken: Boolean = true,
        connectImmediately: Boolean = true,
        reuseTunnelHandle: BridgeTunnelHandle? = null,
    ): ProfileSaveOutcome =
        withContext(dispatchers.io) {
            mutex.withLock {
                var handedOffHandle: BridgeTunnelHandle? = reuseTunnelHandle
                try {
                    check(!closed) { "控制器已关闭，不能保存实例档案" }
                    val existing: BackendProfile? =
                        profileId?.let { id -> profileStore.profiles.first().firstOrNull { profile -> profile.id == id } }
                    require(profileId == null || existing != null) { "编辑的实例不存在：${profileId?.value}" }
                    val id: ProfileId = existing?.id ?: ProfileId(UUID.randomUUID().toString())
                    val storedToken: Secret? =
                        when {
                            !rememberToken -> null
                            connectionToken != null -> connectionToken
                            else -> existing?.accessToken
                        }
                    val profile =
                        BackendProfile(
                            id = id,
                            displayName = displayName,
                            endpoint =
                                ServerEndpoint(
                                    scheme = Scheme.Https,
                                    host = bridgeConfig.sniHost,
                                    port = bridgeConfig.remotePort,
                                    basePath = "",
                                ),
                            trustPolicy = TrustPolicy.PinnedCertificate(bridgeConfig.pinnedFingerprintBytes()),
                            cleartextAcknowledged = false,
                            accessToken = storedToken,
                            autoLogin = autoLogin,
                            connectionType = ConnectionProfileType.Bridge,
                            bridgeConfig = bridgeConfig,
                        )
                    profileStore.upsert(profile)
                    var sessionState: SessionState? = null
                    if (connectImmediately) {
                        if (connectionToken != null) {
                            credentialCache.replace(connectionToken)
                            ephemeralCredentialProfile = if (rememberToken) null else id
                        } else if (!rememberToken) {
                            ephemeralCredentialProfile = id
                        }
                        when {
                            existing == null -> {
                                profileStore.setCurrent(id)
                                val handleToUse: BridgeTunnelHandle? = handedOffHandle
                                handedOffHandle = null
                                handshake(reuseBridgeTunnel = handleToUse)
                                sessionState = mutableState.value
                            }

                            isCurrentProfile(id) -> {
                                val reconnect: Boolean =
                                    connectionChanged(existing = existing, profile = profile, token = connectionToken) ||
                                        mutableState.value !is SessionState.Ready
                                if (reconnect) {
                                    val handleToUse: BridgeTunnelHandle? = handedOffHandle
                                    handedOffHandle = null
                                    handshake(reuseBridgeTunnel = handleToUse)
                                    sessionState = mutableState.value
                                }
                            }

                            else -> {}
                        }
                    }
                    ProfileSaveOutcome(
                        profile = profile,
                        sessionState = sessionState,
                    )
                } finally {
                    handedOffHandle?.close()
                }
            }
        }

    /**
     * 修改访问令牌（docs/ARCHITECTURE.md §6.3 第 5 条）。
     *
     * 成功后先更新内存缓存与本地档案中的凭证，再重新握手；隧道桥接档案只保存响应下发的 `mpbs1.` 设备会话凭证。
     */
    public suspend fun changeToken(
        targetProfileId: ProfileId,
        newToken: Secret,
    ): MaintenanceOutcome<Unit> =
        withContext(dispatchers.io) {
            mutex.withLock {
                check(!closed) { "控制器已关闭，不能修改访问令牌" }
                val profile: BackendProfile = profileStore.currentProfile() ?: return@withLock MaintenanceOutcome.TargetChanged
                if (profile.id != targetProfileId) {
                    return@withLock MaintenanceOutcome.TargetChanged
                }
                val api: AuthApi = maintenanceApi()
                val (result: ApiResult<MessageResponseDto>, received: Secret?) =
                    executeWithCredentialReceiving(enabled = profile.isBridge) {
                        api.updateToken(UpdateTokenRequestDto(newToken = newToken))
                    }
                when (result) {
                    is ApiResult.Success -> {
                        val tokenToStore: Secret =
                            if (profile.isBridge) {
                                received ?: run {
                                    credentialCache.replace(null)
                                    transitionTo(SessionState.NeedsLogin())
                                    return@withLock MaintenanceOutcome.Failed(
                                        ApiError.Contract(UPDATE_TOKEN_SUMMARY, "修改令牌成功但响应缺少设备会话凭证"),
                                    )
                                }
                            } else {
                                newToken
                            }
                        credentialCache.replace(tokenToStore)
                        ephemeralCredentialProfile = null
                        profileStore.updateAccessToken(targetProfileId, tokenToStore)
                        val reusedTunnel: BridgeTunnelHandle? = mutableActiveSession.value?.detachBridgeTunnelHandle()
                        handshake(reuseBridgeTunnel = reusedTunnel)
                        MaintenanceOutcome.Completed(
                            value = Unit,
                            sessionState = mutableState.value,
                        )
                    }

                    is ApiResult.Failure -> {
                        MaintenanceOutcome.Failed(result.error)
                    }
                }
            }
        }

    /**
     * 重新生成访问令牌（docs/ARCHITECTURE.md §6.3 第 5 条）。
     */
    public suspend fun regenerateToken(targetProfileId: ProfileId): MaintenanceOutcome<Secret> =
        withContext(dispatchers.io) {
            mutex.withLock {
                check(!closed) { "控制器已关闭，不能重新生成访问令牌" }
                val profile: BackendProfile = profileStore.currentProfile() ?: return@withLock MaintenanceOutcome.TargetChanged
                if (profile.id != targetProfileId) {
                    return@withLock MaintenanceOutcome.TargetChanged
                }
                val api: AuthApi = maintenanceApi()
                val (result: ApiResult<RegenerateTokenResponseDto>, received: Secret?) =
                    executeWithCredentialReceiving(enabled = profile.isBridge) {
                        api.regenerateToken()
                    }
                when (result) {
                    is ApiResult.Success -> {
                        val newToken: Secret = result.value.token
                        mutableIssuedCredential.value = newToken
                        val tokenToStore: Secret =
                            if (profile.isBridge) {
                                received ?: run {
                                    credentialCache.replace(null)
                                    transitionTo(SessionState.NeedsLogin())
                                    return@withLock MaintenanceOutcome.Failed(
                                        ApiError.Contract(REGENERATE_TOKEN_SUMMARY, "重新生成令牌成功但响应缺少设备会话凭证"),
                                    )
                                }
                            } else {
                                newToken
                            }
                        credentialCache.replace(tokenToStore)
                        ephemeralCredentialProfile = null
                        profileStore.updateAccessToken(targetProfileId, tokenToStore)
                        val reusedTunnel: BridgeTunnelHandle? = mutableActiveSession.value?.detachBridgeTunnelHandle()
                        handshake(reuseBridgeTunnel = reusedTunnel)
                        MaintenanceOutcome.Completed(
                            value = newToken,
                            sessionState = mutableState.value,
                        )
                    }

                    is ApiResult.Failure -> {
                        MaintenanceOutcome.Failed(result.error)
                    }
                }
            }
        }

    /**
     * 标记首次配置已完成（docs/ARCHITECTURE.md §6.2、§6.3）。
     */
    public suspend fun completeSetup(): ApiResult<Unit> =
        withContext(dispatchers.io) {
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
                        val reusedTunnel: BridgeTunnelHandle? = mutableActiveSession.value?.detachBridgeTunnelHandle()
                        handshake(reuseBridgeTunnel = reusedTunnel)
                        ApiResult.Success(Unit)
                    }

                    is ApiResult.Failure -> {
                        result
                    }
                }
            }
        }

    /**
     * 重置首次配置状态（docs/ARCHITECTURE.md §6.3 第 5 条）。
     */
    public suspend fun resetSetup(
        targetProfileId: ProfileId,
        resetToken: Boolean,
    ): MaintenanceOutcome<Unit> =
        withContext(dispatchers.io) {
            mutex.withLock {
                check(!closed) { "控制器已关闭，不能重置首次配置" }
                if (!isCurrentProfile(targetProfileId)) {
                    return@withLock MaintenanceOutcome.TargetChanged
                }
                val api: AuthApi = maintenanceApi()
                val (result: ApiResult<MessageResponseDto>, received: Secret?) =
                    executeWithCredentialReceiving(enabled = resetToken) {
                        api.resetSetup(ResetSetupRequestDto(resetPassword = resetToken))
                    }
                if (result is ApiResult.Failure) {
                    return@withLock MaintenanceOutcome.Failed(result.error)
                }
                val issued: Secret? = received
                if (resetToken && issued == null) {
                    transitionTo(SessionState.NeedsLogin())
                    return@withLock MaintenanceOutcome.Failed(
                        ApiError.Contract(RESET_SETUP_SUMMARY, "重置成功但响应没有下发新令牌"),
                    )
                }
                if (issued != null) {
                    credentialCache.replace(issued)
                    ephemeralCredentialProfile = null
                    profileStore.updateAccessToken(targetProfileId, issued)
                }
                val reusedTunnel: BridgeTunnelHandle? = mutableActiveSession.value?.detachBridgeTunnelHandle()
                handshake(reuseBridgeTunnel = reusedTunnel)
                MaintenanceOutcome.Completed(
                    value = Unit,
                    sessionState = mutableState.value,
                )
            }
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
        withContext(dispatchers.io) {
            mutex.withLock {
                val current: BackendProfile? = profileStore.currentProfile()
                if (current != null && current.id == id) {
                    deleteCurrentProfile(current)
                } else {
                    deleteOtherProfile(id)
                }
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
    private suspend fun handshake(
        preserveCachedCredential: Boolean = false,
        reuseBridgeTunnel: BridgeTunnelHandle? = null,
    ) {
        // 调用方必须持有 mutex。
        if (closed) {
            reuseBridgeTunnel?.close()
            return
        }
        val startedAt: Instant = clock.now()
        try {
            withCancellableOperation {
                runHandshake(
                    preserveCachedCredential = preserveCachedCredential,
                    reuseBridgeTunnel = reuseBridgeTunnel,
                )
            }
        } finally {
            val elapsedMillis: Long = Duration.between(startedAt, clock.now()).toMillis()
            logger.debug("握手处理结束，用时 $elapsedMillis 毫秒")
        }
    }

    private suspend inline fun <T> withCancellableOperation(block: suspend () -> T): T {
        val currentJob: Job? = currentCoroutineContext()[Job]
        val previous: Job? = activeOperationJob.getAndSet(currentJob)
        return try {
            block()
        } finally {
            activeOperationJob.compareAndSet(currentJob, previous)
        }
    }

    private suspend fun runHandshake(
        preserveCachedCredential: Boolean,
        reuseBridgeTunnel: BridgeTunnelHandle? = null,
    ) {
        var unusedTunnel: BridgeTunnelHandle? = reuseBridgeTunnel
        try {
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
                if (closed) {
                    return
                }
                credentialCache.replace(profile.accessToken)
                if (closed) {
                    credentialCache.replace(null)
                }
            }
            // 关闭之后不再建立新会话，进行中的握手到此结束。
            if (closed) {
                return
            }
            val session: BackendSession =
                if (profile.isBridge) {
                    val bridgeConfig: BridgeConfig = requireNotNull(profile.bridgeConfig)
                    val handleToAdopt: BridgeTunnelHandle? = unusedTunnel
                    unusedTunnel = null
                    try {
                        sessionFactory.createBridge(config = bridgeConfig, reuseTunnelHandle = handleToAdopt)
                    } catch (error: IOException) {
                        logger.error("远程隧道建立失败", error)
                        transitionTo(SessionState.Unreachable(failure = NetworkFailure.Unreachable))
                        return
                    }
                } else {
                    sessionFactory.create(
                        endpoint = profile.endpoint,
                        trustPolicy = profile.trustPolicy,
                        cleartextAcknowledged = profile.cleartextAcknowledged,
                    )
                }
            var currentSession: BackendSession = session
            var currentProfile: BackendProfile = profile
            try {
                val healthApi: AuthApi = currentSession.api(AuthApi::class)
                val healthResult: ApiResult<HealthDto> = fetchHealthWithBridgeWarmup(profile = currentProfile, api = healthApi)
                if (currentProfile.isBridge && healthResult is ApiResult.Success && !closed) {
                    val updatedProfile: BackendProfile? = syncBridgeRuntimeProfile(profile = currentProfile, session = currentSession)
                    if (updatedProfile != null && updatedProfile != currentProfile && !closed) {
                        currentProfile = updatedProfile
                        val refreshedBridge: BridgeConfig = requireNotNull(currentProfile.bridgeConfig)
                        currentSession.close()
                        currentSession =
                            try {
                                sessionFactory.createBridge(refreshedBridge)
                            } catch (error: IOException) {
                                logger.error("应用新隧道配置重连失败", error)
                                transitionTo(SessionState.Unreachable(failure = NetworkFailure.Unreachable))
                                return
                            }
                        val refreshedHealth: ApiResult<HealthDto> =
                            fetchHealthWithBridgeWarmup(profile = currentProfile, api = currentSession.api(AuthApi::class))
                        runHandshakeRequests(profile = currentProfile, session = currentSession, initialHealthResult = refreshedHealth)
                        return
                    }
                }
                runHandshakeRequests(profile = currentProfile, session = currentSession, initialHealthResult = healthResult)
            } finally {
                // 没有转为活动会话的会话（失败或取消分支）在这里释放。
                if (mutableActiveSession.value !== currentSession) {
                    currentSession.close()
                }
            }
        } catch (cancelled: CancellationException) {
            if (mutableState.value is SessionState.Connecting) {
                transitionTo(SessionState.NoProfile)
            }
            throw cancelled
        } finally {
            unusedTunnel?.close()
        }
    }

    private suspend fun syncBridgeRuntimeProfile(
        profile: BackendProfile,
        session: BackendSession,
    ): BackendProfile? {
        val currentConfig: BridgeConfig = profile.bridgeConfig ?: return null
        val response: ApiResult<BridgeRuntimeProfileDto> = session.fetchBridgeRuntimeProfile() ?: return null
        if (response !is ApiResult.Success) {
            return null
        }
        val dto: BridgeRuntimeProfileDto = response.value
        val nextFlags: BridgeTunnelFlags =
            dto.tunnelFlags?.let(BridgeTunnelFlags::fromDto) ?: currentConfig.tunnelFlags
        val nextPeers: List<String> =
            dto.peers
                .map(::normalizeBridgePeerUri)
                .filter(String::isNotEmpty)
                .distinct()
                .ifEmpty { currentConfig.peers }
        val updatedConfig: BridgeConfig =
            currentConfig.copy(
                peers = nextPeers,
                tunnelFlags = nextFlags,
            )
        if (updatedConfig == currentConfig) {
            return null
        }
        val updatedProfile: BackendProfile = profile.copy(bridgeConfig = updatedConfig)
        try {
            profileStore.upsert(updatedProfile)
        } catch (error: IOException) {
            logger.warn("持久化宿主机下发的隧道配置失败：${error.message}")
            return null
        }
        logger.info("已同步宿主机下发的 EasyTier 传输配置与节点列表")
        return updatedProfile
    }

    private suspend fun runHandshakeRequests(
        profile: BackendProfile,
        session: BackendSession,
        initialHealthResult: ApiResult<HealthDto>,
    ) {
        val api: AuthApi = session.api(AuthApi::class)

        val healthResult: ApiResult<HealthDto> = initialHealthResult
        val serviceIsMaiBot: Boolean =
            when (healthResult) {
                is ApiResult.Failure -> {
                    failHandshake(profile = profile, session = session, error = healthResult.error)
                    return
                }

                is ApiResult.Success -> {
                    healthResult.value.isMaiBotWebUi()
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
                    if (classified == CoreSupport.BelowMinimum || classified == CoreSupport.Excluded) {
                        logger.warn("服务端版本 $coreVersion 不在支持集合中（结论：$classified）")
                        transitionTo(
                            SessionState.Incompatible(
                                serverVersion = coreVersion,
                                minSupported = CoreCompatibility.MIN_SUPPORTED,
                                maxSupported = CoreCompatibility.MAX_SUPPORTED,
                                excluded = classified == CoreSupport.Excluded,
                                excludedVersions = CoreCompatibility.EXCLUDED_VERSIONS.sorted(),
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
            transitionTo(
                SessionState.Ready(
                    compatibility = support,
                    serverVersion = coreVersion,
                ),
                ReadyTarget(profile, session),
            )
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
            profileStore.updateAccessToken(id = profile.id, accessToken = token)
            ephemeralCredentialProfile = null
        } else {
            profileStore.updateAccessToken(id = profile.id, accessToken = null)
            ephemeralCredentialProfile = profile.id
        }
        credentialCache.replace(token)
        // 桥接会话登录成功后移交并复用已有活跃隧道，不重复关闭与重启 EasyTier 实例。
        val reusedTunnel: BridgeTunnelHandle? = mutableActiveSession.value?.detachBridgeTunnelHandle()
        handshake(
            preserveCachedCredential = !rememberToken,
            reuseBridgeTunnel = reusedTunnel,
        )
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

    private suspend fun <T> executeWithCredentialReceiving(
        enabled: Boolean,
        block: suspend () -> ApiResult<T>,
    ): Pair<ApiResult<T>, Secret?> {
        if (enabled) {
            credentialCache.beginReceiving()
        }
        var received: Secret? = null
        val result: ApiResult<T> =
            try {
                block()
            } finally {
                if (enabled) {
                    received = credentialCache.endReceiving()
                }
            }
        return result to received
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
            existing.connectionType != profile.connectionType ||
            existing.bridgeConfig != profile.bridgeConfig ||
            existing.endpoint != profile.endpoint ||
            existing.trustPolicy != profile.trustPolicy ||
            existing.cleartextAcknowledged != profile.cleartextAcknowledged

    private suspend fun fetchHealthWithBridgeWarmup(
        profile: BackendProfile,
        api: AuthApi,
    ): ApiResult<HealthDto> {
        val maxAttempts: Int = if (profile.isBridge) BRIDGE_HEALTH_RETRY_COUNT else 1
        var result: ApiResult<HealthDto> = api.health()
        var attempt = 1
        while (attempt < maxAttempts && result is ApiResult.Failure) {
            val error: ApiError = result.error
            val retryable: Boolean =
                error is ApiError.Network && error.failure != NetworkFailure.UntrustedCertificate
            if (!retryable) {
                return result
            }
            delay(BRIDGE_HEALTH_RETRY_DELAY_MS)
            result = api.health()
            attempt += 1
        }
        return result
    }

    /**
     * 删除当前实例：有活动会话先做不发状态事件的内部登出，随后删除档案，由 [handshake] 发布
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
        profileStore.delete(profile.id)
        cleanupBridgeKey(profile)
        handshake()
    }

    /** 删除其他实例：删除档案，外键级联清理关联数据，当前会话与状态不变。 */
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
        profileStore.delete(id)
        cleanupBridgeKey(profile)
    }

    private fun cleanupBridgeKey(profile: BackendProfile) {
        val alias: String = profile.bridgeConfig?.keystoreAlias ?: return
        bridgeKeyStore?.deleteKeyPair(alias)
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
    @Synchronized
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
                mutableReadyTarget.value = null
                mutableReadyProfileId.value = null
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
    @Synchronized
    private fun transitionTo(
        next: SessionState,
        target: ReadyTarget? = null,
    ) {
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
        mutableReadyTarget.value = target
        mutableReadyProfileId.value = target?.profile?.id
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
        if (profile.isBridge) {
            false
        } else {
            localNetworkGate.check(profile.endpoint) == LocalNetworkAccess.PermissionRequired
        }

    @Synchronized
    private fun closeSession() {
        mutableReadyTarget.value = null
        mutableBridgeTopology.value = null
        val session: BackendSession? = mutableActiveSession.value
        if (session != null) {
            mutableActiveSession.compareAndSet(session, null)
            session.close()
        }
    }
}

internal data class ReadyTarget(
    val profile: BackendProfile,
    val session: BackendSession,
)

private val VERIFY_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/verify")
private val UPDATE_TOKEN_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/update")
private val REGENERATE_TOKEN_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/auth/regenerate")
private val RESET_SETUP_SUMMARY: RequestSummary = RequestSummary(method = "POST", pathTemplate = "/api/webui/setup/reset")
private const val BRIDGE_HEALTH_RETRY_COUNT: Int = 3
private const val BRIDGE_HEALTH_RETRY_DELAY_MS: Long = 1_200L
private const val BRIDGE_TELEMETRY_REPORT_INTERVAL_MS: Long = 5_000L
