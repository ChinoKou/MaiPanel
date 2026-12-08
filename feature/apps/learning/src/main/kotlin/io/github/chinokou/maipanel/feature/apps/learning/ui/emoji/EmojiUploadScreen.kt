package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiUploadUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.EmotionTagEditor

/** 表情包单图/批量上传全屏页。 */
@Composable
internal fun EmojiUploadScreen(
    state: EmojiUploadUiState,
    onBack: () -> Unit,
    onPickImages: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onUpdateMeta: (description: String, emotions: List<String>) -> Unit,
    onExecuteUpload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_emoji_upload),
                onBack = onBack,
            )
        },
        bottomBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            ) {
                MaiButton(
                    text =
                        if (state.uploading) {
                            "上传中（${(state.progressFraction * 100).toInt()}%）…"
                        } else {
                            "上传并注册（${state.files.size} 张）"
                        },
                    onClick = onExecuteUpload,
                    enabled = !state.uploading && state.files.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            MaiButton(
                text = stringResource(R.string.learning_emoji_pick_images),
                onClick = onPickImages,
                enabled = !state.uploading,
                style = MaiButtonStyle.Secondary,
                icon = MaiIcons.Action.imageAdd,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.uploading) {
                MaiProgress(progress = state.progressFraction)
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }

            if (state.files.isNotEmpty()) {
                MaiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        if (state.files.size == 1) {
                            MaiTextField(
                                value = state.description,
                                onValueChange = { onUpdateMeta(it, state.emotions) },
                                label = "表情描述（可选，单图上传时有效）",
                                enabled = !state.uploading,
                                minLines = 2,
                                maxLines = 4,
                            )
                        }
                        EmotionTagEditor(
                            emotions = state.emotions,
                            onEmotionsChange = { onUpdateMeta(state.description, it) },
                            enabled = !state.uploading,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaiText(text = "待上传图片（${state.files.size}）", role = MaiTextRole.Label)
                    state.files.forEach { file ->
                        MaiCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(56.dp)
                                            .clip(MaiShape.field)
                                            .background(MaiColor.surfaceSunken),
                                ) {
                                    MaiMediaThumbnail(
                                        source = MediaSource.Inline(bytes = file.bytes, contentType = file.mimeType),
                                        contentDescription = file.fileName,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    MaiText(
                                        text = file.fileName,
                                        role = MaiTextRole.Label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MaiText(
                                        text = "${file.mimeType} · ${MaiFormatters.formatByteSize(file.bytes.size.toLong())}",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                                MaiIconButton(
                                    icon = MaiIcons.Navigation.close,
                                    contentDescription = "移除图片",
                                    onClick = { onRemoveFile(file.localId) },
                                    enabled = !state.uploading,
                                    style = MaiButtonStyle.Text,
                                    size = MaiButtonSize.Small,
                                )
                            }
                        }
                    }
                }
            }

            val outcome = state.outcome
            if (outcome != null) {
                MaiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaiText(
                            text = "上传结果：成功 ${outcome.uploaded} / 总计 ${outcome.total}（失败 ${outcome.failed}）",
                            role = MaiTextRole.Label,
                        )
                        outcome.details.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MaiText(
                                    text = item.fileName,
                                    role = MaiTextRole.Caption,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                when {
                                    !item.success -> MaiTag(text = item.error ?: "失败", tone = MaiTagTone.Status(MaiStatus.Danger))
                                    item.existed -> MaiTag(text = "已存在 #${item.emojiId ?: ""}", tone = MaiTagTone.Status(MaiStatus.Info))
                                    else -> MaiTag(text = "已上传 #${item.emojiId ?: ""}", tone = MaiTagTone.Status(MaiStatus.Success))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
