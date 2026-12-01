package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelManager
import io.github.chinokou.maipanel.core.network.bridge.SoftwareBridgeKeyStore
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.testing.FakeBridgeTunnelEngine
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeLocalNetworkGate
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class BridgeSessionControllerTest {
    @Test
    fun bridgeProfileSkipsLocalNetworkGateHandshakesAndDeletesKeyOnRemoval() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-anonymous"))
                }
                server.on("POST", "/api/webui/auth/logout") {
                    FakeResponse(body = Fixtures.read("auth", "auth-logout"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-ctrl-1")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val localGate = FakeLocalNetworkGate(access = LocalNetworkAccess.PermissionRequired)
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = localGate,
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )

                try {
                    val config =
                        BridgeConfig(
                            networkName = "mpb-ctrl",
                            networkSecret = Secret.of("secret-ctrl"),
                            peers = listOf("tcp://relay-a.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-ctrl",
                            keystoreAlias = "alias-ctrl-1",
                        )
                    val saved =
                        controller.saveBridgeProfile(
                            profileId = null,
                            displayName = "远程实例",
                            bridgeConfig = config,
                        )
                    assertTrue(saved.profile.isBridge)
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                    assertNotNull(keyStore.publicKeyFingerprintShort("alias-ctrl-1"))

                    controller.deleteProfile(saved.profile.id)
                    assertEquals(SessionState.NoProfile, controller.state.value)
                    assertNull(keyStore.publicKeyFingerprintShort("alias-ctrl-1"))
                    assertEquals(engine.startedInstances.size, engine.stoppedInstances.size)
                } finally {
                    controller.close()
                }
            }
        }

    @Test
    fun bridgeHandshakeSyncsRemoteTunnelFlagsAndReopensTunnelOnce() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/_bridge/v1/profile") {
                    FakeResponse(
                        body =
                            """
                            {
                              "bridge_version": "1",
                              "server_name": "MaiBot-Home",
                              "peers": ["tcp://relay-1.example.invalid:11010/", "wss://edge-c.example.invalid/"],
                              "tunnel_flags": {
                                "enable_kcp_proxy": true,
                                "enable_udp_fec": true,
                                "data_compress_algo": "Zstd",
                                "mtu": 1340
                              }
                            }
                            """.trimIndent(),
                    )
                }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-anonymous"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-sync-1")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(access = LocalNetworkAccess.PermissionRequired),
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val initial =
                        BridgeConfig(
                            networkName = "mpb-sync",
                            networkSecret = Secret.of("secret-sync"),
                            peers = listOf("tcp://old.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-sync",
                            keystoreAlias = "alias-sync-1",
                        )
                    controller.saveBridgeProfile(
                        profileId = null,
                        displayName = "同步实例",
                        bridgeConfig = initial,
                    )
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                    assertEquals(2, engine.startedInstances.size)
                    val secondToml: String = engine.startedInstances[1].tomlConfig
                    assertTrue(secondToml.contains("enable_kcp_proxy = true"))
                    assertTrue(secondToml.contains("enable_udp_fec = true"))
                    assertTrue(secondToml.contains("""data_compress_algo = "Zstd""""))
                    assertTrue(secondToml.contains("mtu = 1340"))

                    val stored: BridgeConfig = requireNotNull(profileStore.currentProfile()?.bridgeConfig)
                    assertEquals(listOf("tcp://relay-1.example.invalid:11010", "wss://edge-c.example.invalid"), stored.peers)
                    assertTrue(stored.tunnelFlags.enableKcpProxy)
                    assertTrue(stored.tunnelFlags.enableUdpFec)
                    assertEquals("Zstd", stored.tunnelFlags.dataCompressAlgo)
                    assertEquals(1340, stored.tunnelFlags.mtu)
                } finally {
                    controller.close()
                }
            }
        }

    @Test
    fun bridgeSaveOnlySkipsConnectAndHandoffPlusLoginReusesSingleTunnel() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            FakeMaiBotServer().use { server ->
                var verified = false
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(
                        body =
                            if (verified) {
                                Fixtures.read("auth", "auth-check-authenticated")
                            } else {
                                Fixtures.read("auth", "auth-check-anonymous")
                            },
                    )
                }
                server.on("POST", "/api/webui/auth/verify") {
                    verified = true
                    FakeResponse(
                        headers =
                            listOf("Set-Cookie" to "maibot_session=mpbs1.login-issued-01; Max-Age=604800; Path=/; HttpOnly; SameSite=Lax"),
                        body = Fixtures.read("auth", "auth-verify-success"),
                    )
                }
                server.on("GET", "/api/webui/setup/status") {
                    FakeResponse(body = Fixtures.read("auth", "setup-status-done"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-reuse-1")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(access = LocalNetworkAccess.PermissionRequired),
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val config =
                        BridgeConfig(
                            networkName = "mpb-reuse",
                            networkSecret = Secret.of("secret-reuse"),
                            peers = listOf("tcp://relay-a.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-reuse",
                            keystoreAlias = "alias-reuse-1",
                        )

                    // 仅保存不连接，不启动 EasyTier
                    val savedOnly =
                        controller.saveBridgeProfile(
                            profileId = null,
                            displayName = "仅保存实例",
                            bridgeConfig = config,
                            connectionToken = Secret.of("tok-1"),
                            connectImmediately = false,
                        )
                    assertNull(savedOnly.sessionState)
                    assertEquals(0, engine.startedInstances.size)

                    // 模拟配对阶段移交已打开的隧道句柄并登录，随后 login() 也继续复用该隧道
                    val existingHandle = tunnelManager.open(config)
                    assertEquals(1, engine.startedInstances.size)
                    controller.saveBridgeProfile(
                        profileId = null,
                        displayName = "复用隧道实例",
                        bridgeConfig = config,
                        connectionToken = null,
                        connectImmediately = true,
                        reuseTunnelHandle = existingHandle,
                    )
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                    assertEquals(1, engine.startedInstances.size)
                    assertEquals(0, engine.stoppedInstances.size)

                    val loginResult = controller.login(Secret.of("tok-2"), rememberToken = true)
                    assertTrue(loginResult is ApiResult.Success)
                    assertTrue(controller.state.value is SessionState.Ready)
                    assertEquals(Secret.of("mpbs1.login-issued-01"), profileStore.currentProfile()?.accessToken)
                    assertEquals(Secret.of("mpbs1.login-issued-01"), credentialCache.currentSecret())
                    assertEquals(1, engine.startedInstances.size)
                    assertEquals(0, engine.stoppedInstances.size)
                } finally {
                    controller.close()
                }
                assertEquals(1, engine.stoppedInstances.size)
            }
        }

    @Test
    fun bridgeLoginRejectsMissingIssuedSessionCookieWithoutPersistingPlaintext() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-anonymous"))
                }
                server.on("POST", "/api/webui/auth/verify") {
                    FakeResponse(body = Fixtures.read("auth", "auth-verify-success"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-nocookie")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(),
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val config =
                        BridgeConfig(
                            networkName = "mpb-nocookie",
                            networkSecret = Secret.of("secret-nc"),
                            peers = listOf("tcp://relay-a.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-nc",
                            keystoreAlias = "alias-nocookie",
                        )
                    controller.saveBridgeProfile(
                        profileId = null,
                        displayName = "缺密文实例",
                        bridgeConfig = config,
                    )
                    assertTrue(controller.state.value is SessionState.NeedsLogin)

                    val result = controller.login(Secret.of("PlaintextToken1!"), rememberToken = true)
                    assertTrue(result is ApiResult.Failure)
                    assertTrue((result as ApiResult.Failure).error is ApiError.Contract)
                    assertNull(profileStore.currentProfile()?.accessToken)
                    assertNull(credentialCache.currentSecret())
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                } finally {
                    controller.close()
                }
            }
        }

    @Test
    fun bridgeTokenMaintenancePersistsOnlySealedCookieAndHandlesMissingCookieAndAuthEvent() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            FakeMaiBotServer().use { server ->
                var issueUpdateCookie = true
                var issueRegenCookie = true
                var rejectSetupWith401 = false
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-authenticated"))
                }
                server.on("GET", "/api/webui/setup/status") {
                    if (rejectSetupWith401) {
                        FakeResponse(status = 401, body = """{"error_code":"BRIDGE_SESSION_INVALID","message":"会话已失效"}""")
                    } else {
                        FakeResponse(body = Fixtures.read("auth", "setup-status-done"))
                    }
                }
                server.on("POST", "/api/webui/auth/update") {
                    if (issueUpdateCookie) {
                        FakeResponse(
                            headers =
                                listOf("Set-Cookie" to "maibot_session=mpbs1.updated-01; Max-Age=604800; Path=/; HttpOnly; SameSite=Lax"),
                            body = """{"success":true,"message":"updated"}""",
                        )
                    } else {
                        FakeResponse(body = """{"success":true,"message":"updated"}""")
                    }
                }
                server.on("POST", "/api/webui/auth/regenerate") {
                    if (issueRegenCookie) {
                        FakeResponse(
                            headers =
                                listOf(
                                    "Set-Cookie" to "maibot_session=mpbs1.regen-01; Max-Age=604800; Path=/; HttpOnly; SameSite=Lax",
                                ),
                            body = """{"success":true,"token":"PlainRegenToken1!","message":"regenerated"}""",
                        )
                    } else {
                        FakeResponse(body = """{"success":true,"token":"PlainRegenToken2!","message":"regenerated"}""")
                    }
                }
                server.on("POST", "/api/webui/setup/reset") {
                    FakeResponse(
                        headers = listOf("Set-Cookie" to "maibot_session=mpbs1.reset-01; Max-Age=604800; Path=/; HttpOnly; SameSite=Lax"),
                        body = """{"success":true,"message":"reset"}""",
                    )
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-maint")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(),
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val config =
                        BridgeConfig(
                            networkName = "mpb-maint",
                            networkSecret = Secret.of("secret-maint"),
                            peers = listOf("tcp://relay-a.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-maint",
                            keystoreAlias = "alias-maint",
                        )
                    val saved =
                        controller.saveBridgeProfile(
                            profileId = null,
                            displayName = "维护桥接实例",
                            bridgeConfig = config,
                            connectionToken = Secret.of("mpbs1.initial-01"),
                            connectImmediately = true,
                        )
                    val profileId = saved.profile.id
                    assertTrue(controller.state.value is SessionState.Ready)

                    // 1. changeToken 只持久化网关下发的 mpbs1. 密文
                    val changeOutcome = controller.changeToken(profileId, Secret.of("NewPlainToken1!"))
                    assertTrue(changeOutcome is MaintenanceOutcome.Completed)
                    assertEquals(Secret.of("mpbs1.updated-01"), profileStore.currentProfile()?.accessToken)
                    assertEquals(Secret.of("mpbs1.updated-01"), credentialCache.currentSecret())

                    // 2. regenerateToken 保留明文供一次性展示，持久化仅存 mpbs1. 密文
                    val regenOutcome = controller.regenerateToken(profileId)
                    assertTrue(regenOutcome is MaintenanceOutcome.Completed)
                    assertEquals(Secret.of("PlainRegenToken1!"), controller.issuedCredential.value)
                    assertEquals(Secret.of("mpbs1.regen-01"), profileStore.currentProfile()?.accessToken)
                    assertEquals(Secret.of("mpbs1.regen-01"), credentialCache.currentSecret())

                    // 3. resetSetup(resetToken = true) 持久化 mpbs1. 密文
                    val resetOutcome = controller.resetSetup(profileId, resetToken = true)
                    assertTrue(resetOutcome is MaintenanceOutcome.Completed)
                    assertEquals(Secret.of("mpbs1.reset-01"), profileStore.currentProfile()?.accessToken)
                    assertEquals(Secret.of("mpbs1.reset-01"), credentialCache.currentSecret())

                    // 4. 在线请求收到 401 后经 AuthEvents 立即转入 NeedsLogin
                    rejectSetupWith401 = true
                    val rejectedCall = requireNotNull(controller.activeSession.value).api(AuthApi::class).setupStatus()
                    assertTrue(rejectedCall is ApiResult.Failure)
                    assertTrue((rejectedCall as ApiResult.Failure).error is ApiError.Unauthorized)
                    val after401 = controller.state.first { it is SessionState.NeedsLogin }
                    assertTrue(after401 is SessionState.NeedsLogin)
                    rejectSetupWith401 = false

                    // 5. 恢复 Ready 后，changeToken 缺 Set-Cookie 返回 Contract 错误并转入 NeedsLogin
                    controller.retry()
                    assertTrue(controller.state.value is SessionState.Ready)
                    issueUpdateCookie = false
                    val missingUpdate = controller.changeToken(profileId, Secret.of("NewPlainToken2!"))
                    assertTrue(missingUpdate is MaintenanceOutcome.Failed)
                    assertTrue((missingUpdate as MaintenanceOutcome.Failed).error is ApiError.Contract)
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                    assertEquals(Secret.of("mpbs1.reset-01"), profileStore.currentProfile()?.accessToken)

                    // 6. 恢复 Ready 后，regenerateToken 缺 Set-Cookie 仍提供一次展示，返回 Contract 错误并转入 NeedsLogin
                    controller.retry()
                    assertTrue(controller.state.value is SessionState.Ready)
                    issueRegenCookie = false
                    val missingRegen = controller.regenerateToken(profileId)
                    assertTrue(missingRegen is MaintenanceOutcome.Failed)
                    assertTrue((missingRegen as MaintenanceOutcome.Failed).error is ApiError.Contract)
                    assertEquals(Secret.of("PlainRegenToken2!"), controller.issuedCredential.value)
                    assertTrue(controller.state.value is SessionState.NeedsLogin)
                    assertEquals(Secret.of("mpbs1.reset-01"), profileStore.currentProfile()?.accessToken)
                } finally {
                    controller.close()
                }
            }
        }

    @Test
    fun cancelConnectionAbortsInFlightBridgeHandshakeStopsTunnelAndAllowsRetry() =
        runBlocking {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256Hex =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(held.certificate.encoded)
                    .joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }

            val healthEntered = CountDownLatch(1)
            val blockHealth = AtomicBoolean(true)
            val releaseBlockedHealth = CountDownLatch(1)

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("GET", "/api/webui/health") {
                    if (blockHealth.get()) {
                        healthEntered.countDown()
                        releaseBlockedHealth.await(5, TimeUnit.SECONDS)
                    }
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                }
                server.on("GET", "/api/webui/version-compatibility") {
                    FakeResponse(body = """{"main_program_version":"${CoreCompatibility.MIN_SUPPORTED}"}""")
                }
                server.on("GET", "/api/webui/auth/check") {
                    FakeResponse(body = Fixtures.read("auth", "auth-check-authenticated"))
                }
                server.on("GET", "/api/webui/setup/status") {
                    FakeResponse(body = Fixtures.read("auth", "setup-status-done"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                keyStore.ensureKeyPair("alias-cancel-1")
                val logger = RecordingLogger()
                val clock = FakeClock(Instant.now())
                val authEvents = AuthEvents()
                val credentialCache = SessionCredentialCache()
                val profileStore = InMemoryProfileStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = logger,
                        clock = clock,
                        authEvents = authEvents,
                        userAgent = "MaiPanel/test",
                        secretProvider = credentialCache,
                        issuedSecretSink = credentialCache,
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val controller =
                    SessionController(
                        profileStore = profileStore,
                        credentialCache = credentialCache,
                        sessionFactory = factory,
                        authEvents = authEvents,
                        localNetworkGate = FakeLocalNetworkGate(access = LocalNetworkAccess.Allowed),
                        dispatchers = io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers,
                        logger = logger,
                        clock = clock,
                        bridgeKeyStore = keyStore,
                    )
                try {
                    val config =
                        BridgeConfig(
                            networkName = "mpb-cancel",
                            networkSecret = Secret.of("secret-cancel"),
                            peers = listOf("tcp://relay.example.invalid:11010"),
                            remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                            remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                            sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                            pinnedCertSha256 = certSha256Hex,
                            deviceId = "dev-cancel",
                            keystoreAlias = "alias-cancel-1",
                        )
                    val saved =
                        controller.saveBridgeProfile(
                            profileId = null,
                            displayName = "可取消桥接实例",
                            bridgeConfig = config,
                            connectionToken = Secret.of("mpbs1.cancel-token"),
                            connectImmediately = false,
                        )
                    profileStore.setCurrent(saved.profile.id)

                    val connectJob = async(Dispatchers.Default) { controller.connect() }
                    assertTrue("握手应进入 health 请求", healthEntered.await(5, TimeUnit.SECONDS))
                    assertEquals(SessionState.Connecting, controller.state.value)
                    assertEquals(1, engine.startedInstances.size)

                    controller.cancelConnection()
                    val cancelled =
                        try {
                            connectJob.await()
                            false
                        } catch (_: CancellationException) {
                            true
                        }
                    assertTrue(cancelled)
                    assertEquals(SessionState.NoProfile, controller.state.value)
                    assertNull(controller.activeSession.value)
                    assertEquals(listOf(engine.startedInstances.single().instanceName), engine.stoppedInstances)

                    // 取消后互斥量已释放，后续重新连接应可立即完成
                    blockHealth.set(false)
                    releaseBlockedHealth.countDown()
                    controller.connect()
                    assertTrue(controller.state.value is SessionState.Ready)
                    assertNotNull(controller.activeSession.value)
                } finally {
                    releaseBlockedHealth.countDown()
                    controller.close()
                }
            }
        }
}
