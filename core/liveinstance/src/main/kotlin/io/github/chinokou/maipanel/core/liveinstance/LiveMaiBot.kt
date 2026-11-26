package io.github.chinokou.maipanel.core.liveinstance

import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.reflect.KClass

/**
 * 本机 MaiBot 实例的统一访问接口（docs/ARCHITECTURE.md §13 第 3 条）。
 *
 * 端点固定为实例默认监听地址，凭证从实例目录的 `data/webui.json` 读取；[session] 懒加载，
 * [close] 关闭会话。一次启动对应一个实例与一个会话。
 */
public interface LiveMaiBot : AutoCloseable {
    /** 实例端点。 */
    public val endpoint: ServerEndpoint

    /** 实例凭证。 */
    public val token: Secret

    /** 实例会话；首次调用时创建，之后返回同一个会话。 */
    public fun session(): BackendSession

    /** 取得 [service] 的 Retrofit 实现。 */
    public fun <T : Any> api(service: KClass<T>): T

    /** 关闭会话。 */
    override fun close()
}

/**
 * 打开由 `startLiveInstance` 启动的实例。
 *
 * 实例目录经系统属性 [LiveInstanceSettings.INSTANCE_DIRECTORY_KEY] 取得；属性缺失时抛出错误，
 * 不回退到其他位置。
 */
public fun openLiveMaiBot(): LiveMaiBot = createLiveMaiBot(instanceDirectoryFromSystemProperty())

/**
 * 打开仓库根 `local.properties` 指定实例目录的实例；供工具在同一份本机配置上工作。
 */
public fun openLiveMaiBot(repositoryRoot: Path): LiveMaiBot = createLiveMaiBot(liveInstanceDirectory(repositoryRoot))

/**
 * 在 `.local/maibot-instance` 下创建临时实例目录并启动带观察器的实例，正常结束后清理临时目录。
 */
public fun <T> withLiveInstance(
    repositoryRoot: Path,
    sourceRoot: Path,
    observer: Path,
    operation: (LiveMaiBot, Path) -> T,
): T {
    val parent = liveInstanceDirectory(repositoryRoot)
    LiveInstanceLayout.validateInstanceDirectory(parent, sourceRoot, repositoryRoot)
    val directory =
        java.nio.file.Files
            .createTempDirectory(parent, "verify-")
    val settings = LiveInstanceSettings(repositoryRoot, sourceRoot, directory)
    LiveInstanceProcess.start(settings, observer)
    var completed = false
    try {
        val result = createLiveMaiBot(directory).use { operation(it, directory) }
        completed = true
        return result
    } finally {
        LiveInstanceProcess.stop(settings.instanceDirectory)
        if (completed) {
            LiveInstanceLayout.deleteRecursively(directory)
        }
    }
}

private fun createLiveMaiBot(instanceDirectory: Path): LiveMaiBot {
    val token: Secret = LiveInstanceLayout.readToken(instanceDirectory)
    val sessionFactory: BackendSessionFactory =
        BackendSessionFactory(
            logger = ConsoleLogger,
            clock = SystemClock,
            authEvents = AuthEvents(),
            userAgent = USER_AGENT,
            secretProvider = SecretProvider { token },
            issuedSecretSink = IssuedSecretSink { },
        )
    return LiveMaiBotImpl(
        endpoint = LiveInstanceLayout.endpoint(),
        token = token,
        sessionFactory = sessionFactory,
    )
}

private fun instanceDirectoryFromSystemProperty(): Path {
    val key: String = LiveInstanceSettings.INSTANCE_DIRECTORY_KEY
    val value: String? = System.getProperty(key)
    check(!value.isNullOrBlank()) { "缺少系统属性 $key" }
    val path: Path = Paths.get(value)
    check(path.isAbsolute) { "系统属性 $key 必须是绝对路径：$value" }
    return path.normalize()
}

private class LiveMaiBotImpl(
    override val endpoint: ServerEndpoint,
    override val token: Secret,
    private val sessionFactory: BackendSessionFactory,
) : LiveMaiBot {
    private var createdSession: BackendSession? = null

    override fun session(): BackendSession {
        createdSession?.let { return it }
        // 本机实例是维护者自己启动的明文端点，用户已在 local.properties 中确认使用它。
        val session: BackendSession =
            sessionFactory.create(
                endpoint = endpoint,
                trustPolicy = TrustPolicy.System,
                cleartextAcknowledged = true,
            )
        createdSession = session
        return session
    }

    override fun <T : Any> api(service: KClass<T>): T = session().api(service)

    override fun close() {
        createdSession?.close()
        createdSession = null
    }
}

/**
 * 实机测试的日志出口。
 *
 * 实机测试只在维护者本机运行，日志写标准输出；凭证不进日志（docs/ARCHITECTURE.md §9.1）。
 */
private object ConsoleLogger : Logger {
    override fun debug(message: String): Unit = Unit

    override fun info(message: String) {
        println(message)
    }

    override fun warn(
        message: String,
        error: Throwable?,
    ) {
        System.err.println(appendCause(message, error))
    }

    override fun error(
        message: String,
        error: Throwable?,
    ) {
        System.err.println(appendCause(message, error))
    }

    private fun appendCause(
        message: String,
        error: Throwable?,
    ): String = if (error == null) message else "$message：${error.message}"
}

/**
 * 实机测试的 `User-Agent`。
 *
 * 服务端防爬只拒绝含 `bot`、`crawler`、`spider` 等字样的客户端；实机诊断套件不读取应用版本，
 * 因此固定写成 `MaiPanel/liveTest`。这是 `MaiPanel/<应用版本>` 规则的唯一例外。
 */
private const val USER_AGENT: String = "MaiPanel/liveTest"
