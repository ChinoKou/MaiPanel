package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.media.MaiAvatarImage
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.feature.apps.chat.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatOverlaysHost(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
) {
    // 1. 文本文件附件预览弹窗
    state.filePreviewDialog?.let { preview ->
        MaiDialogContent(
            title = preview.fileName,
            onDismiss = callbacks.onDismissFileTextPreview,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        preview.loading -> {
                            MaiText(text = stringResource(R.string.chat_loading_file_preview), tone = MaiTextTone.Secondary)
                        }

                        preview.errorMessage != null -> {
                            MaiText(text = preview.errorMessage, tone = MaiTextTone.DangerText)
                        }

                        else -> {
                            MaiText(text = preview.text.orEmpty(), role = MaiTextRole.Code)
                        }
                    }
                }
            },
            buttons = {
                if (!preview.text.isNullOrBlank()) {
                    MaiButton(
                        text = stringResource(R.string.chat_action_copy),
                        onClick = { callbacks.onCopyText(preview.fileName, preview.text) },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                    Spacer(modifier = Modifier.size(MaiSpacing.inline))
                }
                MaiButton(
                    text = stringResource(R.string.chat_action_close),
                    onClick = callbacks.onDismissFileTextPreview,
                    size = MaiButtonSize.Small,
                )
            },
        )
    }

    // 2. 主人身份与头像面板
    if (state.ownerIdentitySheet.visible) {
        val sheet = state.ownerIdentitySheet
        MaiDialogContent(
            title = stringResource(R.string.chat_owner_sheet_title),
            onDismiss = callbacks.onDismissOwnerIdentitySheet,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        MaiAvatarImage(
                            source = state.ownerAvatarSource,
                            fallbackLabel = state.ownerUserName,
                            size = 52.dp,
                        )
                        MaiButton(
                            text =
                                stringResource(
                                    if (sheet.uploadingAvatar) R.string.chat_uploading else R.string.chat_owner_upload_avatar,
                                ),
                            onClick = callbacks.onPickAndUploadAvatar,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            enabled = !sheet.uploadingAvatar,
                        )
                    }
                    MaiTextField(
                        value = sheet.nicknameDraft,
                        onValueChange = callbacks.onNicknameDraftChange,
                        label = stringResource(R.string.chat_owner_nickname_label),
                        placeholder = stringResource(R.string.chat_owner_nickname_hint),
                    )
                    MaiDivider()
                    MaiSettingSwitch(
                        title = stringResource(R.string.chat_setting_hide_preview_title),
                        subtitle = stringResource(R.string.chat_setting_hide_preview_desc),
                        checked = state.config.hideNotificationPreview,
                        onCheckedChange = callbacks.onUpdateHideNotificationPreview,
                    )
                    MaiSettingSwitch(
                        title = stringResource(R.string.chat_setting_avatar_fetch_title),
                        subtitle = stringResource(R.string.chat_setting_avatar_fetch_desc),
                        checked = state.config.avatarFetchEnabled,
                        onCheckedChange = callbacks.onUpdateAvatarFetchEnabled,
                    )
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.chat_action_cancel),
                    onClick = callbacks.onDismissOwnerIdentitySheet,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.chat_action_save),
                    onClick = callbacks.onSaveOwnerNickname,
                    size = MaiButtonSize.Small,
                    enabled = !sheet.savingNickname && sheet.nicknameDraft.isNotBlank(),
                )
            },
        )
    }

    // 3. 本地用户表情管理面板
    if (state.userEmojiSheet.visible) {
        val sheet = state.userEmojiSheet
        MaiDialogContent(
            title = stringResource(R.string.chat_emoji_sheet_title),
            onDismiss = callbacks.onDismissUserEmojiSheet,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaiButton(
                            text =
                                stringResource(
                                    if (sheet.uploading) R.string.chat_uploading else R.string.chat_emoji_upload,
                                ),
                            onClick = callbacks.onPickAndUploadUserEmoji,
                            size = MaiButtonSize.Small,
                            enabled = !sheet.uploading,
                            icon = MaiIcons.Action.add,
                        )
                        MaiButton(
                            text = stringResource(R.string.chat_emoji_send_local),
                            onClick = callbacks.onSendPickedEmojiFile,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                        )
                    }
                    if (!sheet.errorMessage.isNullOrBlank()) {
                        MaiText(text = sheet.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                    }
                    if (sheet.loading) {
                        MaiText(text = stringResource(R.string.chat_emoji_loading), tone = MaiTextTone.Secondary)
                    } else if (sheet.items.isEmpty()) {
                        MaiText(text = stringResource(R.string.chat_emoji_empty), tone = MaiTextTone.Secondary)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            sheet.items.forEach { emoji ->
                                Box(
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(MaiShape.field)
                                            .background(MaiColor.surfaceSunken)
                                            .border(1.dp, MaiColor.border, MaiShape.field),
                                ) {
                                    MaiMediaThumbnail(
                                        source = callbacks.emojiMediaSource(emoji.id),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(4.dp),
                                    )
                                    Box(
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .size(22.dp)
                                                .clip(MaiShape.pill)
                                                .background(MaiColor.surface)
                                                .clickable(role = Role.Button) { callbacks.onDeleteUserEmoji(emoji) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MaiIcon(
                                            ref = MaiIcons.Navigation.close,
                                            contentDescription = stringResource(R.string.chat_action_delete),
                                            tint = MaiColor.danger,
                                            modifier = Modifier.size(12.dp),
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
                    text = stringResource(R.string.chat_action_close),
                    onClick = callbacks.onDismissUserEmojiSheet,
                    size = MaiButtonSize.Small,
                )
            },
        )
    }

    // 4. 新建虚拟身份模拟群聊向导面板
    if (state.virtualCreator.visible) {
        val creator = state.virtualCreator
        MaiDialogContent(
            title = stringResource(R.string.chat_virtual_creator_title),
            onDismiss = callbacks.onDismissVirtualCreator,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    if (!creator.errorMessage.isNullOrBlank()) {
                        MaiText(text = creator.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                    }
                    if (creator.loadingPlatforms) {
                        MaiText(text = stringResource(R.string.chat_virtual_loading_platforms), tone = MaiTextTone.Secondary)
                    } else if (creator.platforms.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            creator.platforms.forEach { plat ->
                                val selected: Boolean = plat.platform == creator.selectedPlatform
                                MaiTag(
                                    text = "${plat.platform} (${plat.count})",
                                    tone = if (selected) MaiTagTone.Accent else MaiTagTone.Neutral,
                                    modifier = Modifier.clickable(role = Role.Button) { callbacks.onSelectVirtualPlatform(plat.platform) },
                                )
                            }
                        }
                    }
                    MaiTextField(
                        value = creator.searchQuery,
                        onValueChange = callbacks.onVirtualPersonSearchChange,
                        label = stringResource(R.string.chat_virtual_search_person),
                    )
                    MaiTextField(
                        value = creator.customGroupName,
                        onValueChange = callbacks.onVirtualGroupNameChange,
                        label = stringResource(R.string.chat_virtual_group_name_label),
                        placeholder = stringResource(R.string.chat_virtual_group_name_hint),
                    )
                    if (creator.loadingPersons) {
                        MaiText(text = stringResource(R.string.chat_virtual_loading_persons), tone = MaiTextTone.Secondary)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            creator.persons.take(30).forEach { person ->
                                MaiChoiceCard(
                                    option =
                                        MaiChoiceOption(
                                            id = person.personId,
                                            label = person.displayName,
                                            description = "${person.platform} · ${person.userId}",
                                            badge = if (person.isKnown) stringResource(R.string.chat_person_known) else null,
                                        ),
                                    selected = person.personId == creator.selectedPersonId,
                                    onClick = { callbacks.onSelectVirtualPerson(person.personId) },
                                )
                            }
                        }
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.chat_action_cancel),
                    onClick = callbacks.onDismissVirtualCreator,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
                Spacer(modifier = Modifier.size(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.chat_virtual_action_create),
                    onClick = callbacks.onConfirmCreateVirtualTab,
                    size = MaiButtonSize.Small,
                    enabled = !creator.creating && creator.selectedPersonId.isNotBlank(),
                )
            },
        )
    }
}
