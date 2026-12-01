package io.github.chinokou.maipanel.core.contract.bridge

import io.github.chinokou.maipanel.core.common.security.Secret
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** EasyTier 高级传输参数 DTO（随配对响应与运行时配置接口下发）。 */
@Serializable
public data class BridgeTunnelFlagsDto(
    @SerialName("default_protocol") public val defaultProtocol: String = "tcp",
    @SerialName("mtu") public val mtu: Int = 1380,
    @SerialName("latency_first") public val latencyFirst: Boolean = false,
    @SerialName("enable_ipv6") public val enableIpv6: Boolean = true,
    @SerialName("multi_thread") public val multiThread: Boolean = true,
    @SerialName("enable_kcp_proxy") public val enableKcpProxy: Boolean = false,
    @SerialName("enable_quic_proxy") public val enableQuicProxy: Boolean = false,
    @SerialName("enable_udp_fec") public val enableUdpFec: Boolean = false,
    @SerialName("enable_udp_fec_kcp") public val enableUdpFecKcp: Boolean = false,
    @SerialName("enable_udp_fec_quic") public val enableUdpFecQuic: Boolean = false,
    @SerialName("data_compress_algo") public val dataCompressAlgo: String = "None",
    @SerialName("encryption_algorithm") public val encryptionAlgorithm: String = "aes-gcm",
    @SerialName("disable_p2p") public val disableP2p: Boolean = false,
    @SerialName("disable_udp_hole_punching") public val disableUdpHolePunching: Boolean = false,
    @SerialName("disable_tcp_hole_punching") public val disableTcpHolePunching: Boolean = false,
    @SerialName("disable_sym_hole_punching") public val disableSymHolePunching: Boolean = false,
)

/** 远程隧道桥两阶段配对阶段 1 请求体（`POST /_bridge/v1/pair/begin`）。 */
@Serializable
public data class BridgePairBeginRequestDto(
    @SerialName("pair_token") public val pairToken: Secret,
    @SerialName("client_id") public val clientId: String,
    @SerialName("device_model") public val deviceModel: String,
    @SerialName("device_public_key_spki_b64") public val devicePublicKeySpkiBase64: String,
    @SerialName("proof_sig") public val proofSignature: String,
)

/** 远程隧道桥两阶段配对阶段 1 响应体。 */
@Serializable
public data class BridgePairBeginResponseDto(
    @SerialName("device_id") public val deviceId: String,
    @SerialName("bridge_version") public val bridgeVersion: String = "1",
    @SerialName("server_name") public val serverName: String = "",
    @SerialName("peers") public val peers: List<String> = emptyList(),
    @SerialName("tunnel_flags") public val tunnelFlags: BridgeTunnelFlagsDto? = null,
    @SerialName("expires_at") public val expiresAt: Double = 0.0,
)

/** 远程隧道桥两阶段配对阶段 2 请求体（`POST /_bridge/v1/pair/complete`）。 */
@Serializable
public data class BridgePairCompleteRequestDto(
    @SerialName("pair_token") public val pairToken: Secret,
    @SerialName("client_id") public val clientId: String,
    @SerialName("proof_sig") public val proofSignature: String,
    @SerialName("webui_token") public val webuiToken: Secret,
)

/** 远程隧道桥两阶段配对阶段 2 响应体。 */
@Serializable
public data class BridgePairCompleteResponseDto(
    @SerialName("device_id") public val deviceId: String,
    @SerialName("device_name") public val deviceName: String = "",
    @SerialName("bridge_version") public val bridgeVersion: String = "1",
    @SerialName("server_name") public val serverName: String = "",
    @SerialName("peers") public val peers: List<String> = emptyList(),
    @SerialName("tunnel_flags") public val tunnelFlags: BridgeTunnelFlagsDto? = null,
    @SerialName("session_token") public val sessionToken: Secret? = null,
    @SerialName("session_expires_at") public val sessionExpiresAt: Double = 0.0,
)

/** 远程隧道桥主动终止配对请求体（`POST /_bridge/v1/pair/cancel`）。 */
@Serializable
public data class BridgePairCancelRequestDto(
    @SerialName("pair_token") public val pairToken: Secret,
)

/** 远程隧道桥主动终止配对响应体。 */
@Serializable
public data class BridgePairCancelResponseDto(
    @SerialName("cancelled") public val cancelled: Boolean = false,
)

/** 宿主机网关下发的实时隧道运行参数响应体（`GET /_bridge/v1/profile`）。 */
@Serializable
public data class BridgeRuntimeProfileDto(
    @SerialName("bridge_version") public val bridgeVersion: String = "1",
    @SerialName("server_name") public val serverName: String = "",
    @SerialName("peers") public val peers: List<String> = emptyList(),
    @SerialName("tunnel_flags") public val tunnelFlags: BridgeTunnelFlagsDto? = null,
)

/** 远程隧道桥网关错误响应体。 */
@Serializable
public data class BridgeErrorResponseDto(
    @SerialName("error_code") public val errorCode: String? = null,
    @SerialName("message") public val message: String? = null,
    @SerialName("detail") public val detail: String? = null,
)
