package io.github.chinokou.maipanel.feature.apps.learning.ui.jargon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonEditorUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleMultiChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatServerTimeText

/** 黑话详情、新建与编辑全屏页。 */
@Composable
internal fun JargonEditorScreen(
    state: JargonEditorUiState,
    chatTargets: List<JargonChatInfo>,
    onBack: () -> Unit,
    onUpdateDraft: (content: String, meaning: String, isGlobal: Boolean, sessionIds: List<String>, isJargon: Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val chatOptions =
        remember(chatTargets) {
            chatTargets.map { target ->
                MaiChoiceOption(
                    id = target.sessionId,
                    label = target.chatName,
                    description =
                        listOfNotNull(
                            target.platform.takeIf(String::isNotBlank),
                            if (target.isGroup) "群聊" else "私聊",
                        ).joinToString(" · "),
                )
            }
        }
    val createdLabel = remember(state.createdTimestamp) { formatServerTimeText(state.createdTimestamp) }
    val updatedLabel = remember(state.updatedTimestamp) { formatServerTimeText(state.updatedTimestamp) }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title =
                    if (state.isEditMode) {
                        stringResource(R.string.learning_jargon_editor_edit)
                    } else {
                        stringResource(R.string.learning_jargon_editor_new)
                    },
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
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (state.isEditMode && onDelete != null) {
                    MaiButton(
                        text = stringResource(R.string.learning_action_delete),
                        onClick = onDelete,
                        enabled = !state.saving,
                        style = MaiButtonStyle.Danger,
                        icon = MaiIcons.Action.delete,
                    )
                }
                MaiButton(
                    text = if (state.saving) "保存中…" else stringResource(R.string.learning_action_save),
                    onClick = onSave,
                    enabled = !state.saving && !state.loadingDetail,
                    icon = MaiIcons.Action.save,
                    modifier = Modifier.weight(1f),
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
            if (state.loadingDetail) {
                MaiLoadingState(description = "正在加载黑话详情…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }
            if (state.isEditMode) {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = "出现次数", value = state.count.toString()),
                            MaiScreenMetric(label = "推断状态", value = if (state.isComplete) "已完成" else "进行中"),
                        ),
                )
                val timeLine =
                    buildList {
                        if (createdLabel.isNotBlank()) add("创建 $createdLabel")
                        if (updatedLabel.isNotBlank()) add("更新 $updatedLabel")
                    }.joinToString(" · ")
                if (timeLine.isNotBlank()) {
                    MaiText(
                        text = timeLine,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            MaiCard(
                title = "归属范围",
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiSettingSwitch(
                    title = "全局黑话（所有聊天生效）",
                    checked = state.isGlobal,
                    onCheckedChange = { onUpdateDraft(state.content, state.meaning, it, state.selectedSessionIds, state.isJargon) },
                )
                if (!state.isGlobal) {
                    CollapsibleMultiChoiceSelector(
                        title = "归属聊天流（可多选）",
                        options = chatOptions,
                        selectedIds = state.selectedSessionIds,
                        onSelectedIdsChange = { next ->
                            onUpdateDraft(state.content, state.meaning, false, next, state.isJargon)
                        },
                        stateKey = "jargon_editor_screen_chat_targets",
                        searchable = true,
                        emptyText = "暂无可选聊天目标，可开启全局黑话",
                        showChatIcon = true,
                    )
                }
            }
            MaiCard(
                title = "黑话内容",
                contentSpacing = MaiSpacing.field,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiTextField(
                    value = state.content,
                    onValueChange = { onUpdateDraft(it, state.meaning, state.isGlobal, state.selectedSessionIds, state.isJargon) },
                    label = stringResource(R.string.learning_jargon_content_label),
                    placeholder = "输入黑话或缩写词条…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
                MaiTextField(
                    value = state.meaning,
                    onValueChange = { onUpdateDraft(state.content, it, state.isGlobal, state.selectedSessionIds, state.isJargon) },
                    label = stringResource(R.string.learning_jargon_meaning_label),
                    placeholder = "解释这个黑话的具体含义与语境…",
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    minLines = 3,
                    maxLines = 8,
                )
                if (state.isEditMode) {
                    MaiSettingSwitch(
                        title = "标记为有效黑话",
                        subtitle = "开启后作为有效黑话参与对话理解",
                        checked = state.isJargon,
                        onCheckedChange = { onUpdateDraft(state.content, state.meaning, state.isGlobal, state.selectedSessionIds, it) },
                    )
                }
            }
        }
    }
}
