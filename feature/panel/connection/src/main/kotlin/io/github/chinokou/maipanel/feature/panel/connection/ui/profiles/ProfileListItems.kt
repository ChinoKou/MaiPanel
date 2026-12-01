package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.addressText
import java.text.Collator

/** 档案列表到列表项的映射：按显示名本地化排序，当前实例带会话状态标签（docs/ARCHITECTURE.md §6.1）。 */
internal fun List<BackendProfile>.toProfileItems(
    currentId: ProfileId?,
    session: SessionState,
): List<ProfileListItem> {
    val collator: Collator = Collator.getInstance()
    return sortedWith { left, right -> collator.compare(left.displayName, right.displayName) }
        .map { profile ->
            val isCurrent: Boolean = profile.id == currentId
            ProfileListItem(
                id = profile.id.value,
                displayName = profile.displayName,
                address =
                    if (profile.isBridge) {
                        profile.bridgeConfig?.peers?.joinToString(" · ") ?: profile.displayAddress()
                    } else {
                        profile.endpoint.addressText()
                    },
                isCurrent = isCurrent,
                status = if (isCurrent) session.toProfileStatus() else ProfileStatusUi.NotCurrent,
                isBridge = profile.isBridge,
            )
        }
}

/** 会话状态到状态标签的映射。 */
internal fun SessionState.toProfileStatus(): ProfileStatusUi =
    when (this) {
        SessionState.NoProfile -> ProfileStatusUi.NotCurrent
        SessionState.Connecting -> ProfileStatusUi.Connecting
        SessionState.LocalNetworkPermissionRequired -> ProfileStatusUi.LocalNetworkPermissionRequired
        is SessionState.Unreachable -> ProfileStatusUi.Unreachable
        SessionState.NotMaiBot -> ProfileStatusUi.NotMaiBot
        is SessionState.Incompatible -> ProfileStatusUi.Incompatible
        is SessionState.NeedsLogin -> ProfileStatusUi.NeedsLogin
        is SessionState.SetupRequired -> ProfileStatusUi.SetupRequired
        is SessionState.Ready -> ProfileStatusUi.Ready
    }

/** 状态标签的文案资源。 */
internal fun ProfileStatusUi.textResource(): Int =
    when (this) {
        ProfileStatusUi.Ready -> R.string.connection_profile_status_ready
        ProfileStatusUi.NeedsLogin -> R.string.connection_profile_status_needs_login
        ProfileStatusUi.SetupRequired -> R.string.connection_profile_status_setup_required
        ProfileStatusUi.Unreachable -> R.string.connection_profile_status_unreachable
        ProfileStatusUi.NotMaiBot -> R.string.connection_profile_status_not_maibot
        ProfileStatusUi.Incompatible -> R.string.connection_profile_status_incompatible
        ProfileStatusUi.Connecting -> R.string.connection_profile_status_connecting
        ProfileStatusUi.LocalNetworkPermissionRequired -> R.string.connection_profile_status_local_network
        ProfileStatusUi.NotCurrent -> R.string.connection_profile_status_not_current
    }
