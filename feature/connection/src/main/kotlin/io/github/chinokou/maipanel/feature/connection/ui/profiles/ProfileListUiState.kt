package io.github.chinokou.maipanel.feature.connection.ui.profiles

/**
 * 实例列表页的状态。
 *
 * [pendingDeleteId] 是等待确认删除的实例；[localWriteFailed] 表示本机数据写入失败，页面显示提示并保留列表。
 */
internal data class ProfileListUiState(
    val items: List<ProfileListItem> = emptyList(),
    val pendingDeleteId: String? = null,
    val localWriteFailed: Boolean = false,
)
