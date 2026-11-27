package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeRequest
import io.github.chinokou.maipanel.core.contract.realtime.encodeRealtimeRequest
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.wireName
import io.github.chinokou.maipanel.core.network.pipeline.decodeFailureReason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Duration

/**
 * 一条 WebSocket 连接的实时通道实现（docs/ARCHITECTURE.md §6.5）。
 *
 * 连接、订阅、心跳、退避重连与帧分发都在本类。WebSocketListener 的回调来自 OkHttp 的读取线程，
 * 与协程之间的共享状态用 [lock] 保护；持锁代码只做状态读写，不阻塞、不挂起。
 */
internal class OkHttpRealtimeChannel(
    private val client: OkHttpClient,
    private val endpoint: ServerEndpoint,
    private val declaration: RealtimeEndpoint,
    private val tokenSource: WsTokenSource,
    private val authEvents: AuthEvents,
    private val logger: Logger,
    private val dispatchers: AppDispatchers,
    private val timing: RealtimeTiming = RealtimeTiming(),
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : RealtimeChannel {
    private val lock: Any = Any()
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val mutableConnectionState: MutableStateFlow<RealtimeConnectionState> =
        MutableStateFlow(RealtimeConnectionState())

    override val connectionState: StateFlow<RealtimeConnectionState> = mutableConnectionState.asStateFlow()

    /** WebSocket 不设读取超时，连接存活由心跳判定（docs/ARCHITECTURE.md §6.4 第 5 条）。 */
    private val webSocketClient: OkHttpClient = client.newBuilder().readTimeout(Duration.ZERO).build()
    private val subscriptions: MutableMap<Long, RealtimeSubscription<*>> = LinkedHashMap()
    private val pendingCalls: MutableMap<String, CompletableDeferred<RealtimeFrame.Response?>> = mutableMapOf()
    private val pendingControlIds: MutableMap<String, String> = mutableMapOf()
    private val connectionWaiters: MutableList<CompletableDeferred<Boolean>> = mutableListOf()
    private var nextSubscriptionId: Long = 1L
    private var nextControlId: Long = 1L
    private var nextCallId: Long = 1L
    private var socket: WebSocket? = null
    private var maintainConnection: Boolean = false
    private var suspended: Boolean = false
    private var connected: Boolean = false
    private var connecting: Boolean = false
    private var closed: Boolean = false
    private var authRejected: Boolean = false
    private var connectionCount: Int = 0
    private var reconnectAttempt: Int = 0
    private var connectionGeneration: Long = 0L
    private var lastInboundNanos: Long = 0L
    private var connectedSinceEpochMillis: Long? = null
    private var lastInboundEpochMillis: Long? = null
    private var lastErrorMessage: String? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var graceJob: Job? = null

    override fun start() {
        val shouldEnsure: Boolean =
            synchronized(lock) {
                if (closed) {
                    return
                }
                maintainConnection = true
                graceJob?.cancel()
                graceJob = null
                publishStateLocked()
                !suspended && !authRejected
            }
        if (shouldEnsure) {
            ensureConnection()
        }
    }

    override fun reconnectNow() {
        val oldSocket: WebSocket?
        val waiters: List<CompletableDeferred<Boolean>>
        val calls: List<CompletableDeferred<RealtimeFrame.Response?>>
        val shouldEnsure: Boolean
        synchronized(lock) {
            if (closed || authRejected) {
                return
            }
            suspended = false
            reconnectAttempt = 0
            lastErrorMessage = null
            reconnectJob?.cancel()
            reconnectJob = null
            graceJob?.cancel()
            graceJob = null
            if (socket != null || connecting) {
                connectionGeneration += 1
                oldSocket = socket
                socket = null
                connected = false
                connecting = false
                connectedSinceEpochMillis = null
                heartbeatJob?.cancel()
                heartbeatJob = null
                pendingControlIds.clear()
                waiters = connectionWaiters.toList()
                connectionWaiters.clear()
                calls = pendingCalls.values.toList()
                pendingCalls.clear()
            } else {
                oldSocket = null
                waiters = emptyList()
                calls = emptyList()
            }
            shouldEnsure = maintainConnection || subscriptions.isNotEmpty() || pendingCalls.isNotEmpty()
            publishStateLocked()
        }
        waiters.forEach { waiter -> waiter.complete(false) }
        calls.forEach { call -> call.complete(null) }
        oldSocket?.close(NORMAL_CLOSE_CODE, MANUAL_RECONNECT_REASON)
        if (shouldEnsure) {
            ensureConnection()
        }
    }

    override fun suspendConnection() {
        val oldSocket: WebSocket?
        val waiters: List<CompletableDeferred<Boolean>>
        val calls: List<CompletableDeferred<RealtimeFrame.Response?>>
        synchronized(lock) {
            if (closed || suspended) {
                return
            }
            suspended = true
            connectionGeneration += 1
            oldSocket = socket
            socket = null
            connected = false
            connecting = false
            connectedSinceEpochMillis = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            graceJob?.cancel()
            graceJob = null
            pendingControlIds.clear()
            waiters = connectionWaiters.toList()
            connectionWaiters.clear()
            calls = pendingCalls.values.toList()
            pendingCalls.clear()
            publishStateLocked()
        }
        waiters.forEach { waiter -> waiter.complete(false) }
        calls.forEach { call -> call.complete(null) }
        oldSocket?.close(NORMAL_CLOSE_CODE, SUSPEND_REASON)
        logger.info("实时通道已暂停，等待恢复")
    }

    override fun resumeConnection() {
        val shouldEnsure: Boolean =
            synchronized(lock) {
                if (closed) {
                    return
                }
                suspended = false
                reconnectAttempt = 0
                lastErrorMessage = null
                publishStateLocked()
                !authRejected && (maintainConnection || subscriptions.isNotEmpty() || pendingCalls.isNotEmpty())
            }
        if (shouldEnsure) {
            ensureConnection()
        }
    }

    override fun <T : Any> subscribe(
        domain: RealtimeDomain<T>,
        topic: String?,
        data: String?,
    ): Flow<RealtimeEvent<T>> {
        val dataElement: JsonObject? = data?.let { payload -> parsePayload(domain.name, payload) }
        check(!synchronized(lock) { closed }) { "实时通道已关闭，不能再订阅" }
        return callbackFlow {
            val subscription: RealtimeSubscription<T> =
                synchronized(lock) {
                    check(!closed) { "实时通道已关闭，不能再订阅" }
                    val events: Channel<RealtimeEvent<T>> = Channel(Channel.UNLIMITED)
                    val id: Long = nextSubscriptionId++
                    RealtimeSubscription(
                        id = id,
                        frameId = "s$id",
                        domain = domain,
                        topic = topic,
                        data = dataElement,
                        events = events,
                    ).also { created ->
                        created.hasConnectedOnce = connected
                        subscriptions[id] = created
                    }
                }
            val pump: Job =
                launch {
                    for (event in subscription.events) {
                        send(event)
                    }
                    close()
                }
            ensureConnection()
            sendSubscribeIfNeeded(subscription)
            awaitClose {
                pump.cancel()
                removeSubscription(subscription)
            }
        }
    }

    override suspend fun <T : Any> call(
        domain: String,
        method: String,
        payload: String?,
        session: String?,
        decode: (String) -> T,
    ): ApiResult<T> {
        check(!synchronized(lock) { closed }) { "实时通道已关闭，不能再调用" }
        val dataElement: JsonObject? = payload?.let { value -> parsePayload(domain, value) }
        val frameId: String = synchronized(lock) { "c${nextCallId++}" }
        val deferred: CompletableDeferred<RealtimeFrame.Response?> = CompletableDeferred()
        synchronized(lock) { pendingCalls[frameId] = deferred }
        val wait: ConnectionWait = awaitConnected()
        if (wait != ConnectionWait.Connected) {
            synchronized(lock) { pendingCalls.remove(frameId) }
            scheduleGracefulCloseIfIdle()
            return ApiResult.Failure(
                when (wait) {
                    ConnectionWait.Timeout -> {
                        ApiError.Network(summary(), NetworkFailure.Timeout)
                    }

                    ConnectionWait.Failed -> {
                        if (synchronized(lock) { authRejected }) {
                            ApiError.Unauthorized(summary())
                        } else {
                            ApiError.Network(summary(), NetworkFailure.Unreachable)
                        }
                    }

                    ConnectionWait.Connected -> {
                        ApiError.Network(summary(), NetworkFailure.Unreachable)
                    }
                },
            )
        }
        val sent: Boolean = socketSend(callFrame(frameId, domain, method, session, dataElement))
        if (!sent) {
            synchronized(lock) { pendingCalls.remove(frameId) }
            scheduleGracefulCloseIfIdle()
            return ApiResult.Failure(ApiError.Network(summary(), NetworkFailure.Unreachable))
        }
        val response: RealtimeFrame.Response? =
            withTimeoutOrNull(timing.callTimeout.toMillis()) { deferred.await() }
        synchronized(lock) { pendingCalls.remove(frameId) }
        scheduleGracefulCloseIfIdle()
        if (response == null) {
            return ApiResult.Failure(ApiError.Network(summary(), NetworkFailure.Timeout))
        }
        return decodeResponse(response, decode)
    }

    override fun close() {
        val currentSocket: WebSocket?
        val currentSubscriptions: List<RealtimeSubscription<*>>
        val currentCalls: List<CompletableDeferred<RealtimeFrame.Response?>>
        val waiters: List<CompletableDeferred<Boolean>>
        synchronized(lock) {
            if (closed) {
                return
            }
            closed = true
            connectionGeneration += 1
            currentSocket = socket
            socket = null
            connected = false
            connecting = false
            connectedSinceEpochMillis = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            graceJob?.cancel()
            graceJob = null
            pendingControlIds.clear()
            currentSubscriptions = subscriptions.values.toList()
            subscriptions.clear()
            currentCalls = pendingCalls.values.toList()
            pendingCalls.clear()
            waiters = connectionWaiters.toList()
            connectionWaiters.clear()
            publishStateLocked()
        }
        waiters.forEach { waiter -> waiter.complete(false) }
        currentCalls.forEach { call -> call.complete(null) }
        currentSubscriptions.forEach { subscription -> subscription.events.close() }
        currentSocket?.close(NORMAL_CLOSE_CODE, null)
        scope.cancel()
        logger.info("实时通道已关闭")
    }

    private suspend fun awaitConnected(): ConnectionWait {
        val waiter: CompletableDeferred<Boolean>
        synchronized(lock) {
            if (closed || authRejected || suspended) {
                return ConnectionWait.Failed
            }
            if (connected && socket != null) {
                return ConnectionWait.Connected
            }
            waiter = CompletableDeferred()
            connectionWaiters += waiter
        }
        ensureConnection()
        val result: Boolean? = withTimeoutOrNull(timing.connectTimeout.toMillis()) { waiter.await() }
        if (result == null) {
            synchronized(lock) { connectionWaiters.remove(waiter) }
            return ConnectionWait.Timeout
        }
        return if (result) ConnectionWait.Connected else ConnectionWait.Failed
    }

    private fun ensureConnection() {
        val generation: Long? =
            synchronized(lock) {
                if (closed || authRejected || suspended || connected || connecting || socket != null) {
                    null
                } else {
                    connecting = true
                    lastErrorMessage = null
                    val attemptGeneration: Long = ++connectionGeneration
                    publishStateLocked()
                    attemptGeneration
                }
            }
        if (generation != null) {
            scope.launch { connect(generation) }
        }
    }

    private suspend fun connect(generation: Long) {
        val tokenResult: ApiResult<Secret> = tokenSource.fetch()
        val token: String =
            when (tokenResult) {
                is ApiResult.Success -> {
                    tokenResult.value.reveal()
                }

                is ApiResult.Failure -> {
                    val error: ApiError = tokenResult.error
                    val waiters: List<CompletableDeferred<Boolean>>
                    val calls: List<CompletableDeferred<RealtimeFrame.Response?>>
                    synchronized(lock) {
                        if (closed || !isCurrentGeneration(generation)) {
                            return
                        }
                        connecting = false
                        connectedSinceEpochMillis = null
                        lastErrorMessage = error.detailMessage()
                        if (error is ApiError.Unauthorized) {
                            authRejected = true
                            waiters = connectionWaiters.toList()
                            connectionWaiters.clear()
                            calls = pendingCalls.values.toList()
                            pendingCalls.clear()
                        } else {
                            waiters = emptyList()
                            calls = emptyList()
                            if (!suspended && (maintainConnection || subscriptions.isNotEmpty() || pendingCalls.isNotEmpty())) {
                                scheduleReconnectLocked()
                            }
                        }
                        publishStateLocked()
                    }
                    waiters.forEach { waiter -> waiter.complete(false) }
                    calls.forEach { call -> call.complete(null) }
                    if (error is ApiError.Unauthorized) {
                        logger.warn("实时通道握手凭证鉴权失败，停止重连")
                    }
                    return
                }
            }
        val stillValid: Boolean =
            synchronized(lock) {
                if (closed || suspended || !isCurrentGeneration(generation)) {
                    false
                } else {
                    true
                }
            }
        if (!stillValid) {
            return
        }
        val request: Request =
            Request
                .Builder()
                .url(webSocketUrl(token))
                .build()
        val webSocket: WebSocket = webSocketClient.newWebSocket(request, Listener(generation))
        val accepted: Boolean =
            synchronized(lock) {
                if (closed ||
                    suspended ||
                    !isCurrentGeneration(generation) ||
                    (!maintainConnection && subscriptions.isEmpty() && pendingCalls.isEmpty())
                ) {
                    if (isCurrentGeneration(generation)) {
                        connecting = false
                        publishStateLocked()
                    }
                    false
                } else {
                    socket = webSocket
                    true
                }
            }
        if (!accepted) {
            webSocket.cancel()
        }
    }

    private fun webSocketUrl(token: String): HttpUrl {
        val builder: HttpUrl.Builder =
            HttpUrl
                .Builder()
                .scheme(endpoint.scheme.wireName)
                .host(endpoint.host)
                .port(endpoint.port)
        declaration.pathTemplate
            .split('/')
            .filter { segment -> segment.isNotEmpty() }
            .forEach { segment -> builder.addPathSegment(segment) }
        builder.addQueryParameter("token", token)
        return builder.build()
    }

    private inner class Listener(
        private val generation: Long,
    ) : WebSocketListener() {
        override fun onOpen(
            webSocket: WebSocket,
            response: Response,
        ) {
            handleOpen(webSocket = webSocket, generation = generation)
        }

        override fun onMessage(
            webSocket: WebSocket,
            text: String,
        ) {
            handleMessage(webSocket = webSocket, generation = generation, text = text)
        }

        override fun onClosing(
            webSocket: WebSocket,
            code: Int,
            reason: String,
        ) {
            // 对端发起关闭时回送关闭帧，完成关闭握手后才会收到 onClosed（OkHttp 的约定）。
            webSocket.close(code, null)
        }

        override fun onClosed(
            webSocket: WebSocket,
            code: Int,
            reason: String,
        ) {
            handleConnectionLost(
                webSocket = webSocket,
                generation = generation,
                closeCode = code,
                errorMessage = reason.takeIf { it.isNotBlank() && code != NORMAL_CLOSE_CODE },
            )
        }

        override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?,
        ) {
            val failureCode: Int =
                if (response?.code == HTTP_UNAUTHORIZED_CODE) {
                    HTTP_UNAUTHORIZED_CODE
                } else {
                    NO_CLOSE_CODE
                }
            val message: String? = response?.message?.takeIf { it.isNotBlank() } ?: t.message
            handleConnectionLost(
                webSocket = webSocket,
                generation = generation,
                closeCode = failureCode,
                errorMessage = message,
            )
        }
    }

    private fun handleOpen(
        webSocket: WebSocket,
        generation: Long,
    ) {
        val snapshot: List<RealtimeSubscription<*>>
        val waiters: List<CompletableDeferred<Boolean>>
        val reconnected: Boolean
        val nowMillis: Long = clockMillis()
        synchronized(lock) {
            if (closed || suspended || !isCurrentGeneration(generation)) {
                return
            }
            socket = webSocket
            connected = true
            connecting = false
            reconnectAttempt = 0
            reconnectJob?.cancel()
            reconnectJob = null
            connectionCount += 1
            lastInboundNanos = System.nanoTime()
            connectedSinceEpochMillis = nowMillis
            lastInboundEpochMillis = nowMillis
            lastErrorMessage = null
            reconnected = connectionCount > 1
            snapshot = subscriptions.values.toList()
            waiters = connectionWaiters.toList()
            connectionWaiters.clear()
            publishStateLocked()
        }
        waiters.forEach { waiter -> waiter.complete(true) }
        snapshot.forEach { subscription ->
            if (reconnected && subscription.hasConnectedOnce) {
                subscription.emitReconnected()
            }
            subscription.hasConnectedOnce = true
            sendSubscribeIfNeeded(subscription)
        }
        startHeartbeat(webSocket = webSocket, generation = generation)
        logger.info("实时通道已连接")
    }

    private fun handleMessage(
        webSocket: WebSocket,
        generation: Long,
        text: String,
    ) {
        val nowMillis: Long = clockMillis()
        synchronized(lock) {
            if (closed || !isCurrentGeneration(generation)) {
                return
            }
            lastInboundNanos = System.nanoTime()
            lastInboundEpochMillis = nowMillis
            publishStateLocked()
        }
        val frame: RealtimeFrame =
            parseRealtimeFrame(text) ?: run {
                emitUndecodable(domain = null, raw = text)
                return
            }
        when (frame) {
            is RealtimeFrame.Pong -> Unit
            is RealtimeFrame.Response -> deliverResponse(frame)
            is RealtimeFrame.Event -> deliverEvent(frame, text)
            is RealtimeFrame.Unknown -> emitUndecodable(domain = null, raw = frame.raw)
        }
    }

    private fun deliverEvent(
        frame: RealtimeFrame.Event,
        raw: String,
    ) {
        val targets: List<RealtimeSubscription<*>> =
            synchronized(lock) {
                subscriptions.values.filter { subscription ->
                    subscription.domain.name == frame.domain &&
                        (subscription.topic == null || subscription.topic == frame.topic)
                }
            }
        var needsReconnect = false
        targets.forEach { subscription ->
            if (subscription.dispatch(frame = frame, raw = raw)) {
                needsReconnect = true
            }
        }
        if (needsReconnect) {
            logger.warn("实时域 ${frame.domain} 增量解码基准失步，触发重连恢复")
            reconnectNow()
        }
    }

    private fun deliverResponse(frame: RealtimeFrame.Response) {
        val id: String =
            frame.id ?: run {
                logger.warn("实时应答缺少 id，已忽略")
                return
            }
        val controlOperation: String?
        val deferred: CompletableDeferred<RealtimeFrame.Response?>?
        synchronized(lock) {
            deferred = pendingCalls.remove(id)
            controlOperation = if (deferred == null) pendingControlIds.remove(id) else null
        }
        if (deferred != null) {
            deferred.complete(frame)
            return
        }
        if (controlOperation != null) {
            if (frame.ok) {
                logger.debug("实时控制应答已确认：$controlOperation ($id)")
            } else {
                val message: String = frame.error?.message ?: frame.error?.code ?: "未知错误"
                logger.warn("实时控制请求未通过：$controlOperation ($id) - $message")
            }
            return
        }
        logger.warn("实时应答没有对应的调用，已忽略：$id")
    }

    private fun emitUndecodable(
        domain: String?,
        raw: String,
    ) {
        val targets: List<RealtimeSubscription<*>> = synchronized(lock) { subscriptions.values.toList() }
        targets.forEach { subscription -> subscription.emitUndecodable(domain = domain, raw = raw) }
    }

    private fun handleConnectionLost(
        webSocket: WebSocket,
        generation: Long,
        closeCode: Int,
        errorMessage: String? = null,
    ) {
        val waiters: List<CompletableDeferred<Boolean>>
        val calls: List<CompletableDeferred<RealtimeFrame.Response?>>
        val isAuthFailure: Boolean = closeCode == AUTH_CLOSE_CODE || closeCode == HTTP_UNAUTHORIZED_CODE
        synchronized(lock) {
            if (closed || !isCurrentGeneration(generation)) {
                return
            }
            socket = null
            connected = false
            connecting = false
            connectedSinceEpochMillis = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            graceJob?.cancel()
            graceJob = null
            pendingControlIds.clear()
            waiters = connectionWaiters.toList()
            connectionWaiters.clear()
            calls = pendingCalls.values.toList()
            pendingCalls.clear()
            lastErrorMessage = errorMessage
            if (isAuthFailure) {
                authRejected = true
            }
            val shouldReconnect: Boolean = (maintainConnection || subscriptions.isNotEmpty()) && !authRejected && !suspended
            if (shouldReconnect) {
                scheduleReconnectLocked()
            }
            publishStateLocked()
        }
        waiters.forEach { waiter -> waiter.complete(false) }
        calls.forEach { call -> call.complete(null) }
        if (closeCode == AUTH_CLOSE_CODE) {
            authEvents.emit(AuthEvent.Unauthorized)
            logger.warn("实时通道认证失败（4001），停止重连")
        } else if (closeCode == HTTP_UNAUTHORIZED_CODE) {
            logger.warn("实时通道握手鉴权失败（401），停止重连")
        } else {
            logger.info("实时通道已断开")
        }
    }

    private fun startHeartbeat(
        webSocket: WebSocket,
        generation: Long,
    ) {
        val job: Job =
            scope.launch {
                while (isActive) {
                    delay(timing.pingInterval.toMillis())
                    val idleMillis: Long =
                        synchronized(lock) {
                            if (closed || !isCurrentGeneration(generation)) {
                                return@launch
                            }
                            (System.nanoTime() - lastInboundNanos) / NANOS_PER_MILLI
                        }
                    if (idleMillis >= timing.readTimeout.toMillis()) {
                        logger.warn("实时通道心跳超时，重新连接")
                        handleConnectionLost(
                            webSocket = webSocket,
                            generation = generation,
                            closeCode = NO_CLOSE_CODE,
                            errorMessage = "心跳超时",
                        )
                        webSocket.cancel()
                        return@launch
                    }
                    webSocket.send(encodeRealtimeRequest(RealtimeRequest.Ping))
                }
            }
        synchronized(lock) {
            heartbeatJob?.cancel()
            heartbeatJob = job
        }
    }

    private fun scheduleReconnectLocked() {
        if (closed || authRejected || suspended || reconnectJob?.isActive == true) {
            return
        }
        reconnectAttempt += 1
        val attempt: Int = reconnectAttempt
        reconnectJob =
            scope.launch {
                delay(backoffMillis(attempt))
                synchronized(lock) {
                    reconnectJob = null
                }
                ensureConnection()
            }
    }

    private fun backoffMillis(attempt: Int): Long {
        val baseMillis: Long = timing.backoffBase.toMillis()
        val maxMillis: Long = timing.backoffMax.toMillis()
        val grown: Long = if (attempt > Int.MAX_VALUE / baseMillis.coerceAtLeast(1L)) maxMillis else baseMillis * attempt
        return grown.coerceAtMost(maxMillis).coerceAtLeast(0L)
    }

    private fun sendSubscribeIfNeeded(subscription: RealtimeSubscription<*>) {
        val frame: String =
            synchronized(lock) {
                if (!connected || subscription.topic == null || subscription.sentGeneration == connectionGeneration) {
                    return
                }
                subscription.sentGeneration = connectionGeneration
                pendingControlIds[subscription.frameId] = "subscribe:${subscription.domain.name}"
                subscribeFrame(subscription)
            }
        if (!socketSend(frame)) {
            synchronized(lock) {
                pendingControlIds.remove(subscription.frameId)
            }
        }
    }

    private fun removeSubscription(subscription: RealtimeSubscription<*>) {
        val unsubscribeFrameId: String?
        val frame: String?
        synchronized(lock) {
            subscriptions.remove(subscription.id)
            val hasRemainingSubscriber: Boolean =
                subscription.topic != null &&
                    subscriptions.values.any { other ->
                        other.domain.name == subscription.domain.name && other.topic == subscription.topic
                    }
            if (subscription.topic != null && !hasRemainingSubscriber && connected && socket != null) {
                val id: String = "u${nextControlId++}"
                pendingControlIds[id] = "unsubscribe:${subscription.domain.name}"
                unsubscribeFrameId = id
                frame = unsubscribeFrame(frameId = id, subscription = subscription)
            } else {
                unsubscribeFrameId = null
                frame = null
            }
        }
        subscription.events.close()
        if (frame != null && unsubscribeFrameId != null) {
            if (!socketSend(frame)) {
                synchronized(lock) { pendingControlIds.remove(unsubscribeFrameId) }
            }
        }
        scheduleGracefulCloseIfIdle()
    }

    private fun scheduleGracefulCloseIfIdle() {
        val idle: Boolean =
            synchronized(lock) {
                !maintainConnection &&
                    subscriptions.isEmpty() &&
                    pendingCalls.isEmpty() &&
                    (socket != null || connecting)
            }
        if (idle) {
            scheduleGracefulClose()
        }
    }

    private fun scheduleGracefulClose() {
        val job: Job =
            scope.launch {
                delay(timing.gracePeriod.toMillis())
                closeIdleConnection()
            }
        synchronized(lock) {
            graceJob?.cancel()
            graceJob = job
        }
    }

    private fun closeIdleConnection() {
        val webSocket: WebSocket?
        synchronized(lock) {
            if (closed || maintainConnection || subscriptions.isNotEmpty() || pendingCalls.isNotEmpty()) {
                return
            }
            webSocket = socket
            socket = null
            connected = false
            connecting = false
            connectedSinceEpochMillis = null
            connectionGeneration += 1
            pendingControlIds.clear()
            heartbeatJob?.cancel()
            heartbeatJob = null
            graceJob = null
            publishStateLocked()
        }
        webSocket?.close(NORMAL_CLOSE_CODE, null)
        logger.info("实时通道已关闭空闲连接")
    }

    private fun socketSend(frame: String): Boolean {
        val currentSocket: WebSocket? = synchronized(lock) { socket }
        return currentSocket?.send(frame) ?: false
    }

    private fun subscribeFrame(subscription: RealtimeSubscription<*>): String {
        val topic: String = requireNotNull(subscription.topic) { "订阅请求需要 topic" }
        return encodeRealtimeRequest(
            RealtimeRequest.Subscribe(
                id = subscription.frameId,
                domain = subscription.domain.name,
                topic = topic,
                data = subscription.data,
            ),
        )
    }

    private fun unsubscribeFrame(
        frameId: String,
        subscription: RealtimeSubscription<*>,
    ): String {
        val topic: String = requireNotNull(subscription.topic) { "退订请求需要 topic" }
        return encodeRealtimeRequest(
            RealtimeRequest.Unsubscribe(
                id = frameId,
                domain = subscription.domain.name,
                topic = topic,
            ),
        )
    }

    private fun callFrame(
        id: String,
        domain: String,
        method: String,
        session: String?,
        data: JsonObject?,
    ): String =
        encodeRealtimeRequest(
            RealtimeRequest.Call(
                id = id,
                domain = domain,
                method = method,
                session = session,
                data = data,
            ),
        )

    private fun <T : Any> decodeResponse(
        response: RealtimeFrame.Response,
        decode: (String) -> T,
    ): ApiResult<T> {
        if (!response.ok) {
            return ApiResult.Failure(ApiError.Business(summary(), response.error?.message))
        }
        val data: String =
            response.data
                ?: return ApiResult.Failure(ApiError.Contract(summary(), "实时应答缺少 data"))
        return try {
            ApiResult.Success(decode(data))
        } catch (error: SerializationException) {
            ApiResult.Failure(ApiError.Contract(summary(), decodeFailureReason(error)))
        }
    }

    private fun summary(): RequestSummary = RequestSummary(method = WEBSOCKET_METHOD, pathTemplate = declaration.pathTemplate)

    private fun parsePayload(
        domain: String,
        payload: String,
    ): JsonObject =
        try {
            val element: JsonElement = ContractJson.parseToJsonElement(payload)
            element as? JsonObject
                ?: throw IllegalArgumentException("实时通道的 data 必须是 JSON 对象：$domain")
        } catch (error: SerializationException) {
            throw IllegalArgumentException("实时通道的 data 不是合法 JSON：$domain", error)
        }

    /** 回调携带的连接是否仍是当前连接：连接序号不相同时是旧连接的回调。 */
    private fun isCurrentGeneration(generation: Long): Boolean = connectionGeneration == generation

    /** 在持有 [lock] 时根据内部字段计算并发布对外状态快照。 */
    private fun publishStateLocked() {
        val nextStatus: RealtimeConnectionStatus =
            when {
                closed -> RealtimeConnectionStatus.Idle
                authRejected -> RealtimeConnectionStatus.Unauthorized
                suspended -> RealtimeConnectionStatus.Paused
                connected -> RealtimeConnectionStatus.Connected
                connecting -> RealtimeConnectionStatus.Connecting
                reconnectJob?.isActive == true -> RealtimeConnectionStatus.Reconnecting
                else -> RealtimeConnectionStatus.Idle
            }
        mutableConnectionState.value =
            RealtimeConnectionState(
                status = nextStatus,
                reconnectAttempt = reconnectAttempt,
                connectedSinceEpochMillis = if (connected && !closed) connectedSinceEpochMillis else null,
                lastInboundEpochMillis = lastInboundEpochMillis,
                lastErrorMessage = lastErrorMessage,
                suspended = suspended,
            )
    }

    private fun ApiError.detailMessage(): String =
        when (this) {
            is ApiError.Unauthorized -> "认证已失效"
            is ApiError.Network -> failure.toString()
            is ApiError.Http -> "HTTP $status"
            is ApiError.Validation -> message ?: "参数校验失败"
            is ApiError.Business -> message ?: "业务错误"
            is ApiError.RateLimited -> "请求过于频繁"
            is ApiError.Contract -> reason
        }

    private enum class ConnectionWait {
        Connected,
        Timeout,
        Failed,
    }

    private companion object {
        private const val WEBSOCKET_METHOD: String = "WEBSOCKET"
        private const val NORMAL_CLOSE_CODE: Int = 1000
        private const val AUTH_CLOSE_CODE: Int = 4001
        private const val HTTP_UNAUTHORIZED_CODE: Int = 401
        private const val NO_CLOSE_CODE: Int = 0
        private const val NANOS_PER_MILLI: Long = 1_000_000L
        private const val SUSPEND_REASON: String = "suspended"
        private const val MANUAL_RECONNECT_REASON: String = "manual reconnect"
    }
}

/** 一条订阅的本地状态：域、topic、订阅请求的 data 与事件出口（docs/ARCHITECTURE.md §6.5）。 */
private class RealtimeSubscription<T : Any>(
    val id: Long,
    val frameId: String,
    val domain: RealtimeDomain<T>,
    val topic: String?,
    val data: JsonObject?,
    val events: Channel<RealtimeEvent<T>>,
) {
    /** 是否已经在某条连接上建立过；只有这样的订阅在重连后才收到 `Reconnected`。 */
    var hasConnectedOnce: Boolean = false

    /** 已经发送过订阅请求的连接序号；同一连接不重复发送。 */
    var sentGeneration: Long = Long.MIN_VALUE

    /** 分发单帧事件；当增量解码器判定基准失步时返回 true 通知通道重连。 */
    fun dispatch(
        frame: RealtimeFrame.Event,
        raw: String,
    ): Boolean {
        val event: RealtimeEvent<T> =
            try {
                val payload: T? = domain.decode(event = frame.event, data = frame.data)
                if (payload == null) {
                    RealtimeEvent.Undecodable(domain = frame.domain, raw = raw)
                } else {
                    RealtimeEvent.Domain(
                        domain = frame.domain,
                        session = frame.session,
                        topic = frame.topic,
                        event = frame.event,
                        payload = payload,
                    )
                }
            } catch (_: RealtimeDecoderCorruptedException) {
                events.trySend(RealtimeEvent.Undecodable(domain = frame.domain, raw = raw))
                return true
            } catch (_: SerializationException) {
                RealtimeEvent.Undecodable(domain = frame.domain, raw = raw)
            }
        events.trySend(event)
        return false
    }

    fun emitReconnected() {
        events.trySend(RealtimeEvent.Reconnected)
    }

    fun emitUndecodable(
        domain: String?,
        raw: String,
    ) {
        events.trySend(RealtimeEvent.Undecodable(domain = domain, raw = raw))
    }
}
