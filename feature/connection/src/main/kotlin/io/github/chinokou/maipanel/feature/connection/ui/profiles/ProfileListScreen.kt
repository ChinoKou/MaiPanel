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
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags

/**
 * 实例列表页（docs/ARCHITECTURE.md §6.1、§11.2 的集合模板）。
 *
 * 每项显示显示名、地址与状态；点击切换实例，尾随按钮进入编辑与删除。删除按不可撤销写入确认。
 *
 * @param state 页面状态。
 * @param onAddProfile 添加实例。
 * @param onEditProfile 编辑实例。
 * @param onSelectProfile 切换实例。
 * @param onRequestDelete 请求删除实例。
 * @param onConfirmDelete 确认删除。
 * @param onDismissDelete 取消删除。
 * @param onDismissFeedback 关闭本机写入失败的提示。
 * @param modifier 修饰符。
 */
@Composable
internal fun ProfileListScreen(
    state: ProfileListUiState,
    onAddProfile: () -> Unit,
    onEditProfile: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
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
                        MaiIcon(imageVector = MaiIcons.Status.warning, contentDescription = null)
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
                                if (item.isCurrent) {
                                    MaiIcon(
                                        imageVector = MaiIcons.Status.success,
                                        contentDescription = stringResource(R.string.connection_profile_list_current),
                                    )
                                }
                                MaiIconButton(
                                    icon = MaiIcons.Action.edit,
                                    contentDescription = stringResource(R.string.connection_action_edit),
                                    onClick = { onEditProfile(item.id) },
                                    modifier = Modifier.testTag(ConnectionTestTags.PROFILE_EDIT_PREFIX + item.id),
                                )
                                MaiIconButton(
                                    icon = MaiIcons.Action.delete,
                                    contentDescription = stringResource(R.string.connection_action_delete),
                                    onClick = { onRequestDelete(item.id) },
                                    modifier = Modifier.testTag(ConnectionTestTags.PROFILE_DELETE_PREFIX + item.id),
                                )
                            }
                        },
                    )
                }
            }
        },
    )
    val pendingDeleteId: String? = state.pendingDeleteId
    if (pendingDeleteId != null) {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Irreversible,
            title = stringResource(R.string.connection_profile_delete_title),
            summary = stringResource(R.string.connection_profile_delete_summary),
            confirmLabel = stringResource(R.string.connection_profile_delete_confirm),
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}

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
            onRequestDelete = {},
            onConfirmDelete = {},
            onDismissDelete = {},
            onDismissFeedback = {},
        )
    }
}
