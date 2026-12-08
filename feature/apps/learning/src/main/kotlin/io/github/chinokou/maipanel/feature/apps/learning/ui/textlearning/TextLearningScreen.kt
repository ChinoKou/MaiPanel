package io.github.chinokou.maipanel.feature.apps.learning.ui.textlearning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.data.LearningConstants
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningTargetKind
import io.github.chinokou.maipanel.feature.apps.learning.ui.TextLearningUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleMultiChoiceSelector

/** 表达与黑话共享的长文自动学习全屏工作台。 */
@Composable
internal fun TextLearningScreen(
    state: TextLearningUiState,
    expressionChats: List<ExpressionChatInfo>,
    jargonChats: List<JargonChatInfo>,
    onBack: () -> Unit,
    onSourceChange: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onRequestPause: () -> Unit,
    onResetText: () -> Unit,
    onRetryFailedChunk: (Int) -> Unit,
    onRetryAllFailed: () -> Unit,
    onToggleCandidate: (String) -> Unit,
    onToggleAllCandidates: (Boolean) -> Unit,
    onUpdateCandidate: (id: String, title: String, description: String, evidence: String) -> Unit,
    onUpdateImportTarget: (isGlobal: Boolean, expressionChatId: String, jargonSessionIds: List<String>) -> Unit,
    onImportSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedImportableCount = state.selectedImportableCandidates.size
    val currentScopeKey = state.currentScopeKey
    val importableAll = state.candidates.filter { currentScopeKey !in it.importedScopeKeys }
    val allImportableSelected = importableAll.isNotEmpty() && importableAll.all { it.selected }
    val someImportableSelected = importableAll.any { it.selected } && !allImportableSelected

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title =
                    when (state.kind) {
                        TextLearningTargetKind.Expression -> stringResource(R.string.learning_text_title_expression)
                        TextLearningTargetKind.Jargon -> stringResource(R.string.learning_text_title_jargon)
                    },
                onBack = onBack,
            )
        },
        bottomBar = {
            if (state.candidates.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                ) {
                    MaiButton(
                        text =
                            if (state.importing) {
                                "正在导入…"
                            } else {
                                stringResource(R.string.learning_text_import_selected, selectedImportableCount)
                            },
                        onClick = onImportSelected,
                        enabled = !state.importing && !state.running && selectedImportableCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "source_input") {
                MaiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(text = "待学习素材文本", role = MaiTextRole.Label)
                            MaiText(
                                text = "${state.textLength} / ${LearningConstants.MAX_TEXT_LEARNING_LENGTH}",
                                role = MaiTextRole.Caption,
                                tone = if (state.exceedsLengthLimit) MaiTextTone.DangerText else MaiTextTone.Secondary,
                            )
                        }
                        MaiTextField(
                            value = state.sourceText,
                            onValueChange = onSourceChange,
                            label = "正文内容",
                            placeholder = stringResource(R.string.learning_text_input_hint),
                            enabled = !state.running && !state.preparing && state.chunks.isEmpty(),
                            minLines = 5,
                            maxLines = 10,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            if (state.running) {
                                MaiButton(
                                    text = if (state.pauseRequested) "等待当前段完成…" else stringResource(R.string.learning_text_pause),
                                    onClick = onRequestPause,
                                    enabled = !state.pauseRequested,
                                    style = MaiButtonStyle.Secondary,
                                    icon = MaiIcons.Action.pause,
                                    modifier = Modifier.weight(1f),
                                )
                            } else if (state.canResume) {
                                MaiButton(
                                    text = stringResource(R.string.learning_text_resume),
                                    onClick = onStartOrResume,
                                    icon = MaiIcons.Action.play,
                                    modifier = Modifier.weight(1f),
                                )
                                MaiButton(
                                    text = stringResource(R.string.learning_text_change_text),
                                    onClick = onResetText,
                                    style = MaiButtonStyle.Secondary,
                                )
                            } else {
                                MaiButton(
                                    text = if (state.preparing) "切分段落中…" else stringResource(R.string.learning_text_start),
                                    onClick = onStartOrResume,
                                    enabled = !state.preparing && state.sourceText.isNotBlank() && !state.exceedsLengthLimit,
                                    icon = MaiIcons.Action.play,
                                    modifier = Modifier.weight(1f),
                                )
                                if (state.chunks.isNotEmpty()) {
                                    MaiButton(
                                        text = stringResource(R.string.learning_text_change_text),
                                        onClick = onResetText,
                                        style = MaiButtonStyle.Secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                item(key = "error_strip") {
                    MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
                }
            }
            if (state.lastImportMessage != null) {
                item(key = "import_strip") {
                    MaiInlineFeedbackStrip(text = state.lastImportMessage, status = MaiStatus.Success)
                }
            }

            if (state.totalChunks > 0) {
                item(key = "progress_block") {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        MaiScreenMetricRow(
                            metrics =
                                listOf(
                                    MaiScreenMetric(label = "分段进度", value = "${state.processedChunks}/${state.totalChunks}"),
                                    MaiScreenMetric(label = "成功段", value = state.succeededChunks.toString()),
                                    MaiScreenMetric(
                                        label = "失败段",
                                        value = state.failedChunks.size.toString(),
                                        valueTone =
                                            if (state.failedChunks.isNotEmpty()) MaiTextTone.DangerText else MaiTextTone.ScreenContent,
                                    ),
                                    MaiScreenMetric(label = "去重候选", value = state.candidates.size.toString()),
                                ),
                        )
                        MaiProgress(progress = state.progressFraction)
                    }
                }
            }

            if (state.failedChunks.isNotEmpty()) {
                item(key = "failed_chunks_fold") {
                    var failedExpanded by remember { mutableStateOf(false) }
                    MaiFoldCard(
                        title = "失败分段（${state.failedChunks.size}）",
                        subtitle = "可展开查看原文并单段重试",
                        expanded = failedExpanded,
                        onToggle = { failedExpanded = !failedExpanded },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiButton(
                                text = stringResource(R.string.learning_text_retry_all_failed),
                                onClick = onRetryAllFailed,
                                enabled = !state.running && !state.importing,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                            state.failedChunks.forEach { chunk ->
                                MaiCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(text = "第 ${chunk.index + 1} 段", role = MaiTextRole.Label)
                                            MaiButton(
                                                text = if (chunk.retrying) "重试中…" else stringResource(R.string.learning_text_retry_chunk),
                                                onClick = { onRetryFailedChunk(chunk.index) },
                                                enabled = !state.running && !chunk.retrying,
                                                style = MaiButtonStyle.Secondary,
                                                size = MaiButtonSize.Small,
                                            )
                                        }
                                        MaiText(text = chunk.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                                        MaiText(
                                            text = chunk.chunkText.take(240),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.candidates.isNotEmpty()) {
                item(key = "import_target_scope") {
                    var scopeExpanded by remember { mutableStateOf(false) }
                    MaiFoldCard(
                        title = "导入目标作用域",
                        subtitle =
                            if (state.isGlobal) {
                                "全局生效"
                            } else if (state.kind == TextLearningTargetKind.Expression) {
                                expressionChats.firstOrNull { it.chatId == state.selectedExpressionChatId }?.chatName
                                    ?: state.selectedExpressionChatId.ifBlank { "未选择聊天" }
                            } else {
                                "已选 ${state.selectedJargonSessionIds.size} 个聊天"
                            },
                        expanded = scopeExpanded,
                        onToggle = { scopeExpanded = !scopeExpanded },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MaiSettingSwitch(
                                title = "导入为全局记录",
                                checked = state.isGlobal,
                                onCheckedChange = { global ->
                                    onUpdateImportTarget(global, state.selectedExpressionChatId, state.selectedJargonSessionIds)
                                },
                            )
                            if (!state.isGlobal) {
                                when (state.kind) {
                                    TextLearningTargetKind.Expression -> {
                                        val expOptions =
                                            remember(expressionChats) {
                                                expressionChats.map { target ->
                                                    MaiChoiceOption(id = target.chatId, label = target.chatName)
                                                }
                                            }
                                        CollapsibleChoiceSelector(
                                            title = "导入目标聊天",
                                            options = expOptions,
                                            selectedId = state.selectedExpressionChatId,
                                            onSelect = { chatId ->
                                                onUpdateImportTarget(false, chatId, state.selectedJargonSessionIds)
                                            },
                                            stateKey = "text_learning_exp_chat",
                                            searchable = true,
                                            modified = state.selectedExpressionChatId.isNotBlank(),
                                            showChatIcon = true,
                                        )
                                    }

                                    TextLearningTargetKind.Jargon -> {
                                        val jargonOptions =
                                            remember(jargonChats) {
                                                jargonChats.map { target ->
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
                                        CollapsibleMultiChoiceSelector(
                                            title = "导入目标聊天（可多选）",
                                            options = jargonOptions,
                                            selectedIds = state.selectedJargonSessionIds,
                                            onSelectedIdsChange = { next ->
                                                onUpdateImportTarget(false, state.selectedExpressionChatId, next)
                                            },
                                            stateKey = "text_learning_jargon_chats",
                                            searchable = true,
                                            emptyText = "暂无可选聊天目标，可开启全局导入",
                                            showChatIcon = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "candidates_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MaiCheckbox(
                            checked = allImportableSelected,
                            indeterminate = someImportableSelected,
                            onCheckedChange = { onToggleAllCandidates(!allImportableSelected) },
                            label = "候选列表（${state.candidates.size}）",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                items(state.candidates, key = { it.id }) { candidate ->
                    val alreadyImported = currentScopeKey in candidate.importedScopeKeys
                    var editing by remember(candidate.id) { mutableStateOf(false) }
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                MaiCheckbox(
                                    checked = candidate.selected && !alreadyImported,
                                    onCheckedChange = { onToggleCandidate(candidate.id) },
                                    contentDescription = "勾选候选 ${candidate.title}",
                                    enabled = !alreadyImported,
                                    compactSize = true,
                                )
                                MaiText(
                                    text = candidate.title.ifBlank { "（空白标题）" },
                                    role = MaiTextRole.Label,
                                    modifier = Modifier.weight(1f),
                                )
                                if (alreadyImported) {
                                    MaiTag(
                                        text = stringResource(R.string.learning_text_imported_badge),
                                        tone = MaiTagTone.Status(MaiStatus.Success),
                                    )
                                } else {
                                    MaiButton(
                                        text = if (editing) "收起" else "微调",
                                        onClick = { editing = !editing },
                                        style = MaiButtonStyle.Text,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                            if (editing && !alreadyImported) {
                                MaiDivider(engraved = false)
                                MaiTextField(
                                    value = candidate.title,
                                    onValueChange = { onUpdateCandidate(candidate.id, it, candidate.description, candidate.evidence) },
                                    label = if (state.kind == TextLearningTargetKind.Expression) "使用情境" else "黑话词条",
                                )
                                MaiTextField(
                                    value = candidate.description,
                                    onValueChange = { onUpdateCandidate(candidate.id, candidate.title, it, candidate.evidence) },
                                    label = if (state.kind == TextLearningTargetKind.Expression) "表达风格" else "词条释义",
                                    minLines = 2,
                                    maxLines = 5,
                                )
                                MaiTextField(
                                    value = candidate.evidence,
                                    onValueChange = { onUpdateCandidate(candidate.id, candidate.title, candidate.description, it) },
                                    label = "原文依据",
                                    minLines = 1,
                                    maxLines = 4,
                                )
                            } else {
                                MaiText(text = candidate.description, role = MaiTextRole.Body)
                                if (candidate.evidence.isNotBlank()) {
                                    MaiText(
                                        text = "原文：${candidate.evidence}",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
