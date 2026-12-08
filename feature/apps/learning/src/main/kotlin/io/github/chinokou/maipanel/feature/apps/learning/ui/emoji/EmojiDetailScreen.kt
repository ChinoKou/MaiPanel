package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MaiImageLightboxDialog
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.media.saveImageToGallery
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiDetailUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.EmotionTagEditor
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis
import kotlinx.coroutines.launch

/**
 * 弹窗式表情包详情与编辑面板（参照前端 `EmojiEditDialog` 与表达/黑话弹窗风格）：
 * 统一编辑表情状态与情绪标签，顶栏提供唯一的存相册、删除与保存操作。
 */
@Composable
internal fun EmojiDetailSheet(
    visible: Boolean,
    state: EmojiDetailUiState,
    onDismiss: () -> Unit,
    onOpenLightbox: (Boolean) -> Unit,
    onUpdateDraft: (emotions: List<String>, status: EmojiItemStatus) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onGallerySavedFeedback: (String, Boolean) -> Unit,
) {
    val item = state.item
    val context = LocalContext.current
    val imageLoader = LocalMaiImageLoader.current
    val scope = rememberCoroutineScope()
    var savingToGallery by remember { mutableStateOf(false) }

    val originalSource =
        remember(item?.id, item?.thumbnailPath, item?.originalQuery) {
            item?.let { MediaSource.SessionPath(path = it.thumbnailPath, query = it.originalQuery) }
        }
    val thumbSource =
        remember(item?.id, item?.thumbnailPath, item?.thumbnailQuery) {
            item?.let { MediaSource.SessionPath(path = it.thumbnailPath, query = it.thumbnailQuery) }
        }

    val statusOptions =
        remember {
            listOf(
                MaiChoiceOption(
                    id = EmojiItemStatus.Adopted.name,
                    label = "据为己用",
                    description = "已注册，允许麦麦在对话中主动发送",
                ),
                MaiChoiceOption(
                    id = EmojiItemStatus.Known.name,
                    label = "认识",
                    description = "保留情绪标注，暂不注册发送",
                ),
                MaiChoiceOption(
                    id = EmojiItemStatus.Unknown.name,
                    label = "不认识",
                    description = "清空情绪标注，等待重新识别",
                ),
                MaiChoiceOption(
                    id = EmojiItemStatus.Discarded.name,
                    label = "丢弃",
                    description = "封禁该表情包，不再参与发送",
                ),
            )
        }

    fun saveCurrentToGallery() {
        val current = item ?: return
        val src = originalSource ?: return
        if (savingToGallery) return
        savingToGallery = true
        scope.launch {
            try {
                val raw = imageLoader.loadRawBytes(src)
                if (raw == null || raw.bytes.isEmpty()) {
                    onGallerySavedFeedback("无法读取表情原图，保存失败", true)
                } else {
                    val ext = current.format.lowercase().ifBlank { "png" }
                    val mime =
                        when (ext) {
                            "gif" -> "image/gif"
                            "webp" -> "image/webp"
                            "jpg", "jpeg" -> "image/jpeg"
                            else -> raw.contentType
                        }
                    val ok =
                        saveImageToGallery(
                            context = context,
                            bytes = raw.bytes,
                            suggestedFileName = "emoji_${current.id}_${current.emojiHash.take(8)}.$ext",
                            mimeType = mime,
                        )
                    if (ok) {
                        onGallerySavedFeedback("已保存到系统相册（Pictures/MaiPanel）", false)
                    } else {
                        onGallerySavedFeedback("保存到系统相册失败", true)
                    }
                }
            } finally {
                savingToGallery = false
            }
        }
    }

    MaiEditorSheet(
        visible = visible,
        title = stringResource(R.string.learning_emoji_detail_title),
        onDismiss = onDismiss,
        confirmLabel = if (state.saving) "保存中…" else stringResource(R.string.learning_action_save),
        confirmEnabled = !state.saving && item != null && state.dirty,
        dismissOnConfirm = false,
        onConfirm = onSave,
        headerActions =
            if (item != null) {
                {
                    MaiIconButton(
                        icon = MaiIcons.Action.download,
                        contentDescription = stringResource(R.string.learning_emoji_save_gallery),
                        enabled = !savingToGallery,
                        size = MaiButtonSize.Small,
                        style = MaiButtonStyle.Text,
                        onClick = ::saveCurrentToGallery,
                    )
                    MaiButton(
                        text = stringResource(R.string.learning_action_delete),
                        onClick = onDelete,
                        enabled = !state.saving,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            } else {
                null
            },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (state.loading && item == null) {
                MaiLoadingState(description = "正在加载表情包详情…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }

            if (item != null && originalSource != null) {
                // 居中高清原图预览（GIF / WebP 直接动图播放，点击进入全屏双指缩放）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(172.dp)
                                .clip(MaiShape.card)
                                .background(MaiColor.surfaceSunken)
                                .clickable(role = Role.Button) { onOpenLightbox(true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiMediaThumbnail(
                            source = originalSource,
                            contentDescription = item.description.ifBlank { "表情包 #${item.id}" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                        )
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(MaiShape.field)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .padding(4.dp),
                        ) {
                            MaiIcon(
                                ref = MaiIcons.Action.search,
                                contentDescription = "全屏查看",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }

                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = "使用次数", value = item.usageCount.toString()),
                            MaiScreenMetric(
                                label = "格式",
                                value = item.format.uppercase().ifBlank { "未知" },
                            ),
                            MaiScreenMetric(
                                label = "编号",
                                value = "#${item.id}",
                            ),
                        ),
                )

                // 分组卡 1：状态与情绪（单一真实字段，一次保存生效）
                MaiCard(
                    title = "状态与情绪",
                    accentColor = MaiColor.accent,
                    contentSpacing = MaiSpacing.field,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CollapsibleChoiceSelector(
                        title = "表情包状态",
                        options = statusOptions,
                        selectedId = state.statusDraft.name,
                        onSelect = { id ->
                            onUpdateDraft(state.emotionsDraft, EmojiItemStatus.valueOf(id))
                        },
                        stateKey = "emoji_detail_status_${item.id}",
                        modified = state.statusDraft != item.status,
                    )

                    if (state.statusDraft == EmojiItemStatus.Unknown) {
                        MaiText(
                            text = "切换为「不认识」后保存将清空当前情绪标注。",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    } else {
                        EmotionTagEditor(
                            emotions = state.emotionsDraft,
                            onEmotionsChange = { next ->
                                onUpdateDraft(next, state.statusDraft)
                            },
                            enabled = !state.saving,
                        )
                    }
                }

                // 分组卡 2：记录信息（紧凑时间与缩略哈希）
                val recordTime = formatShortEpochMillis(item.recordEpochMillis).ifBlank { "—" }
                val registerTime = formatShortEpochMillis(item.registerEpochMillis).ifBlank { "—" }
                val lastUsedTime = formatShortEpochMillis(item.lastUsedEpochMillis).ifBlank { "—" }
                val shortHash =
                    if (item.emojiHash.length > 16) {
                        "${item.emojiHash.take(8)}…${item.emojiHash.takeLast(6)}"
                    } else {
                        item.emojiHash.ifBlank { "—" }
                    }

                MaiCard(
                    title = "记录信息",
                    contentSpacing = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MaiKeyValueRow(label = "记录时间", value = recordTime)
                    if (registerTime != "—") {
                        MaiKeyValueRow(label = "注册时间", value = registerTime)
                    }
                    if (lastUsedTime != "—") {
                        MaiKeyValueRow(label = "最后使用", value = lastUsedTime)
                    }
                    MaiKeyValueRow(label = "内容摘要", value = shortHash)
                }

                Spacer(modifier = Modifier.height(MaiSpacing.inline))

                if (state.lightboxOpen) {
                    val ext = item.format.lowercase().ifBlank { "png" }
                    val mime =
                        when (ext) {
                            "gif" -> "image/gif"
                            "webp" -> "image/webp"
                            "jpg", "jpeg" -> "image/jpeg"
                            else -> "image/png"
                        }
                    MaiImageLightboxDialog(
                        source = originalSource,
                        previewSource = thumbSource,
                        onDismiss = { onOpenLightbox(false) },
                        title = item.description.ifBlank { "表情包 #${item.id}" },
                        suggestedFileName = "emoji_${item.id}_${item.emojiHash.take(8)}.$ext",
                        mimeType = mime,
                    )
                }
            }
        }
    }
}
