package io.github.chinokou.maipanel.core.testing

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.HttpUrl
import okhttp3.WebSocketListener
import okhttp3.tls.HandshakeCertificates
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * 测试用的 MaiBot 服务端（docs/ARCHITECTURE.md §13）。
 *
 * 包装 `mockwebserver3.MockWebServer`：按方法与不含查询的路径精确匹配路由，记录全部请求。
 * 路由表与请求记录都用 [lock] 保护；路由回调在锁外执行，回调中可以再访问本服务器的其他成员。
 * 服务端绑定 IPv4 回环地址，[url] 返回的字面地址与绑定地址一致，测试不依赖本机的域名解析结果。
 */
public class FakeMaiBotServer : AutoCloseable {
    private val server: MockWebServer = MockWebServer()
    private val lock: Any = Any()
    private val routes: MutableList<Route> = mutableListOf()
    private val received: MutableList<RecordedRequest> = mutableListOf()

    /** 启动服务端，端口由系统分配。 */
    public fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val respond: (() -> FakeResponse)? =
                        synchronized(lock) {
                            received += request
                            routes
                                .firstOrNull { candidate ->
                                    candidate.method == request.method && candidate.path == request.url.encodedPath
                                }?.respond
                        }
                    val response: FakeResponse = respond?.invoke() ?: FakeResponse(status = 404)
                    return toMockResponse(response)
                }
            }
        server.start(LOOPBACK, 0)
    }

    /** 当前服务的地址。 */
    public fun url(path: String = "/"): HttpUrl =
        server
            .url(path)
            .newBuilder()
            .host(LOOPBACK_HOST)
            .build()

    /** 注册路由；按方法与不含查询的路径精确匹配。 */
    public fun on(
        method: String,
        path: String,
        respond: () -> FakeResponse,
    ) {
        synchronized(lock) { routes += Route(method, path, respond) }
    }

    /** 转为 HTTPS，供证书指纹信任的测试使用；必须在 [start] 之前调用。 */
    public fun useHttps(certificates: HandshakeCertificates) {
        server.useHttps(certificates.sslSocketFactory())
    }

    /** 取一个已收到的请求；超时仍没有请求时抛出 [IllegalStateException]。 */
    public fun takeRequest(timeoutMillis: Long = 5_000): RecordedRequest {
        val request: RecordedRequest? = server.takeRequest(timeoutMillis, TimeUnit.MILLISECONDS)
        return request ?: throw IllegalStateException("没有在 $timeoutMillis 毫秒内收到请求")
    }

    /** 全部已收到的请求。 */
    public fun requests(): List<RecordedRequest> = synchronized(lock) { received.toList() }

    override fun close() {
        server.close()
    }
}

/**
 * 一次路由响应的内容。
 *
 * [webSocketListener] 非空时把响应当作 WebSocket 升级：由监听器处理握手后的输入帧，[body] 被忽略。
 */
public data class FakeResponse(
    public val status: Int = 200,
    public val headers: List<Pair<String, String>> = emptyList(),
    public val body: String = "",
    public val dropConnection: Boolean = false,
    public val webSocketListener: WebSocketListener? = null,
)

private data class Route(
    val method: String,
    val path: String,
    val respond: () -> FakeResponse,
)

private fun toMockResponse(fake: FakeResponse): MockResponse {
    val builder: MockResponse.Builder = MockResponse.Builder().code(fake.status)
    val webSocketListener: WebSocketListener? = fake.webSocketListener
    if (webSocketListener == null) {
        builder.body(fake.body)
    } else {
        builder.webSocketUpgrade(webSocketListener)
    }
    if (fake.headers.none { (name, _) -> name.equals("Content-Type", ignoreCase = true) }) {
        if (webSocketListener == null) {
            builder.addHeader("Content-Type", "application/json")
        }
    }
    fake.headers.forEach { (name, value) -> builder.addHeader(name, value) }
    if (fake.dropConnection) {
        builder.onResponseStart(SocketEffect.CloseSocket())
    }
    return builder.build()
}

private const val LOOPBACK_HOST: String = "127.0.0.1"

private val LOOPBACK: InetAddress = InetAddress.getByName(LOOPBACK_HOST)
