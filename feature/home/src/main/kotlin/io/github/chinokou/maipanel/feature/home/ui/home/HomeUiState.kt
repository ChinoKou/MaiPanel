package io.github.chinokou.maipanel.feature.home.ui.home

import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard

/**
 * 首页的状态。
 *
 * @param moduleOrder 抽屉卡中可见的应用顺序；页面按当前列数截取。
 * @param cards 可见小组件，按保存顺序。
 * @param instanceName 当前实例的显示名。
 * @param connection 连接状态文本的取值。
 * @param hasNoticeBadge 是否有未读的更新提示。
 */
internal data class HomeUiState(
    val moduleOrder: List<ModuleDescriptor> = emptyList(),
    val cards: List<HomeCard> = emptyList(),
    val instanceName: String = "",
    val connection: HomeConnection = HomeConnection.Connecting,
    val hasNoticeBadge: Boolean = false,
    val layoutReady: Boolean = false,
    val updateNoticeReady: Boolean = false,
    val updateNoticeFailed: Boolean = false,
)

/** 实例卡的连接状态；首页只在会话就绪时显示，连接中来自切换实例的短暂时段。 */
internal enum class HomeConnection {
    /** 会话就绪。 */
    Connected,

    /** 正在连接或尚未就绪。 */
    Connecting,
}
