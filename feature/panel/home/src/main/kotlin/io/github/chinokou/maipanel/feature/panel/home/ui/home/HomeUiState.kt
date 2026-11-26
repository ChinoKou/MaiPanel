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
 * @param pulse 实例链路的实时心跳。
 * @param runtime 共享运行信息；顶部版本与运行卡使用同一份。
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
