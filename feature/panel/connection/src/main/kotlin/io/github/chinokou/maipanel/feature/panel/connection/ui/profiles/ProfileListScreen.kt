package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags

/**
 * 实例管理页（docs/ARCHITECTURE.md §6.1、§11.2）。
 *
 * 仅管理已有实例档案：每个实例采用单行紧凑卡片布局，左侧展示图标与状态色带，中间展示实例名称、
 * 状态标签与等宽地址，右侧紧贴「切换」与「编辑」按钮；整卡不响应点击，防止误切换；删除集中在编辑页底部完成。
 */
@Composable
internal fun ProfileListScreen(
    state: ProfileListUiState,
    onEditProfile: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.connection_profile_list_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        if (state.items.isEmpty() && !state.localWriteFailed) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(MaiSpacing.page),
                contentAlignment = Alignment.Center,
            ) {
                MaiEmptyState(
                    title = stringResource(R.string.connection_profile_list_empty_title),
                    description = stringResource(R.string.connection_profile_list_empty_body),
                    icon = MaiIcons.Domain.connection,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                if (state.localWriteFailed) {
                    item(key = "local-write-failed") {
                        MaiBanner(
                            title = stringResource(R.string.connection_editor_local_write_failed),
                            status = MaiStatus.Danger,
                            actionLabel = stringResource(R.string.connection_action_retry),
                            onAction = onDismissFeedback,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                if (state.items.isEmpty()) {
                    item(key = "empty") {
                        MaiEmptyState(
                            title = stringResource(R.string.connection_profile_list_empty_title),
                            description = stringResource(R.string.connection_profile_list_empty_body),
                            icon = MaiIcons.Domain.connection,
                        )
                    }
                } else {
                    items(
                        items = state.items,
                        key = { item -> item.id },
                    ) { item ->
                        ProfileItemCard(
                            item = item,
                            onSelect = { onSelectProfile(item.id) },
                            onEdit = { onEditProfile(item.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileItemCard(
    item: ProfileListItem,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
) {
    val accentColor: Color? = profileAccentColor(item)
    val badgeTone: MaiIconBadgeTone =
        if (accentColor != null) MaiIconBadgeTone.Custom(accentColor) else MaiIconBadgeTone.Neutral
    val currentDesc: String = stringResource(R.string.connection_profile_list_current)

    MaiCard(
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiIconBadge(
                icon = MaiIcons.Domain.server,
                size = MaiIconBadgeSize.Medium,
                tone = badgeTone,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiText(
                        text = item.displayName,
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isCurrent) {
                        MaiTag(
                            text = stringResource(item.status.textResource()),
                            tone = profileTagTone(item),
                            leading =
                                if (item.isConnected) {
                                    {
                                        MaiStatusLed(
                                            active = true,
                                            activeColor = MaiColor.success,
                                            modifier = Modifier.semantics { contentDescription = currentDesc },
                                        )
                                    }
                                } else {
                                    null
                                },
                            modifier = Modifier.testTag(ConnectionTestTags.PROFILE_STATUS_PREFIX + item.id),
                        )
                    }
                }
                MaiText(
                    text = item.address,
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (!item.isCurrent) {
                    MaiButton(
                        text = stringResource(R.string.connection_profile_action_switch_short),
                        onClick = onSelect,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                    )
                }
                MaiCompactActionButton(
                    icon = MaiIcons.Action.edit,
                    contentDescription = stringResource(R.string.connection_action_edit),
                    onClick = onEdit,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.testTag(ConnectionTestTags.PROFILE_EDIT_PREFIX + item.id),
                )
            }
        }
    }
}

@Composable
private fun profileAccentColor(item: ProfileListItem): Color? =
    when {
        item.isConnected -> {
            MaiColor.success
        }

        !item.isCurrent -> {
            null
        }

        else -> {
            when (item.status) {
                ProfileStatusUi.Ready -> MaiColor.success

                ProfileStatusUi.Connecting -> MaiColor.accent

                ProfileStatusUi.NeedsLogin,
                ProfileStatusUi.SetupRequired,
                ProfileStatusUi.LocalNetworkPermissionRequired,
                -> MaiColor.warning

                ProfileStatusUi.Unreachable,
                ProfileStatusUi.NotMaiBot,
                ProfileStatusUi.Incompatible,
                -> MaiColor.danger

                ProfileStatusUi.NotCurrent -> null
            }
        }
    }

private fun profileTagTone(item: ProfileListItem): MaiTagTone =
    when {
        item.isConnected -> {
            MaiTagTone.Status(MaiStatus.Success)
        }

        !item.isCurrent -> {
            MaiTagTone.Neutral
        }

        else -> {
            when (item.status) {
                ProfileStatusUi.Ready -> MaiTagTone.Status(MaiStatus.Success)

                ProfileStatusUi.Connecting -> MaiTagTone.Status(MaiStatus.Info)

                ProfileStatusUi.NeedsLogin,
                ProfileStatusUi.SetupRequired,
                ProfileStatusUi.LocalNetworkPermissionRequired,
                -> MaiTagTone.Status(MaiStatus.Warning)

                ProfileStatusUi.Unreachable,
                ProfileStatusUi.NotMaiBot,
                ProfileStatusUi.Incompatible,
                -> MaiTagTone.Status(MaiStatus.Danger)

                ProfileStatusUi.NotCurrent -> MaiTagTone.Neutral
            }
        }
    }

/** 已连接：实例是当前实例且会话为 `Ready`。 */
internal val ProfileListItem.isConnected: Boolean
    get() = isCurrent && status == ProfileStatusUi.Ready

@MaiPreviews
@Composable
private fun ProfileListScreenPreview() {
    MaiPreviewSurface {
        ProfileListScreen(
            state =
                ProfileListUiState(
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
                                status = ProfileStatusUi.NotCurrent,
                            ),
                        ),
                ),
            onBack = {},
            onEditProfile = {},
            onSelectProfile = {},
            onDismissFeedback = {},
        )
    }
}
