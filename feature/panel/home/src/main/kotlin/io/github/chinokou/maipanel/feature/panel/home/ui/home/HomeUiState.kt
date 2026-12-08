package io.github.chinokou.maipanel.feature.panel.home.ui.home

import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulse

/**
 * 首页的状态。
 *
 * @param moduleOrder 抽屉卡中可见的应用顺序；页面按当前列数截取。
 * @param cards 已添加的小组件，按保存顺序。
 * @param instanceName 当前实例的显示名。
 * @param connection 连接状态文本的取值。
 * @param bridgeTunnel 远程隧道桥模式下的 EasyTier 实时遥测；直连实例为 null。
 * @param pulse 实例链路的实时心跳。
 * @param runtime 共享运行信息；首页顶部统一实例总览卡直接呈现。
 * @param compatibility 会话给出的兼容结论；没有可用会话时为未知。
 * @param hasNoticeBadge 是否有未读的更新提示或本地收件箱告警。
 * @param unreadInboxCount 本地通知收件箱未读条目数。
 * @param refreshing 是否正在下拉刷新。
 * @param refreshToken 下拉刷新的计数；每次下拉加一，卡片据此重新取数。
 */
internal data class HomeUiState(
    val moduleOrder: List<ModuleDescriptor> = emptyList(),
    val cards: List<HomeCard> = emptyList(),
    val instanceName: String = "",
    val connection: HomeConnection = HomeConnection.Connecting,
    val bridgeTunnel: HomeBridgeTunnelUi? = null,
    val pulse: InstancePulse = InstancePulse(),
    val realtimeStatus: HomeRealtimeStatus = HomeRealtimeStatus.Idle,
    val realtimeReconnectAttempt: Int = 0,
    val realtimeLastInboundEpochMillis: Long? = null,
    val runtime: ContentState<HomeRuntime> = ContentState.Loading,
    val compatibility: HomeCompatibility = HomeCompatibility.Unknown,
    val hasNoticeBadge: Boolean = false,
    val unreadInboxCount: Int = 0,
    val layoutReady: Boolean = false,
    val updateNoticeReady: Boolean = false,
    val updateNoticeFailed: Boolean = false,
    val refreshing: Boolean = false,
    val refreshToken: Int = 0,
)

/** 首页展示的兼容结论；与契约类型分开，界面状态只保留结论。 */
internal enum class HomeCompatibility {
    /** 版本已验证。 */
    Supported,

    /** 版本未经验证。 */
    Unverified,

    /** 没有可用结论。 */
    Unknown,
}

/** 实例卡的连接状态；首页只在会话就绪时显示，连接中来自切换实例的短暂时段。 */
internal enum class HomeConnection {
    /** 会话就绪。 */
    Connected,

    /** 正在连接或尚未就绪。 */
    Connecting,
}

/** 首页展示的 WebSocket 实时通道状态；与底层网络类型隔离。 */
internal enum class HomeRealtimeStatus {
    /** 未启动或空闲。 */
    Idle,

    /** 正在握手或建连。 */
    Connecting,

    /** 已连接并持续收发。 */
    Connected,

    /** 已断开，等待退避重连。 */
    Reconnecting,

    /** 应用退后台非保活暂停，保留订阅待恢复。 */
    Paused,

    /** 鉴权拒绝（401 / WS 4001），等待重新登录。 */
    Unauthorized,
}

/** 首页展示的 EasyTier 远程隧道路由状态。 */
internal enum class HomeBridgeRouteMode {
    /** 正在建立隧道连接。 */
    Connecting,

    /** P2P 直连。 */
    P2p,

    /** 节点中转。 */
    Relay,

    /** 隧道实例未运行或出错。 */
    Error,
}

/** 首页展示的 NAT 类型（纯界面枚举，与底层网络模块隔离）。 */
internal enum class HomeBridgeNatType {
    Unknown,
    OpenInternet,
    NoPat,
    FullCone,
    Restricted,
    PortRestricted,
    Symmetric,
    SymUdpFirewall,
    SymmetricEasyInc,
    SymmetricEasyDec,
}

/** 首页网络拓扑详情弹窗展示的单个中转或公共节点遥测。 */
internal data class HomeBridgeRelayNodeUi(
    val hostname: String,
    val ipv4: String? = null,
    val tunnelProtocol: String? = null,
    val latencyMillis: Long? = null,
    val lossRate: Float? = null,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val cost: Int = 1,
    val version: String? = null,
)

/** 首页网络拓扑节点的角色分类。 */
internal enum class HomeBridgeTopologyNodeRole {
    Host,
    Relay,
    Client,
}

/** 首页网络拓扑直连边的分类。 */
internal enum class HomeBridgeTopologyEdgeKind {
    P2pDirect,
    RelayLink,
    ClientMesh,
    ConnectorPending,
}

/** 首页网络拓扑边指标的采集来源。 */
internal enum class HomeBridgeTopologyEdgeSource {
    HostDirect,
    ClientReport,
    PeerCenterOnly,
    Connector,
}

/** 首页弹窗网络拓扑图中的单个节点模型。 */
internal data class HomeBridgeTopologyNodeUi(
    val id: String,
    val role: HomeBridgeTopologyNodeRole,
    val label: String,
    val ipv4: String = "",
    val version: String = "",
    val isLocalDevice: Boolean = false,
    val isPublicServer: Boolean = false,
    val isOnline: Boolean = true,
)

/** 首页弹窗网络拓扑图中的单条直连边模型。 */
internal data class HomeBridgeTopologyEdgeUi(
    val id: String,
    val source: String,
    val target: String,
    val kind: HomeBridgeTopologyEdgeKind,
    val isActivePath: Boolean,
    val latencyMillis: Double? = null,
    val forwardLatencyMillis: Double? = null,
    val reverseLatencyMillis: Double? = null,
    val lossRate: Float? = null,
    val protocols: List<String> = emptyList(),
    val rxBytes: Long? = null,
    val txBytes: Long? = null,
    val fecActive: Boolean = false,
    val metricsSource: HomeBridgeTopologyEdgeSource = HomeBridgeTopologyEdgeSource.PeerCenterOnly,
)

/** 首页弹窗展示的完整或本地兜底网络拓扑快照。 */
internal data class HomeBridgeTopologyUi(
    val nodes: List<HomeBridgeTopologyNodeUi> = emptyList(),
    val edges: List<HomeBridgeTopologyEdgeUi> = emptyList(),
    val hostSynced: Boolean = false,
)

/** 首页顶栏胶囊与详情弹窗使用的 EasyTier 远程隧道完整遥测；直连实例为 null。 */
internal data class HomeBridgeTunnelUi(
    val routeMode: HomeBridgeRouteMode,
    val latencyMillis: Long? = null,
    val relayHops: Int? = null,
    val tunnelProtocol: String? = null,
    val lossRate: Float? = null,
    val localVirtualIpv4: String? = null,
    val localHostname: String? = null,
    val localVersion: String? = null,
    val localUdpNatType: HomeBridgeNatType = HomeBridgeNatType.Unknown,
    val localTcpNatType: HomeBridgeNatType = HomeBridgeNatType.Unknown,
    val remoteVirtualIpv4: String? = null,
    val remoteHostname: String? = null,
    val remoteVersion: String? = null,
    val remoteUdpNatType: HomeBridgeNatType = HomeBridgeNatType.Unknown,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val relayNodes: List<HomeBridgeRelayNodeUi> = emptyList(),
    val topology: HomeBridgeTopologyUi? = null,
    val errorMessage: String? = null,
)
