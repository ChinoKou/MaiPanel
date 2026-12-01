package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.bridge.BridgeErrorResponseDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairBeginRequestDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairBeginResponseDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairCancelRequestDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairCompleteRequestDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgePairCompleteResponseDto
import io.github.chinokou.maipanel.core.network.pipeline.CONNECT_TIMEOUT
import io.github.chinokou.maipanel.core.network.pipeline.httpErrorFor
import io.github.chinokou.maipanel.core.network.pipeline.mapNetworkFailure
import io.github.chinokou.maipanel.core.network.session.createPinnedSslConfig
import io.github.chinokou.maipanel.core.network.session.runNetworkCloseOffMainThread
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.time.Duration
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean

/** 远程隧道桥两阶段配对进度阶段。 */
public enum class BridgePairingStage {
    GeneratingKey,
    StartingTunnel,
    Handshaking,
    AwaitingLogin,
    VerifyingLogin,
    Completed,
}

/** 远程配对与登录验证完成后的完整结果。 */
public data class BridgePairingOutcome(
    public val bridgeConfig: BridgeConfig,
    public val serverName: String,
    public val deviceName: String,
    public val bridgeVersion: String,
    /** 宿主机网关签发的 AEAD 封装设备会话凭证（`mpbs1.` 前缀），供客户端持久化与后续鉴权使用。 */
    public val sessionToken: Secret,
    /** 设备会话凭证到期时间戳（Unix 秒）。 */
    public val sessionExpiresAtEpochSeconds: Double = 0.0,
    /** 当以 `keepTunnelOpen = true` 完成配对时移交的已连通隧道句柄，供后续直接登录复用。 */
    public val activeTunnelHandle: BridgeTunnelHandle? = null,
)

/**
 * 阶段 1 握手成功后的挂起配对会话。
 *
 * 保持临时隧道处于打开状态，供阶段 2 提交 WebUI 访问令牌完成最终验证入库；
 * 若用户返回或退出页面，必须调用 [cancel] 或 [close] 释放临时隧道与临时密钥。
 */
public interface BridgePendingPairingSession : AutoCloseable {
    public val deviceId: String
    public val serverName: String
    public val bridgeVersion: String
    public val expiresAtEpochSeconds: Double
    public val remoteOverlayHost: String
    public val peers: List<String>
    public val certFingerprintShort: String

    /**
     * 阶段 2：提交 WebUI 访问令牌完成宿主机验证与设备授权入库。
     *
     * @param keepTunnelOpen 为 true 时验证成功后不关闭底层 EasyTier 隧道，将句柄移交至 [BridgePairingOutcome.activeTunnelHandle]。
     */
    public suspend fun complete(
        webuiToken: Secret,
        keepTunnelOpen: Boolean = false,
    ): ApiResult<BridgePairingOutcome>

    /** 主动向宿主机发送取消通知，关闭临时隧道并清理本次临时新建的密钥。 */
    public suspend fun cancel()
}

/**
 * 远程隧道桥设备两阶段配对客户端。
 *
 * 阶段 1（[beginPairing]）：生成本机设备密钥、拉起临时隧道并与宿主机网关完成握手；
 * 阶段 2（[BridgePendingPairingSession.complete]）：经同一临时隧道提交 WebUI 访问令牌，
 * 校验通过后才在宿主机正式登记设备，并交由上层持久化实例档案。
 */
public class BridgePairingClient(
    private val tunnelManager: BridgeTunnelManager,
    private val keyStore: BridgeKeyStore,
    private val userAgent: String,
    private val clock: Clock,
    private val logger: Logger,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val exchangeRetryCount: Int = DEFAULT_RETRY_COUNT,
    private val exchangeRetryDelayMillis: Long = DEFAULT_RETRY_DELAY_MS,
) {
    /** 执行阶段 1 握手，成功后返回保持隧道打开的挂起配对会话；失败时自动回收隧道与密钥。 */
    public suspend fun beginPairing(
        payload: BridgePairingPayload,
        clientId: String,
        deviceModel: String,
        keystoreAlias: String,
        onStage: (BridgePairingStage) -> Unit = {},
    ): ApiResult<BridgePendingPairingSession> =
        withContext(dispatchers.io) {
            onStage(BridgePairingStage.GeneratingKey)
            val keyMaterial: BridgeKeyMaterial =
                try {
                    keyStore.ensureKeyPair(keystoreAlias)
                } catch (error: IllegalArgumentException) {
                    return@withContext ApiResult.Failure(ApiError.Contract(BEGIN_SUMMARY, error.message ?: "设备密钥参数错误"))
                } catch (error: IllegalStateException) {
                    return@withContext ApiResult.Failure(ApiError.Contract(BEGIN_SUMMARY, error.message ?: "设备密钥初始化失败"))
                }

            onStage(BridgePairingStage.StartingTunnel)
            val tunnelHandle: BridgeTunnelHandle =
                try {
                    tunnelManager.openTemporary(payload = payload, clientDeviceId = clientId)
                } catch (error: IOException) {
                    keyStore.deleteKeyPair(keystoreAlias)
                    logger.error("临时隧道启动失败", error)
                    return@withContext ApiResult.Failure(ApiError.Network(BEGIN_SUMMARY, mapNetworkFailure(error)))
                }

            val client: OkHttpClient = buildPairingClient(payload = payload)
            var handedOff = false
            try {
                onStage(BridgePairingStage.Handshaking)
                val proofBytes: ByteArray = keyStore.sign(keystoreAlias, payload.pairToken.reveal().encodeToByteArray())
                val proofEncoded: String = Base64.getUrlEncoder().withoutPadding().encodeToString(proofBytes)
                val requestDto =
                    BridgePairBeginRequestDto(
                        pairToken = payload.pairToken,
                        clientId = clientId.trim(),
                        deviceModel = deviceModel.trim().ifEmpty { DEFAULT_DEVICE_MODEL },
                        devicePublicKeySpkiBase64 = keyMaterial.publicKeySpkiBase64,
                        proofSignature = proofEncoded,
                    )
                val jsonBody: String =
                    ContractJson.encodeToString(BridgePairBeginRequestDto.serializer(), requestDto)
                val result: ApiResult<BridgePairBeginResponseDto> =
                    executeBeginWithRetry(
                        client = client,
                        payload = payload,
                        localPort = tunnelHandle.endpoint.localPort,
                        jsonBody = jsonBody,
                    )
                when (result) {
                    is ApiResult.Failure -> {
                        result
                    }

                    is ApiResult.Success -> {
                        val response: BridgePairBeginResponseDto = result.value
                        if (response.deviceId.isBlank()) {
                            ApiResult.Failure(ApiError.Contract(BEGIN_SUMMARY, "服务端响应缺少设备标识"))
                        } else {
                            handedOff = true
                            onStage(BridgePairingStage.AwaitingLogin)
                            ApiResult.Success(
                                ActivePendingSession(
                                    payload = payload,
                                    keystoreAlias = keystoreAlias,
                                    proofEncoded = proofEncoded,
                                    beginResponse = response,
                                    tunnelHandle = tunnelHandle,
                                    httpClient = client,
                                ),
                            )
                        }
                    }
                }
            } finally {
                if (!handedOff) {
                    shutdownClient(client)
                    tunnelHandle.close()
                    keyStore.deleteKeyPair(keystoreAlias)
                }
            }
        }

    private inner class ActivePendingSession(
        private val payload: BridgePairingPayload,
        private val keystoreAlias: String,
        private val proofEncoded: String,
        private val beginResponse: BridgePairBeginResponseDto,
        private val tunnelHandle: BridgeTunnelHandle,
        private val httpClient: OkHttpClient,
    ) : BridgePendingPairingSession {
        private val closed: AtomicBoolean = AtomicBoolean(false)
        private val completed: AtomicBoolean = AtomicBoolean(false)

        override val deviceId: String = beginResponse.deviceId
        override val serverName: String = beginResponse.serverName.trim()
        override val bridgeVersion: String = beginResponse.bridgeVersion
        override val expiresAtEpochSeconds: Double = beginResponse.expiresAt
        override val remoteOverlayHost: String = payload.remoteOverlayHost
        override val peers: List<String> =
            beginResponse.peers
                .map(::normalizeBridgePeerUri)
                .filter(String::isNotEmpty)
                .distinct()
                .ifEmpty { payload.peers }
        override val certFingerprintShort: String = formatShortFingerprint(payload.certFingerprintSha256)

        override suspend fun complete(
            webuiToken: Secret,
            keepTunnelOpen: Boolean,
        ): ApiResult<BridgePairingOutcome> =
            withContext(dispatchers.io) {
                if (closed.get()) {
                    return@withContext ApiResult.Failure(
                        ApiError.Business(COMPLETE_SUMMARY, "配对会话已结束，请重新扫码配对"),
                    )
                }
                val requestDto =
                    BridgePairCompleteRequestDto(
                        pairToken = payload.pairToken,
                        clientId = deviceId,
                        proofSignature = proofEncoded,
                        webuiToken = webuiToken,
                    )
                val jsonBody: String =
                    ContractJson.encodeToString(BridgePairCompleteRequestDto.serializer(), requestDto)
                val url: HttpUrl = buildEndpointUrl(payload, tunnelHandle.endpoint.localPort, "complete")
                val request: Request =
                    Request
                        .Builder()
                        .url(url)
                        .header("User-Agent", userAgent)
                        .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                try {
                    httpClient.newCall(request).execute().use { response: Response ->
                        val text: String = response.body.string()
                        if (!response.isSuccessful) {
                            val errDto: BridgeErrorResponseDto? = parseBridgeErrorDto(text)
                            val errCode: String? = errDto?.errorCode
                            val errMsg: String? =
                                errDto?.message?.takeIf(String::isNotBlank)
                                    ?: errDto?.detail?.takeIf(String::isNotBlank)
                                    ?: errCode?.takeIf(String::isNotBlank)
                            val apiError: ApiError =
                                when {
                                    response.code == 429 -> {
                                        httpErrorFor(
                                            code = response.code,
                                            errorBodyText = text,
                                            headers = response.headers,
                                            now = clock.now(),
                                            summary = COMPLETE_SUMMARY,
                                        )
                                    }

                                    response.code == 401 -> {
                                        if (errMsg != null) {
                                            ApiError.Business(COMPLETE_SUMMARY, errMsg)
                                        } else {
                                            ApiError.Unauthorized(COMPLETE_SUMMARY)
                                        }
                                    }

                                    errMsg != null -> {
                                        ApiError.Business(COMPLETE_SUMMARY, errMsg)
                                    }

                                    else -> {
                                        httpErrorFor(
                                            code = response.code,
                                            errorBodyText = text,
                                            headers = response.headers,
                                            now = clock.now(),
                                            summary = COMPLETE_SUMMARY,
                                        )
                                    }
                                }
                            if (response.code == 403 && errCode in TERMINAL_PAIR_ERROR_CODES) {
                                releaseResources(deleteKey = true)
                            }
                            return@withContext ApiResult.Failure(apiError)
                        }

                        val dto: BridgePairCompleteResponseDto =
                            try {
                                ContractJson.decodeFromString(BridgePairCompleteResponseDto.serializer(), text)
                            } catch (_: SerializationException) {
                                return@withContext ApiResult.Failure(
                                    ApiError.Contract(COMPLETE_SUMMARY, "配对完成响应格式不合法"),
                                )
                            }
                        if (dto.deviceId.isBlank()) {
                            return@withContext ApiResult.Failure(
                                ApiError.Contract(COMPLETE_SUMMARY, "服务端响应缺少设备标识"),
                            )
                        }
                        val issuedSessionToken: Secret? = dto.sessionToken
                        if (issuedSessionToken == null || issuedSessionToken.reveal().isBlank()) {
                            return@withContext ApiResult.Failure(
                                ApiError.Contract(COMPLETE_SUMMARY, "服务端响应缺少设备会话凭证"),
                            )
                        }

                        completed.set(true)
                        val handedOffTunnel: BridgeTunnelHandle? =
                            if (keepTunnelOpen && tunnelHandle.isActive()) {
                                releaseResources(deleteKey = false, closeTunnel = false)
                                tunnelHandle
                            } else {
                                releaseResources(deleteKey = false, closeTunnel = true)
                                null
                            }
                        val resolvedFlags: BridgeTunnelFlags? =
                            (dto.tunnelFlags ?: beginResponse.tunnelFlags)?.let(BridgeTunnelFlags::fromDto)
                        val resolvedPeers: List<String> = dto.peers.ifEmpty { beginResponse.peers }
                        ApiResult.Success(
                            BridgePairingOutcome(
                                bridgeConfig =
                                    payload.toBridgeConfig(
                                        deviceId = dto.deviceId,
                                        keystoreAlias = keystoreAlias,
                                        peersOverride = resolvedPeers,
                                        tunnelFlagsOverride = resolvedFlags,
                                    ),
                                serverName = dto.serverName.trim().ifEmpty { serverName },
                                deviceName = dto.deviceName.trim(),
                                bridgeVersion = dto.bridgeVersion.ifBlank { bridgeVersion },
                                sessionToken = issuedSessionToken,
                                sessionExpiresAtEpochSeconds = dto.sessionExpiresAt,
                                activeTunnelHandle = handedOffTunnel,
                            ),
                        )
                    }
                } catch (error: IOException) {
                    ApiResult.Failure(ApiError.Network(COMPLETE_SUMMARY, mapNetworkFailure(error)))
                }
            }

        override suspend fun cancel() {
            if (closed.get()) {
                return
            }
            withContext(dispatchers.io) {
                try {
                    val cancelDto = BridgePairCancelRequestDto(pairToken = payload.pairToken)
                    val body: String =
                        ContractJson.encodeToString(BridgePairCancelRequestDto.serializer(), cancelDto)
                    val url: HttpUrl = buildEndpointUrl(payload, tunnelHandle.endpoint.localPort, "cancel")
                    val request: Request =
                        Request
                            .Builder()
                            .url(url)
                            .header("User-Agent", userAgent)
                            .post(body.toRequestBody(JSON_MEDIA_TYPE))
                            .build()
                    httpClient.newCall(request).execute().close()
                } catch (error: IOException) {
                    logger.debug("发送取消配对通知失败（已忽略）：${error.message}")
                } finally {
                    releaseResources(deleteKey = !completed.get())
                }
            }
        }

        override fun close() {
            releaseResources(deleteKey = !completed.get())
        }

        private fun releaseResources(
            deleteKey: Boolean,
            closeTunnel: Boolean = true,
        ) {
            if (!closed.compareAndSet(false, true)) {
                return
            }
            runNetworkCloseOffMainThread(dispatchers.io) {
                shutdownClient(httpClient)
                if (closeTunnel) {
                    tunnelHandle.close()
                }
                if (deleteKey) {
                    keyStore.deleteKeyPair(keystoreAlias)
                }
            }
        }
    }

    private suspend fun executeBeginWithRetry(
        client: OkHttpClient,
        payload: BridgePairingPayload,
        localPort: Int,
        jsonBody: String,
    ): ApiResult<BridgePairBeginResponseDto> {
        val url: HttpUrl = buildEndpointUrl(payload, localPort, "begin")
        val request: Request =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()

        val attempts: Int = exchangeRetryCount.coerceAtLeast(1)
        var lastNetworkError: IOException? = null
        for (attempt in 1..attempts) {
            try {
                client.newCall(request).execute().use { response: Response ->
                    val text: String = response.body.string()
                    if (!response.isSuccessful) {
                        val bridgeMessage: String? = parseBridgeErrorMessage(text)
                        val apiError: ApiError =
                            if (bridgeMessage != null) {
                                ApiError.Business(BEGIN_SUMMARY, bridgeMessage)
                            } else {
                                httpErrorFor(
                                    code = response.code,
                                    errorBodyText = text,
                                    headers = response.headers,
                                    now = clock.now(),
                                    summary = BEGIN_SUMMARY,
                                )
                            }
                        return ApiResult.Failure(apiError)
                    }
                    return try {
                        ApiResult.Success(
                            ContractJson.decodeFromString(BridgePairBeginResponseDto.serializer(), text),
                        )
                    } catch (_: SerializationException) {
                        ApiResult.Failure(ApiError.Contract(BEGIN_SUMMARY, "配对握手响应数据格式不合法"))
                    }
                }
            } catch (error: IOException) {
                lastNetworkError = error
                val failure: NetworkFailure = mapNetworkFailure(error)
                if (failure == NetworkFailure.UntrustedCertificate) {
                    return ApiResult.Failure(ApiError.Network(BEGIN_SUMMARY, failure))
                }
                if (attempt < attempts) {
                    logger.debug("配对通道等待就绪，第 $attempt/$attempts 次重试")
                    delay(exchangeRetryDelayMillis)
                }
            }
        }
        val finalError: IOException = requireNotNull(lastNetworkError)
        return ApiResult.Failure(ApiError.Network(BEGIN_SUMMARY, mapNetworkFailure(finalError)))
    }

    private fun buildEndpointUrl(
        payload: BridgePairingPayload,
        localPort: Int,
        action: String,
    ): HttpUrl =
        HttpUrl
            .Builder()
            .scheme("https")
            .host(payload.sniHost)
            .port(localPort)
            .addPathSegment("_bridge")
            .addPathSegment("v1")
            .addPathSegment("pair")
            .addPathSegment(action)
            .build()

    private fun buildPairingClient(payload: BridgePairingPayload): OkHttpClient {
        val pinnedBytes: ByteArray = decodeHexBytes(payload.certFingerprintSha256)
        val (socketFactory, trustManager) = createPinnedSslConfig(pinnedBytes)
        return OkHttpClient
            .Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .cookieJar(CookieJar.NO_COOKIES)
            .connectTimeout(CONNECT_TIMEOUT)
            .readTimeout(PAIR_READ_TIMEOUT)
            .writeTimeout(PAIR_READ_TIMEOUT)
            .dns(LoopbackOverrideDns(payload.sniHost))
            .sslSocketFactory(socketFactory, trustManager)
            .build()
    }

    private fun shutdownClient(client: OkHttpClient) {
        client.dispatcher.cancelAll()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    private fun parseBridgeErrorDto(body: String): BridgeErrorResponseDto? =
        try {
            ContractJson.decodeFromString(BridgeErrorResponseDto.serializer(), body)
        } catch (_: SerializationException) {
            null
        }

    private fun parseBridgeErrorMessage(body: String): String? {
        val dto: BridgeErrorResponseDto = parseBridgeErrorDto(body) ?: return null
        return dto.message?.takeIf(String::isNotBlank)
            ?: dto.detail?.takeIf(String::isNotBlank)
            ?: dto.errorCode?.takeIf(String::isNotBlank)
    }

    private fun formatShortFingerprint(hex: String): String =
        hex
            .take(16)
            .uppercase()
            .chunked(2)
            .joinToString(":")

    private companion object {
        private val BEGIN_SUMMARY: RequestSummary =
            RequestSummary(method = "POST", pathTemplate = "/_bridge/v1/pair/begin")
        private val COMPLETE_SUMMARY: RequestSummary =
            RequestSummary(method = "POST", pathTemplate = "/_bridge/v1/pair/complete")
        private val TERMINAL_PAIR_ERROR_CODES: Set<String> =
            setOf(
                "BRIDGE_PAIR_EXPIRED",
                "BRIDGE_PAIR_INVALID",
                "BRIDGE_DEVICE_MISMATCH",
                "BRIDGE_PAIR_LOCKED",
            )
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val PAIR_READ_TIMEOUT: Duration = Duration.ofSeconds(12)
        private const val DEFAULT_DEVICE_MODEL: String = "MaiPanel Android"
        private const val DEFAULT_RETRY_COUNT: Int = 5
        private const val DEFAULT_RETRY_DELAY_MS: Long = 1_200L
    }
}

/** 将目标主机名解析为本地回环地址，使 TLS 连接通过本地转发端口完成主机名与证书校验。 */
internal class LoopbackOverrideDns(
    private val targetHost: String,
) : Dns {
    override fun lookup(hostname: String): List<InetAddress> =
        if (hostname.equals(targetHost, ignoreCase = true)) {
            listOf(InetAddress.getByName("127.0.0.1"))
        } else {
            Dns.SYSTEM.lookup(hostname)
        }
}
