package io.github.chinokou.maipanel.feature.connection.ui.switcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileStatusUi

/**
 * 实例切换面板（docs/ARCHITECTURE.md §10.2）。
 *
 * 面板由 `MaiOverlays.bottomSheet()` 的浮层条目承载，点击条目切换实例并关闭面板；列表底部提供添加实例与
 * 访问令牌管理的入口。
 *
 * @param state 面板状态。
 * @param onSelectProfile 切换实例。
 * @param onAddProfile 添加实例。
 * @param onManageToken 打开访问令牌管理。
 * @param modifier 修饰符。
 */
@Composable
internal fun ProfileSwitcherScreen(
    state: ProfileSwitcherUiState,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit,
    onManageToken: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiText(
            text = stringResource(R.string.connection_switcher_title),
            role = MaiTextRole.Subtitle,
            modifier = Modifier.padding(vertical = MaiSpacing.field),
        )
        state.items.forEach { item: ProfileListItem ->
            MaiListRow(
                title = item.displayName,
                subtitle = item.address,
                onClick = { onSelectProfile(item.id) },
                trailing = {
                    MaiText(
                        text = stringResource(item.status.textResource()),
                        role = MaiTextRole.Caption,
                        tone = if (item.isCurrent) MaiTextTone.Content else MaiTextTone.Secondary,
                    )
                },
                modifier = Modifier.testTag(ConnectionTestTags.SWITCHER_ITEM_PREFIX + item.id),
            )
        }
        MaiButton(
            text = stringResource(R.string.connection_action_add_profile),
            onClick = onAddProfile,
            style = MaiButtonStyle.Text,
        )
        if (state.canManageToken) {
            MaiButton(
                text = stringResource(R.string.connection_action_manage_token),
                onClick = onManageToken,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(ConnectionTestTags.SWITCHER_MANAGE_TOKEN),
            )
        }
    }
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

@MaiPreviews
@Composable
private fun ProfileSwitcherScreenPreview() {
    MaiPreviewSurface {
        ProfileSwitcherScreen(
            state =
                ProfileSwitcherUiState(
                    items =
                        listOf(
                            ProfileListItem(
                                id = "profile-1",
                                displayName = "家里的 MaiBot",
                                address = "http://192.168.1.2:8001",
                                isCurrent = true,
                                status = ProfileStatusUi.Ready,
                            ),
                            ProfileListItem(
                                id = "profile-2",
                                displayName = "办公室的 MaiBot",
                                address = "https://maibot.example.com",
                                isCurrent = false,
                                status = ProfileStatusUi.NeedsLogin,
                            ),
                        ),
                    canManageToken = true,
                ),
            onSelectProfile = {},
            onAddProfile = {},
            onManageToken = {},
        )
    }
}
