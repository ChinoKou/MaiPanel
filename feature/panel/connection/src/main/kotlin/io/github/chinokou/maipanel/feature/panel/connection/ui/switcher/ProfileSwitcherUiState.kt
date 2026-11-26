package io.github.chinokou.maipanel.feature.panel.connection.ui.switcher

import io.github.chinokou.maipanel.feature.panel.connection.ui.profiles.ProfileListItem

/**
 * 实例切换面板的状态（docs/ARCHITECTURE.md §10.2）。
 *
 * 面板提供"管理实例"入口，关闭面板后进入实例列表；新增连接在登录页完成，服务器维护在实例编辑页完成。
 */
internal data class ProfileSwitcherUiState(
    val items: List<ProfileListItem> = emptyList(),
    val loaded: Boolean = false,
)
