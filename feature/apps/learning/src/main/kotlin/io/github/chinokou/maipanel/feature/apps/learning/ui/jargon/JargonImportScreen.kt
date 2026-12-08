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
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonConflictMode
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonJsonImportUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleMultiChoiceSelector

/** 黑话 JSON 导入全屏页：采用折叠多选聊天流选择器，视觉与表达方式 JSON 导入页保持一致。 */
@Composable
internal fun JargonImportScreen(
    state: JargonJsonImportUiState,
    chatTargets: List<JargonChatInfo>,
    onBack: () -> Unit,
    onPickJsonFile: () -> Unit,
    onUpdateConfig: (isGlobal: Boolean, sessionIds: List<String>, conflictMode: JargonConflictMode) -> Unit,
    onExecuteImport: () -> Unit,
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

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_jargon_import_title),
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
                    text = if (state.importing) "导入中…" else "导入 ${state.items.size} 条黑话",
                    onClick = onExecuteImport,
                    enabled = !state.importing && state.items.isNotEmpty(),
                    style =
                        if (state.conflictMode == JargonConflictMode.Overwrite) {
                            MaiButtonStyle.Danger
                        } else {
                            MaiButtonStyle.Primary
                        },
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
                text = if (state.fileName.isBlank()) "选取黑话导出 JSON 文件" else "重新选取（${state.fileName}）",
                onClick = onPickJsonFile,
                style = MaiButtonStyle.Secondary,
                icon = MaiIcons.Action.attachFile,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.parseError != null) {
                MaiInlineFeedbackStrip(text = state.parseError, status = MaiStatus.Danger)
            }
            if (state.resultMessage != null) {
                MaiInlineFeedbackStrip(text = state.resultMessage, status = MaiStatus.Success)
            }
            if (state.items.isNotEmpty()) {
                MaiInlineFeedbackStrip(
                    text = "已解析 ${state.items.size} 条黑话，预览前 3 条：",
                    status = MaiStatus.Info,
                )
                state.items.take(3).forEach { draft ->
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MaiText(text = draft.content, role = MaiTextRole.Label)
                            MaiText(text = draft.meaning.ifBlank { "（无释义）" }, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                        }
                    }
                }
            }

            MaiCard(
                title = "冲突处理策略",
                contentSpacing = MaiSpacing.inline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MaiSegmentedBar(
                    options =
                        listOf(
                            MaiSegmentedOption(
                                id = JargonConflictMode.Skip.name,
                                label = stringResource(R.string.learning_jargon_conflict_skip),
                            ),
                            MaiSegmentedOption(
                                id = JargonConflictMode.Overwrite.name,
                                label = stringResource(R.string.learning_jargon_conflict_overwrite),
                            ),
                        ),
                    selectedId = state.conflictMode.name,
                    onSelect = { selected ->
                        onUpdateConfig(state.isGlobal, state.targetSessionIds, JargonConflictMode.valueOf(selected))
                    },
                    compact = true,
                )
            }

            MaiSettingSwitch(
                title = "导入为全局黑话",
                checked = state.isGlobal,
                onCheckedChange = { onUpdateConfig(it, state.targetSessionIds, state.conflictMode) },
            )
            if (!state.isGlobal) {
                CollapsibleMultiChoiceSelector(
                    title = "目标聊天流（可多选）",
                    options = chatOptions,
                    selectedIds = state.targetSessionIds,
                    onSelectedIdsChange = { nextIds ->
                        onUpdateConfig(false, nextIds, state.conflictMode)
                    },
                    stateKey = "jargon_json_import_chat_targets",
                    searchable = true,
                    emptyText = "暂无可选聊天流，可开启全局导入",
                    showChatIcon = true,
                )
            }
        }
    }
}
