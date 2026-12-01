package io.github.chinokou.maipanel.feature.panel.connection.ui.switcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.panel.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.panel.connection.ui.profiles.ProfileStatusUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.profiles.isConnected
import io.github.chinokou.maipanel.feature.panel.connection.ui.profiles.textResource

/**
 * 实例切换面板（docs/ARCHITECTURE.md §10.2）。
 *
 * 带状态 LED 与接入类型徽标的紧凑卡片列表，点击条目切换实例并关闭面板。
 */
@Composable
internal fun ProfileSwitcherScreen(
    state: ProfileSwitcherUiState,
    onSelectProfile: (String) -> Unit,
    onManageProfiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiText(
            text = stringResource(R.string.connection_switcher_title),
            role = MaiTextRole.Subtitle,
            modifier = Modifier.padding(vertical = MaiSpacing.inline),
        )
        state.items.forEach { item: ProfileListItem ->
            MaiCard(
                accentColor =
                    if (item.isConnected) {
                        MaiColor.success
                    } else if (item.isCurrent) {
                        MaiColor.accent
                    } else {
                        null
                    },
                contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 12.dp),
                onClick = { onSelectProfile(item.id) },
                modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.SWITCHER_ITEM_PREFIX + item.id),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiStatusLed(
                        active = item.isConnected || item.isCurrent,
                        activeColor = if (item.isConnected) MaiColor.success else MaiColor.accent,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MaiText(
                            text = item.displayName,
                            role = MaiTextRole.Subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.isBridge) {
                            MaiTag(
                                text = stringResource(R.string.connection_badge_bridge),
                                tone = MaiTagTone.Status(MaiStatus.Info),
                            )
                        } else {
                            MaiText(
                                text = item.address,
                                role = MaiTextRole.Code,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    MaiText(
                        text = stringResource(item.status.textResource()),
                        role = MaiTextRole.Caption,
                        tone = if (item.isConnected) MaiTextTone.SuccessText else MaiTextTone.Secondary,
                    )
                }
            }
        }
        MaiButton(
            text = stringResource(R.string.connection_action_manage_profiles),
            onClick = onManageProfiles,
            style = MaiButtonStyle.Text,
            modifier = Modifier.testTag(ConnectionTestTags.SWITCHER_MANAGE_PROFILES),
        )
    }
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
                                displayName = "远程 MaiBot",
                                address = "tcp://public.easytier.cn:11010",
                                isCurrent = false,
                                status = ProfileStatusUi.NotCurrent,
                                isBridge = true,
                            ),
                        ),
                ),
            onSelectProfile = {},
            onManageProfiles = {},
        )
    }
}
