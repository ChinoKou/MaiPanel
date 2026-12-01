package io.github.chinokou.maipanel.feature.panel.connection.ui.history

/** 历史连接中的一个已保存实例（docs/ARCHITECTURE.md §10.1）。 */
internal data class ConnectionHistoryItemUi(
    val id: String,
    val displayName: String,
    val address: String,
    val autoLogin: Boolean,
    val current: Boolean,
    val isBridge: Boolean = false,
)

/** 历史连接面板的状态。 */
internal data class ConnectionHistoryUiState(
    val items: List<ConnectionHistoryItemUi> = emptyList(),
)
