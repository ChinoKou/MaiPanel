package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

/**
 * 实例列表页的状态。
 *
 * [localWriteFailed] 表示本机数据写入失败，页面显示提示并保留列表。删除实例集中在编辑页，列表只提供
 * 编辑入口（docs/ARCHITECTURE.md §6.1）。
 */
internal data class ProfileListUiState(
    val items: List<ProfileListItem> = emptyList(),
    val localWriteFailed: Boolean = false,
    val canLogout: Boolean = false,
)
