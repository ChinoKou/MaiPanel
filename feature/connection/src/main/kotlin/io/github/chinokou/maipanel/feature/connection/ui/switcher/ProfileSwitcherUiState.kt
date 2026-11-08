package io.github.chinokou.maipanel.feature.connection.ui.switcher

import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem

/**
 * 实例切换面板的状态（docs/ARCHITECTURE.md §10.2）。
 *
 * 面板提供"添加实例"与"管理实例"两个入口，关闭面板后分别进入实例编辑页与实例列表；服务器维护在实例
 * 编辑页完成，面板不再提供独立的令牌管理入口。
 */
internal data class ProfileSwitcherUiState(
    val items: List<ProfileListItem> = emptyList(),
    val loaded: Boolean = false,
)
