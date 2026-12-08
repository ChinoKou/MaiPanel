package io.github.chinokou.maipanel.core.network.bridge

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryLinkDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryReportDto
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToLong

/** 远程隧道底层引擎适配接口。 */
public interface BridgeTunnelEngine {
    /** 启动指定名称的隧道实例；失败时抛出 [IOException]。 */
    public fun startInstance(
        instanceName: String,
        tomlConfig: String,
    )

    /** 停止指定名称的隧道实例；不存在时忽略。 */
    public fun stopInstance(instanceName: String)

    /** 查询当前运行中实例的状态快照文本。 */
    public fun collectNetworkInfos(maxLength: Int = 16): String?
}

/** 隧道本地转发监听地址。 */
public data class BridgeTunnelEndpoint(
    public val instanceName: String,
    public val localHost: String,
    public val localPort: Int,
)

/** EasyTier 隧道与目标宿主之间的当前路由状态。 */
public enum class BridgeTunnelRouteMode {
    /** 隧道已启动，正在等待对等节点建链。 */
    Connecting,

    /** 与宿主机之间已建立 P2P 直连。 */
    P2p,

    /** 经公共或自建节点中转连通。 */
    Relay,

    /** 隧道实例未运行或出现错误。 */
    Error,
}

/** EasyTier STUN 探测得到的 NAT 类型（对应 `common.proto` 的 `NatType`）。 */
public enum class BridgeNatType {
    Unknown,
    OpenInternet,
    NoPAT,
    FullCone,
    Restricted,
    PortRestricted,
    Symmetric,
    SymUdpFirewall,
    SymmetricEasyInc,
    SymmetricEasyDec,
}

/** EasyTier 拓扑中单个已连接中转或直连节点的运行遥测。 */
public data class BridgeRelayNodeTelemetry(
    public val hostname: String,
    public val ipv4: String? = null,
    public val tunnelProtocol: String? = null,
    public val latencyMs: Long? = null,
    public val lossRate: Float? = null,
    public val rxBytes: Long = 0L,
    public val txBytes: Long = 0L,
    public val cost: Int = 1,
    public val version: String? = null,
    public val peerId: Long? = null,
    public val isPublicServer: Boolean = true,
    public val fecActive: Boolean = false,
)

/** EasyTier 隧道运行期实时遥测快照。 */
public data class BridgeTunnelTelemetry(
    public val running: Boolean,
    public val routeMode: BridgeTunnelRouteMode,
    public val latencyMs: Long? = null,
    public val relayHops: Int? = null,
    public val tunnelProtocol: String? = null,
    public val lossRate: Float? = null,
    public val localVirtualIpv4: String? = null,
    public val errorMessage: String? = null,
    public val localHostname: String? = null,
    public val localVersion: String? = null,
    public val localUdpNatType: BridgeNatType = BridgeNatType.Unknown,
    public val localTcpNatType: BridgeNatType = BridgeNatType.Unknown,
    public val remoteVirtualIpv4: String? = null,
    public val remoteHostname: String? = null,
    public val remoteVersion: String? = null,
    public val remoteUdpNatType: BridgeNatType = BridgeNatType.Unknown,
    public val rxBytes: Long = 0L,
    public val txBytes: Long = 0L,
    public val relayNodes: List<BridgeRelayNodeTelemetry> = emptyList(),
    public val localPeerId: Long? = null,
    public val remotePeerId: Long? = null,
    public val hostNextHopPeerId: Long? = null,
    public val directLinks: List<BridgeRelayNodeTelemetry> = emptyList(),
) {
    /** 将本机隧道遥测转换为上报给宿主机网关的轻量 DTO；隧道未运行或尚未取得节点信息时返回 `null`。 */
    public fun toClientReportDto(): BridgeClientTelemetryReportDto? {
        if (!running || routeMode == BridgeTunnelRouteMode.Error) {
            return null
        }
        val effectiveLinks: List<BridgeRelayNodeTelemetry> = directLinks.ifEmpty { relayNodes }
        if (localPeerId == null && effectiveLinks.isEmpty()) {
            return null
        }
        val modeLabel: String =
            when (routeMode) {
                BridgeTunnelRouteMode.P2p -> "p2p"
                BridgeTunnelRouteMode.Relay -> "relay"
                BridgeTunnelRouteMode.Connecting, BridgeTunnelRouteMode.Error -> "connecting"
            }
        return BridgeClientTelemetryReportDto(
            localPeerId = localPeerId?.takeIf { it > 0L },
            localVirtualIpv4 = localVirtualIpv4.orEmpty(),
            localUdpNatType = localUdpNatType.name,
            localTcpNatType = localTcpNatType.name,
            routeMode = modeLabel,
            hostNextHopPeerId = hostNextHopPeerId?.takeIf { it > 0L },
            directLinks =
                effectiveLinks.take(MAX_REPORTED_LINKS).map { link ->
                    val protos: List<String> =
                        link.tunnelProtocol
                            .orEmpty()
                            .split(",")
                            .map(String::trim)
                            .filter(String::isNotEmpty)
                            .distinct()
                    BridgeClientTelemetryLinkDto(
                        remotePeerId = link.peerId?.takeIf { it > 0L },
                        remoteHostname = link.hostname,
                        remoteIpv4 = link.ipv4.orEmpty(),
                        isPublicServer = link.isPublicServer,
                        tunnelProtos = protos,
                        latencyMs = link.latencyMs?.toDouble(),
                        lossRate = link.lossRate?.toDouble()?.coerceIn(0.0, 1.0),
                        rxBytes = link.rxBytes.coerceAtLeast(0L),
                        txBytes = link.txBytes.coerceAtLeast(0L),
                        fecActive = link.fecActive,
                    )
                },
        )
    }

    private companion object {
        private const val MAX_REPORTED_LINKS: Int = 32
    }
}

/** 已启动隧道的生命周期句柄。 */
public interface BridgeTunnelHandle : AutoCloseable {
    public val endpoint: BridgeTunnelEndpoint

    public fun isActive(): Boolean

    /** 采集当前隧道实例的 EasyTier 实时遥测状态。 */
    public fun readTelemetry(): BridgeTunnelTelemetry =
        BridgeTunnelTelemetry(
            running = isActive(),
            routeMode = if (isActive()) BridgeTunnelRouteMode.Connecting else BridgeTunnelRouteMode.Error,
        )
}

/** 解析 EasyTier JNI `collectNetworkInfos` 输出的 JSON 遥测结构。 */
public object BridgeTunnelTelemetryParser {
    public fun parse(
        rawJson: String?,
        instanceName: String,
        remoteOverlayHost: String,
    ): BridgeTunnelTelemetry {
        val text: String = rawJson?.trim().orEmpty()
        if (text.isEmpty()) {
            return BridgeTunnelTelemetry(running = true, routeMode = BridgeTunnelRouteMode.Connecting)
        }
        val infoMap: Map<String, EasyTierRunningInfoDto> =
            try {
                ContractJson.decodeFromString(EasyTierRunningInfoMapDto.serializer(), text).map
            } catch (_: SerializationException) {
                return BridgeTunnelTelemetry(running = true, routeMode = BridgeTunnelRouteMode.Connecting)
            }
        val info: EasyTierRunningInfoDto =
            infoMap[instanceName]
                ?: infoMap.values.singleOrNull()
                ?: return BridgeTunnelTelemetry(running = false, routeMode = BridgeTunnelRouteMode.Connecting)

        val localIp: String? =
            info.myNodeInfo
                ?.virtualIpv4
                ?.address
                ?.addr
                ?.let(::formatIpv4)
        val localHostname: String? =
            info.myNodeInfo
                ?.hostname
                ?.trim()
                ?.takeIf(String::isNotEmpty)
        val localVersion: String? =
            info.myNodeInfo
                ?.version
                ?.trim()
                ?.takeIf(String::isNotEmpty)
        val localPeerId: Long? = info.myNodeInfo?.peerId?.takeIf { it > 0L }
        val localUdpNat: BridgeNatType = parseNatType(info.myNodeInfo?.stunInfo?.udpNatType)
        val localTcpNat: BridgeNatType = parseNatType(info.myNodeInfo?.stunInfo?.tcpNatType)
        val relayNodes: List<BridgeRelayNodeTelemetry> =
            collectRelayNodes(
                pairs = info.peerRoutePairs,
                routes = info.routes,
                peers = info.peers,
                localPeerId = localPeerId,
            )
        val directLinks: List<BridgeRelayNodeTelemetry> =
            collectDirectLinks(
                pairs = info.peerRoutePairs,
                routes = info.routes,
                peers = info.peers,
                localPeerId = localPeerId,
            )

        val errMsg: String? = info.errorMsg?.trim()?.takeIf(String::isNotEmpty)
        if (!info.running || errMsg != null) {
            return BridgeTunnelTelemetry(
                running = info.running,
                routeMode = BridgeTunnelRouteMode.Error,
                localVirtualIpv4 = localIp,
                errorMessage = errMsg,
                localHostname = localHostname,
                localVersion = localVersion,
                localUdpNatType = localUdpNat,
                localTcpNatType = localTcpNat,
                relayNodes = relayNodes,
                localPeerId = localPeerId,
                directLinks = directLinks,
            )
        }

        val targetPair: EasyTierPeerRoutePairDto? =
            selectTargetPeerRoute(
                pairs = info.peerRoutePairs,
                routes = info.routes,
                peers = info.peers,
                remoteOverlayHost = remoteOverlayHost,
                localPeerId = localPeerId,
            )
        val route: EasyTierRouteDto =
            targetPair?.route
                ?: return BridgeTunnelTelemetry(
                    running = true,
                    routeMode = BridgeTunnelRouteMode.Connecting,
                    localVirtualIpv4 = localIp,
                    localHostname = localHostname,
                    localVersion = localVersion,
                    localUdpNatType = localUdpNat,
                    localTcpNatType = localTcpNat,
                    relayNodes = relayNodes,
                    localPeerId = localPeerId,
                    directLinks = directLinks,
                )

        val activeConns: List<EasyTierPeerConnInfoDto> =
            targetPair.peer
                ?.conns
                ?.filter { conn -> !conn.isClosed }
                .orEmpty()
        val bestConn: EasyTierPeerConnInfoDto? =
            activeConns.minByOrNull { conn ->
                val latUs: Long = conn.stats?.latencyUs ?: Long.MAX_VALUE
                if (latUs > 0L) latUs else Long.MAX_VALUE
            }
        val connLatencyMs: Long? =
            bestConn
                ?.stats
                ?.latencyUs
                ?.takeIf { it > 0L }
                ?.let { us -> (us / 1000.0).roundToLong().coerceAtLeast(1L) }
        val routeLatencyMs: Long? =
            (route.pathLatencyLatencyFirst ?: route.pathLatency)
                .takeIf { it > 0 }
                ?.toLong()
        val effectiveCost: Int = (route.costLatencyFirst ?: route.cost).coerceAtLeast(1)
        val isP2p: Boolean = effectiveCost == 1 && activeConns.isNotEmpty()
        val mode: BridgeTunnelRouteMode = if (isP2p) BridgeTunnelRouteMode.P2p else BridgeTunnelRouteMode.Relay
        val totalRxBytes: Long = activeConns.sumOf { conn -> conn.stats?.rxBytes ?: 0L }
        val totalTxBytes: Long = activeConns.sumOf { conn -> conn.stats?.txBytes ?: 0L }
        val remoteIp: String? =
            route.ipv4Addr
                ?.address
                ?.addr
                ?.let(::formatIpv4)
                ?: remoteOverlayHost.trim().takeIf(String::isNotEmpty)
        return BridgeTunnelTelemetry(
            running = true,
            routeMode = mode,
            latencyMs = connLatencyMs ?: routeLatencyMs,
            relayHops = if (mode == BridgeTunnelRouteMode.Relay) effectiveCost else null,
            tunnelProtocol =
                bestConn
                    ?.tunnel
                    ?.tunnelType
                    ?.trim()
                    ?.takeIf(String::isNotEmpty),
            lossRate = bestConn?.lossRate,
            localVirtualIpv4 = localIp,
            localHostname = localHostname,
            localVersion = localVersion,
            localUdpNatType = localUdpNat,
            localTcpNatType = localTcpNat,
            remoteVirtualIpv4 = remoteIp,
            remoteHostname = route.hostname.trim().takeIf(String::isNotEmpty),
            remoteVersion = route.version.trim().takeIf(String::isNotEmpty),
            remoteUdpNatType = parseNatType(route.stunInfo?.udpNatType),
            rxBytes = totalRxBytes,
            txBytes = totalTxBytes,
            relayNodes = relayNodes,
            localPeerId = localPeerId,
            remotePeerId = route.peerId.takeIf { it > 0L },
            hostNextHopPeerId = (route.nextHopPeerIdLatencyFirst ?: route.nextHopPeerId).takeIf { it > 0L },
            directLinks = directLinks,
        )
    }

    private fun collectDirectLinks(
        pairs: List<EasyTierPeerRoutePairDto>,
        routes: List<EasyTierRouteDto>,
        peers: List<EasyTierPeerInfoDto>,
        localPeerId: Long?,
    ): List<BridgeRelayNodeTelemetry> {
        val candidates: List<EasyTierPeerRoutePairDto> =
            if (pairs.isNotEmpty()) {
                pairs
            } else {
                val peerById: Map<Long, EasyTierPeerInfoDto> = peers.associateBy { it.peerId }
                routes.map { route -> EasyTierPeerRoutePairDto(route = route, peer = peerById[route.peerId]) }
            }
        return candidates.mapNotNull { pair ->
            val route: EasyTierRouteDto = pair.route ?: return@mapNotNull null
            if (localPeerId != null && route.peerId == localPeerId) {
                return@mapNotNull null
            }
            val activeConns: List<EasyTierPeerConnInfoDto> =
                pair.peer
                    ?.conns
                    ?.filter { conn -> !conn.isClosed }
                    .orEmpty()
            if (activeConns.isEmpty()) {
                return@mapNotNull null
            }
            val isPublicServer: Boolean =
                route.featureFlag?.isPublicServer == true ||
                    route.hostname.startsWith("PublicServer_", ignoreCase = true)
            buildNodeLinkTelemetry(route = route, activeConns = activeConns, isPublicServer = isPublicServer)
        }
    }

    private fun buildNodeLinkTelemetry(
        route: EasyTierRouteDto,
        activeConns: List<EasyTierPeerConnInfoDto>,
        isPublicServer: Boolean,
    ): BridgeRelayNodeTelemetry {
        val bestConn: EasyTierPeerConnInfoDto? =
            activeConns.minByOrNull { conn ->
                val latUs: Long = conn.stats?.latencyUs ?: Long.MAX_VALUE
                if (latUs > 0L) latUs else Long.MAX_VALUE
            }
        val connLatencyMs: Long? =
            bestConn
                ?.stats
                ?.latencyUs
                ?.takeIf { it > 0L }
                ?.let { us -> (us / 1000.0).roundToLong().coerceAtLeast(1L) }
        val routeLatencyMs: Long? =
            (route.pathLatencyLatencyFirst ?: route.pathLatency)
                .takeIf { it > 0 }
                ?.toLong()
        return BridgeRelayNodeTelemetry(
            hostname = route.hostname.trim().ifEmpty { "Peer #${route.peerId}" },
            ipv4 =
                route.ipv4Addr
                    ?.address
                    ?.addr
                    ?.let(::formatIpv4),
            tunnelProtocol =
                activeConns
                    .mapNotNull { conn ->
                        conn.tunnel
                            ?.tunnelType
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                    }.distinct()
                    .joinToString(", ")
                    .takeIf(String::isNotEmpty),
            latencyMs = connLatencyMs ?: routeLatencyMs,
            lossRate = bestConn?.lossRate,
            rxBytes = activeConns.sumOf { conn -> conn.stats?.rxBytes ?: 0L },
            txBytes = activeConns.sumOf { conn -> conn.stats?.txBytes ?: 0L },
            cost = (route.costLatencyFirst ?: route.cost).coerceAtLeast(1),
            version = route.version.trim().takeIf(String::isNotEmpty),
            peerId = route.peerId.takeIf { it > 0L },
            isPublicServer = isPublicServer,
            fecActive = activeConns.any { conn -> conn.fec?.active == true },
        )
    }

    private fun collectRelayNodes(
        pairs: List<EasyTierPeerRoutePairDto>,
        routes: List<EasyTierRouteDto>,
        peers: List<EasyTierPeerInfoDto>,
        localPeerId: Long?,
    ): List<BridgeRelayNodeTelemetry> {
        val candidates: List<EasyTierPeerRoutePairDto> =
            if (pairs.isNotEmpty()) {
                pairs
            } else {
                val peerById: Map<Long, EasyTierPeerInfoDto> = peers.associateBy { it.peerId }
                routes.map { route -> EasyTierPeerRoutePairDto(route = route, peer = peerById[route.peerId]) }
            }
        return candidates.mapNotNull { pair ->
            val route: EasyTierRouteDto = pair.route ?: return@mapNotNull null
            if (localPeerId != null && route.peerId == localPeerId) {
                return@mapNotNull null
            }
            val isPublicServer: Boolean =
                route.featureFlag?.isPublicServer == true ||
                    route.hostname.startsWith("PublicServer_", ignoreCase = true)
            if (!isPublicServer) {
                return@mapNotNull null
            }
            val activeConns: List<EasyTierPeerConnInfoDto> =
                pair.peer
                    ?.conns
                    ?.filter { conn -> !conn.isClosed }
                    .orEmpty()
            buildNodeLinkTelemetry(route = route, activeConns = activeConns, isPublicServer = true)
        }
    }

    private fun parseNatType(raw: JsonElement?): BridgeNatType {
        val primitive: JsonPrimitive = raw as? JsonPrimitive ?: return BridgeNatType.Unknown
        val intValue: Int? = primitive.intOrNull
        if (intValue != null) {
            return when (intValue) {
                1 -> BridgeNatType.OpenInternet
                2 -> BridgeNatType.NoPAT
                3 -> BridgeNatType.FullCone
                4 -> BridgeNatType.Restricted
                5 -> BridgeNatType.PortRestricted
                6 -> BridgeNatType.Symmetric
                7 -> BridgeNatType.SymUdpFirewall
                8 -> BridgeNatType.SymmetricEasyInc
                9 -> BridgeNatType.SymmetricEasyDec
                else -> BridgeNatType.Unknown
            }
        }
        return when (primitive.content.trim().lowercase()) {
            "openinternet", "open_internet" -> BridgeNatType.OpenInternet
            "nopat", "no_pat" -> BridgeNatType.NoPAT
            "fullcone", "full_cone" -> BridgeNatType.FullCone
            "restricted" -> BridgeNatType.Restricted
            "portrestricted", "port_restricted" -> BridgeNatType.PortRestricted
            "symmetric" -> BridgeNatType.Symmetric
            "symudpfirewall", "sym_udp_firewall" -> BridgeNatType.SymUdpFirewall
            "symmetriceasyinc", "symmetric_easy_inc" -> BridgeNatType.SymmetricEasyInc
            "symmetriceasydec", "symmetric_easy_dec" -> BridgeNatType.SymmetricEasyDec
            else -> BridgeNatType.Unknown
        }
    }

    private fun selectTargetPeerRoute(
        pairs: List<EasyTierPeerRoutePairDto>,
        routes: List<EasyTierRouteDto>,
        peers: List<EasyTierPeerInfoDto>,
        remoteOverlayHost: String,
        localPeerId: Long?,
    ): EasyTierPeerRoutePairDto? {
        val candidates: List<EasyTierPeerRoutePairDto> =
            if (pairs.isNotEmpty()) {
                pairs
            } else {
                val peerById: Map<Long, EasyTierPeerInfoDto> = peers.associateBy { it.peerId }
                routes.map { route -> EasyTierPeerRoutePairDto(route = route, peer = peerById[route.peerId]) }
            }
        val remoteCandidates: List<EasyTierPeerRoutePairDto> =
            candidates.filter { pair ->
                val route = pair.route ?: return@filter false
                localPeerId == null || route.peerId != localPeerId
            }
        val normalizedHost: String = remoteOverlayHost.trim()
        remoteCandidates
            .firstOrNull { pair ->
                val ip: String? =
                    pair.route
                        ?.ipv4Addr
                        ?.address
                        ?.addr
                        ?.let(::formatIpv4)
                ip != null && ip == normalizedHost
            }?.let { return it }

        return remoteCandidates.firstOrNull { pair ->
            val route = pair.route ?: return@firstOrNull false
            val isPublicServer: Boolean =
                route.featureFlag?.isPublicServer == true ||
                    route.hostname.startsWith("PublicServer_", ignoreCase = true)
            !isPublicServer && route.ipv4Addr?.address?.addr != null
        }
    }

    private fun formatIpv4(rawAddr: Long): String {
        val a: Long = (rawAddr ushr 24) and 0xFFL
        val b: Long = (rawAddr ushr 16) and 0xFFL
        val c: Long = (rawAddr ushr 8) and 0xFFL
        val d: Long = rawAddr and 0xFFL
        return "$a.$b.$c.$d"
    }
}

@Serializable
private data class EasyTierRunningInfoMapDto(
    @SerialName("map") val map: Map<String, EasyTierRunningInfoDto> = emptyMap(),
)

@Serializable
private data class EasyTierRunningInfoDto(
    @SerialName("my_node_info") val myNodeInfo: EasyTierMyNodeInfoDto? = null,
    @SerialName("routes") val routes: List<EasyTierRouteDto> = emptyList(),
    @SerialName("peers") val peers: List<EasyTierPeerInfoDto> = emptyList(),
    @SerialName("peer_route_pairs") val peerRoutePairs: List<EasyTierPeerRoutePairDto> = emptyList(),
    @SerialName("running") val running: Boolean = false,
    @SerialName("error_msg") val errorMsg: String? = null,
)

@Serializable
private data class EasyTierMyNodeInfoDto(
    @SerialName("virtual_ipv4") val virtualIpv4: EasyTierIpv4InetDto? = null,
    @SerialName("peer_id") val peerId: Long? = null,
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("version") val version: String? = null,
    @SerialName("stun_info") val stunInfo: EasyTierStunInfoDto? = null,
)

@Serializable
private data class EasyTierStunInfoDto(
    @SerialName("udp_nat_type") val udpNatType: JsonElement? = null,
    @SerialName("tcp_nat_type") val tcpNatType: JsonElement? = null,
)

@Serializable
private data class EasyTierIpv4InetDto(
    @SerialName("address") val address: EasyTierIpv4AddrDto? = null,
)

@Serializable
private data class EasyTierIpv4AddrDto(
    @SerialName("addr") val addr: Long = 0L,
)

@Serializable
private data class EasyTierPeerRoutePairDto(
    @SerialName("route") val route: EasyTierRouteDto? = null,
    @SerialName("peer") val peer: EasyTierPeerInfoDto? = null,
)

@Serializable
private data class EasyTierRouteDto(
    @SerialName("peer_id") val peerId: Long = 0L,
    @SerialName("ipv4_addr") val ipv4Addr: EasyTierIpv4InetDto? = null,
    @SerialName("next_hop_peer_id") val nextHopPeerId: Long = 0L,
    @SerialName("cost") val cost: Int = 1,
    @SerialName("path_latency") val pathLatency: Int = 0,
    @SerialName("next_hop_peer_id_latency_first") val nextHopPeerIdLatencyFirst: Long? = null,
    @SerialName("cost_latency_first") val costLatencyFirst: Int? = null,
    @SerialName("path_latency_latency_first") val pathLatencyLatencyFirst: Int? = null,
    @SerialName("hostname") val hostname: String = "",
    @SerialName("version") val version: String = "",
    @SerialName("stun_info") val stunInfo: EasyTierStunInfoDto? = null,
    @SerialName("feature_flag") val featureFlag: EasyTierPeerFeatureFlagDto? = null,
)

@Serializable
private data class EasyTierPeerFeatureFlagDto(
    @SerialName("is_public_server") val isPublicServer: Boolean = false,
)

@Serializable
private data class EasyTierPeerInfoDto(
    @SerialName("peer_id") val peerId: Long = 0L,
    @SerialName("conns") val conns: List<EasyTierPeerConnInfoDto> = emptyList(),
)

@Serializable
private data class EasyTierPeerConnInfoDto(
    @SerialName("tunnel") val tunnel: EasyTierTunnelInfoDto? = null,
    @SerialName("stats") val stats: EasyTierPeerConnStatsDto? = null,
    @SerialName("loss_rate") val lossRate: Float? = null,
    @SerialName("is_closed") val isClosed: Boolean = false,
    @SerialName("fec") val fec: EasyTierPeerConnFecDto? = null,
)

@Serializable
private data class EasyTierPeerConnFecDto(
    @SerialName("active") val active: Boolean = false,
)

@Serializable
private data class EasyTierTunnelInfoDto(
    @SerialName("tunnel_type") val tunnelType: String = "",
)

@Serializable
private data class EasyTierPeerConnStatsDto(
    @SerialName("rx_bytes") val rxBytes: Long = 0L,
    @SerialName("tx_bytes") val txBytes: Long = 0L,
    @SerialName("latency_us") val latencyUs: Long = 0L,
)

/** 隧道实例配置文本构建器。 */
public object BridgeTunnelConfigBuilder {
    /** 为给定隧道连接参数生成 TOML 配置。 */
    public fun buildClientToml(
        instanceName: String,
        networkName: String,
        networkSecret: Secret,
        peers: List<String>,
        localBindPort: Int,
        remoteOverlayHost: String,
        remotePort: Int,
        tunnelFlags: BridgeTunnelFlags = BridgeTunnelFlags.DEFAULT,
        hostname: String? = null,
    ): String {
        val normalizedPeers: List<String> = peers.map(::normalizeBridgePeerUri).filter(String::isNotEmpty).distinct()
        require(instanceName.isNotBlank()) { "实例名称不能为空" }
        require(networkName.isNotBlank()) { "网络名称不能为空" }
        require(normalizedPeers.isNotEmpty()) { "至少需要一个对等节点" }
        require(localBindPort in 1..65535) { "本地端口超出范围：$localBindPort" }
        require(remotePort in 1..65535) { "远端端口超出范围：$remotePort" }

        val cleanHostname: String? = hostname?.trim()?.takeIf(String::isNotEmpty)
        return buildString {
            appendLine("instance_name = ${tomlString(instanceName)}")
            if (cleanHostname != null) {
                appendLine("hostname = ${tomlString(cleanHostname)}")
            }
            appendLine("dhcp = true")
            appendLine("listeners = [")
            appendLine("    \"tcp://0.0.0.0:0\",")
            appendLine("    \"udp://0.0.0.0:0\",")
            appendLine("    \"quic://0.0.0.0:0\",")
            appendLine("    \"ws://0.0.0.0:0\",")
            appendLine("]")
            appendLine()
            appendLine("[network_identity]")
            appendLine("network_name = ${tomlString(networkName)}")
            appendLine("network_secret = ${tomlString(networkSecret.reveal())}")
            appendLine()
            normalizedPeers.forEach { peer ->
                appendLine("[[peer]]")
                appendLine("uri = ${tomlString(peer)}")
                appendLine()
            }
            appendLine("[[port_forward]]")
            appendLine("bind_addr = ${tomlString("127.0.0.1:$localBindPort")}")
            appendLine("dst_addr = ${tomlString("$remoteOverlayHost:$remotePort")}")
            appendLine("proto = \"tcp\"")
            appendLine()
            appendLine("[flags]")
            appendLine("no_tun = true")
            appendLine("enable_encryption = true")
            appendLine("private_mode = true")
            appendLine("default_protocol = ${tomlString(tunnelFlags.defaultProtocol)}")
            appendLine("mtu = ${tunnelFlags.mtu}")
            appendLine("latency_first = ${tunnelFlags.latencyFirst}")
            appendLine("enable_ipv6 = ${tunnelFlags.enableIpv6}")
            appendLine("multi_thread = ${tunnelFlags.multiThread}")
            appendLine("enable_kcp_proxy = ${tunnelFlags.enableKcpProxy}")
            appendLine("enable_quic_proxy = ${tunnelFlags.enableQuicProxy}")
            appendLine("enable_udp_fec = ${tunnelFlags.enableUdpFec}")
            appendLine("enable_udp_fec_kcp = ${tunnelFlags.enableUdpFecKcp}")
            appendLine("enable_udp_fec_quic = ${tunnelFlags.enableUdpFecQuic}")
            appendLine("data_compress_algo = ${tomlString(tunnelFlags.dataCompressAlgo)}")
            appendLine("encryption_algorithm = ${tomlString(tunnelFlags.encryptionAlgorithm)}")
            appendLine("disable_p2p = ${tunnelFlags.disableP2p}")
            appendLine("disable_udp_hole_punching = ${tunnelFlags.disableUdpHolePunching}")
            appendLine("disable_tcp_hole_punching = ${tunnelFlags.disableTcpHolePunching}")
            appendLine("disable_sym_hole_punching = ${tunnelFlags.disableSymHolePunching}")
        }
    }

    private fun tomlString(raw: String): String {
        val escaped: String =
            buildString(raw.length + 2) {
                append('"')
                raw.forEach { ch ->
                    when (ch) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> append(ch)
                    }
                }
                append('"')
            }
        return escaped
    }
}

/**
 * 远程隧道桥隧道管理器。
 *
 * 负责分配本地转发端口、在 IO 调度器上串行启停底层实例，并在句柄关闭时精确回收对应实例。
 */
public class BridgeTunnelManager(
    private val engine: BridgeTunnelEngine,
    private val logger: Logger,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val portAllocator: () -> Int = ::allocateEphemeralPort,
    private val probeLocalPortReady: Boolean = true,
) {
    private val mutex: Mutex = Mutex()

    /** 为持久化的 [BridgeConfig] 启动一条独立隧道。 */
    public suspend fun open(config: BridgeConfig): BridgeTunnelHandle =
        openRaw(
            networkName = config.networkName,
            networkSecret = config.networkSecret,
            peers = config.peers,
            remoteOverlayHost = config.remoteOverlayHost,
            remotePort = config.remotePort,
            tunnelFlags = config.tunnelFlags,
            hostname = config.deviceId,
            instancePrefix = "mpb-sess",
        )

    /** 为一次性配对载荷启动临时隧道。 */
    public suspend fun openTemporary(
        payload: BridgePairingPayload,
        clientDeviceId: String? = null,
    ): BridgeTunnelHandle =
        openRaw(
            networkName = payload.networkName,
            networkSecret = payload.networkSecret,
            peers = payload.peers,
            remoteOverlayHost = payload.remoteOverlayHost,
            remotePort = payload.remotePort,
            tunnelFlags = payload.tunnelFlags,
            hostname = clientDeviceId,
            instancePrefix = "mpb-pair",
        )

    private suspend fun openRaw(
        networkName: String,
        networkSecret: Secret,
        peers: List<String>,
        remoteOverlayHost: String,
        remotePort: Int,
        tunnelFlags: BridgeTunnelFlags,
        hostname: String?,
        instancePrefix: String,
    ): BridgeTunnelHandle =
        withContext(dispatchers.io) {
            val instanceName: String = "$instancePrefix-${UUID.randomUUID().toString().take(8)}"
            val localPort: Int = portAllocator()
            val toml: String =
                BridgeTunnelConfigBuilder.buildClientToml(
                    instanceName = instanceName,
                    networkName = networkName,
                    networkSecret = networkSecret,
                    peers = peers,
                    localBindPort = localPort,
                    remoteOverlayHost = remoteOverlayHost,
                    remotePort = remotePort,
                    tunnelFlags = tunnelFlags,
                    hostname = hostname,
                )
            mutex.withLock {
                logger.info("正在启动远程隧道实例：$instanceName（本地端口 $localPort）")
                engine.startInstance(instanceName = instanceName, tomlConfig = toml)
            }
            try {
                if (probeLocalPortReady) {
                    awaitLocalForwardListener(localPort = localPort)
                }
                currentCoroutineContext().ensureActive()
            } catch (error: Throwable) {
                withContext(NonCancellable) {
                    mutex.withLock {
                        runCatching {
                            logger.info("远程隧道启动中止，回收实例：$instanceName")
                            engine.stopInstance(instanceName)
                        }
                    }
                }
                throw error
            }
            ManagedHandle(
                endpoint =
                    BridgeTunnelEndpoint(
                        instanceName = instanceName,
                        localHost = LOCAL_LOOPBACK,
                        localPort = localPort,
                    ),
                remoteOverlayHost = remoteOverlayHost,
            )
        }

    private suspend fun awaitLocalForwardListener(localPort: Int) {
        val deadlineNanos: Long = System.nanoTime() + LOCAL_LISTENER_WAIT_NANOS
        while (System.nanoTime() < deadlineNanos) {
            currentCoroutineContext().ensureActive()
            val listening: Boolean =
                try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(LOCAL_LOOPBACK, localPort), PROBE_CONNECT_TIMEOUT_MS)
                        true
                    }
                } catch (_: IOException) {
                    false
                }
            if (listening) {
                return
            }
            delay(PROBE_INTERVAL_MS)
        }
    }

    private inner class ManagedHandle(
        override val endpoint: BridgeTunnelEndpoint,
        private val remoteOverlayHost: String,
    ) : BridgeTunnelHandle {
        private val active: AtomicBoolean = AtomicBoolean(true)

        override fun isActive(): Boolean = active.get()

        override fun readTelemetry(): BridgeTunnelTelemetry {
            if (!active.get()) {
                return BridgeTunnelTelemetry(running = false, routeMode = BridgeTunnelRouteMode.Error)
            }
            val rawJson: String? = engine.collectNetworkInfos()
            return BridgeTunnelTelemetryParser.parse(
                rawJson = rawJson,
                instanceName = endpoint.instanceName,
                remoteOverlayHost = remoteOverlayHost,
            )
        }

        override fun close() {
            if (!active.compareAndSet(true, false)) {
                return
            }
            runBlocking(dispatchers.io) {
                mutex.withLock {
                    logger.info("正在停止远程隧道实例：${endpoint.instanceName}")
                    engine.stopInstance(endpoint.instanceName)
                }
            }
        }
    }

    private companion object {
        private const val LOCAL_LOOPBACK: String = "127.0.0.1"
        private const val LOCAL_LISTENER_WAIT_NANOS: Long = 2_000_000_000L
        private const val PROBE_CONNECT_TIMEOUT_MS: Int = 150
        private const val PROBE_INTERVAL_MS: Long = 100L
    }
}

private fun allocateEphemeralPort(): Int =
    ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { socket ->
        socket.reuseAddress = true
        socket.localPort
    }
