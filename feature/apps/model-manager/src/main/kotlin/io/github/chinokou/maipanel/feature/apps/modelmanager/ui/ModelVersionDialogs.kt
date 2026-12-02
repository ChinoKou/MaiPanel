package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusDot
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 整合后的配置副本管理弹窗（长按顶栏保存胶囊打开）。
 *
 * 将原本占去主屏顶部的副本切换框与“保存副本”“管理副本”合并进同一弹窗，
 * 页面有未保存草稿时阻止新建或切换，保证与服务端文件状态一致。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VersionHubDialog(
    state: ModelConfigUiState,
    onCreateLabelChange: (String) -> Unit,
    onCreateVersion: () -> Unit,
    onActivateVersion: (String) -> Unit,
    onRenameVersion: (String) -> Unit,
    onDeleteVersion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeLabel: String =
        state.activeVersionLabel.ifBlank {
            stringResource(R.string.config_model_version_active)
        }

    MaiDialogContent(
        title = stringResource(R.string.config_model_versions_title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ConfigTestTags.MODEL_VERSION_MENU),
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = VERSION_HUB_MAX_HEIGHT_DP.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiSurface(
                    kind = MaiSurfaceKind.Screen,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiStatusDot(
                            status = if (state.activeVersionValid) MaiStatus.Success else MaiStatus.Danger,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                        ) {
                            MaiText(
                                text = stringResource(R.string.config_model_version_active),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.ScreenSecondary,
                            )
                            MaiText(
                                text = activeLabel,
                                role = MaiTextRole.Body,
                                tone = MaiTextTone.ScreenContent,
                            )
                            if (!state.activeVersionValid) {
                                MaiText(
                                    text = stringResource(R.string.config_model_version_invalid),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.DangerText,
                                )
                            }
                        }
                    }
                }

                if (state.hasUnsavedChanges) {
                    MaiBanner(
                        title = stringResource(R.string.config_model_version_unsaved_guard),
                        status = MaiStatus.Warning,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiTextField(
                        value = state.versionCreateLabel,
                        onValueChange = onCreateLabelChange,
                        label = stringResource(R.string.config_model_version_create_placeholder),
                        enabled = !state.versionCreating && !state.hasUnsavedChanges,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.versionCreateError?.let { error ->
                        MaiText(text = error, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                    }
                    MaiButton(
                        text = stringResource(R.string.config_model_version_save),
                        onClick = onCreateVersion,
                        icon = MaiIcons.Action.copy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        loading = state.versionCreating,
                        enabled = !state.versionCreating && !state.hasUnsavedChanges,
                    )
                }

                MaiDivider(engraved = false)

                if (state.versions.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.config_model_version_none),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        state.versions.forEachIndexed { index, version ->
                            if (index > 0) {
                                MaiDivider(engraved = false)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                ) {
                                    MaiStatusDot(
                                        status = if (version.valid) MaiStatus.Success else MaiStatus.Danger,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        MaiText(text = version.label, role = MaiTextRole.Body)
                                        MaiText(
                                            text =
                                                stringResource(
                                                    R.string.config_model_version_meta,
                                                    formatVersionTime(version.createdAtEpochSeconds),
                                                    stringResource(
                                                        if (version.valid) {
                                                            R.string.config_model_version_available
                                                        } else {
                                                            R.string.config_model_version_unavailable
                                                        },
                                                    ),
                                                ),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                        if (!version.valid && !version.error.isNullOrBlank()) {
                                            MaiText(
                                                text = version.error,
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.DangerText,
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                ) {
                                    MaiButton(
                                        text = stringResource(R.string.config_model_version_switch_action),
                                        onClick = { onActivateVersion(version.id) },
                                        enabled = version.valid && !state.hasUnsavedChanges,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                    MaiButton(
                                        text = stringResource(R.string.config_model_version_rename),
                                        onClick = { onRenameVersion(version.id) },
                                        style = MaiButtonStyle.Text,
                                        size = MaiButtonSize.Small,
                                    )
                                    MaiButton(
                                        text = stringResource(R.string.config_model_delete),
                                        onClick = { onDeleteVersion(version.id) },
                                        style = MaiButtonStyle.Text,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
        },
    )
}

/** 副本的切换、重命名与删除二次操作弹窗。 */
@Composable
internal fun VersionActionDialog(
    dialog: VersionDialogUiState,
    onLabelChange: (String) -> Unit,
    onToggleArchiveCurrent: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title: String =
        when (dialog.type) {
            VersionDialogType.Create -> stringResource(R.string.config_model_version_save)
            VersionDialogType.Rename -> stringResource(R.string.config_model_version_rename)
            VersionDialogType.Delete -> stringResource(R.string.config_model_version_delete)
            VersionDialogType.Activate -> stringResource(R.string.config_model_version_activate)
        }
    MaiDialogContent(
        title = title,
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                when (dialog.type) {
                    VersionDialogType.Create, VersionDialogType.Rename -> {
                        MaiTextField(
                            value = dialog.label,
                            onValueChange = onLabelChange,
                            label = stringResource(R.string.config_model_version_name),
                        )
                    }

                    VersionDialogType.Delete -> {
                        MaiText(
                            text = stringResource(R.string.config_model_version_delete_confirm),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.DangerText,
                        )
                    }

                    VersionDialogType.Activate -> {
                        MaiText(
                            text = stringResource(R.string.config_model_version_activate_confirm),
                            role = MaiTextRole.Body,
                        )
                        MaiSwitch(
                            checked = dialog.archiveCurrent,
                            onCheckedChange = onToggleArchiveCurrent,
                            label = stringResource(R.string.config_model_version_archive),
                        )
                        if (dialog.archiveCurrent) {
                            MaiTextField(
                                value = dialog.label,
                                onValueChange = onLabelChange,
                                label = stringResource(R.string.config_model_version_archive_label),
                            )
                        }
                    }
                }
                dialog.error?.let { error ->
                    MaiText(text = error, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = title,
                onClick = onSubmit,
                enabled = dialog.submitState !is SubmitState.Submitting,
                loading = dialog.submitState is SubmitState.Submitting,
                style =
                    if (dialog.type == VersionDialogType.Delete) {
                        MaiButtonStyle.Danger
                    } else {
                        MaiButtonStyle.Primary
                    },
            )
        },
    )
}

/** 副本创建时间的显示文字；缺少时间时显示破折号。 */
private fun formatVersionTime(epochSeconds: Double): String {
    if (epochSeconds <= 0.0) {
        return "—"
    }
    return Instant
        .ofEpochSecond(epochSeconds.toLong())
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
}

private const val VERSION_HUB_MAX_HEIGHT_DP: Int = 440
