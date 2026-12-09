package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.contract.bridge.BridgeTopologyEdgeDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeTopologyGraphDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeTopologyNodeDto
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.network.bridge.BridgeNatType
import io.github.chinokou.maipanel.core.network.bridge.BridgeRelayNodeTelemetry
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelRouteMode
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelTelemetry
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulse
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulseRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 首页的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.2）。
 *
 * 布局来自 [HomeLayoutRepository]；页面只投影已添加应用与已添加小组件。运行信息经共享来源
 * [HomeRuntimeRepository] 读取，顶部版本与运行卡使用同一份；更新提示只经共享来源
 * [UpdateNoticeRepository] 读取，整个首页只发出一次请求。实例链路的实时状态来自
 * [InstancePulseRepository]，只在首页可见时按心跳间隔探测。
 *
 * @param layoutRepository 布局状态来源。
 * @param runtimeRepository 运行信息与功能状态的共享来源。
 * @param instancePulseRepository 实例链路心跳的共享来源。
 * @param updateNoticeRepository 更新提示的共享来源。
 * @param profileStore 当前实例档案。
 * @param sessionController 会话状态。
 */
@HiltViewModel
internal class HomeViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        private val runtimeRepository: HomeRuntimeRepository,
        private val instancePulseRepository: InstancePulseRepository,
        private val updateNoticeRepository: UpdateNoticeRepository,
        private val profileStore: ProfileStore,
        private val sessionController: SessionController,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val notificationInboxStore: NotificationInboxStore,
    ) : ViewModel() {
        internal constructor(
            layoutRepository: HomeLayoutRepository,
            runtimeRepository: HomeRuntimeRepository,
            instancePulseRepository: InstancePulseRepository,
            updateNoticeRepository: UpdateNoticeRepository,
            profileStore: ProfileStore,
            sessionController: SessionController,
            realtimeCoordinator: RealtimeCoordinator,
        ) : this(
            layoutRepository = layoutRepository,
            runtimeRepository = runtimeRepository,
            instancePulseRepository = instancePulseRepository,
            updateNoticeRepository = updateNoticeRepository,
            profileStore = profileStore,
            sessionController = sessionController,
            realtimeCoordinator = realtimeCoordinator,
            notificationInboxStore = EmptyInboxStore,
        )

        private val mutableState: MutableStateFlow<HomeUiState> = MutableStateFlow(HomeUiState())
        private var pulseJob: Job? = null
        private var currentBridgeDeviceId: String? = null
        private var latestLocalBridgeTelemetry: BridgeTunnelTelemetry? = null
        private var latestHostBridgeTopology: BridgeTopologyGraphDto? = null

        /** 页面状态。 */
        val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout -> applyLayout(layout) }
            }
            viewModelScope.launch {
                runtimeRepository.runtime.collect { runtime -> applyRuntime(runtime) }
            }
            viewModelScope.launch {
                instancePulseRepository.pulse.collect { pulse -> applyPulse(pulse) }
            }
            viewModelScope.launch {
                combine(
                    updateNoticeRepository.state,
                    notificationInboxStore.observeUnreadCount(),
                ) { shared, unreadCount -> shared to unreadCount }
                    .collect { (shared, unreadCount) -> applyUpdateNotice(shared, unreadCount) }
            }
            viewModelScope.launch {
                sessionController.state.collect { session ->
                    mutableState.update { state ->
                        state.copy(
                            connection =
                                if (session is SessionState.Ready) {
                                    HomeConnection.Connected
                                } else {
                                    HomeConnection.Connecting
                                },
                            compatibility = (session as? SessionState.Ready)?.compatibility.toHomeCompatibility(),
                        )
                    }
                }
            }
            viewModelScope.launch {
                sessionController.activeSession.collect { session ->
                    updateBridgeTunnelFromSession(session)
                }
            }
            viewModelScope.launch {
                sessionController.bridgeTopology.collect { topology ->
                    latestHostBridgeTopology = topology
                    applyBridgeTopologyOverlay()
                }
            }
            viewModelScope.launch {
                combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                    profiles.firstOrNull { profile -> profile.id == currentId }
                }.collect { profile: BackendProfile? ->
                    currentBridgeDeviceId = profile?.bridgeConfig?.deviceId
                    mutableState.update { state ->
                        state.copy(
                            instanceName = profile?.displayName.orEmpty(),
                            bridgeTunnel =
                                if (profile?.isBridge == true) {
                                    state.bridgeTunnel ?: HomeBridgeTunnelUi(routeMode = HomeBridgeRouteMode.Connecting)
                                } else {
                                    latestLocalBridgeTelemetry = null
                                    latestHostBridgeTopology = null
                                    null
                                },
                        )
                    }
                }
            }
            viewModelScope.launch {
                realtimeCoordinator.connectionState.collect { rt ->
                    mutableState.update { state ->
                        state.copy(
                            realtimeStatus = rt.status.toHomeRealtimeStatus(),
                            realtimeReconnectAttempt = rt.reconnectAttempt,
                            realtimeLastInboundEpochMillis = rt.lastInboundEpochMillis,
                        )
                    }
                }
            }
            updateNoticeRepository.refresh()
        }

        /** 手动立即触发一次实时 WebSocket 重连。 */
        fun reconnectRealtime() {
            realtimeCoordinator.reconnectNow()
        }

        /** 手动立即重新采集 EasyTier 隧道遥测并向宿主机拉取最新全网拓扑（供网络详情弹窗刷新按钮调用）。 */
        fun refreshBridgeTelemetry() {
            updateBridgeTunnelFromSession(sessionController.activeSession.value)
            viewModelScope.launch {
                sessionController.refreshBridgeTelemetryNow()
                updateBridgeTunnelFromSession(sessionController.activeSession.value)
            }
        }

        /** 手动重试读取运行状态（合并卡片运行态失败时调用）。 */
        fun retryRuntime() {
            if (sessionController.activeSession.value == null) {
                return
            }
            viewModelScope.launch {
                if (sessionController.activeSession.value != null) {
                    runtimeRepository.refresh(force = true)
                }
            }
        }

        /** 读取运行信息；读取节奏由页面在可见时驱动，重复调用由共享来源合并。 */
        suspend fun refreshRuntime() {
            if (sessionController.activeSession.value == null) {
                return
            }
            runtimeRepository.refresh()
        }

        /**
         * 下拉刷新：运行信息强制重新读取，更新提示重新请求，卡片按新的刷新计数重新取数。
         *
         * 同一时刻只处理一次下拉；指示器在运行信息读取结束后收起，各卡片的读取继续在后台完成。
         */
        suspend fun pullRefresh() {
            if (mutableState.value.refreshing || sessionController.activeSession.value == null) {
                return
            }
            mutableState.update { state -> state.copy(refreshing = true, refreshToken = state.refreshToken + 1) }
            updateBridgeTunnelFromSession(sessionController.activeSession.value)
            viewModelScope.launch { instancePulseRepository.probe() }
            try {
                updateNoticeRepository.refresh()
                if (sessionController.activeSession.value != null) {
                    runtimeRepository.refresh(force = true)
                }
            } finally {
                mutableState.update { state -> state.copy(refreshing = false) }
            }
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    moduleOrder = layout.drawerModules,
                    cards = layout.cards,
                    layoutReady = true,
                )
            }
        }

        /**
         * 开始实例链路心跳；首页可见且会话就绪时由页面调用，重复调用不叠加循环。
         *
         * 每次探测的结果决定下一次等待时间：可达与身份不符保持 3 秒，失败按 1、2、3 秒快速重试。
         */
        fun startPulse() {
            if (pulseJob?.isActive == true) {
                return
            }
            pulseJob =
                viewModelScope.launch {
                    while (isActive) {
                        updateBridgeTunnelFromSession(sessionController.activeSession.value)
                        val waitMillis: Long = instancePulseRepository.probe().toMillis()
                        updateBridgeTunnelFromSession(sessionController.activeSession.value)
                        delay(waitMillis)
                    }
                }
        }

        /** 停止实例链路心跳；首页不可见或会话不就绪时调用。 */
        fun stopPulse() {
            pulseJob?.cancel()
            pulseJob = null
        }

        override fun onCleared() {
            stopPulse()
        }

        private fun applyPulse(pulse: InstancePulse) {
            mutableState.update { state -> state.copy(pulse = pulse) }
        }

        private fun updateBridgeTunnelFromSession(session: BackendSession?) {
            if (session == null || !session.isBridgeSession) {
                if (session != null) {
                    latestLocalBridgeTelemetry = null
                    latestHostBridgeTopology = null
                    mutableState.update { state -> state.copy(bridgeTunnel = null) }
                }
                return
            }
            val telemetry: BridgeTunnelTelemetry = session.readBridgeTunnelTelemetry() ?: return
            latestLocalBridgeTelemetry = telemetry
            val resolvedTopology: HomeBridgeTopologyUi? =
                resolveTopologyUi(
                    hostTopology = latestHostBridgeTopology,
                    localTelemetry = telemetry,
                    localDeviceId = currentBridgeDeviceId,
                )
            mutableState.update { state ->
                state.copy(
                    bridgeTunnel = telemetry.toHomeBridgeTunnelUi(topology = resolvedTopology),
                )
            }
        }

        private fun applyBridgeTopologyOverlay() {
            val localTelemetry: BridgeTunnelTelemetry? = latestLocalBridgeTelemetry
            val resolvedTopology: HomeBridgeTopologyUi? =
                resolveTopologyUi(
                    hostTopology = latestHostBridgeTopology,
                    localTelemetry = localTelemetry,
                    localDeviceId = currentBridgeDeviceId,
                )
            mutableState.update { state ->
                val currentTunnel: HomeBridgeTunnelUi = state.bridgeTunnel ?: return@update state
                state.copy(bridgeTunnel = currentTunnel.copy(topology = resolvedTopology))
            }
        }

        private fun applyRuntime(runtime: ContentState<HomeRuntime>) {
            mutableState.update { state -> state.copy(runtime = runtime) }
        }

        private fun applyUpdateNotice(
            shared: UpdateNoticeState,
            unreadInboxCount: Int,
        ) {
            val hasBadge: Boolean = unreadInboxCount > 0 || shared.notice is ContentState.Content
            mutableState.update { state ->
                state.copy(
                    hasNoticeBadge = hasBadge,
                    unreadInboxCount = unreadInboxCount,
                    updateNoticeReady = shared.notice != ContentState.Loading,
                    updateNoticeFailed =
                        shared.notice is ContentState.Failed ||
                            (shared.notice is ContentState.Content && shared.notice.partialErrors.isNotEmpty()),
                )
            }
        }

        private object EmptyInboxStore : NotificationInboxStore {
            override fun observeAll(): Flow<List<StoredNotificationEntry>> = emptyFlow()

            override fun observeUnreadCount(): Flow<Int> = kotlinx.coroutines.flow.flowOf(0)

            override suspend fun record(entry: StoredNotificationEntry) {}

            override suspend fun markRead(id: String) {}

            override suspend fun markAllRead() {}

            override suspend fun delete(id: String) {}

            override suspend fun clearRead() {}

            override suspend fun clearAll() {}
        }
    }

/** 会话兼容结论到界面结论的映射；低于下限不会进入就绪状态。 */
private fun CoreSupport?.toHomeCompatibility(): HomeCompatibility =
    when (this) {
        CoreSupport.Supported -> HomeCompatibility.Supported
        CoreSupport.Unverified -> HomeCompatibility.Unverified
        CoreSupport.BelowMinimum, CoreSupport.Excluded, null -> HomeCompatibility.Unknown
    }

private fun RealtimeConnectionStatus.toHomeRealtimeStatus(): HomeRealtimeStatus =
    when (this) {
        RealtimeConnectionStatus.Idle -> HomeRealtimeStatus.Idle
        RealtimeConnectionStatus.Connecting -> HomeRealtimeStatus.Connecting
        RealtimeConnectionStatus.Connected -> HomeRealtimeStatus.Connected
        RealtimeConnectionStatus.Reconnecting -> HomeRealtimeStatus.Reconnecting
        RealtimeConnectionStatus.Paused -> HomeRealtimeStatus.Paused
        RealtimeConnectionStatus.Unauthorized -> HomeRealtimeStatus.Unauthorized
    }

private fun BridgeTunnelTelemetry.toHomeBridgeTunnelUi(topology: HomeBridgeTopologyUi? = null): HomeBridgeTunnelUi =
    HomeBridgeTunnelUi(
        routeMode =
            when (routeMode) {
                BridgeTunnelRouteMode.Connecting -> HomeBridgeRouteMode.Connecting
                BridgeTunnelRouteMode.P2p -> HomeBridgeRouteMode.P2p
                BridgeTunnelRouteMode.Relay -> HomeBridgeRouteMode.Relay
                BridgeTunnelRouteMode.Error -> HomeBridgeRouteMode.Error
            },
        latencyMillis = latencyMs,
        relayHops = relayHops,
        tunnelProtocol = tunnelProtocol,
        lossRate = lossRate,
        localVirtualIpv4 = localVirtualIpv4,
        localHostname = localHostname,
        localVersion = localVersion,
        localUdpNatType = localUdpNatType.toHomeNatType(),
        localTcpNatType = localTcpNatType.toHomeNatType(),
        remoteVirtualIpv4 = remoteVirtualIpv4,
        remoteHostname = remoteHostname,
        remoteVersion = remoteVersion,
        remoteUdpNatType = remoteUdpNatType.toHomeNatType(),
        rxBytes = rxBytes,
        txBytes = txBytes,
        relayNodes = relayNodes.map(BridgeRelayNodeTelemetry::toHomeRelayNodeUi),
        topology = topology,
        errorMessage = errorMessage,
    )

private fun resolveTopologyUi(
    hostTopology: BridgeTopologyGraphDto?,
    localTelemetry: BridgeTunnelTelemetry?,
    localDeviceId: String?,
): HomeBridgeTopologyUi? {
    if (hostTopology != null && hostTopology.available && hostTopology.nodes.isNotEmpty()) {
        val localPeerId: Long? = localTelemetry?.localPeerId
        val localIpv4: String? = localTelemetry?.localVirtualIpv4?.takeIf(String::isNotBlank)
        val mappedNodes: List<HomeBridgeTopologyNodeUi> =
            hostTopology.nodes.map { node: BridgeTopologyNodeDto ->
                val isSelf: Boolean =
                    node.role == "client" &&
                        (
                            (localPeerId != null && node.peerId == localPeerId) ||
                                (!localDeviceId.isNullOrBlank() && node.deviceId == localDeviceId) ||
                                (localIpv4 != null && node.ipv4 == localIpv4)
                        )
                HomeBridgeTopologyNodeUi(
                    id = node.id,
                    role =
                        when (node.role) {
                            "host" -> HomeBridgeTopologyNodeRole.Host
                            "client" -> HomeBridgeTopologyNodeRole.Client
                            else -> HomeBridgeTopologyNodeRole.Relay
                        },
                    label = node.label.ifBlank { node.hostname.ifBlank { node.id } },
                    ipv4 = node.ipv4,
                    version = node.version,
                    isLocalDevice = isSelf,
                    isPublicServer = node.isPublicServer,
                    isOnline = node.status == "online",
                )
            }
        val mappedEdges: List<HomeBridgeTopologyEdgeUi> =
            hostTopology.edges.map { edge: BridgeTopologyEdgeDto ->
                HomeBridgeTopologyEdgeUi(
                    id = edge.id,
                    source = edge.source,
                    target = edge.target,
                    kind =
                        when (edge.kind) {
                            "p2p_direct" -> HomeBridgeTopologyEdgeKind.P2pDirect
                            "client_mesh" -> HomeBridgeTopologyEdgeKind.ClientMesh
                            "connector_pending" -> HomeBridgeTopologyEdgeKind.ConnectorPending
                            else -> HomeBridgeTopologyEdgeKind.RelayLink
                        },
                    isActivePath = edge.isActivePath,
                    latencyMillis = edge.latencyMs,
                    forwardLatencyMillis = edge.forwardLatencyMs,
                    reverseLatencyMillis = edge.reverseLatencyMs,
                    lossRate = edge.lossRate?.toFloat(),
                    protocols = edge.protocols,
                    rxBytes = edge.rxBytes,
                    txBytes = edge.txBytes,
                    fecActive = edge.fecActive,
                    metricsSource =
                        when (edge.metricsSource) {
                            "host_direct" -> HomeBridgeTopologyEdgeSource.HostDirect
                            "client_report" -> HomeBridgeTopologyEdgeSource.ClientReport
                            "connector" -> HomeBridgeTopologyEdgeSource.Connector
                            else -> HomeBridgeTopologyEdgeSource.PeerCenterOnly
                        },
                )
            }
        return HomeBridgeTopologyUi(
            nodes = mappedNodes,
            edges = mappedEdges,
            hostSynced = true,
        )
    }

    if (localTelemetry == null || !localTelemetry.running || localTelemetry.routeMode == BridgeTunnelRouteMode.Error) {
        return null
    }
    return buildLocalFallbackTopology(localTelemetry)
}

/** 宿主机尚未返回全网拓扑时，先由本机隧道遥测构建基础视图，待服务端回传后无缝切换为全网视角。 */
private fun buildLocalFallbackTopology(telemetry: BridgeTunnelTelemetry): HomeBridgeTopologyUi? {
    val localId: String = telemetry.localPeerId?.let { "peer:$it" } ?: "local:self"
    val hostId: String = telemetry.remotePeerId?.let { "peer:$it" } ?: "remote:host"
    val nodes = mutableListOf<HomeBridgeTopologyNodeUi>()
    val edges = mutableListOf<HomeBridgeTopologyEdgeUi>()

    nodes +=
        HomeBridgeTopologyNodeUi(
            id = localId,
            role = HomeBridgeTopologyNodeRole.Client,
            label = telemetry.localHostname?.takeIf(String::isNotBlank) ?: "本机",
            ipv4 = telemetry.localVirtualIpv4.orEmpty(),
            version = telemetry.localVersion.orEmpty(),
            isLocalDevice = true,
        )
    if (telemetry.remoteHostname != null || telemetry.remoteVirtualIpv4 != null || telemetry.routeMode == BridgeTunnelRouteMode.P2p) {
        nodes +=
            HomeBridgeTopologyNodeUi(
                id = hostId,
                role = HomeBridgeTopologyNodeRole.Host,
                label = telemetry.remoteHostname?.takeIf(String::isNotBlank) ?: "MaiBot",
                ipv4 = telemetry.remoteVirtualIpv4.orEmpty(),
                version = telemetry.remoteVersion.orEmpty(),
            )
    }

    if (telemetry.routeMode == BridgeTunnelRouteMode.P2p && nodes.any { it.id == hostId }) {
        val protos: List<String> =
            telemetry.tunnelProtocol
                .orEmpty()
                .split(",")
                .map(String::trim)
                .filter(String::isNotEmpty)
        edges +=
            HomeBridgeTopologyEdgeUi(
                id = "$localId--$hostId",
                source = localId,
                target = hostId,
                kind = HomeBridgeTopologyEdgeKind.P2pDirect,
                isActivePath = true,
                latencyMillis = telemetry.latencyMs?.toDouble(),
                lossRate = telemetry.lossRate,
                protocols = protos,
                rxBytes = telemetry.rxBytes,
                txBytes = telemetry.txBytes,
                metricsSource = HomeBridgeTopologyEdgeSource.ClientReport,
            )
    }

    telemetry.relayNodes.forEachIndexed { index, relay ->
        val relayId: String = relay.peerId?.let { "peer:$it" } ?: "relay:$index"
        val displayLabel: String = relay.hostname.removePrefix("PublicServer_").ifBlank { relay.hostname }
        nodes +=
            HomeBridgeTopologyNodeUi(
                id = relayId,
                role = HomeBridgeTopologyNodeRole.Relay,
                label = displayLabel,
                ipv4 = relay.ipv4.orEmpty(),
                version = relay.version.orEmpty(),
                isPublicServer = relay.isPublicServer,
            )
        val protos: List<String> =
            relay.tunnelProtocol
                .orEmpty()
                .split(",")
                .map(String::trim)
                .filter(String::isNotEmpty)
        val isNextHop: Boolean =
            telemetry.routeMode == BridgeTunnelRouteMode.Relay &&
                (
                    (telemetry.hostNextHopPeerId != null && relay.peerId == telemetry.hostNextHopPeerId) ||
                        (telemetry.hostNextHopPeerId == null && index == 0)
                )
        edges +=
            HomeBridgeTopologyEdgeUi(
                id = "$localId--$relayId",
                source = localId,
                target = relayId,
                kind = HomeBridgeTopologyEdgeKind.RelayLink,
                isActivePath = isNextHop,
                latencyMillis = relay.latencyMs?.toDouble(),
                lossRate = relay.lossRate,
                protocols = protos,
                rxBytes = relay.rxBytes,
                txBytes = relay.txBytes,
                fecActive = relay.fecActive,
                metricsSource = HomeBridgeTopologyEdgeSource.ClientReport,
            )
    }

    if (nodes.size < 2) {
        return null
    }
    return HomeBridgeTopologyUi(
        nodes = nodes,
        edges = edges,
        hostSynced = false,
    )
}

private fun BridgeNatType.toHomeNatType(): HomeBridgeNatType =
    when (this) {
        BridgeNatType.Unknown -> HomeBridgeNatType.Unknown
        BridgeNatType.OpenInternet -> HomeBridgeNatType.OpenInternet
        BridgeNatType.NoPAT -> HomeBridgeNatType.NoPat
        BridgeNatType.FullCone -> HomeBridgeNatType.FullCone
        BridgeNatType.Restricted -> HomeBridgeNatType.Restricted
        BridgeNatType.PortRestricted -> HomeBridgeNatType.PortRestricted
        BridgeNatType.Symmetric -> HomeBridgeNatType.Symmetric
        BridgeNatType.SymUdpFirewall -> HomeBridgeNatType.SymUdpFirewall
        BridgeNatType.SymmetricEasyInc -> HomeBridgeNatType.SymmetricEasyInc
        BridgeNatType.SymmetricEasyDec -> HomeBridgeNatType.SymmetricEasyDec
    }

private fun BridgeRelayNodeTelemetry.toHomeRelayNodeUi(): HomeBridgeRelayNodeUi =
    HomeBridgeRelayNodeUi(
        hostname = hostname,
        ipv4 = ipv4,
        tunnelProtocol = tunnelProtocol,
        latencyMillis = latencyMs,
        lossRate = lossRate,
        rxBytes = rxBytes,
        txBytes = txBytes,
        cost = cost,
        version = version,
    )
