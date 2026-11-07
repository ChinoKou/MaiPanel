package io.github.chinokou.maipanel.feature.connection.ui.switcher

import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem

/**
 * 实例切换面板的状态（docs/ARCHITECTURE.md §10.2）。
 *
 * [canManageToken] 为 true 时显示访问令牌管理入口：该操作要求存在已鉴权的会话。
 */
internal data class ProfileSwitcherUiState(
    val items: List<ProfileListItem> = emptyList(),
    val canManageToken: Boolean = false,
    val loaded: Boolean = false,
)
