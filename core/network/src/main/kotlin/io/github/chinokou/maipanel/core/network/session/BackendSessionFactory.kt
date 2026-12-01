package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyStore
import io.github.chinokou.maipanel.core.network.bridge.BridgeSigningInterceptor
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelHandle
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelManager
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelTelemetry
import io.github.chinokou.maipanel.core.network.bridge.LoopbackOverrideDns
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.pipeline.ApiResultCallAdapterFactory
import io.github.chinokou.maipanel.core.network.pipeline.AuthEventInterceptor
import io.github.chinokou.maipanel.core.network.pipeline.CONNECT_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.ENDPOINT_TIMEOUT_MAX
import io.github.chinokou.maipanel.core.network.pipeline.IssuedCookieInterceptor
import io.github.chinokou.maipanel.core.network.pipeline.SecretQueryConverterFactory
import io.github.chinokou.maipanel.core.network.pipeline.SessionHeadersInterceptor
import io.github.chinokou.maipanel.core.network.pipeline.WRITE_TIMEOUT
import okhttp3.ConnectionPool
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * 构建 [BackendSession] 的工厂（docs/ARCHITECTURE.md §6.1、§6.7）。
 *
 * 每个会话构建一套 OkHttp 客户端与 Retrofit 实例；[AuthEvents] 由调用方创建并传入，多个会话共用
 * 一个事件通道，任何时刻只有一个活动会话。[userAgent] 是完整字符串（由 `:app` 给出
 * `MaiPanel/<应用版本>`），不得包含 `bot`、`crawler`、`spider` 等字样。[issuedSecretSink] 接收服务端
 * 在响应中签发的新凭证。
 */
public class BackendSessionFactory(
    private val logger: Logger,
    private val clock: Clock,
    private val authEvents: AuthEvents,
    private val userAgent: String,
    private val secretProvider: SecretProvider,
    private val issuedSecretSink: IssuedSecretSink,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val bridgeTunnelManager: BridgeTunnelManager? = null,
    private val bridgeKeyStore: BridgeKeyStore? = null,
) {
    /**
     * 为 [endpoint] 构建直连会话。
     *
     * 明文端点必须经用户确认后才允许构建会话，未确认时抛出 [IllegalArgumentException]（编程错误）。
     */
    public fun create(
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
    ): BackendSession {
        require(endpoint.scheme != Scheme.Http || cleartextAcknowledged) {
            "明文 HTTP 端点未经用户确认，不得构建会话：${endpoint.host}:${endpoint.port}"
        }

        val dispatcher: Dispatcher = Dispatcher()
        val connectionPool: ConnectionPool = ConnectionPool()
        val clientBuilder: OkHttpClient.Builder =
            baseClientBuilder(
                endpoint = endpoint,
                dispatcher = dispatcher,
                connectionPool = connectionPool,
            ).addInterceptor(AuthEventInterceptor(clock, authEvents))
                .addInterceptor(IssuedCookieInterceptor(clock, issuedSecretSink))

        if (trustPolicy is TrustPolicy.PinnedCertificate) {
            val (socketFactory, trustManager) = createPinnedSslConfig(trustPolicy.sha256)
            clientBuilder.sslSocketFactory(socketFactory, trustManager)
        }

        val client: OkHttpClient = clientBuilder.build()
        return buildSession(
            endpoint = endpoint,
            dispatcher = dispatcher,
            connectionPool = connectionPool,
            client = client,
            onClose = {},
        )
    }

    /**
     * 为远程接入桥配置构建会话。
     *
     * 若传入了已连通的 [reuseTunnelHandle] 则直接复用，否则启动独立隧道；会话关闭时若隧道未被移交，
     * 同步释放对应隧道实例。
     */
    public suspend fun createBridge(
        config: BridgeConfig,
        reuseTunnelHandle: BridgeTunnelHandle? = null,
    ): BackendSession {
        val tunnelManager: BridgeTunnelManager =
            checkNotNull(bridgeTunnelManager) { "未配置远程隧道管理器，无法建立远程会话" }
        val keyStore: BridgeKeyStore =
            checkNotNull(bridgeKeyStore) { "未配置设备密钥存储，无法建立远程会话" }
        val tunnelHandle: BridgeTunnelHandle =
            reuseTunnelHandle?.takeIf { handle -> handle.isActive() } ?: tunnelManager.open(config)
        val ownedHandle: AtomicReference<BridgeTunnelHandle?> = AtomicReference<BridgeTunnelHandle?>(tunnelHandle)
        val effectiveEndpoint =
            ServerEndpoint(
                scheme = Scheme.Https,
                host = config.sniHost,
                port = tunnelHandle.endpoint.localPort,
                basePath = "",
            )
        val dispatcher: Dispatcher = Dispatcher()
        val connectionPool: ConnectionPool = ConnectionPool()
        return try {
            val (socketFactory, trustManager) = createPinnedSslConfig(config.pinnedFingerprintBytes())
            val client: OkHttpClient =
                baseClientBuilder(
                    endpoint = effectiveEndpoint,
                    dispatcher = dispatcher,
                    connectionPool = connectionPool,
                ).dns(LoopbackOverrideDns(config.sniHost))
                    .sslSocketFactory(socketFactory, trustManager)
                    .addInterceptor(
                        BridgeSigningInterceptor(
                            deviceId = config.deviceId,
                            keystoreAlias = config.keystoreAlias,
                            keyStore = keyStore,
                            clock = clock,
                        ),
                    ).addInterceptor(AuthEventInterceptor(clock, authEvents))
                    .addInterceptor(IssuedCookieInterceptor(clock, issuedSecretSink))
                    .build()
            buildSession(
                endpoint = effectiveEndpoint,
                dispatcher = dispatcher,
                connectionPool = connectionPool,
                client = client,
                isBridgeSession = true,
                bridgeTelemetryProvider = { ownedHandle.get()?.readTelemetry() ?: tunnelHandle.readTelemetry() },
                detachTunnelHandle = {
                    val current: BridgeTunnelHandle? = ownedHandle.getAndSet(null)
                    current?.takeIf { handle -> handle.isActive() }
                },
                onClose = { ownedHandle.getAndSet(null)?.close() },
            )
        } catch (error: Throwable) {
            ownedHandle.getAndSet(null)?.close()
            throw error
        }
    }

    /**
     * 为未保存的直连输入构建临时会话（docs/ARCHITECTURE.md §6.1 第 2 条）。
     *
     * 实例编辑页的"测试连接"用它处理尚未保存的端点：不携带当前凭证，401 与 429 不进入当前会话的
     * 鉴权事件通道，服务端签发的凭证被忽略。返回的会话由调用方关闭。
     */
    public fun createAnonymous(
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
    ): BackendSession =
        anonymousFactory().create(
            endpoint = endpoint,
            trustPolicy = trustPolicy,
            cleartextAcknowledged = cleartextAcknowledged,
        )

    /** 为远程接入桥档案构建不携带当前 WebUI 凭证的临时会话，供连通性测试使用。 */
    public suspend fun createAnonymousBridge(config: BridgeConfig): BackendSession = anonymousFactory().createBridge(config)

    private fun anonymousFactory(): BackendSessionFactory =
        BackendSessionFactory(
            logger = logger,
            clock = clock,
            authEvents = AuthEvents(),
            userAgent = userAgent,
            secretProvider = SecretProvider { null },
            issuedSecretSink = IssuedSecretSink { },
            dispatchers = dispatchers,
            bridgeTunnelManager = bridgeTunnelManager,
            bridgeKeyStore = bridgeKeyStore,
        )

    private fun baseClientBuilder(
        endpoint: ServerEndpoint,
        dispatcher: Dispatcher,
        connectionPool: ConnectionPool,
    ): OkHttpClient.Builder =
        OkHttpClient
            .Builder()
            .dispatcher(dispatcher)
            .connectionPool(connectionPool)
            .followRedirects(false)
            .followSslRedirects(false)
            .cookieJar(CookieJar.NO_COOKIES)
            .connectTimeout(CONNECT_TIMEOUT)
            // 单次调用的时限由 ApiResultCallAdapter 按端点注解或默认值设置；读取超时取端点上限，
            // 留出服务端调用供应商的时间（docs/ARCHITECTURE.md §6.4 第 5 条）。
            .readTimeout(ENDPOINT_TIMEOUT_MAX)
            .writeTimeout(WRITE_TIMEOUT)
            .addInterceptor(SessionHeadersInterceptor(endpoint, userAgent, secretProvider))

    private fun buildSession(
        endpoint: ServerEndpoint,
        dispatcher: Dispatcher,
        connectionPool: ConnectionPool,
        client: OkHttpClient,
        isBridgeSession: Boolean = false,
        bridgeTelemetryProvider: (() -> BridgeTunnelTelemetry)? = null,
        detachTunnelHandle: (() -> BridgeTunnelHandle?)? = null,
        onClose: () -> Unit,
    ): BackendSession {
        val retrofit: Retrofit =
            Retrofit
                .Builder()
                .baseUrl(baseUrl(endpoint))
                .client(client)
                .addConverterFactory(ScalarsConverterFactory.create())
                .addConverterFactory(ContractJson.asConverterFactory(JSON_MEDIA_TYPE))
                .addConverterFactory(SecretQueryConverterFactory())
                .addCallAdapterFactory(ApiResultCallAdapterFactory(logger, clock))
                .build()
        return BackendSessionImpl(
            id = SessionId(UUID.randomUUID().toString()),
            endpoint = endpoint,
            retrofit = retrofit,
            dispatcher = dispatcher,
            connectionPool = connectionPool,
            client = client,
            logger = logger,
            dispatchers = dispatchers,
            authEvents = authEvents,
            clock = clock,
            isBridgeSession = isBridgeSession,
            bridgeTelemetryProvider = bridgeTelemetryProvider,
            detachTunnelHandle = detachTunnelHandle,
            onClose = onClose,
        )
    }
}

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private fun baseUrl(endpoint: ServerEndpoint): HttpUrl =
    HttpUrl
        .Builder()
        .scheme(
            when (endpoint.scheme) {
                Scheme.Http -> "http"
                Scheme.Https -> "https"
            },
        ).host(endpoint.host)
        .port(endpoint.port)
        .build()

/** 构建仅信任指定证书指纹的 TLS 套接字配置。 */
internal fun createPinnedSslConfig(expectedSha256: ByteArray): Pair<SSLSocketFactory, X509TrustManager> {
    val trustManager: X509TrustManager = CertificateFingerprintTrustManager(expectedSha256)
    val sslContext: SSLContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
    return sslContext.socketFactory to trustManager
}

/** 只信任指定证书指纹；主机名校验由 OkHttp 在握手后执行（docs/ARCHITECTURE.md §6.7 第 3 条）。 */
private class CertificateFingerprintTrustManager(
    private val expectedSha256: ByteArray,
) : X509TrustManager {
    override fun checkClientTrusted(
        chain: Array<out X509Certificate>,
        authType: String,
    ): Unit = throw CertificateException("客户端证书不受信任")

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>,
        authType: String,
    ) {
        val leaf: X509Certificate = chain.firstOrNull() ?: throw CertificateException("服务端未提供证书")
        val actual: ByteArray = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
        if (!MessageDigest.isEqual(actual, expectedSha256)) {
            throw CertificateException("证书指纹不匹配")
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
