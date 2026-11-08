package io.github.chinokou.maipanel.feature.connection.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags

/**
 * 实例列表页（docs/ARCHITECTURE.md §6.1、§11.2 的集合模板）。
 *
 * 每项显示显示名、地址与状态；点击其他实例切换连接，已经连接成功的当前实例点击后保持页面。尾部按钮进入
 * 编辑页，删除在编辑页底部完成。已连接高亮要求实例是当前实例且状态为 `Ready`，连接中、需要认证、配置
 * 待完成与网络失败各用自己的状态标签表达。
 *
 * @param state 页面状态。
 * @param onAddProfile 添加实例。
 * @param onEditProfile 编辑实例。
 * @param onSelectProfile 切换实例。
 * @param onDismissFeedback 关闭本机写入失败的提示。
 * @param modifier 修饰符。
 */
@Composable
internal fun ProfileListScreen(
    state: ProfileListUiState,
    onAddProfile: () -> Unit,
    onEditProfile: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCollectionTemplate(
        title = stringResource(R.string.connection_profile_list_title),
        modifier = modifier,
        primaryAction = {
            MaiButton(
                text = stringResource(R.string.connection_action_add_profile),
                onClick = onAddProfile,
                modifier = Modifier.testTag(ConnectionTestTags.PROFILE_ADD),
            )
        },
        items = {
            if (state.localWriteFailed) {
                item(key = "local-write-failed") {
                    Row(
                        modifier =
                            Modifier
                                .padding(horizontal = MaiSpacing.page)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiIcon(ref = MaiIcons.Status.warning, contentDescription = null)
                        MaiText(
                            text = stringResource(R.string.connection_editor_local_write_failed),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Danger,
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_action_retry),
                            onClick = onDismissFeedback,
                            style = MaiButtonStyle.Text,
                        )
                    }
                }
            }
            if (state.items.isEmpty()) {
                item(key = "empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.connection_profile_list_empty_title),
                        description = stringResource(R.string.connection_profile_list_empty_body),
                        actionLabel = stringResource(R.string.connection_action_add_profile),
                        onAction = onAddProfile,
                    )
                }
            } else {
                items(count = state.items.size, key = { index -> state.items[index].id }) { index ->
                    val item: ProfileListItem = state.items[index]
                    MaiListRow(
                        title = item.displayName,
                        subtitle = item.address,
                        onClick = { onSelectProfile(item.id) },
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                if (item.isConnected) {
                                    MaiIcon(
                                        ref = MaiIcons.Status.success,
                                        contentDescription = stringResource(R.string.connection_profile_list_current),
                                    )
                                }
                                MaiText(
                                    text = stringResource(item.status.textResource()),
                                    role = MaiTextRole.Caption,
                                    tone = if (item.isConnected) MaiTextTone.Content else MaiTextTone.Secondary,
                                    modifier =
                                        Modifier.testTag(
                                            ConnectionTestTags.PROFILE_STATUS_PREFIX + item.id,
                                        ),
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.edit,
                                    contentDescription = stringResource(R.string.connection_action_edit),
                                    onClick = { onEditProfile(item.id) },
                                    modifier = Modifier.testTag(ConnectionTestTags.PROFILE_EDIT_PREFIX + item.id),
                                )
                            }
                        },
                    )
                }
            }
        },
    )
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
                                status = ProfileStatusUi.NeedsLogin,
                            ),
                        ),
                ),
            onAddProfile = {},
            onEditProfile = {},
            onSelectProfile = {},
            onDismissFeedback = {},
        )
    }
}
