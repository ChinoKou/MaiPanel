package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.history.ProfileHistoryCleanup
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionCredentialCache
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import mockwebserver3.RecordedRequest
import java.time.Instant

/**
 * 会话测试环境（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 把会话状态机用到的全部替身与路由助手组装在一起：[controller] 与 [sessionFactory] 共用
 * [`credentialCache`][SessionCredentialCache] 与 [authEvents]，与生产的装配方式一致。构造时启动
 * [server]；[close] 关闭控制器与服务端，测试需要在 `@After` 中调用。
 *
 * 时钟取真实时刻：请求管线用系统时间把 Cookie 的 `Max-Age` 换算成 `expiresAt`，固定时刻会让带正
 * `Max-Age` 的 Cookie 被判为过期。
 */
@OptIn(ExperimentalCoroutinesApi::class) // StandardTestDispatcher 是协程库的实验 API，测试注入它以使用虚拟时间。
public class TestSessionEnvironment private constructor(
    public val dispatchers: AppDispatchers,
) : AutoCloseable {
    /**
     * 虚拟时间版本：控制器与会话工厂使用 [scope] 的测试调度器，测试用 `TestScope` 推进时间。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    public constructor(scope: TestScope) : this(
        FakeAppDispatchers(
            io = StandardTestDispatcher(scope.testScheduler),
            default = StandardTestDispatcher(scope.testScheduler),
        ),
    )

    /**
     * 真实时间版本：界面测试用；控制器与会话工厂使用应用调度器，测试不需要推进虚拟时间。
     */
    public constructor() : this(DefaultAppDispatchers)

    /** 测试用的 MaiBot 服务端。 */
    public val server: FakeMaiBotServer = FakeMaiBotServer().apply { start() }

    /** 实例档案的替身。 */
    public val profileStore: InMemoryProfileStore = InMemoryProfileStore()

    /** 凭证存储的替身。 */
    public val tokenVault: FakeTokenVault = FakeTokenVault()

    /** 本地网络门禁的替身。 */
    public val localNetworkGate: FakeLocalNetworkGate = FakeLocalNetworkGate()

    /** 记录日志的替身。 */
    public val logger: RecordingLogger = RecordingLogger()

    /** 测试时钟。 */
    public val clock: FakeClock = FakeClock(Instant.now())

    /** 鉴权事件通道。 */
    public val authEvents: AuthEvents = AuthEvents()

    /** 内存凭证缓存；同时作为工厂的凭证来源与签发凭证接收方。 */
    public val credentialCache: SessionCredentialCache = SessionCredentialCache()

    /** 内存日志历史存储替身。 */
    public val logHistoryStore: InMemoryLogHistoryStore = InMemoryLogHistoryStore()

    /** 实例历史清理替身。 */
    public val profileHistoryCleanup: ProfileHistoryCleanup =
        ProfileHistoryCleanup { profileId -> logHistoryStore.clearProfileLogs(profileId) }

    /** 应用设置替身。 */
    public val preferencesStore: InMemoryPreferencesStore = InMemoryPreferencesStore()

    /** 后台保活控制器替身。 */
    public val backgroundKeepAliveController: FakeBackgroundKeepAliveController = FakeBackgroundKeepAliveController()

    /** 会话工厂。 */
    public val sessionFactory: BackendSessionFactory

    /** 会话控制器。 */
    public val controller: SessionController

    init {
        sessionFactory =
            BackendSessionFactory(
                logger = logger,
                clock = clock,
                authEvents = authEvents,
                userAgent = USER_AGENT,
                secretProvider = credentialCache,
                issuedSecretSink = credentialCache,
            )
        controller =
            SessionController(
                profileStore = profileStore,
                tokenVault = tokenVault,
                credentialCache = credentialCache,
                sessionFactory = sessionFactory,
                authEvents = authEvents,
                localNetworkGate = localNetworkGate,
                dispatchers = dispatchers,
                logger = logger,
                clock = clock,
                profileHistoryCleanup = profileHistoryCleanup,
            )
    }

    /** 写入一个实例档案；[current] 为 true 时同时设为当前实例。 */
    public suspend fun seedProfile(
        id: String = DEFAULT_PROFILE_ID,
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

    /** 把 [target] 的监听地址转换为端点。 */
    public fun endpointOf(target: FakeMaiBotServer): ServerEndpoint {
        val url = target.url("/")
        return ServerEndpoint(scheme = Scheme.Http, host = url.host, port = url.port, basePath = "")
    }

    /** 为一次成功握手登记全部路由。 */
    public fun routeHandshake(
        target: FakeMaiBotServer = server,
        version: String = CoreCompatibility.MIN_SUPPORTED.toString(),
        setupStatus: String = Fixtures.read("auth", "setup-status-done"),
    ) {
        routeHealth(target = target)
        routeVersion(target = target, version = version)
        routeAuthCheck(target = target)
        routeSetupStatus(target = target, body = setupStatus)
    }

    /** 为一次以"未登录"结束的握手登记全部路由。 */
    public fun routeHandshakeWithAnonymousAuth() {
        routeHealth()
        routeVersion()
        routeAuthCheck(body = Fixtures.read("auth", "auth-check-anonymous"))
        routeSetupStatus()
    }

    /** 登记 health 路由。 */
    public fun routeHealth(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "health-ok"),
    ) {
        target.on("GET", "/api/webui/health") { FakeResponse(body = body) }
    }

    /** 登记版本协商路由。 */
    public fun routeVersion(
        target: FakeMaiBotServer = server,
        version: String = CoreCompatibility.MIN_SUPPORTED.toString(),
    ) {
        target.on("GET", "/api/webui/version-compatibility") { FakeResponse(body = versionBody(version)) }
    }

    /** 登记登录状态探测路由。 */
    public fun routeAuthCheck(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "auth-check-authenticated"),
    ) {
        target.on("GET", "/api/webui/auth/check") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的 auth/check 响应，用尽后重复最后一项；`null` 项返回 401。 */
    public fun routeAuthCheckSequence(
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

    /** 登记首次配置状态路由。 */
    public fun routeSetupStatus(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "setup-status-done"),
    ) {
        target.on("GET", "/api/webui/setup/status") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的 setup/status 响应，用尽后重复最后一项。 */
    public fun routeSetupStatusSequence(
        target: FakeMaiBotServer = server,
        bodies: List<String>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/setup/status") {
            val body: String = bodies[minOf(index, bodies.lastIndex)]
            index += 1
            FakeResponse(body = body)
        }
    }

    /** 登记标记首次配置完成路由。 */
    public fun routeCompleteSetup(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "setup-complete"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/setup/complete") { FakeResponse(status = status, body = body) }
    }

    /** 登记主配置读取路由。 */
    public fun routeBotConfig(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "bot-config"),
    ) {
        target.on("GET", "/api/webui/config/bot") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的主配置读取响应，用尽后重复最后一项。 */
    public fun routeBotConfigSequence(
        target: FakeMaiBotServer = server,
        bodies: List<String>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/config/bot") {
            val body: String = bodies[minOf(index, bodies.lastIndex)]
            index += 1
            FakeResponse(body = body)
        }
    }

    /** 登记主配置 schema 读取路由。 */
    public fun routeBotSchema(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "bot-schema"),
    ) {
        target.on("GET", "/api/webui/config/schema/bot") { FakeResponse(body = body) }
    }

    /** 登记主配置原文读取路由。 */
    public fun routeBotRaw(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "bot-raw"),
    ) {
        target.on("GET", "/api/webui/config/bot/raw") { FakeResponse(body = body) }
    }

    /** 登记主配置原文写入路由。 */
    public fun routeBotRawSave(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "section-saved"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/config/bot/raw") { FakeResponse(status = status, body = body) }
    }

    /** 登记模型配置 schema 读取路由。 */
    public fun routeModelSchema(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "model-schema"),
    ) {
        target.on("GET", "/api/webui/config/schema/model") { FakeResponse(body = body) }
    }

    /** 登记单个配置类的浅 schema 路由。 */
    public fun routeSectionSchema(
        target: FakeMaiBotServer = server,
        section: String,
        body: String = Fixtures.read("config", "schema-section"),
    ) {
        target.on("GET", "/api/webui/config/schema/section/$section") { FakeResponse(body = body) }
    }

    /** 登记模型配置分节写入路由。 */
    public fun routeModelSection(
        target: FakeMaiBotServer = server,
        section: String,
        body: String = Fixtures.read("config", "section-saved"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/config/model/section/$section") { FakeResponse(status = status, body = body) }
    }

    /** 登记模型配置副本列表路由。 */
    public fun routeModelVersions(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "model-versions"),
    ) {
        target.on("GET", "/api/webui/config/model/versions") { FakeResponse(body = body) }
    }

    /** 登记创建模型配置副本路由。 */
    public fun routeModelVersionCreate(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "model-version-created"),
    ) {
        target.on("POST", "/api/webui/config/model/versions") { FakeResponse(body = body) }
    }

    /** 登记重命名、删除与切换模型配置副本的路由；路径按副本 ID 匹配。 */
    public fun routeModelVersionActions(
        target: FakeMaiBotServer = server,
        versionId: String,
        renameBody: String = Fixtures.read("config", "model-version-created"),
        deleteBody: String = """{"success": true, "message": "模型配置副本已删除"}""",
        activateBody: String = Fixtures.read("config", "model-version-created"),
    ) {
        target.on("PATCH", "/api/webui/config/model/versions/$versionId") { FakeResponse(body = renameBody) }
        target.on("DELETE", "/api/webui/config/model/versions/$versionId") { FakeResponse(body = deleteBody) }
        target.on("POST", "/api/webui/config/model/versions/$versionId/activate") { FakeResponse(body = activateBody) }
    }

    /** 登记按已保存提供商拉取模型列表的路由。 */
    public fun routeModelsListByName(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("models", "list"),
        status: Int = 200,
    ) {
        target.on("GET", "/api/webui/models/list") { FakeResponse(status = status, body = body) }
    }

    /** 登记已注册客户端类型列表路由。 */
    public fun routeClientTypes(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("models", "client-types"),
        status: Int = 200,
    ) {
        target.on("GET", "/api/webui/models/client-types") { FakeResponse(status = status, body = body) }
    }

    /** 登记按已保存提供商测试连接的路由。 */
    public fun routeTestConnectionByName(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("models", "test-connection"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/models/test-connection-by-name") { FakeResponse(status = status, body = body) }
    }

    /** 登记单模型能力测试路由。 */
    public fun routeTestModel(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("models", "test-model"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/models/test-model") { FakeResponse(status = status, body = body) }
    }

    /** 登记聊天流列表路由。 */
    public fun routeChatSessions(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("chat", "sessions-list"),
    ) {
        target.on("GET", "/api/chat/sessions") { FakeResponse(body = body) }
    }

    /** 登记任务用量路由。 */
    public fun routeTaskUsage(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("statistics", "task-usage"),
    ) {
        target.on("GET", "/api/webui/statistics/task-usage") { FakeResponse(body = body) }
    }

    /** 登记表达库向量构建进度路由。 */
    public fun routeExpressionVectorProgress(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("corpus", "expression-vector-build-progress"),
    ) {
        target.on("GET", "/api/webui/expression/vector-build-progress") { FakeResponse(body = body) }
    }

    /** 登记记忆运行时配置路由。 */
    public fun routeMemoryRuntimeConfig(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("memory", "graph/runtime-config"),
    ) {
        target.on("GET", "/api/webui/memory/runtime/config") { FakeResponse(body = body) }
    }

    /** 登记主配置分区写入路由。 */
    public fun routeBotSection(
        target: FakeMaiBotServer = server,
        section: String,
        body: String = Fixtures.read("config", "section-saved"),
    ) {
        target.on("POST", "/api/webui/config/bot/section/$section") { FakeResponse(body = body) }
    }

    /** 登记模型配置读取路由。 */
    public fun routeModelConfig(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "model-config"),
    ) {
        target.on("GET", "/api/webui/config/model") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的模型配置读取响应，用尽后重复最后一项。 */
    public fun routeModelConfigSequence(
        target: FakeMaiBotServer = server,
        bodies: List<String>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/config/model") {
            val body: String = bodies[minOf(index, bodies.lastIndex)]
            index += 1
            FakeResponse(body = body)
        }
    }

    /** 登记模型配置写入路由。 */
    public fun routeModelSave(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("config", "model-saved"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/config/model") { FakeResponse(status = status, body = body) }
    }

    /** 登记模型列表读取路由。 */
    public fun routeModelsList(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("models", "list-by-url"),
        status: Int = 200,
    ) {
        target.on("GET", "/api/webui/models/list-by-url") { FakeResponse(status = status, body = body) }
    }

    /** 登记实例状态路由。 */
    public fun routeSystemStatus(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("system", "system-status"),
    ) {
        target.on("GET", "/api/webui/system/status") { FakeResponse(body = body) }
    }

    /** 按顺序返回 [bodies] 的实例状态响应，用尽后重复最后一项。 */
    public fun routeSystemStatusSequence(
        target: FakeMaiBotServer = server,
        bodies: List<String>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/system/status") {
            val body: String = bodies[minOf(index, bodies.lastIndex)]
            index += 1
            FakeResponse(body = body)
        }
    }

    /** 登记公告路由。 */
    public fun routeNews(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("system", "news"),
        status: Int = 200,
    ) {
        target.on("GET", "/api/webui/news") { FakeResponse(status = status, body = body) }
    }

    /** 按顺序返回 [responses] 的公告响应，用尽后重复最后一项。 */
    public fun routeNewsSequence(
        target: FakeMaiBotServer = server,
        responses: List<FakeResponse>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/news") {
            val response: FakeResponse = responses[minOf(index, responses.lastIndex)]
            index += 1
            response
        }
    }

    /** 登记更新提示路由。 */
    public fun routeUpdateNotice(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("system", "update-notice-none"),
        status: Int = 200,
    ) {
        target.on("GET", "/api/webui/system/update-notice") { FakeResponse(status = status, body = body) }
    }

    /** 按顺序返回 [responses] 的更新提示响应，用尽后重复最后一项。 */
    public fun routeUpdateNoticeSequence(
        target: FakeMaiBotServer = server,
        responses: List<FakeResponse>,
    ) {
        var index: Int = 0
        target.on("GET", "/api/webui/system/update-notice") {
            val response: FakeResponse = responses[minOf(index, responses.lastIndex)]
            index += 1
            response
        }
    }

    /** 登记确认更新提示路由。 */
    public fun routeUpdateNoticeAck(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("system", "update-notice-ack"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/system/update-notice/ack") { FakeResponse(status = status, body = body) }
    }

    /** 登记登录路由。 */
    public fun routeVerify(
        target: FakeMaiBotServer = server,
        body: String,
    ) {
        target.on("POST", "/api/webui/auth/verify") { FakeResponse(body = body) }
    }

    /** 登记登出路由。 */
    public fun routeLogout(target: FakeMaiBotServer = server) {
        target.on("POST", "/api/webui/auth/logout") { FakeResponse(body = Fixtures.read("auth", "auth-logout")) }
    }

    /** 登记修改访问令牌路由。 */
    public fun routeUpdateToken(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "auth-update-success"),
        status: Int = 200,
    ) {
        target.on("POST", "/api/webui/auth/update") { FakeResponse(status = status, body = body) }
    }

    /** 登记重新生成访问令牌路由。 */
    public fun routeRegenerateToken(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "auth-regenerate"),
    ) {
        target.on("POST", "/api/webui/auth/regenerate") { FakeResponse(body = body) }
    }

    /**
     * 登记重置首次配置路由。
     *
     * [issuedToken] 非空时响应同时下发 `Set-Cookie: maibot_session=<值>`，用于验证签发凭证的接收。
     */
    public fun routeResetSetup(
        target: FakeMaiBotServer = server,
        body: String = Fixtures.read("auth", "setup-reset"),
        issuedToken: String? = null,
    ) {
        val headers: List<Pair<String, String>> =
            if (issuedToken == null) {
                emptyList()
            } else {
                listOf("Set-Cookie" to "maibot_session=$issuedToken; Max-Age=604800; Path=/; HttpOnly")
            }
        target.on("POST", "/api/webui/setup/reset") { FakeResponse(headers = headers, body = body) }
    }

    /** 服务端收到的请求，供断言使用。 */
    public fun requests(): List<RecordedRequest> = server.requests()

    override fun close() {
        controller.close()
        server.close()
    }

    private fun versionBody(version: String): String = """{"main_program_version": "$version"}"""

    private companion object {
        private const val DEFAULT_PROFILE_ID: String = "profile-1"
        private const val USER_AGENT: String = "MaiPanel/test"
    }
}
