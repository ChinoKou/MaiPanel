package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.pipeline.ApiResultCallAdapterFactory
import io.github.chinokou.maipanel.core.network.pipeline.AuthEventInterceptor
import io.github.chinokou.maipanel.core.network.pipeline.CONNECT_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.READ_TIMEOUT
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
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.reflect.KClass

/**
 * 构建 [BackendSession] 的工厂（docs/ARCHITECTURE.md §6.1、§6.7）。
 *
 * 每个会话构建一套 OkHttp 客户端与 Retrofit 实例；[AuthEvents] 由调用方创建并传入，多个会话共用
 * 一个事件通道，任何时刻只有一个活动会话。[userAgent] 是完整字符串（由 `:app` 给出
 * `MaiPanel/<应用版本>`），不得包含 `bot`、`crawler`、`spider` 等字样。
 */
public class BackendSessionFactory(
    private val logger: Logger,
    private val clock: Clock,
    private val authEvents: AuthEvents,
    private val userAgent: String,
    private val secretProvider: SecretProvider,
) {
    /**
     * 为 [endpoint] 构建会话。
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
            OkHttpClient
                .Builder()
                .dispatcher(dispatcher)
                .connectionPool(connectionPool)
                .followRedirects(false)
                .followSslRedirects(false)
                .cookieJar(CookieJar.NO_COOKIES)
                .connectTimeout(CONNECT_TIMEOUT)
                .readTimeout(READ_TIMEOUT)
                .writeTimeout(WRITE_TIMEOUT)
                .addInterceptor(SessionHeadersInterceptor(endpoint, userAgent, secretProvider))
                .addInterceptor(AuthEventInterceptor(clock, authEvents))

        if (trustPolicy is TrustPolicy.PinnedCertificate) {
            val trustManager: X509TrustManager = CertificateFingerprintTrustManager(trustPolicy.sha256)
            val sslContext: SSLContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
            clientBuilder.sslSocketFactory(sslContext.socketFactory, trustManager)
        }

        val client: OkHttpClient = clientBuilder.build()
        val retrofit: Retrofit =
            Retrofit
                .Builder()
                .baseUrl(baseUrl(endpoint))
                .client(client)
                .addConverterFactory(ContractJson.asConverterFactory(JSON_MEDIA_TYPE))
                .addCallAdapterFactory(ApiResultCallAdapterFactory(logger, clock))
                .build()
        return BackendSessionImpl(
            id = SessionId(UUID.randomUUID().toString()),
            endpoint = endpoint,
            retrofit = retrofit,
            dispatcher = dispatcher,
            connectionPool = connectionPool,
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

private class BackendSessionImpl(
    override val id: SessionId,
    override val endpoint: ServerEndpoint,
    private val retrofit: Retrofit,
    private val dispatcher: Dispatcher,
    private val connectionPool: ConnectionPool,
) : BackendSession {
    @Volatile
    private var closed: Boolean = false

    override fun <T : Any> api(service: KClass<T>): T {
        check(!closed) { "会话已关闭，不能再取得 Api 实现" }
        return retrofit.create(service.java)
    }

    override fun close() {
        if (closed) {
            return
        }
        closed = true
        dispatcher.cancelAll()
        dispatcher.executorService.shutdown()
        connectionPool.evictAll()
    }
}

/** 只信任指定证书 DER 的 SHA-256；主机名校验由 OkHttp 在握手后执行（docs/ARCHITECTURE.md §6.7 第 3 条）。 */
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
