package io.github.chinokou.maipanel.feature.connection.ui.profiles

import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.connection.ui.model.addressText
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
                address = profile.endpoint.addressText(),
                isCurrent = isCurrent,
                status = if (isCurrent) session.toProfileStatus() else ProfileStatusUi.NotCurrent,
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
