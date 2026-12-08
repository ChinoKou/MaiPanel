package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairBeginRequestDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairCompleteRequestDto
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.testing.FakeBridgeTunnelEngine
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64

class BridgeProtocolTest {
    @Test
    fun pairingCodecRoundTripsDefaultsAndCustomOverrides() {
        val netId = ByteArray(16) { index -> (index + 1).toByte() }
        val netSecret = ByteArray(32) { index -> (index * 3 + 7).toByte() }
        val certFp = ByteArray(32) { index -> (0xA0 + index).toByte() }
        val pairToken = ByteArray(16) { index -> (0x50 + index).toByte() }
        val peers =
            listOf(
                "tcp://relay-a.example.invalid:11010",
                "wss://relay-b.example.invalid:443/ws",
                "https://edge-a.example.invalid:8443",
            )

        val defaultCode: String =
            BridgePairingCodec.encode(
                netIdBytes = netId,
                netSecretBytes = netSecret,
                certFpBytes = certFp,
                pairTokenBytes = pairToken,
                peers = peers,
            )
        assertTrue(defaultCode.startsWith("MPB1:"))
        val decoded: BridgePairingPayload = BridgePairingCodec.decode(defaultCode)
        assertEquals("maipanel-0102030405060708090a0b0c0d0e0f10", decoded.networkName)
        assertEquals(Base64.getUrlEncoder().withoutPadding().encodeToString(netSecret), decoded.networkSecret.reveal())
        assertEquals(encodeHexLower(certFp), decoded.certFingerprintSha256)
        assertEquals(encodeHexLower(pairToken), decoded.pairToken.reveal())
        assertEquals(peers, decoded.peers)
        assertEquals(BridgeConfig.DEFAULT_OVERLAY_HOST, decoded.remoteOverlayHost)
        assertEquals(BridgeConfig.DEFAULT_REMOTE_PORT, decoded.remotePort)
        assertEquals(BridgeConfig.DEFAULT_SNI_HOST, decoded.sniHost)

        val customFlags =
            BridgeTunnelFlags(
                defaultProtocol = "udp",
                mtu = 1320,
                enableKcpProxy = true,
                enableQuicProxy = true,
                enableUdpFec = true,
                enableUdpFecKcp = true,
                dataCompressAlgo = "Zstd",
                encryptionAlgorithm = "chacha20",
            )
        val customCode: String =
            BridgePairingCodec.encode(
                netIdBytes = netId,
                netSecretBytes = netSecret,
                certFpBytes = certFp,
                pairTokenBytes = pairToken,
                peers = listOf("udp://198.51.100.4:11010/", "quic://custom.example.invalid:11012"),
                remoteOverlayHost = "10.99.0.1",
                remotePort = 24443,
                sniHost = "custom.bridge.local",
                tunnelFlags = customFlags,
            )
        val customDecoded: BridgePairingPayload = BridgePairingCodec.decode(customCode)
        assertEquals("10.99.0.1", customDecoded.remoteOverlayHost)
        assertEquals(24443, customDecoded.remotePort)
        assertEquals("custom.bridge.local", customDecoded.sniHost)
        assertEquals(listOf("udp://198.51.100.4:11010", "quic://custom.example.invalid:11012"), customDecoded.peers)
        assertEquals(customFlags, customDecoded.tunnelFlags)

        val clientToml: String =
            BridgeTunnelConfigBuilder.buildClientToml(
                instanceName = "mpb-test",
                networkName = customDecoded.networkName,
                networkSecret = customDecoded.networkSecret,
                peers = customDecoded.peers,
                localBindPort = 18080,
                remoteOverlayHost = customDecoded.remoteOverlayHost,
                remotePort = customDecoded.remotePort,
                tunnelFlags = customDecoded.tunnelFlags,
                hostname = "mp-a1b2c3d4e5f6",
            )
        assertTrue(clientToml.contains("""hostname = "mp-a1b2c3d4e5f6""""))
        assertTrue(clientToml.contains(""""tcp://0.0.0.0:0""""))
        assertTrue(clientToml.contains(""""udp://0.0.0.0:0""""))
        assertTrue(clientToml.contains(""""quic://0.0.0.0:0""""))
        assertTrue(clientToml.contains(""""ws://0.0.0.0:0""""))
        assertTrue(clientToml.contains("enable_kcp_proxy = true"))
        assertTrue(clientToml.contains("enable_udp_fec = true"))
        assertTrue(clientToml.contains("""data_compress_algo = "Zstd""""))
        assertTrue(clientToml.contains("""encryption_algorithm = "chacha20""""))
        assertTrue(clientToml.contains("mtu = 1320"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pairingCodecRejectsWrongPrefix() {
        BridgePairingCodec.decode("INVALID:12345")
    }

    @Test
    fun twoStagePairingRetriesWrongTokenAndCompletesAtomically() =
        runTest {
            val held: HeldCertificate =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val serverCerts: HandshakeCertificates =
                HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256: ByteArray = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)

            FakeMaiBotServer().use { server ->
                server.useHttps(serverCerts)
                server.on("POST", "/_bridge/v1/pair/begin") {
                    FakeResponse(
                        body =
                            """
                            {
                              "device_id": "mp-112233445566",
                              "bridge_version": "1",
                              "server_name": "MaiBot-Home",
                              "expires_at": 1730000480.0
                            }
                            """.trimIndent(),
                    )
                }
                var completeCalls = 0
                server.on("POST", "/_bridge/v1/pair/complete") {
                    completeCalls += 1
                    if (completeCalls == 1) {
                        FakeResponse(status = 401, body = """{"valid":false,"message":"令牌错误"}""")
                    } else {
                        FakeResponse(
                            body =
                                """
                                {
                                  "device_id": "mp-112233445566",
                                  "device_name": "V2329A",
                                  "bridge_version": "1",
                                  "server_name": "MaiBot-Home",
                                  "session_token": "mpbs1.sealed-session-01",
                                  "session_expires_at": 1730604800.0
                                }
                                """.trimIndent(),
                        )
                    }
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val logger = RecordingLogger()
                val keyStore = SoftwareBridgeKeyStore()
                val clock = FakeClock(Instant.ofEpochSecond(1_730_000_000L))
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = logger,
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val client =
                    BridgePairingClient(
                        tunnelManager = tunnelManager,
                        keyStore = keyStore,
                        userAgent = "MaiPanel/test",
                        clock = clock,
                        logger = logger,
                        exchangeRetryCount = 1,
                    )

                val payload =
                    BridgePairingPayload(
                        networkName = "maipanel-0102030405060708090a0b0c0d0e0f10",
                        networkSecret = Secret.of("secret-value"),
                        certFingerprintSha256 = encodeHexLower(certSha256),
                        pairToken = Secret.of("abcdef0123456789abcdef0123456789"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                    )

                val stages = mutableListOf<BridgePairingStage>()
                val beginResult =
                    client.beginPairing(
                        payload = payload,
                        clientId = "mp-112233445566",
                        deviceModel = "V2329A",
                        keystoreAlias = "bridge-alias-1",
                        onStage = { stages += it },
                    )

                assertTrue(beginResult is ApiResult.Success)
                val pending = (beginResult as ApiResult.Success).value
                assertEquals("mp-112233445566", pending.deviceId)
                assertEquals("MaiBot-Home", pending.serverName)
                assertEquals(
                    listOf(
                        BridgePairingStage.GeneratingKey,
                        BridgePairingStage.StartingTunnel,
                        BridgePairingStage.Handshaking,
                        BridgePairingStage.AwaitingLogin,
                    ),
                    stages,
                )
                // 阶段 1 完成后临时隧道仍在运行，未提前关闭
                assertEquals(1, engine.startedInstances.size)
                assertTrue(
                    engine.startedInstances
                        .single()
                        .tomlConfig
                        .contains("""hostname = "mp-112233445566""""),
                )
                assertTrue(engine.stoppedInstances.isEmpty())

                // 阶段 2 输入错误令牌：返回业务失败但保留隧道与密钥支持重试
                val wrongResult = pending.complete(Secret.of("bad-token"))
                assertTrue(wrongResult is ApiResult.Failure)
                assertTrue(engine.stoppedInstances.isEmpty())
                assertNotNull(keyStore.publicKeyFingerprintShort("bridge-alias-1"))

                // 阶段 2 输入正确令牌：完成入库并关闭临时隧道，保留设备密钥
                val okResult = pending.complete(Secret.of("valid-token"))
                assertTrue(okResult is ApiResult.Success)
                val outcome = (okResult as ApiResult.Success).value
                assertEquals("mp-112233445566", outcome.bridgeConfig.deviceId)
                assertEquals("V2329A", outcome.deviceName)
                assertEquals(Secret.of("mpbs1.sealed-session-01"), outcome.sessionToken)
                assertEquals(1_730_604_800.0, outcome.sessionExpiresAtEpochSeconds, 0.001)
                assertEquals(2, completeCalls)
                assertEquals(engine.startedInstances.single().instanceName, engine.stoppedInstances.single())
                assertNotNull(keyStore.publicKeyFingerprintShort("bridge-alias-1"))

                val beginReq = server.requests().first()
                val beginDto = ContractJson.decodeFromString(BridgePairBeginRequestDto.serializer(), beginReq.body?.utf8().orEmpty())
                assertEquals("mp-112233445566", beginDto.clientId)
                assertEquals("V2329A", beginDto.deviceModel)
                val completeReq = server.requests().last()
                val completeDto =
                    ContractJson.decodeFromString(
                        BridgePairCompleteRequestDto.serializer(),
                        completeReq.body?.utf8().orEmpty(),
                    )
                assertEquals("valid-token", completeDto.webuiToken.reveal())
                val pubBytes = Base64.getDecoder().decode(beginDto.devicePublicKeySpkiBase64)
                val pubKey: PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
                val proofBytes = Base64.getUrlDecoder().decode(beginDto.proofSignature)
                val verifier = Signature.getInstance("SHA256withECDSA")
                verifier.initVerify(pubKey)
                verifier.update(payload.pairToken.reveal().encodeToByteArray())
                assertTrue(verifier.verify(proofBytes))
            }
        }

    @Test
    fun cancellingPendingPairingNotifiesHostAndCleansUpKeyAndTunnel() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256 = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("POST", "/_bridge/v1/pair/begin") {
                    FakeResponse(body = """{"device_id":"mp-cancel01","server_name":"Host"}""")
                }
                var cancelCalled = false
                server.on("POST", "/_bridge/v1/pair/cancel") {
                    cancelCalled = true
                    FakeResponse(body = """{"cancelled":true}""")
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = RecordingLogger(),
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val client =
                    BridgePairingClient(
                        tunnelManager = tunnelManager,
                        keyStore = keyStore,
                        userAgent = "MaiPanel/test",
                        clock = FakeClock(Instant.now()),
                        logger = RecordingLogger(),
                        exchangeRetryCount = 1,
                    )
                val payload =
                    BridgePairingPayload(
                        networkName = "mpb-cancel",
                        networkSecret = Secret.of("secret"),
                        certFingerprintSha256 = encodeHexLower(certSha256),
                        pairToken = Secret.of("0123456789abcdef0123456789abcdef"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                    )

                val pending =
                    (
                        client.beginPairing(
                            payload = payload,
                            clientId = "mp-cancel01",
                            deviceModel = "Pixel",
                            keystoreAlias = "bridge-alias-cancel",
                        ) as ApiResult.Success
                    ).value

                pending.cancel()
                assertTrue(cancelCalled)
                assertEquals(1, engine.stoppedInstances.size)
                assertNull(keyStore.publicKeyFingerprintShort("bridge-alias-cancel"))
            }
        }

    @Test
    fun completePairingRejectsMissingSessionToken() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256 = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("POST", "/_bridge/v1/pair/begin") {
                    FakeResponse(body = """{"device_id":"mp-nosess","server_name":"Host"}""")
                }
                server.on("POST", "/_bridge/v1/pair/complete") {
                    FakeResponse(body = """{"device_id":"mp-nosess","device_name":"Pixel","server_name":"Host"}""")
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = RecordingLogger(),
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val client =
                    BridgePairingClient(
                        tunnelManager = tunnelManager,
                        keyStore = keyStore,
                        userAgent = "MaiPanel/test",
                        clock = FakeClock(Instant.now()),
                        logger = RecordingLogger(),
                        exchangeRetryCount = 1,
                    )
                val payload =
                    BridgePairingPayload(
                        networkName = "mpb-nosess",
                        networkSecret = Secret.of("secret"),
                        certFingerprintSha256 = encodeHexLower(certSha256),
                        pairToken = Secret.of("0123456789abcdef0123456789abcdef"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                    )

                val pending =
                    (
                        client.beginPairing(
                            payload = payload,
                            clientId = "mp-nosess",
                            deviceModel = "Pixel",
                            keystoreAlias = "bridge-alias-nosess",
                        ) as ApiResult.Success
                    ).value
                try {
                    val result = pending.complete(Secret.of("valid-token"))
                    assertTrue(result is ApiResult.Failure)
                    val error = (result as ApiResult.Failure).error
                    assertTrue(error is ApiError.Contract)
                } finally {
                    pending.close()
                }
            }
        }

    @Test
    fun completePairingCleansUpTunnelAndKeyOnPairLocked() =
        runTest {
            val held =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val certs = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256 = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)

            FakeMaiBotServer().use { server ->
                server.useHttps(certs)
                server.on("POST", "/_bridge/v1/pair/begin") {
                    FakeResponse(body = """{"device_id":"mp-locked","server_name":"Host"}""")
                }
                server.on("POST", "/_bridge/v1/pair/complete") {
                    FakeResponse(
                        status = 403,
                        body = """{"error_code":"BRIDGE_PAIR_LOCKED","message":"配对令牌核验失败次数过多，配对码已失效"}""",
                    )
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = RecordingLogger(),
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val client =
                    BridgePairingClient(
                        tunnelManager = tunnelManager,
                        keyStore = keyStore,
                        userAgent = "MaiPanel/test",
                        clock = FakeClock(Instant.now()),
                        logger = RecordingLogger(),
                        exchangeRetryCount = 1,
                    )
                val payload =
                    BridgePairingPayload(
                        networkName = "mpb-locked",
                        networkSecret = Secret.of("secret"),
                        certFingerprintSha256 = encodeHexLower(certSha256),
                        pairToken = Secret.of("0123456789abcdef0123456789abcdef"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                    )

                val pending =
                    (
                        client.beginPairing(
                            payload = payload,
                            clientId = "mp-locked",
                            deviceModel = "Pixel",
                            keystoreAlias = "bridge-alias-locked",
                        ) as ApiResult.Success
                    ).value

                val result = pending.complete(Secret.of("bad-token"))
                assertTrue(result is ApiResult.Failure)
                val error = (result as ApiResult.Failure).error
                assertTrue(error is ApiError.Business)
                assertEquals(1, engine.stoppedInstances.size)
                assertNull(keyStore.publicKeyFingerprintShort("bridge-alias-locked"))
            }
        }

    @Test
    fun pairingClientCleansKeyPairOnCertificateMismatch() =
        runTest {
            val held: HeldCertificate =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val serverCerts = HandshakeCertificates.Builder().heldCertificate(held).build()

            FakeMaiBotServer().use { server ->
                server.useHttps(serverCerts)
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = RecordingLogger(),
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val client =
                    BridgePairingClient(
                        tunnelManager = tunnelManager,
                        keyStore = keyStore,
                        userAgent = "MaiPanel/test",
                        clock = FakeClock(Instant.now()),
                        logger = RecordingLogger(),
                        exchangeRetryCount = 1,
                    )

                val wrongPayload =
                    BridgePairingPayload(
                        networkName = "maipanel-0102030405060708090a0b0c0d0e0f10",
                        networkSecret = Secret.of("secret-value"),
                        certFingerprintSha256 = "00".repeat(32),
                        pairToken = Secret.of("abcdef0123456789abcdef0123456789"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                    )

                val result =
                    client.beginPairing(
                        payload = wrongPayload,
                        clientId = "mp-bad01",
                        deviceModel = "Pixel",
                        keystoreAlias = "bridge-alias-bad",
                    )

                assertTrue(result is ApiResult.Failure)
                val error = (result as ApiResult.Failure).error
                assertTrue(error is ApiError.Network && error.failure == NetworkFailure.UntrustedCertificate)
                assertNull(keyStore.publicKeyFingerprintShort("bridge-alias-bad"))
                assertEquals(1, engine.stoppedInstances.size)
            }
        }

    @Test
    fun telemetryParserDistinguishesP2pRelayConnectingAndError() {
        // 10.126.126.1 = (10 << 24) | (126 << 16) | (126 << 8) | 1 = 176061953
        // 10.126.126.2 = 176061954
        val p2pJson =
            """
            {
              "map": {
                "mpb-sess-1": {
                  "running": true,
                  "my_node_info": {
                    "peer_id": 200,
                    "virtual_ipv4": { "address": { "addr": 176061954 }, "network_length": 24 }
                  },
                  "peer_route_pairs": [
                    {
                      "route": {
                        "peer_id": 100,
                        "ipv4_addr": { "address": { "addr": 176061953 }, "network_length": 24 },
                        "cost": 1,
                        "path_latency": 22,
                        "hostname": "maibot-host"
                      },
                      "peer": {
                        "peer_id": 100,
                        "conns": [
                          {
                            "tunnel": { "tunnel_type": "udp" },
                            "stats": { "latency_us": 24600 },
                            "loss_rate": 0.0,
                            "is_closed": false
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        val p2p = BridgeTunnelTelemetryParser.parse(p2pJson, "mpb-sess-1", "10.126.126.1")
        assertTrue(p2p.running)
        assertEquals(BridgeTunnelRouteMode.P2p, p2p.routeMode)
        assertEquals(25L, p2p.latencyMs)
        assertNull(p2p.relayHops)
        assertEquals("udp", p2p.tunnelProtocol)
        assertEquals("10.126.126.2", p2p.localVirtualIpv4)

        val relayJson =
            """
            {
              "map": {
                "mpb-sess-1": {
                  "running": true,
                  "my_node_info": { "peer_id": 200 },
                  "peer_route_pairs": [
                    {
                      "route": {
                        "peer_id": 100,
                        "ipv4_addr": { "address": { "addr": 176061953 }, "network_length": 24 },
                        "cost": 2,
                        "path_latency": 58,
                        "hostname": "maibot-host"
                      },
                      "peer": null
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        val relay = BridgeTunnelTelemetryParser.parse(relayJson, "mpb-sess-1", "10.126.126.1")
        assertEquals(BridgeTunnelRouteMode.Relay, relay.routeMode)
        assertEquals(58L, relay.latencyMs)
        assertEquals(2, relay.relayHops)

        val errorJson = """{"map":{"mpb-sess-1":{"running":false,"error_msg":"peer offline"}}}"""
        val err = BridgeTunnelTelemetryParser.parse(errorJson, "mpb-sess-1", "10.126.126.1")
        assertFalse(err.running)
        assertEquals(BridgeTunnelRouteMode.Error, err.routeMode)
        assertEquals("peer offline", err.errorMessage)
    }

    @Test
    fun bridgeSessionSignsRequestsExposesTelemetryAndReleasesTunnelOnClose() =
        runTest {
            val held: HeldCertificate =
                HeldCertificate
                    .Builder()
                    .commonName(BridgeConfig.DEFAULT_SNI_HOST)
                    .addSubjectAlternativeName(BridgeConfig.DEFAULT_SNI_HOST)
                    .build()
            val serverCerts = HandshakeCertificates.Builder().heldCertificate(held).build()
            val certSha256 = MessageDigest.getInstance("SHA-256").digest(held.certificate.encoded)

            FakeMaiBotServer().use { server ->
                server.useHttps(serverCerts)
                server.on("GET", "/api/webui/health") {
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                }
                server.start()

                val engine = FakeBridgeTunnelEngine()
                val keyStore = SoftwareBridgeKeyStore()
                val material = keyStore.ensureKeyPair("alias-session")
                val clock = FakeClock(Instant.ofEpochSecond(1_730_000_123L))
                val tunnelManager =
                    BridgeTunnelManager(
                        engine = engine,
                        logger = RecordingLogger(),
                        portAllocator = { server.url("/").port },
                        probeLocalPortReady = false,
                    )
                val factory =
                    BackendSessionFactory(
                        logger = RecordingLogger(),
                        clock = clock,
                        authEvents = AuthEvents(),
                        userAgent = "MaiPanel/test",
                        secretProvider = SecretProvider { null },
                        issuedSecretSink = IssuedSecretSink { },
                        bridgeTunnelManager = tunnelManager,
                        bridgeKeyStore = keyStore,
                    )
                val config =
                    BridgeConfig(
                        networkName = "mpb-test",
                        networkSecret = Secret.of("secret-1"),
                        peers = listOf("tcp://relay-a.example.invalid:11010"),
                        remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                        remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                        sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                        pinnedCertSha256 = encodeHexLower(certSha256),
                        deviceId = "mp-dev99",
                        keystoreAlias = "alias-session",
                    )

                val session = factory.createBridge(config)
                try {
                    assertTrue(session.isBridgeSession)
                    val instanceName = engine.startedInstances.single().instanceName
                    engine.networkInfosJson =
                        """{"map":{"$instanceName":{"running":true,"peer_route_pairs":[{"route":{"peer_id":1,"ipv4_addr":{"address":{"addr":176061953}},"cost":2,"path_latency":41}}]}}}"""
                    val telemetry = requireNotNull(session.readBridgeTunnelTelemetry())
                    assertEquals(BridgeTunnelRouteMode.Relay, telemetry.routeMode)
                    assertEquals(41L, telemetry.latencyMs)
                    assertEquals(2, telemetry.relayHops)

                    val health = session.api(AuthApi::class).health()
                    assertTrue(health is ApiResult.Success)
                } finally {
                    session.close()
                }
                assertNull(session.readBridgeTunnelTelemetry())

                assertEquals(1, engine.startedInstances.size)
                assertTrue(
                    engine.startedInstances
                        .single()
                        .tomlConfig
                        .contains("""hostname = "mp-dev99""""),
                )
                assertEquals(engine.startedInstances.single().instanceName, engine.stoppedInstances.single())

                val req = server.requests().single()
                val deviceId = req.headers[BridgeSigningInterceptor.HEADER_DEVICE_ID]
                val timestamp = req.headers[BridgeSigningInterceptor.HEADER_TIMESTAMP]
                val nonce = req.headers[BridgeSigningInterceptor.HEADER_NONCE]
                val sig = req.headers[BridgeSigningInterceptor.HEADER_SIGNATURE]
                assertEquals("mp-dev99", deviceId)
                assertEquals("1730000123", timestamp)
                assertNotNull(nonce)
                assertNotNull(sig)

                val emptyBodyHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
                val canonical = "GET\n/api/webui/health\n$timestamp\n$nonce\n$emptyBodyHash".encodeToByteArray()
                val pubBytes = Base64.getDecoder().decode(material.publicKeySpkiBase64)
                val pubKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
                val verifier = Signature.getInstance("SHA256withECDSA")
                verifier.initVerify(pubKey)
                verifier.update(canonical)
                assertTrue(verifier.verify(Base64.getUrlDecoder().decode(sig)))
            }
        }

    @Test
    fun telemetryParserExtractsNatTypesTrafficAndRelayNodes() {
        val raw =
            """
            {
              "map": {
                "mpb-sess-1": {
                  "running": true,
                  "my_node_info": {
                    "peer_id": 100,
                    "hostname": "mp-phone01",
                    "version": "2.7.1",
                    "virtual_ipv4": { "address": { "addr": 178814466 } },
                    "stun_info": { "udp_nat_type": 5, "tcp_nat_type": "FullCone" }
                  },
                  "peer_route_pairs": [
                    {
                      "route": {
                        "peer_id": 200,
                        "hostname": "maibot-host",
                        "version": "2.7.1",
                        "ipv4_addr": { "address": { "addr": 176061953 } },
                        "cost": 1,
                        "path_latency": 28,
                        "stun_info": { "udp_nat_type": 3 }
                      },
                      "peer": {
                        "peer_id": 200,
                        "conns": [
                          {
                            "is_closed": false,
                            "loss_rate": 0.01,
                            "tunnel": { "tunnel_type": "udp" },
                            "stats": { "rx_bytes": 1024, "tx_bytes": 2048, "latency_us": 26500 }
                          }
                        ]
                      }
                    },
                    {
                      "route": {
                        "peer_id": 300,
                        "hostname": "PublicServer_relay-cn",
                        "version": "2.7.1",
                        "cost": 1,
                        "path_latency": 45,
                        "feature_flag": { "is_public_server": true }
                      },
                      "peer": {
                        "peer_id": 300,
                        "conns": [
                          {
                            "is_closed": false,
                            "loss_rate": 0.0,
                            "tunnel": { "tunnel_type": "tcp" },
                            "stats": { "rx_bytes": 512, "tx_bytes": 768, "latency_us": 44000 }
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
            """.trimIndent()

        val telemetry: BridgeTunnelTelemetry =
            BridgeTunnelTelemetryParser.parse(
                rawJson = raw,
                instanceName = "mpb-sess-1",
                remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
            )

        assertTrue(telemetry.running)
        assertEquals(BridgeTunnelRouteMode.P2p, telemetry.routeMode)
        assertEquals(27L, telemetry.latencyMs)
        assertEquals("udp", telemetry.tunnelProtocol)
        assertEquals("mp-phone01", telemetry.localHostname)
        assertEquals("2.7.1", telemetry.localVersion)
        assertEquals(BridgeNatType.PortRestricted, telemetry.localUdpNatType)
        assertEquals(BridgeNatType.FullCone, telemetry.localTcpNatType)
        assertEquals("maibot-host", telemetry.remoteHostname)
        assertEquals(BridgeNatType.FullCone, telemetry.remoteUdpNatType)
        assertEquals(1024L, telemetry.rxBytes)
        assertEquals(2048L, telemetry.txBytes)
        assertEquals(1, telemetry.relayNodes.size)
        val relay = telemetry.relayNodes.single()
        assertEquals("PublicServer_relay-cn", relay.hostname)
        assertEquals("tcp", relay.tunnelProtocol)
        assertEquals(44L, relay.latencyMs)
        assertEquals(512L, relay.rxBytes)
        assertEquals(768L, relay.txBytes)
        assertEquals(300L, relay.peerId)
        assertEquals(100L, telemetry.localPeerId)
        assertEquals(200L, telemetry.remotePeerId)
        assertEquals(2, telemetry.directLinks.size)

        val report = telemetry.toClientReportDto()
        assertNotNull(report)
        assertEquals(100L, report?.localPeerId)
        assertEquals("p2p", report?.routeMode)
        assertEquals(2, report?.directLinks?.size)
        val reportedRelay = report?.directLinks?.firstOrNull { it.remotePeerId == 300L }
        assertNotNull(reportedRelay)
        assertEquals(listOf("tcp"), reportedRelay?.tunnelProtos)
        assertEquals(44.0, reportedRelay?.latencyMs)
        assertEquals(512L, reportedRelay?.rxBytes)
        assertEquals(768L, reportedRelay?.txBytes)
    }

    @Test
    fun cancellingTunnelOpenDuringLocalProbeStopsStartedInstance() =
        runBlocking {
            val engine = FakeBridgeTunnelEngine()
            // 选取一个未监听的本地端口，使 awaitLocalForwardListener 进入轮询等待并验证取消时立即回收实例。
            val unusedPort: Int =
                java.net.ServerSocket(0).use { socket -> socket.localPort }
            val manager =
                BridgeTunnelManager(
                    engine = engine,
                    logger = RecordingLogger(),
                    portAllocator = { unusedPort },
                    probeLocalPortReady = true,
                )
            val config =
                BridgeConfig(
                    networkName = "mpb-cancel-probe",
                    networkSecret = Secret.of("secret-cancel"),
                    peers = listOf("tcp://relay.example.invalid:11010"),
                    remoteOverlayHost = BridgeConfig.DEFAULT_OVERLAY_HOST,
                    remotePort = BridgeConfig.DEFAULT_REMOTE_PORT,
                    sniHost = BridgeConfig.DEFAULT_SNI_HOST,
                    pinnedCertSha256 = "00".repeat(32),
                    deviceId = "dev-cancel",
                    keystoreAlias = "alias-cancel",
                )
            val openJob = async(Dispatchers.Default) { manager.open(config) }
            val deadline = System.nanoTime() + 3_000_000_000L
            while (engine.startedInstances.isEmpty() && System.nanoTime() < deadline) {
                delay(10)
            }
            assertEquals(1, engine.startedInstances.size)

            openJob.cancel()
            val cancelled =
                try {
                    openJob.await()
                    false
                } catch (_: CancellationException) {
                    true
                }
            assertTrue(cancelled)
            assertEquals(
                listOf(engine.startedInstances.single().instanceName),
                engine.stoppedInstances,
            )
        }
}
