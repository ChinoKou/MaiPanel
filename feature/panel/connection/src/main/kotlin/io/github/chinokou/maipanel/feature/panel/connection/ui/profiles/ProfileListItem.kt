package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

/** 实例列表与切换器中的一项。 */
internal data class ProfileListItem(
    val id: String,
    val displayName: String,
    val address: String,
    val isCurrent: Boolean,
    val status: ProfileStatusUi,
    val isBridge: Boolean = false,
)

/** 实例的状态标签；非当前实例显示 [NotCurrent]。 */
internal enum class ProfileStatusUi {
    Ready,
    NeedsLogin,
    SetupRequired,
    Unreachable,
    NotMaiBot,
    Incompatible,
    Connecting,
    LocalNetworkPermissionRequired,
    NotCurrent,
}
