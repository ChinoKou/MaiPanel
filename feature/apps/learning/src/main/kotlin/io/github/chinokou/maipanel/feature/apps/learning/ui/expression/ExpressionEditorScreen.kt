package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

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
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionEditorUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector

/** 表达方式新建与编辑全屏页。 */
@Composable
internal fun ExpressionEditorScreen(
    state: ExpressionEditorUiState,
    chatTargets: List<ExpressionChatInfo>,
    onBack: () -> Unit,
    onUpdateDraft: (isGlobal: Boolean, chatId: String, situation: String, style: String, checked: Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title =
                    if (state.isEditMode) {
                        stringResource(R.string.learning_exp_editor_edit)
                    } else {
                        stringResource(R.string.learning_exp_editor_new)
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
                MaiLoadingState(description = "正在加载表达详情…")
            }
            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }

            if (!state.isEditMode) {
                MaiSettingSwitch(
                    title = "全局表达方式（所有聊天可见）",
                    checked = state.isGlobal,
                    onCheckedChange = { global ->
                        onUpdateDraft(global, state.chatId, state.situation, state.style, state.checked)
                    },
                )
            } else if (state.isGlobal) {
                MaiInlineFeedbackStrip(
                    text = "当前为全局表达方式（服务端不支持直接变更全局属性）",
                    status = MaiStatus.Info,
                )
            }

            if (!state.isGlobal) {
                val chatOptions =
                    remember(chatTargets) {
                        chatTargets.map { target ->
                            MaiChoiceOption(
                                id = target.chatId,
                                label = target.chatName,
                                description =
                                    listOfNotNull(
                                        target.platform.takeIf(String::isNotBlank),
                                        if (target.isGroup) "群聊" else "私聊",
                                    ).joinToString(" · "),
                            )
                        }
                    }
                CollapsibleChoiceSelector(
                    title = "归属聊天流",
                    options = chatOptions,
                    selectedId = state.chatId,
                    onSelect = { chatId ->
                        onUpdateDraft(false, chatId, state.situation, state.style, state.checked)
                    },
                    stateKey = "exp_editor_screen_chat",
                    searchable = true,
                    emptyText = "暂无可选聊天目标，可切换为全局表达。",
                    modified = state.chatId.isNotBlank(),
                    showChatIcon = true,
                )
            }

            MaiTextField(
                value = state.situation,
                onValueChange = { onUpdateDraft(state.isGlobal, state.chatId, it, state.style, state.checked) },
                label = "使用情境",
                placeholder = "例如：朋友发来好消息或聊起趣事时…",
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 2,
                maxLines = 5,
            )

            MaiTextField(
                value = state.style,
                onValueChange = { onUpdateDraft(state.isGlobal, state.chatId, state.situation, it, state.checked) },
                label = "表达风格",
                placeholder = "例如：语气轻快简洁，带一点调侃…",
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 2,
                maxLines = 6,
            )

            if (state.isEditMode) {
                MaiSettingSwitch(
                    title = "人工精选状态（已审核通过）",
                    checked = state.checked,
                    onCheckedChange = { checked ->
                        onUpdateDraft(state.isGlobal, state.chatId, state.situation, state.style, checked)
                    },
                )
            }
        }
    }
}
