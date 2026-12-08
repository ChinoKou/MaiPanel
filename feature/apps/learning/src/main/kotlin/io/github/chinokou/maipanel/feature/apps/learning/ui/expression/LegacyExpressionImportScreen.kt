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
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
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
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionJsonImportUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.LegacyExpressionImportUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.CollapsibleChoiceSelector

/** 表达方式 JSON 文件导入全屏页。 */
@Composable
internal fun ExpressionJsonImportScreen(
    state: ExpressionJsonImportUiState,
    chatTargets: List<ExpressionChatInfo>,
    onBack: () -> Unit,
    onPickJsonFile: () -> Unit,
    onUpdateTarget: (isGlobal: Boolean, chatId: String) -> Unit,
    onExecuteImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_action_import),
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
                    text = if (state.importing) "导入中…" else "导入 ${state.items.size} 条表达",
                    onClick = onExecuteImport,
                    enabled = !state.importing && state.items.isNotEmpty(),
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
                text = if (state.fileName.isBlank()) "选取表达导出 JSON 文件" else "重新选取（${state.fileName}）",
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
                    text = "已解析 ${state.items.size} 条表达方式，可预览前 3 条：",
                    status = MaiStatus.Info,
                )
                state.items.take(3).forEach { draft ->
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MaiText(text = draft.situation, role = MaiTextRole.Label)
                            MaiText(text = draft.style, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                        }
                    }
                }
            }
            MaiSettingSwitch(
                title = "导入为全局表达方式",
                checked = state.isGlobal,
                onCheckedChange = { onUpdateTarget(it, state.targetChatId) },
            )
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
                    title = "目标聊天流",
                    options = chatOptions,
                    selectedId = state.targetChatId,
                    onSelect = { onUpdateTarget(false, it) },
                    stateKey = "exp_json_import_chat",
                    searchable = true,
                    emptyText = "暂无可选聊天流，可开启全局导入",
                    modified = state.targetChatId.isNotBlank(),
                    showChatIcon = true,
                )
            }
        }
    }
}

/** 旧版 SQLite 表达数据库迁移导入全屏页（支持服务端路径与手机文件上传两种预览方式）。 */
@Composable
internal fun LegacyExpressionImportScreen(
    state: LegacyExpressionImportUiState,
    chatTargets: List<ExpressionChatInfo>,
    onBack: () -> Unit,
    onPathChange: (String) -> Unit,
    onPreviewByPath: () -> Unit,
    onPickDbFile: () -> Unit,
    onToggleMapping: (oldChatId: String, targetChatId: String) -> Unit,
    onExecuteImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = state.preview
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_exp_legacy_import),
                onBack = onBack,
            )
        },
        bottomBar = {
            if (preview != null) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                ) {
                    MaiButton(
                        text = if (state.importing) "迁移导入中…" else stringResource(R.string.learning_exp_legacy_execute),
                        onClick = onExecuteImport,
                        enabled = !state.importing && state.mappings.values.any(List<String>::isNotEmpty),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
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
            MaiCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                    MaiText(text = "方式一：上传本机旧版数据库文件", role = MaiTextRole.Label)
                    MaiButton(
                        text =
                            if (state.uploadingFile) {
                                "正在上传并解析（${(state.uploadProgress * 100).toInt()}%）…"
                            } else {
                                stringResource(R.string.learning_exp_legacy_pick_file)
                            },
                        onClick = onPickDbFile,
                        enabled = !state.uploadingFile && !state.previewLoading,
                        style = MaiButtonStyle.Secondary,
                        icon = MaiIcons.Action.attachFile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.uploadingFile) {
                        MaiProgress(progress = state.uploadProgress)
                    }
                    MaiDivider(engraved = false)
                    MaiText(text = "方式二：填写服务端本地路径", role = MaiTextRole.Label)
                    MaiTextField(
                        value = state.dbPathInput,
                        onValueChange = onPathChange,
                        label = "服务端数据库路径",
                        placeholder = stringResource(R.string.learning_exp_legacy_path_hint),
                    )
                    MaiButton(
                        text = if (state.previewLoading) "解析中…" else stringResource(R.string.learning_exp_legacy_preview),
                        onClick = onPreviewByPath,
                        enabled = !state.previewLoading && !state.uploadingFile && state.dbPathInput.isNotBlank(),
                        size = MaiButtonSize.Small,
                    )
                }
            }

            if (state.errorMessage != null) {
                MaiInlineFeedbackStrip(text = state.errorMessage, status = MaiStatus.Danger)
            }
            if (state.resultMessage != null) {
                MaiInlineFeedbackStrip(text = state.resultMessage, status = MaiStatus.Success)
            }

            if (preview != null) {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = "总记录", value = preview.totalCount.toString()),
                            MaiScreenMetric(label = "已匹配", value = preview.matchedCount.toString()),
                            MaiScreenMetric(label = "待映射", value = preview.unmatchedCount.toString()),
                        ),
                )
                MaiText(
                    text = "请为需要迁移的旧聊天分组勾选一个或多个目标聊天流（未勾选的分组将忽略）：",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                preview.groups.forEach { group ->
                    val chosenTargets = state.mappings[group.oldChatId].orEmpty()
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MaiText(
                                    text = group.oldChatId,
                                    role = MaiTextRole.Label,
                                    modifier = Modifier.weight(1f),
                                )
                                MaiTag(
                                    text = "${group.expressionCount} 条",
                                    tone = if (chosenTargets.isNotEmpty()) MaiTagTone.Status(MaiStatus.Success) else MaiTagTone.Neutral,
                                )
                            }
                            val originMeta =
                                listOfNotNull(
                                    group.platform.takeIf(String::isNotBlank),
                                    group.chatType.takeIf(String::isNotBlank),
                                    group.targetId.takeIf(String::isNotBlank),
                                ).joinToString(" · ")
                            if (originMeta.isNotBlank()) {
                                MaiText(text = originMeta, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                            }
                            if (group.matchedSessions.isNotEmpty()) {
                                MaiText(text = "推荐匹配候选：", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                                group.matchedSessions.forEach { candidate ->
                                    MaiCheckbox(
                                        checked = candidate.sessionId in chosenTargets,
                                        onCheckedChange = { onToggleMapping(group.oldChatId, candidate.sessionId) },
                                        label = "${candidate.chatName}（推荐）",
                                    )
                                }
                            }
                            val extraTargets =
                                chatTargets.filter { target ->
                                    group.matchedSessions.none { it.sessionId == target.chatId }
                                }
                            if (extraTargets.isNotEmpty()) {
                                MaiText(text = "全部可用聊天：", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                                extraTargets.take(12).forEach { target ->
                                    MaiCheckbox(
                                        checked = target.chatId in chosenTargets,
                                        onCheckedChange = { onToggleMapping(group.oldChatId, target.chatId) },
                                        label = target.chatName,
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
