package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.declaration.TestRealtimeDeclaration
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 实时通道（docs/ARCHITECTURE.md §6.5）。 */
class RealtimeChannelTest {
    private lateinit var server: FakeMaiBotServer
    private lateinit var logger: RecordingLogger
    private lateinit var authEvents: AuthEvents
    private lateinit var session: BackendSession
    private lateinit var flowScope: CoroutineScope
    private lateinit var authScope: CoroutineScope
    private lateinit var authCollector: Job
    private val connections: CopyOnWriteArrayList<ServerConnection> = CopyOnWriteArrayList()
    private val authReceived: CopyOnWriteArrayList<AuthEvent> = CopyOnWriteArrayList()
    private val channels: MutableList<RealtimeChannel> = mutableListOf()
    private var onInbound: ((ServerConnection, String) -> Unit)? = null
    private var wsResponse: (() -> FakeResponse)? = null

    @Before
    fun setUp() {
        server = FakeMaiBotServer()
        server.start()
        logger = RecordingLogger()
        authEvents = AuthEvents()
        authScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val subscribed = CountDownLatch(1)
        authCollector =
            authScope.launch {
                authEvents.events
                    .onSubscription { subscribed.countDown() }
                    .collect { event -> authReceived += event }
            }
        assertTrue(subscribed.await(2, TimeUnit.SECONDS), "鉴权事件收集器没有订阅成功")
        flowScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        session = newSession()
        wsResponse = { FakeResponse(webSocketListener = serverListener()) }
        server.on("GET", WS_PATH) { wsResponse?.invoke() ?: FakeResponse(webSocketListener = serverListener()) }
    }

    @After
    fun tearDown() {
        channels.forEach { channel -> channel.close() }
        flowScope.cancel()
        authCollector.cancel()
        authScope.cancel()
        session.close()
        server.close()
    }

    @Test
    fun firstSubscriptionConnectsWithTokenAndCookie() {
        val channel: RealtimeChannel = newChannel()
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC, """{"replay":10}""").collect { event -> events += event }
        }

        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()
        val handshake = server.requests().first { request -> request.url.encodedPath == WS_PATH }
        assertEquals("ws-token", handshake.url.queryParameter("token"))
        assertEquals("maibot_session=session-token", handshake.headers["Cookie"])

        val subscribeFrame: String = connection.awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }
        assertTrue(subscribeFrame.contains("\"domain\":\"logs\""))
        assertTrue(subscribeFrame.contains("\"topic\":\"main\""))
        assertTrue(subscribeFrame.contains("\"data\":{\"replay\":10}"))

        connection.webSocket.send(
            """{"op":"event","domain":"logs","event":"snapshot","topic":"main","data":{"entries":[]}}""",
        )
        awaitUntil { events.any { event -> event is RealtimeEvent.Domain<*> } }
        val domainEvent = events.filterIsInstance<RealtimeEvent.Domain<String>>().single()
        assertEquals("logs", domainEvent.domain)
        assertEquals("snapshot", domainEvent.event)
        assertEquals("""{"entries":[]}""", domainEvent.payload)
    }

    @Test
    fun badFrameBecomesUndecodableAndSubscriptionContinues() {
        val channel: RealtimeChannel = newChannel()
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()
        connection.awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        connection.webSocket.send("not-a-json-frame")
        connection.webSocket.send("""{"op":"event","domain":"logs","event":"entry","topic":"main","data":{"entry":"ok"}}""")

        awaitUntil { events.any { event -> event is RealtimeEvent.Domain<*> } }
        val undecodable = events.filterIsInstance<RealtimeEvent.Undecodable>().single()
        assertEquals("not-a-json-frame", undecodable.raw)
        assertTrue(
            logger.entries.none { entry -> entry.message.contains("not-a-json-frame") },
            "原始帧被写入了日志",
        )
    }

    @Test
    fun undecodableDomainEventKeepsRawFrame() {
        val channel: RealtimeChannel = newChannel()
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel
                .subscribe(realtimeDomain("maisaka_monitor") { _, _ -> null }, REALTIME_MAIN_TOPIC)
                .collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()
        connection.awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        val raw = """{"op":"event","domain":"maisaka_monitor","event":"planner.delta","topic":"main","data":{}}"""
        connection.webSocket.send(raw)

        awaitUntil { events.any { event -> event is RealtimeEvent.Undecodable } }
        assertEquals(raw, events.filterIsInstance<RealtimeEvent.Undecodable>().single().raw)
    }

    @Test
    fun chatPushDomainReceivesSessionWithoutSubscribeFrame() {
        val channel: RealtimeChannel = newChannel()
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(realtimeDomain("chat") { _, data -> data }).collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()

        connection.webSocket.send(
            """{"op":"event","domain":"chat","event":"user_message","session":"s-1","data":{"content":"hi"}}""",
        )
        awaitUntil { events.any { event -> event is RealtimeEvent.Domain<*> } }
        val domainEvent = events.filterIsInstance<RealtimeEvent.Domain<String>>().single()
        assertEquals("chat", domainEvent.domain)
        assertEquals("s-1", domainEvent.session)
        assertNull(domainEvent.topic)
        assertTrue(connection.messages.none { text -> text.contains("\"op\":\"subscribe\"") })
    }

    @Test
    fun lastSubscriptionClosesConnectionAfterGracePeriod() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(gracePeriod = Duration.ofMillis(100)),
            )
        val collector: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()
        assertTrue(!connection.closed)

        collector.cancel()

        awaitUntil { connection.closed }
    }

    @Test
    fun closeEndsSubscriptionFlows() {
        val channel: RealtimeChannel = newChannel()
        val collector: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connections.isNotEmpty() }

        channel.close()

        runBlocking {
            withTimeout(2_000) { collector.join() }
        }
        assertTrue(collector.isCompleted)
    }

    @Test
    fun subscriptionAddedAfterConnectGetsReconnected() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(backoffBase = Duration.ofMillis(30), backoffMax = Duration.ofMillis(100)),
            )
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
        }
        awaitUntil { connections.isNotEmpty() }
        connections.first().awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        val lateEvents: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { event -> lateEvents += event }
        }
        awaitUntil {
            connections.first().messages.count { text -> text.contains("\"op\":\"subscribe\"") } >= 2
        }

        connections.first().webSocket.close(CLOSE_RESTART, "restart")

        awaitUntil { connections.size >= 2 }
        awaitUntil { lateEvents.any { event -> event is RealtimeEvent.Reconnected } }
    }

    @Test
    fun freshSubscriptionAfterIdleCloseGetsNoReconnected() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(gracePeriod = Duration.ofMillis(100)),
            )
        val first: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connections.isNotEmpty() }
        first.cancel()
        awaitUntil { connections.first().closed }

        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { event -> events += event }
        }
        awaitUntil { connections.size >= 2 }
        connections[1].awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        assertTrue(events.none { event -> event is RealtimeEvent.Reconnected })
    }

    @Test
    fun reconnectsAndRestoresSubscriptions() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(backoffBase = Duration.ofMillis(30), backoffMax = Duration.ofMillis(100)),
            )
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        connections.first().awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        connections.first().webSocket.close(CLOSE_RESTART, "restart")

        awaitUntil { connections.size >= 2 }
        val restored: String = connections[1].awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }
        assertTrue(restored.contains("\"domain\":\"logs\""))
        awaitUntil { events.any { event -> event is RealtimeEvent.Reconnected } }
    }

    @Test
    fun authCloseEmitsAuthEventAndStopsReconnecting() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(backoffBase = Duration.ofMillis(30), backoffMax = Duration.ofMillis(100)),
            )
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
        }
        awaitUntil { connections.isNotEmpty() }
        connections.first().awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        connections.first().webSocket.close(CLOSE_AUTH, "认证失败，请重新登录")

        awaitUntil { authReceived.contains(AuthEvent.Unauthorized) }
        Thread.sleep(400)
        assertEquals(1, connections.size, "4001 之后不应重连")
    }

    @Test
    fun heartbeatTimeoutReconnects() {
        val channel: RealtimeChannel =
            newChannel(
                timing =
                    defaultTiming().copy(
                        pingInterval = Duration.ofMillis(100),
                        readTimeout = Duration.ofMillis(250),
                        backoffBase = Duration.ofMillis(30),
                        backoffMax = Duration.ofMillis(100),
                    ),
            )
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
        }
        awaitUntil { connections.isNotEmpty() }

        awaitUntil { connections.size >= 2 }
    }

    @Test
    fun callDecodesResponse() {
        onInbound = { connection, text ->
            if (text.contains("\"op\":\"call\"")) {
                val id: String? = CALL_ID_PATTERN.find(text)?.groupValues?.get(1)
                if (id != null) {
                    connection.webSocket.send("""{"op":"response","id":"$id","ok":true,"data":{"session":"s-1"}}""")
                }
            }
        }
        val channel: RealtimeChannel = newChannel()

        val result: ApiResult<CallResponseDto> =
            runBlocking {
                channel.call(
                    domain = "chat",
                    method = "session.open",
                    payload = """{"user_name":"x"}""",
                    session = "s-1",
                ) { data ->
                    ContractJson.decodeFromString(CallResponseDto.serializer(), data)
                }
            }

        assertEquals("s-1", assertIs<ApiResult.Success<CallResponseDto>>(result).value.session)
        val callFrame: String = connections.first().awaitFrame { text -> text.contains("\"op\":\"call\"") }
        assertTrue(callFrame.contains("\"domain\":\"chat\""))
        assertTrue(callFrame.contains("\"method\":\"session.open\""))
        assertTrue(callFrame.contains("\"session\":\"s-1\""))
        assertTrue(callFrame.contains("\"data\":{\"user_name\":\"x\"}"))
    }

    @Test
    fun callErrorResponseBecomesBusinessFailure() {
        onInbound = { connection, text ->
            if (text.contains("\"op\":\"call\"")) {
                val id: String? = CALL_ID_PATTERN.find(text)?.groupValues?.get(1)
                if (id != null) {
                    connection.webSocket.send(
                        """{"op":"response","id":"$id","ok":false,"error":{"code":"missing_session","message":"缺少 session"}}""",
                    )
                }
            }
        }
        val channel: RealtimeChannel = newChannel()

        val result: ApiResult<CallResponseDto> =
            runBlocking {
                channel.call(domain = "chat", method = "session.open") { data ->
                    ContractJson.decodeFromString(CallResponseDto.serializer(), data)
                }
            }

        val business = assertIs<ApiError.Business>(assertIs<ApiResult.Failure>(result).error)
        assertEquals("缺少 session", business.message)
    }

    @Test
    fun callWithoutDataBecomesContractFailure() {
        onInbound = { connection, text ->
            if (text.contains("\"op\":\"call\"")) {
                val id: String? = CALL_ID_PATTERN.find(text)?.groupValues?.get(1)
                if (id != null) {
                    connection.webSocket.send("""{"op":"response","id":"$id","ok":true}""")
                }
            }
        }
        val channel: RealtimeChannel = newChannel()

        val result: ApiResult<CallResponseDto> =
            runBlocking {
                channel.call(domain = "chat", method = "session.open") { data ->
                    ContractJson.decodeFromString(CallResponseDto.serializer(), data)
                }
            }

        assertIs<ApiError.Contract>(assertIs<ApiResult.Failure>(result).error)
    }

    @Test
    fun startKeepsIdleConnectionOpenWithoutSubscriptionsAndUpdatesState() {
        val channel: RealtimeChannel =
            newChannel(timing = defaultTiming().copy(gracePeriod = Duration.ofMillis(80)))

        channel.start()

        awaitUntil { connections.isNotEmpty() }
        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Connected }
        Thread.sleep(150)
        assertTrue(!connections.first().closed, "持久模式在没有订阅时不应触发空闲关闭")
    }

    @Test
    fun subscribeAckDoesNotEmitUnknownCallWarning() {
        onInbound = { connection, text ->
            if (text.contains("\"op\":\"subscribe\"")) {
                val id: String? = SUBSCRIBE_ID_PATTERN.find(text)?.groupValues?.get(1)
                if (id != null) {
                    connection.webSocket.send("""{"op":"response","id":"$id","ok":true}""")
                }
            }
        }
        val channel: RealtimeChannel = newChannel()
        val collector: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connections.isNotEmpty() }
        connections.first().awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }
        Thread.sleep(100)
        collector.cancel()

        assertTrue(
            logger.entries.none { entry ->
                entry.level == RecordingLogger.Level.Warn && entry.message.contains("没有对应的调用")
            },
        )
    }

    @Test
    fun suspendAndResumeRestoresSubscriptionsAndEmitsReconnected() {
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(backoffBase = Duration.ofMillis(30), backoffMax = Duration.ofMillis(100)),
            )
        channel.start()
        val events: CopyOnWriteArrayList<RealtimeEvent<String>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        connections.first().awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        channel.suspendConnection()
        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Paused }
        awaitUntil { connections.first().closed }
        Thread.sleep(120)
        assertEquals(1, connections.size, "挂起期间不应自动重连")

        channel.resumeConnection()
        awaitUntil { connections.size >= 2 }
        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Connected }
        connections[1].awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }
        awaitUntil { events.any { event -> event is RealtimeEvent.Reconnected } }
    }

    @Test
    fun reconnectNowBreaksLongBackoffWait() {
        var allowToken: Boolean = false
        val channel: RealtimeChannel =
            session
                .realtime(
                    endpoint = TestRealtimeDeclaration,
                    tokenSource =
                        WsTokenSource {
                            if (allowToken) {
                                ApiResult.Success(Secret.of(WS_TOKEN))
                            } else {
                                ApiResult.Failure(
                                    ApiError.Network(
                                        RequestSummary("GET", "/api/webui/ws-token"),
                                        NetworkFailure.Unreachable,
                                    ),
                                )
                            }
                        },
                    timing = defaultTiming().copy(backoffBase = Duration.ofSeconds(30), backoffMax = Duration.ofSeconds(30)),
                ).also { created -> channels += created }

        channel.start()
        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Reconnecting }

        allowToken = true
        channel.reconnectNow()
        awaitUntil { connections.isNotEmpty() }
        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Connected }
    }

    @Test
    fun unauthorizedWsTokenStopsReconnectAndMarksUnauthorized() {
        var tokenCalls: Int = 0
        server.on("GET", "/api/webui/ws-token") {
            tokenCalls += 1
            FakeResponse(status = 401, body = """{"detail":"unauthorized"}""")
        }
        val channel: RealtimeChannel =
            session
                .realtime(
                    endpoint = TestRealtimeDeclaration,
                    timing = defaultTiming().copy(backoffBase = Duration.ofMillis(20), backoffMax = Duration.ofMillis(40)),
                ).also { created -> channels += created }

        channel.start()

        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Unauthorized }
        awaitUntil { authReceived.contains(AuthEvent.Unauthorized) }
        Thread.sleep(150)
        assertEquals(1, tokenCalls, "ws-token 返回 401 后不应继续重试")
        assertTrue(connections.isEmpty())
    }

    @Test
    fun httpUnauthorizedUpgradeStopsReconnect() {
        wsResponse = { FakeResponse(status = 401, body = """{"detail":"bad token"}""") }
        val channel: RealtimeChannel =
            newChannel(
                timing = defaultTiming().copy(backoffBase = Duration.ofMillis(20), backoffMax = Duration.ofMillis(40)),
            )

        channel.start()

        awaitUntil { channel.connectionState.value.status == RealtimeConnectionStatus.Unauthorized }
        awaitUntil { authReceived.contains(AuthEvent.Unauthorized) }
        Thread.sleep(150)
        assertEquals(1, server.requests().count { request -> request.url.encodedPath == WS_PATH })
    }

    private fun serverListener(): WebSocketListener =
        object : WebSocketListener() {
            override fun onOpen(
                webSocket: WebSocket,
                response: Response,
            ) {
                connections += ServerConnection(webSocket)
            }

            override fun onMessage(
                webSocket: WebSocket,
                text: String,
            ) {
                val connection: ServerConnection = connections.firstOrNull { candidate -> candidate.webSocket === webSocket } ?: return
                connection.messages += text
                onInbound?.invoke(connection, text)
            }

            override fun onClosing(
                webSocket: WebSocket,
                code: Int,
                reason: String,
            ) {
                connections.firstOrNull { candidate -> candidate.webSocket === webSocket }?.closed = true
                webSocket.close(code, null)
            }
        }

    private fun logsDomain(): RealtimeDomain<String> = realtimeDomain("logs") { _, data -> data }

    @Test
    fun defaultTokenSourceFetchesWsToken() {
        server.on("GET", "/api/webui/ws-token") {
            FakeResponse(body = """{"success":true,"token":"fetched-token","expires_in":60}""")
        }
        val channel: RealtimeChannel =
            session.realtime(TestRealtimeDeclaration, defaultTiming()).also { created -> channels += created }
        flowScope.launch {
            channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
        }
        awaitUntil { connections.isNotEmpty() }

        val handshake = server.requests().first { request -> request.url.encodedPath == WS_PATH }
        assertEquals("fetched-token", handshake.url.queryParameter("token"))
    }

    @Test
    fun sharedTopicUnsubscribesOnlyWhenLastSubscriberLeaves() {
        val channel: RealtimeChannel = newChannel()
        val firstJob: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connections.isNotEmpty() }
        val connection: ServerConnection = connections.first()
        connection.awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        val secondJob: Job =
            flowScope.launch {
                channel.subscribe(logsDomain(), REALTIME_MAIN_TOPIC).collect { }
            }
        awaitUntil { connection.messages.count { text -> text.contains("\"op\":\"subscribe\"") } >= 2 }

        firstJob.cancel()
        Thread.sleep(150)
        assertTrue(
            connection.messages.none { text -> text.contains("\"op\":\"unsubscribe\"") },
            "同 topic 仍有活跃订阅时不应发送 unsubscribe",
        )

        secondJob.cancel()
        val unsubscribeFrame: String = connection.awaitFrame { text -> text.contains("\"op\":\"unsubscribe\"") }
        assertTrue(unsubscribeFrame.contains("\"domain\":\"logs\""))
        assertTrue(unsubscribeFrame.contains("\"topic\":\"main\""))
    }

    @Test
    fun corruptedMonitorDeltaTriggersReconnect() {
        val channel: RealtimeChannel = newChannel()
        val events: CopyOnWriteArrayList<RealtimeEvent<*>> = CopyOnWriteArrayList()
        flowScope.launch {
            channel.subscribe(ContractRealtimeDomains.monitor(), REALTIME_MAIN_TOPIC).collect { event -> events += event }
        }
        awaitUntil { connections.isNotEmpty() }
        val firstConnection: ServerConnection = connections.first()
        firstConnection.awaitFrame { text -> text.contains("\"op\":\"subscribe\"") }

        // 在未建立 planner 基准时下发 planner.delta，应触发增量损坏重连
        firstConnection.webSocket.send(
            """{"op":"event","domain":"maisaka_monitor","event":"planner.delta","topic":"main","data":{"session_id":"s1","run_id":"r1","cycle_id":1,"base_event_id":99,"event_type":"planner.finalized","changes":{"event_id":100},"removed_fields":[]}}""",
        )

        awaitUntil { connections.size >= 2 }
        assertTrue(events.any { event -> event is RealtimeEvent.Undecodable })
    }

    private fun newChannel(timing: RealtimeTiming = defaultTiming()): RealtimeChannel =
        session
            .realtime(
                endpoint = TestRealtimeDeclaration,
                tokenSource = WsTokenSource { ApiResult.Success(Secret.of(WS_TOKEN)) },
                timing = timing,
            ).also { channel -> channels += channel }

    private fun defaultTiming(): RealtimeTiming =
        RealtimeTiming(
            pingInterval = Duration.ofSeconds(30),
            readTimeout = Duration.ofSeconds(30),
            gracePeriod = Duration.ofMillis(200),
            backoffBase = Duration.ofMillis(50),
            backoffMax = Duration.ofMillis(200),
            connectTimeout = Duration.ofSeconds(5),
            callTimeout = Duration.ofSeconds(5),
        )

    private fun awaitUntil(
        timeoutMillis: Long = 5_000,
        condition: () -> Boolean,
    ) {
        val deadline: Long = System.nanoTime() + timeoutMillis * NANOS_PER_MILLI
        while (System.nanoTime() < deadline) {
            if (condition()) {
                return
            }
            Thread.sleep(POLL_MILLIS)
        }
        throw AssertionError("等待条件超时（${timeoutMillis}ms）")
    }

    private fun newSession(): BackendSession {
        val url = server.url("/")
        val endpoint = ServerEndpoint(scheme = Scheme.Http, host = url.host, port = url.port, basePath = "")
        return BackendSessionFactory(
            logger = logger,
            clock = FakeClock(Instant.now()),
            authEvents = authEvents,
            userAgent = USER_AGENT,
            secretProvider = SecretProvider { Secret.of("session-token") },
            issuedSecretSink = IssuedSecretSink { },
            dispatchers = DefaultAppDispatchers,
        ).create(endpoint = endpoint, trustPolicy = TrustPolicy.System, cleartextAcknowledged = true)
    }

    /** 服务端一侧的一条连接：收到的帧与关闭状态。 */
    private class ServerConnection(
        val webSocket: WebSocket,
    ) {
        val messages: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

        @Volatile
        var closed: Boolean = false

        fun awaitFrame(
            timeoutMillis: Long = 5_000,
            predicate: (String) -> Boolean,
        ): String {
            val deadline: Long = System.nanoTime() + timeoutMillis * NANOS_PER_MILLI
            while (System.nanoTime() < deadline) {
                messages.firstOrNull(predicate)?.let { text -> return text }
                Thread.sleep(POLL_MILLIS)
            }
            throw AssertionError("没有等到期望的帧，已收到：$messages")
        }
    }

    private companion object {
        private const val WS_PATH: String = "/api/webui/ws"
        private const val WS_TOKEN: String = "ws-token"
        private const val USER_AGENT: String = "MaiPanel/test"
        private const val CLOSE_RESTART: Int = 1012
        private const val CLOSE_AUTH: Int = 4001
        private const val POLL_MILLIS: Long = 10L
        private const val NANOS_PER_MILLI: Long = 1_000_000L
        private val CALL_ID_PATTERN: Regex = Regex(""""id":"(c\d+)"""")
        private val SUBSCRIBE_ID_PATTERN: Regex = Regex(""""id":"(s\d+)"""")
    }
}

/** 实时调用应答的最小 DTO。 */
@Serializable
private data class CallResponseDto(
    val session: String = "",
)
