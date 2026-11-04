package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.raw.RawRequests
import io.github.chinokou.maipanel.core.network.raw.RawRequestsImpl
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import kotlin.reflect.KClass

/** 关闭会话时等待已取消调用交付回调的上限。 */
private const val CLOSE_TIMEOUT_MILLIS: Long = 200

/**
 * 会话的实现（docs/ARCHITECTURE.md §6.1）。
 *
 * Retrofit 与原始请求共用同一个 OkHttp 客户端；[close] 取消全部调用后释放连接池与调度器。
 */
internal class BackendSessionImpl(
    override val id: SessionId,
    override val endpoint: ServerEndpoint,
    private val retrofit: Retrofit,
    private val dispatcher: Dispatcher,
    private val connectionPool: ConnectionPool,
    client: OkHttpClient,
    logger: Logger,
    dispatchers: AppDispatchers,
) : BackendSession {
    @Volatile
    private var closed: Boolean = false

    override val raw: RawRequests =
        RawRequestsImpl(client = client, endpoint = endpoint, logger = logger, dispatchers = dispatchers)

    override fun <T : Any> api(service: KClass<T>): T {
        check(!closed) { "会话已关闭，不能再取得 Api 实现" }
        return retrofit.create(service.java)
    }

    /**
     * 关闭会话：取消全部调用、等待已取消调用的失败回调交付完，再释放连接池与调度器。
     *
     * 等待有上限：取消后的回调通常在毫秒级完成，超过上限继续关闭，不阻塞调用方。
     */
    override fun close() {
        if (closed) {
            return
        }
        closed = true
        dispatcher.cancelAll()
        dispatcher.executorService.shutdown()
        try {
            dispatcher.executorService.awaitTermination(CLOSE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        connectionPool.evictAll()
    }
}
