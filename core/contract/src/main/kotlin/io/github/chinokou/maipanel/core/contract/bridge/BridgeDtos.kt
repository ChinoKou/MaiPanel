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

/** 客户端上报的单条直连隧道遥测 DTO（`POST /_bridge/v1/telemetry`）。 */
@Serializable
public data class BridgeClientTelemetryLinkDto(
    @SerialName("remote_peer_id") public val remotePeerId: Long? = null,
    @SerialName("remote_hostname") public val remoteHostname: String = "",
    @SerialName("remote_ipv4") public val remoteIpv4: String = "",
    @SerialName("is_public_server") public val isPublicServer: Boolean = false,
    @SerialName("tunnel_protos") public val tunnelProtos: List<String> = emptyList(),
    @SerialName("latency_ms") public val latencyMs: Double? = null,
    @SerialName("loss_rate") public val lossRate: Double? = null,
    @SerialName("rx_bytes") public val rxBytes: Long = 0L,
    @SerialName("tx_bytes") public val txBytes: Long = 0L,
    @SerialName("fec_active") public val fecActive: Boolean = false,
)

/** 客户端向宿主机网关上报的本机隧道拓扑遥测 DTO（`POST /_bridge/v1/telemetry`）。 */
@Serializable
public data class BridgeClientTelemetryReportDto(
    @SerialName("local_peer_id") public val localPeerId: Long? = null,
    @SerialName("local_virtual_ipv4") public val localVirtualIpv4: String = "",
    @SerialName("local_udp_nat_type") public val localUdpNatType: String = "Unknown",
    @SerialName("local_tcp_nat_type") public val localTcpNatType: String = "Unknown",
    @SerialName("route_mode") public val routeMode: String = "connecting",
    @SerialName("host_next_hop_peer_id") public val hostNextHopPeerId: Long? = null,
    @SerialName("direct_links") public val directLinks: List<BridgeClientTelemetryLinkDto> = emptyList(),
)

/** 拓扑单条底层物理隧道连接明细 DTO（由宿主机随遥测响应下发）。 */
@Serializable
public data class BridgeTopologyConnDetailDto(
    @SerialName("conn_id") public val connId: String = "",
    @SerialName("tunnel_type") public val tunnelType: String = "",
    @SerialName("local_addr") public val localAddr: String = "",
    @SerialName("remote_addr") public val remoteAddr: String = "",
    @SerialName("latency_ms") public val latencyMs: Double? = null,
    @SerialName("loss_rate") public val lossRate: Double? = null,
    @SerialName("rx_bytes") public val rxBytes: Long = 0L,
    @SerialName("tx_bytes") public val txBytes: Long = 0L,
    @SerialName("fec_active") public val fecActive: Boolean = false,
    @SerialName("fec_recovered") public val fecRecovered: Long = 0L,
)

/** 拓扑图单个节点 DTO（宿主机、中转节点或已连入设备）。 */
@Serializable
public data class BridgeTopologyNodeDto(
    @SerialName("id") public val id: String = "",
    @SerialName("role") public val role: String = "relay",
    @SerialName("peer_id") public val peerId: Long? = null,
    @SerialName("label") public val label: String = "",
    @SerialName("hostname") public val hostname: String = "",
    @SerialName("device_id") public val deviceId: String? = null,
    @SerialName("ipv4") public val ipv4: String = "",
    @SerialName("version") public val version: String = "",
    @SerialName("udp_nat_type") public val udpNatType: String = "Unknown",
    @SerialName("tcp_nat_type") public val tcpNatType: String = "Unknown",
    @SerialName("status") public val status: String = "online",
    @SerialName("is_public_server") public val isPublicServer: Boolean = false,
    @SerialName("avoid_relay_data") public val avoidRelayData: Boolean = false,
    @SerialName("active_ws_count") public val activeWsCount: Int = 0,
    @SerialName("telemetry_source") public val telemetrySource: String = "host_cli",
)

/** 拓扑图单条直连边 DTO（含宿主机直采、客户端上报与 PeerCenter 邻接指标）。 */
@Serializable
public data class BridgeTopologyEdgeDto(
    @SerialName("id") public val id: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("target") public val target: String = "",
    @SerialName("kind") public val kind: String = "relay_link",
    @SerialName("is_active_path") public val isActivePath: Boolean = false,
    @SerialName("is_latency_first_path") public val isLatencyFirstPath: Boolean = false,
    @SerialName("latency_ms") public val latencyMs: Double? = null,
    @SerialName("forward_latency_ms") public val forwardLatencyMs: Double? = null,
    @SerialName("reverse_latency_ms") public val reverseLatencyMs: Double? = null,
    @SerialName("loss_rate") public val lossRate: Double? = null,
    @SerialName("protocols") public val protocols: List<String> = emptyList(),
    @SerialName("rx_bytes") public val rxBytes: Long? = null,
    @SerialName("tx_bytes") public val txBytes: Long? = null,
    @SerialName("conn_count") public val connCount: Int = 1,
    @SerialName("fec_active") public val fecActive: Boolean = false,
    @SerialName("conns") public val conns: List<BridgeTopologyConnDetailDto> = emptyList(),
    @SerialName("metrics_source") public val metricsSource: String = "peer_center_only",
)

/** 宿主机至客户端的逐跳路由路径 DTO。 */
@Serializable
public data class BridgeTopologyRoutePathDto(
    @SerialName("target_node_id") public val targetNodeId: String = "",
    @SerialName("mode") public val mode: String = "relay",
    @SerialName("hop_node_ids") public val hopNodeIds: List<String> = emptyList(),
    @SerialName("cost") public val cost: Int = 1,
    @SerialName("path_latency_ms") public val pathLatencyMs: Double? = null,
)

/** 宿主机聚合输出的全网 EasyTier 拓扑图 DTO。 */
@Serializable
public data class BridgeTopologyGraphDto(
    @SerialName("available") public val available: Boolean = false,
    @SerialName("host_node_id") public val hostNodeId: String = "",
    @SerialName("nodes") public val nodes: List<BridgeTopologyNodeDto> = emptyList(),
    @SerialName("edges") public val edges: List<BridgeTopologyEdgeDto> = emptyList(),
    @SerialName("routes") public val routes: List<BridgeTopologyRoutePathDto> = emptyList(),
    @SerialName("client_report_count") public val clientReportCount: Int = 0,
    @SerialName("collected_at") public val collectedAt: Double = 0.0,
)

/** 客户端遥测上报接口响应体（`POST /_bridge/v1/telemetry`），附带宿主机融合后的全网拓扑。 */
@Serializable
public data class BridgeClientTelemetryResponseDto(
    @SerialName("ok") public val ok: Boolean = true,
    @SerialName("ttl_seconds") public val ttlSeconds: Int = 45,
    @SerialName("topology") public val topology: BridgeTopologyGraphDto? = null,
)

/** 远程隧道桥网关错误响应体。 */
@Serializable
public data class BridgeErrorResponseDto(
    @SerialName("error_code") public val errorCode: String? = null,
    @SerialName("message") public val message: String? = null,
    @SerialName("detail") public val detail: String? = null,
)
