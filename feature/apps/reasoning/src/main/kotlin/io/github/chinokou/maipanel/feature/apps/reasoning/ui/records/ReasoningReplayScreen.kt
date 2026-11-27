package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSelect
import io.github.chinokou.maipanel.core.designsystem.component.MaiNumberField
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopeMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiScopePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToTopButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.PageChange
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToTopMetrics
import io.github.chinokou.maipanel.core.ui.reorder.MaiDragHandleGrip
import io.github.chinokou.maipanel.core.ui.reorder.MaiReorderableItemState
import io.github.chinokou.maipanel.core.ui.reorder.MaiReorderableLazyColumn
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayToolDef
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedNaturalBlock
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayRunOutcome
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayToolMode
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningReplayUiState
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningScreenCallbacks
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReplayWorkbenchTab
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt
import io.github.chinokou.maipanel.core.ui.R as CoreUiR

private val REPLAY_ITEM_TYPES: List<Pair<String, String>> =
    listOf(
        "UserMessageItem" to "User 消息",
        "SystemMessageItem" to "System 提示",
        "AssistantMessageItem" to "Assistant 消息",
        "ReasoningItem" to "Reasoning 思考",
        "FunctionCallItem" to "工具调用",
        "FunctionCallOutputItem" to "工具返回",
    )

private enum class ReplayInsertPositionMode {
    End,
    Start,
    Custom,
}

private enum class ReplayAddInputMode {
    Form,
    MessageBlock,
    RawJson,
}

private val MESSAGE_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

/**
 * 推理重放工作台：
 * - 一级页呈现编排/工具入口概览卡片、模型与参数配置、执行重放按钮及批量运行结果；
 * - 二级页提供支持长按手柄自由拖拽的上下文编排页（含多模式新增对话框）与工具定义配置页。
 */
@Composable
internal fun ReasoningReplayScreen(
    state: ReasoningReplayUiState,
    callbacks: ReasoningScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    var editingItem by remember { mutableStateOf<EditableReplayItem?>(null) }
    var addDialogOpen by remember { mutableStateOf(false) }
    var editingTool by remember { mutableStateOf<EditableReplayToolDef?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        MaiPageHost(
            targetState = state.activeTab,
            label = "reasoningReplayHost",
            direction = { from, to ->
                when {
                    from == ReplayWorkbenchTab.Overview && to != ReplayWorkbenchTab.Overview -> PageChange.Enter
                    from != ReplayWorkbenchTab.Overview && to == ReplayWorkbenchTab.Overview -> PageChange.Return
                    else -> PageChange.Replace
                }
            },
        ) { page ->
            when (page) {
                ReplayWorkbenchTab.Overview -> {
                    ReplayOverviewPage(
                        state = state,
                        callbacks = callbacks,
                    )
                }

                ReplayWorkbenchTab.Compose -> {
                    ReplayComposePage(
                        state = state,
                        callbacks = callbacks,
                        onEditItem = { editingItem = it },
                        onOpenAddDialog = { addDialogOpen = true },
                    )
                }

                ReplayWorkbenchTab.Tools -> {
                    ReplayToolsPage(
                        state = state,
                        callbacks = callbacks,
                        onEditTool = { editingTool = it },
                    )
                }
            }
        }
    }

    if (addDialogOpen) {
        ReplayAddItemDialog(
            existingItems = state.items,
            enabled = !state.running,
            onDismiss = { addDialogOpen = false },
            onConfirmAdd = { created, targetIndex ->
                callbacks.onInsertReplayItemAt(created, targetIndex)
                addDialogOpen = false
            },
        )
    }

    editingItem?.let { targetItem ->
        ReplayItemEditDialog(
            initialItem = targetItem,
            enabled = !state.running,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                callbacks.onSaveEditedReplayItem(updated)
                editingItem = null
            },
        )
    }

    editingTool?.let { targetTool ->
        ReplayToolEditDialog(
            initialTool = targetTool,
            enabled = !state.running,
            onDismiss = { editingTool = null },
            onSave = { updated ->
                callbacks.onSaveEditedReplayTool(updated)
                editingTool = null
            },
        )
    }
}

@Composable
private fun ReplayOverviewPage(
    state: ReasoningReplayUiState,
    callbacks: ReasoningScreenCallbacks,
) {
    val modelOptions: List<MaiChoiceOption> =
        remember(state.availableModels, state.selectedModel) {
            val all = (listOf(state.selectedModel) + state.availableModels).filter(String::isNotBlank).distinct()
            all.map { MaiChoiceOption(id = it, label = it) }
        }
    val enabledItemCount: Int = remember(state.items) { state.items.count { it.enabled } }
    val disabledItemCount: Int = (state.items.size - enabledItemCount).coerceAtLeast(0)
    val enabledToolCount: Int = remember(state.tools) { state.tools.count { it.enabled } }
    val toolsPolicyLabel: String =
        when (state.toolMode) {
            ReplayToolMode.InheritSource -> stringResource(R.string.reasoning_replay_tool_mode_inherit)
            ReplayToolMode.Custom -> stringResource(R.string.reasoning_replay_tool_mode_custom)
            ReplayToolMode.Disabled -> stringResource(R.string.reasoning_replay_tool_mode_disabled)
        }
    val toolsActiveCountLabel: String =
        when (state.toolMode) {
            ReplayToolMode.InheritSource -> "${state.tools.size} 个"
            ReplayToolMode.Custom -> "$enabledToolCount / ${state.tools.size} 个"
            ReplayToolMode.Disabled -> "0 个"
        }
    val paramsDirty: Boolean =
        state.selectedModel != state.initialModel ||
            state.temperatureText.isNotBlank() ||
            state.maxTokensText.isNotBlank() ||
            state.repeatCount != 1

    val outcomes: List<ReplayRunOutcome> = state.outcomes
    val successCount: Int = remember(outcomes) { outcomes.count { it.success } }
    val avgDurationMs: Double? =
        remember(outcomes) {
            val durations = outcomes.mapNotNull { it.durationMs }
            if (durations.isEmpty()) null else durations.average()
        }
    val avgTokens: Int? =
        remember(outcomes) {
            val totals = outcomes.mapNotNull { it.totalTokens }
            if (totals.isEmpty()) null else totals.average().roundToInt()
        }

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.reasoning_replay_title),
                onBack = callbacks.onRequestLeaveReplay,
            )
        },
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(layoutDirection),
                        end = padding.calculateEndPadding(layoutDirection),
                    ),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    top = MaiSpacing.inline,
                    end = MaiSpacing.page,
                    bottom = MaiSpacing.page + padding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                item(key = "replay-error") {
                    MaiBanner(title = state.errorMessage, status = MaiStatus.Danger)
                }
            }

            item(key = "replay-compose-entry") {
                ReplayOverviewEntryCard(
                    icon = MaiIcons.Domain.chat,
                    badgeTone = MaiIconBadgeTone.Accent,
                    title = stringResource(R.string.reasoning_replay_compose_title),
                    ctaLabel = stringResource(R.string.reasoning_replay_overview_compose_cta),
                    onClick = { callbacks.onSwitchReplayTab(ReplayWorkbenchTab.Compose) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReplayOverviewMetricCell(
                            label = stringResource(R.string.reasoning_replay_overview_enabled),
                            value = "$enabledItemCount 条",
                            valueTone = if (enabledItemCount > 0) MaiTextTone.SuccessText else MaiTextTone.WarningText,
                            modifier = Modifier.weight(1f),
                        )
                        ReplayMetricVerticalDivider()
                        ReplayOverviewMetricCell(
                            label = stringResource(R.string.reasoning_replay_overview_disabled),
                            value = "$disabledItemCount 条",
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                        ReplayMetricVerticalDivider()
                        ReplayOverviewMetricCell(
                            label = stringResource(R.string.reasoning_replay_overview_total),
                            value = "${state.items.size} 条",
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "replay-tools-entry") {
                ReplayOverviewEntryCard(
                    icon = MaiIcons.Domain.tools,
                    badgeTone = MaiIconBadgeTone.Custom(MaiColor.info),
                    title = stringResource(R.string.reasoning_replay_tools_title),
                    ctaLabel = stringResource(R.string.reasoning_replay_overview_tools_cta),
                    onClick = { callbacks.onSwitchReplayTab(ReplayWorkbenchTab.Tools) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReplayOverviewMetricCell(
                            label = stringResource(R.string.reasoning_replay_overview_tool_policy),
                            value = toolsPolicyLabel,
                            valueTone =
                                when (state.toolMode) {
                                    ReplayToolMode.Disabled -> MaiTextTone.WarningText
                                    ReplayToolMode.Custom -> MaiTextTone.AccentText
                                    ReplayToolMode.InheritSource -> MaiTextTone.ScreenContent
                                },
                            modifier = Modifier.weight(1.3f),
                        )
                        ReplayMetricVerticalDivider()
                        ReplayOverviewMetricCell(
                            label = stringResource(R.string.reasoning_replay_overview_tool_active),
                            value = toolsActiveCountLabel,
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item(key = "replay-params-card") {
                MaiCard(
                    title = stringResource(R.string.reasoning_replay_params_title),
                    headerTrailing = {
                        if (paramsDirty && !state.running) {
                            MaiButton(
                                text = stringResource(R.string.reasoning_replay_params_reset),
                                onClick = callbacks.onResetReplayParams,
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    },
                    contentSpacing = MaiSpacing.inline,
                ) {
                    MaiText(
                        text = stringResource(R.string.reasoning_replay_cost_notice, "$toolsPolicyLabel ($toolsActiveCountLabel)"),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.WarningText,
                    )
                    MaiInlineSelect(
                        title = stringResource(R.string.reasoning_replay_model),
                        options = modelOptions,
                        selectedId = state.selectedModel,
                        onSelect = callbacks.onUpdateReplayModel,
                        enabled = !state.running,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaiNumberField(
                            value = state.temperatureText,
                            onValueChange = callbacks.onUpdateReplayTemperature,
                            label = stringResource(R.string.reasoning_replay_temperature),
                            allowDecimal = true,
                            enabled = !state.running,
                            modifier = Modifier.weight(1f),
                        )
                        MaiNumberField(
                            value = state.maxTokensText,
                            onValueChange = callbacks.onUpdateReplayMaxTokens,
                            label = stringResource(R.string.reasoning_replay_max_tokens),
                            allowDecimal = false,
                            enabled = !state.running,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    MaiSlider(
                        value = state.repeatCount.toFloat(),
                        onValueChange = { callbacks.onUpdateReplayRepeatCount(it.roundToInt()) },
                        range = 1f..20f,
                        steps = 18,
                        label = stringResource(R.string.reasoning_replay_repeat_count),
                        valueText = "${state.repeatCount} 次",
                        enabled = !state.running,
                        framed = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MaiDivider(engraved = false)
                    if (state.running) {
                        MaiButton(
                            text = stringResource(R.string.reasoning_replay_stop),
                            onClick = callbacks.onCancelReplayBatch,
                            style = MaiButtonStyle.Danger,
                            icon = MaiIcons.Navigation.close,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        MaiButton(
                            text =
                                if (state.repeatCount > 1) {
                                    stringResource(R.string.reasoning_replay_run_count, state.repeatCount)
                                } else {
                                    stringResource(R.string.reasoning_replay_run)
                                },
                            onClick = callbacks.onRunReplayBatch,
                            enabled = enabledItemCount > 0 && state.selectedModel.isNotBlank(),
                            style = MaiButtonStyle.Primary,
                            icon = MaiIcons.Action.play,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "replay-results-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiText(
                        text = stringResource(R.string.reasoning_replay_results_title),
                        role = MaiTextRole.Subtitle,
                        modifier = Modifier.weight(1f),
                    )
                    if (outcomes.isNotEmpty()) {
                        MaiTag(
                            text = stringResource(R.string.reasoning_replay_results_count, outcomes.size),
                            tone = MaiTagTone.Neutral,
                        )
                    }
                }
            }

            if (state.running) {
                item(key = "replay-progress-banner") {
                    MaiBanner(
                        title = stringResource(R.string.reasoning_replay_progress, state.currentRunIndex, state.repeatCount),
                        status = MaiStatus.Info,
                    )
                }
            }

            if (outcomes.isEmpty() && !state.running) {
                item(key = "replay-results-empty") {
                    MaiRecessedCard(
                        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.field),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MaiText(
                                text = stringResource(R.string.reasoning_replay_results_empty_title),
                                role = MaiTextRole.Label,
                                tone = MaiTextTone.Content,
                            )
                            MaiText(
                                text = stringResource(R.string.reasoning_replay_results_empty_desc),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                }
            } else {
                if (outcomes.isNotEmpty()) {
                    item(key = "replay-summary-scope") {
                        MaiScopePanel(title = stringResource(R.string.reasoning_replay_summary_title)) {
                            val ratePct: Int = ((successCount.toDouble() / outcomes.size.toDouble()) * 100.0).roundToInt()
                            MaiScopeMetricRow(
                                metrics =
                                    listOf(
                                        MaiScopeMetric(
                                            label = stringResource(R.string.reasoning_replay_summary_success_rate),
                                            value = "$successCount/${outcomes.size} ($ratePct%)",
                                            valueColor = if (successCount == outcomes.size) MaiColor.success else MaiColor.warning,
                                        ),
                                        MaiScopeMetric(
                                            label = stringResource(R.string.reasoning_replay_summary_avg_duration),
                                            value = avgDurationMs?.let(::formatReasoningDuration) ?: "--",
                                        ),
                                        MaiScopeMetric(
                                            label = stringResource(R.string.reasoning_replay_summary_avg_tokens),
                                            value = avgTokens?.let(::formatCompactTokens) ?: "--",
                                        ),
                                    ),
                            )
                        }
                    }
                }

                itemsIndexed(outcomes, key = { _, o -> "outcome-${o.runIndex}" }) { _, outcome ->
                    ReplayOutcomeCard(
                        outcome = outcome,
                        canAppend = !state.running,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayOverviewEntryCard(
    icon: io.github.chinokou.maipanel.core.common.icon.MaiIconRef,
    badgeTone: MaiIconBadgeTone,
    title: String,
    ctaLabel: String,
    onClick: () -> Unit,
    screenContent: @Composable () -> Unit,
) {
    MaiCard(
        onClick = onClick,
        contentPadding = PaddingValues(MaiSpacing.card),
        contentSpacing = MaiSpacing.inline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIconBadge(
                icon = icon,
                size = MaiIconBadgeSize.Small,
                tone = badgeTone,
            )
            MaiText(
                text = title,
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MaiText(
                    text = ctaLabel,
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.AccentText,
                )
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.accentText,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        ) {
            screenContent()
        }
    }
}

@Composable
private fun ReplayOverviewMetricCell(
    label: String,
    value: String,
    valueTone: MaiTextTone,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = MaiSpacing.inline / 2),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.ScreenSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MaiText(
            text = value,
            role = MaiTextRole.Subtitle,
            tone = valueTone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReplayMetricVerticalDivider() {
    Box(
        modifier =
            Modifier
                .width(1.dp)
                .height(26.dp)
                .background(MaiColor.divider),
    )
}

@Composable
private fun ReplayOutcomeCard(
    outcome: ReplayRunOutcome,
    canAppend: Boolean,
    callbacks: ReasoningScreenCallbacks,
) {
    MaiCard(
        title = "#${outcome.runIndex} · ${formatShortModelName(outcome.modelName).ifBlank { outcome.modelName }}",
        accentColor = if (outcome.success) MaiColor.success else MaiColor.danger,
        headerTrailing = {
            MaiTag(
                text =
                    stringResource(
                        if (outcome.success) R.string.reasoning_replay_ok else R.string.reasoning_replay_fail,
                    ),
                tone = MaiTagTone.Status(if (outcome.success) MaiStatus.Success else MaiStatus.Danger),
            )
        },
        contentSpacing = MaiSpacing.inline,
    ) {
        val meta: String =
            listOfNotNull(
                outcome.durationMs?.let(::formatReasoningDuration),
                outcome.totalTokens?.let { "${formatCompactTokens(it)} tok" },
                outcome.cacheHitTokens?.takeIf { it > 0 }?.let { "命中 $it" },
            ).joinToString(" · ")
        if (meta.isNotBlank()) {
            MaiText(text = meta, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }
        if (!outcome.errorMessage.isNullOrBlank()) {
            MaiText(text = outcome.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
        }
        outcome.outputItems.forEachIndexed { oIdx, item ->
            ContextItemCard(
                index = oIdx + 1,
                item = item,
                avatars = emptyMap(),
                toolCallTargets = emptyMap(),
                callbacks = callbacks,
            )
        }
        outcome.attempts.forEachIndexed { aIdx, att ->
            GenerationAttemptCard(
                index = aIdx + 1,
                attempt = att,
            )
        }
        if (outcome.success && outcome.outputItems.isNotEmpty() && canAppend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                MaiButton(
                    text = stringResource(R.string.reasoning_replay_append_outputs),
                    onClick = { callbacks.onAppendOutcomeOutputsToReplay(outcome.runIndex) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.add,
                )
            }
        }
    }
}

@Composable
private fun ReplayComposePage(
    state: ReasoningReplayUiState,
    callbacks: ReasoningScreenCallbacks,
    onEditItem: (EditableReplayItem) -> Unit,
    onOpenAddDialog: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollTopMetrics by rememberScrollToTopMetrics(listState)
    val scope = rememberCoroutineScope()

    var selectedRole by rememberSaveable { mutableStateOf("all") }
    var bulkExpandedState by rememberSaveable { mutableStateOf<Boolean?>(false) }
    var expandedOverrides by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    val enabledItemCount: Int = remember(state.items) { state.items.count { it.enabled } }
    val roleCounts: List<Pair<String, Int>> =
        remember(state.items) {
            val map: LinkedHashMap<String, Int> = LinkedHashMap()
            state.items.forEach { item ->
                val role = replayRoleKey(item.roleLabel)
                map[role] = (map[role] ?: 0) + 1
            }
            map.entries.map { it.key to it.value }
        }

    val visibleItems: List<Pair<Int, EditableReplayItem>> =
        remember(state.items, selectedRole) {
            state.items.mapIndexedNotNull { idx, item ->
                if (selectedRole == "all" || replayRoleKey(item.roleLabel) == selectedRole) {
                    (idx + 1) to item
                } else {
                    null
                }
            }
        }

    val allVisibleCollapsed: Boolean =
        remember(visibleItems, bulkExpandedState, expandedOverrides) {
            visibleItems.all { (_, item) -> !(expandedOverrides[item.id] ?: bulkExpandedState ?: false) }
        }
    val nextActionIsExpand: Boolean = allVisibleCollapsed
    val canDragReorder: Boolean = selectedRole == "all" && !state.running && state.items.size > 1

    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.reasoning_replay_compose_title),
                onBack = { callbacks.onSwitchReplayTab(ReplayWorkbenchTab.Overview) },
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Action.refresh,
                        contentDescription = stringResource(R.string.reasoning_replay_reset_items),
                        enabled = !state.running && state.items != state.initialItems,
                        onClick = callbacks.onResetReplayItems,
                    )
                },
            )
        },
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomInset: Dp = padding.calculateBottomPadding()

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(layoutDirection),
                        end = padding.calculateEndPadding(layoutDirection),
                    ),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaiColor.surface)
                        .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReplayRoleFilterChip(
                        label = "全部 ${state.items.size}",
                        selected = selectedRole == "all",
                        onClick = { selectedRole = "all" },
                    )
                    roleCounts.forEach { (role, count) ->
                        ReplayRoleFilterChip(
                            label = "$role $count",
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                        )
                    }
                }
                MaiCompactActionButton(
                    icon = if (nextActionIsExpand) MaiIcons.Navigation.expand else MaiIcons.Navigation.collapse,
                    contentDescription =
                        stringResource(
                            if (nextActionIsExpand) R.string.reasoning_detail_expand_all else R.string.reasoning_detail_collapse_all,
                        ),
                    onClick = {
                        bulkExpandedState = nextActionIsExpand
                        expandedOverrides = emptyMap()
                    },
                )
            }
            MaiDivider()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.items.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MaiEmptyState(
                            title = "暂无请求 Context Item",
                            description = "点击下方新增条目添加系统提示、用户消息或工具调用。",
                            icon = MaiIcons.Domain.chat,
                        )
                    }
                } else {
                    MaiReorderableLazyColumn(
                        scopeKey = "replay-compose-${state.sourcePath.orEmpty()}-$selectedRole",
                        items = visibleItems,
                        keyOf = { (_, item) -> item.id },
                        onReorder = { orderedIds ->
                            if (selectedRole == "all") {
                                callbacks.onReorderReplayItems(orderedIds)
                            }
                        },
                        listState = listState,
                        dragEnabled = canDragReorder,
                        onMoveUp = if (canDragReorder) ({ id -> callbacks.onMoveReplayItem(id, -1) }) else null,
                        onMoveDown = if (canDragReorder) ({ id -> callbacks.onMoveReplayItem(id, +1) }) else null,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = MaiSpacing.page,
                                top = MaiSpacing.inline,
                                end = MaiSpacing.page,
                                bottom = 72.dp,
                            ),
                        itemSpacing = MaiSpacing.inline,
                    ) { idx, (origIdx, item), dragState ->
                        val displayIndex: Int = if (selectedRole == "all") idx + 1 else origIdx
                        val expanded: Boolean = expandedOverrides[item.id] ?: bulkExpandedState ?: false
                        ReplayContextItemCard(
                            index = displayIndex,
                            item = item,
                            expanded = expanded,
                            editable = !state.running,
                            dragState = dragState,
                            onToggleExpand = {
                                expandedOverrides = expandedOverrides + (item.id to !expanded)
                            },
                            onEdit = { onEditItem(item) },
                            onToggleEnabled = { callbacks.onToggleReplayItemEnabled(item.id) },
                            onDuplicate = { callbacks.onDuplicateReplayItem(item.id) },
                            onDelete = { callbacks.onRemoveReplayItem(item.id) },
                        )
                    }

                    MaiScrollToTopButton(
                        progress = scrollTopMetrics.progress,
                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                        contentDescription = stringResource(CoreUiR.string.mai_scroll_to_top),
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = MaiSpacing.page, bottom = MaiSpacing.field),
                    )
                }
            }

            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Bottom,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MaiDivider(engraved = false)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = MaiSpacing.page,
                                    end = MaiSpacing.page,
                                    top = 8.dp,
                                    bottom = 8.dp + bottomInset,
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MaiText(
                            text =
                                if (selectedRole == "all") {
                                    stringResource(R.string.reasoning_replay_compose_footer_hint, enabledItemCount, state.items.size)
                                } else {
                                    stringResource(
                                        R.string.reasoning_replay_compose_footer_filtered,
                                        visibleItems.size,
                                        state.items.size,
                                    )
                                },
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        MaiButton(
                            text = stringResource(R.string.reasoning_replay_add_item),
                            onClick = onOpenAddDialog,
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Small,
                            icon = MaiIcons.Action.add,
                            enabled = !state.running,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayContextItemCard(
    index: Int,
    item: EditableReplayItem,
    expanded: Boolean,
    editable: Boolean,
    dragState: MaiReorderableItemState,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val chevronRotation: Float by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "replayItemChevronRotation",
    )

    val isSystem: Boolean = item.itemType == "SystemMessageItem"
    val isToolCall: Boolean = item.itemType == "FunctionCallItem"
    val isToolOutput: Boolean = item.itemType == "FunctionCallOutputItem"
    val parsedBlocks: List<ParsedNaturalBlock> =
        remember(item.textContent, item.itemType, item.jsonMode) {
            if (isToolCall || isToolOutput || item.jsonMode || item.textContent.isBlank()) {
                emptyList()
            } else {
                ReasoningSchemaParser.parseNaturalTextBlocks(item.textContent)
            }
        }
    val messageBlocks: List<ParsedNaturalBlock.MessageBlock> =
        remember(parsedBlocks) { parsedBlocks.filterIsInstance<ParsedNaturalBlock.MessageBlock>() }

    val formattedAssistantJson: String? =
        remember(item.textContent, item.itemType, item.jsonMode) {
            if (item.itemType == "AssistantMessageItem" && !item.jsonMode) {
                ReasoningSchemaParser.extractStandaloneJsonDocument(item.textContent)?.prettyText
            } else {
                null
            }
        }
    val formattedOutputJson: String? =
        remember(item.textContent, isToolOutput) {
            if (!isToolOutput) {
                null
            } else {
                ReasoningSchemaParser.extractStandaloneJsonDocument(item.textContent)?.prettyText
            }
        }
    val formattedToolArgsJson: String =
        remember(item.toolArgsJson, isToolCall) {
            if (!isToolCall) {
                ""
            } else {
                ReasoningSchemaParser.formatJsonForEditor(item.toolArgsJson).getOrElse { item.toolArgsJson }
            }
        }

    val collapsedTextPreview: String =
        when {
            isToolCall -> item.toolName.ifBlank { "tool" }
            messageBlocks.isNotEmpty() -> ""
            isSystem && item.textContent.isNotBlank() -> stringResource(R.string.reasoning_detail_system_summary, item.textContent.length)
            item.textContent.isNotBlank() -> item.textContent.replace('\n', ' ').trim()
            item.images.isNotEmpty() -> stringResource(R.string.reasoning_detail_images_summary, item.images.size)
            else -> item.rawJson.replace('\n', ' ').trim()
        }

    val accentColor: Color =
        when {
            dragState.isDragging -> MaiColor.accent
            item.enabled -> replayRoleColor(item.roleLabel)
            else -> MaiColor.border
        }

    MaiCard(
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 10.dp),
        contentSpacing = 0.dp,
        modifier = if (dragState.isDragging) Modifier.border(1.5.dp, MaiColor.accent, MaiShape.card) else Modifier,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .alpha(if (item.enabled) 1f else 0.55f)
                    .clip(MaiShape.field)
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .padding(vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiText(text = "#$index", role = MaiTextRole.Number, tone = MaiTextTone.Secondary)
            MaiTag(
                text = if (isToolCall) "function call" else item.roleLabel,
                tone = MaiTagTone.Neutral,
            )
            if (isToolOutput && item.toolName.isNotBlank()) {
                MaiTag(text = item.toolName, tone = MaiTagTone.Accent)
            }
            if (isToolCall) {
                MaiText(
                    text = item.toolName.ifBlank { "tool" },
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else if (!expanded && messageBlocks.isNotEmpty()) {
                CollapsedMessageHeaderPreview(messageBlocks = messageBlocks)
            } else if (!expanded && collapsedTextPreview.isNotBlank()) {
                MaiText(
                    text = collapsedTextPreview,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (!item.enabled) {
                MaiTag(
                    text = stringResource(R.string.reasoning_replay_disabled_badge),
                    tone = MaiTagTone.Status(MaiStatus.Warning),
                )
            }
            if (dragState.dragEnabled) {
                MaiDragHandleGrip(modifier = dragState.dragHandleModifier)
            }
            MaiIcon(
                ref = MaiIcons.Navigation.expand,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp).rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().alpha(if (item.enabled) 1f else 0.65f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    when {
                        item.jsonMode -> {
                            MaiJsonView(jsonText = item.rawJson)
                        }

                        isToolCall -> {
                            if (item.toolCallId.isNotBlank()) {
                                MaiText(
                                    text = "call_id: ${item.toolCallId}",
                                    role = MaiTextRole.Code,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            MaiJsonView(jsonText = formattedToolArgsJson.ifBlank { "{}" })
                        }

                        isToolOutput -> {
                            if (!item.toolOutputSuccess || item.toolCallId.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!item.toolOutputSuccess) {
                                        MaiTag(
                                            text = stringResource(R.string.reasoning_replay_fail),
                                            tone = MaiTagTone.Status(MaiStatus.Danger),
                                        )
                                    }
                                    if (item.toolCallId.isNotBlank()) {
                                        MaiText(
                                            text = "call_id: ${item.toolCallId}",
                                            role = MaiTextRole.Code,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }
                            if (formattedOutputJson != null) {
                                MaiJsonView(jsonText = formattedOutputJson)
                            } else {
                                MaiText(
                                    text = item.textContent.ifBlank { "(空返回)" },
                                    role = MaiTextRole.Code,
                                    tone = MaiTextTone.Content,
                                )
                            }
                        }

                        formattedAssistantJson != null -> {
                            MaiJsonView(jsonText = formattedAssistantJson)
                        }

                        parsedBlocks.isNotEmpty() -> {
                            NaturalTextBlocksView(
                                blocks = parsedBlocks,
                                avatars = emptyMap(),
                                headerTime = "",
                                monospacePlain = false,
                            )
                        }

                        else -> {
                            MaiText(
                                text = item.textContent.ifBlank { "(空内容)" },
                                role = MaiTextRole.Body,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }

                    if (item.images.isNotEmpty()) {
                        MaiText(
                            text = stringResource(R.string.reasoning_detail_images_summary, item.images.size),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }

                MaiDivider(engraved = false)

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_replay_action_edit),
                        icon = MaiIcons.Action.edit,
                        onClick = onEdit,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                    MaiButton(
                        text =
                            stringResource(
                                if (item.enabled) R.string.reasoning_replay_action_disable else R.string.reasoning_replay_action_enable,
                            ),
                        icon = if (item.enabled) MaiIcons.Action.hide else MaiIcons.Action.show,
                        onClick = onToggleEnabled,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                    MaiButton(
                        text = stringResource(R.string.reasoning_replay_duplicate_item),
                        icon = MaiIcons.Action.copy,
                        onClick = onDuplicate,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                    MaiButton(
                        text = stringResource(R.string.reasoning_replay_remove_item),
                        icon = MaiIcons.Action.delete,
                        onClick = onDelete,
                        style = MaiButtonStyle.Danger,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayAddItemDialog(
    existingItems: List<EditableReplayItem>,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirmAdd: (EditableReplayItem, Int) -> Unit,
) {
    val tempId: String = remember { "custom-${UUID.randomUUID().toString().take(6)}" }
    var draft by remember {
        mutableStateOf(ReasoningSchemaParser.createTemplateReplayItem("UserMessageItem", tempId))
    }
    var positionMode by remember { mutableStateOf(ReplayInsertPositionMode.End) }
    var customPosition by remember { mutableIntStateOf(existingItems.size + 1) }
    var inputMode by remember { mutableStateOf(ReplayAddInputMode.Form) }
    var msgUser by remember { mutableStateOf("用户") }
    var msgTime by remember { mutableStateOf(LocalTime.now().format(MESSAGE_TIME_FMT)) }
    var msgId by remember { mutableStateOf("m_${UUID.randomUUID().toString().take(6)}") }
    var msgBody by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf<String?>(null) }
    val codeState: TextFieldState = remember { TextFieldState(draft.rawJson) }

    val maxInsertPos: Int = existingItems.size + 1
    val clampedCustomPos: Int = customPosition.coerceIn(1, maxInsertPos)

    fun buildStructuredMessageText(): String {
        val attrs =
            buildList {
                if (msgId.isNotBlank()) add("msg_id=\"${escapeXmlAttr(msgId.trim())}\"")
                if (msgTime.isNotBlank()) add("time=\"${escapeXmlAttr(msgTime.trim())}\"")
                if (msgUser.isNotBlank()) add("user=\"${escapeXmlAttr(msgUser.trim())}\"")
            }.joinToString(" ")
        val openTag = if (attrs.isNotBlank()) "<message $attrs>" else "<message>"
        return "$openTag${msgBody.trim()}</message>"
    }

    fun switchInputMode(target: ReplayAddInputMode) {
        if (target == inputMode) return
        if (target == ReplayAddInputMode.RawJson) {
            val prepared: EditableReplayItem =
                if (inputMode == ReplayAddInputMode.MessageBlock && draft.itemType == "UserMessageItem") {
                    draft.copy(textContent = buildStructuredMessageText())
                } else {
                    draft
                }
            val pretty: String = ReasoningSchemaParser.syncReplayItemToPrettyJson(prepared)
            draft = prepared.copy(rawJson = pretty, jsonMode = true)
            codeState.setTextAndPlaceCursorAtEnd(pretty)
            dialogError = null
            inputMode = ReplayAddInputMode.RawJson
        } else if (inputMode == ReplayAddInputMode.RawJson) {
            ReasoningSchemaParser
                .parseReplayItemFromJson(
                    rawJson = codeState.text.toString(),
                    fallbackId = draft.id,
                    enabled = true,
                ).onSuccess { parsed ->
                    draft = parsed.copy(jsonMode = false)
                    dialogError = null
                    inputMode =
                        if (target == ReplayAddInputMode.MessageBlock && parsed.itemType != "UserMessageItem") {
                            ReplayAddInputMode.Form
                        } else {
                            target
                        }
                }.onFailure { err ->
                    dialogError = err.message ?: "JSON 语法无效"
                }
        } else {
            if (inputMode == ReplayAddInputMode.MessageBlock && target == ReplayAddInputMode.Form) {
                draft = draft.copy(textContent = buildStructuredMessageText())
            }
            dialogError = null
            inputMode = target
        }
    }

    MaiDialogContent(
        title = stringResource(R.string.reasoning_replay_add_item_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (inputMode != ReplayAddInputMode.RawJson) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MaiText(
                            text = stringResource(R.string.reasoning_replay_item_type_label),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            REPLAY_ITEM_TYPES.forEach { (typeKey, typeLabel) ->
                                val selected: Boolean = draft.itemType == typeKey
                                ReplayRoleFilterChip(
                                    label = typeLabel,
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            val template = ReasoningSchemaParser.createTemplateReplayItem(typeKey, draft.id)
                                            draft = template
                                            if (typeKey != "UserMessageItem" && inputMode == ReplayAddInputMode.MessageBlock) {
                                                inputMode = ReplayAddInputMode.Form
                                            }
                                            dialogError = null
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaiText(
                        text = stringResource(R.string.reasoning_replay_insert_position_label),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiSegmentedBar(
                        options =
                            listOf(
                                MaiSegmentedOption(
                                    ReplayInsertPositionMode.End.name,
                                    stringResource(R.string.reasoning_replay_insert_pos_end),
                                ),
                                MaiSegmentedOption(
                                    ReplayInsertPositionMode.Start.name,
                                    stringResource(R.string.reasoning_replay_insert_pos_start),
                                ),
                                MaiSegmentedOption(
                                    ReplayInsertPositionMode.Custom.name,
                                    stringResource(R.string.reasoning_replay_insert_pos_custom),
                                ),
                            ),
                        selectedId = positionMode.name,
                        onSelect = { id ->
                            ReplayInsertPositionMode.entries.firstOrNull { it.name == id }?.let { positionMode = it }
                        },
                        compact = true,
                    )

                    if (positionMode == ReplayInsertPositionMode.Custom) {
                        MaiRecessedCard(
                            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 8.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MaiButton(
                                        text = "−",
                                        onClick = { customPosition = (clampedCustomPos - 1).coerceAtLeast(1) },
                                        enabled = clampedCustomPos > 1,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                    MaiText(
                                        text =
                                            stringResource(
                                                R.string.reasoning_replay_insert_pos_preview,
                                                clampedCustomPos,
                                                maxInsertPos,
                                            ),
                                        role = MaiTextRole.Label,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    MaiButton(
                                        text = "+",
                                        onClick = { customPosition = (clampedCustomPos + 1).coerceAtMost(maxInsertPos) },
                                        enabled = clampedCustomPos < maxInsertPos,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                                val neighborHint: String =
                                    remember(existingItems, clampedCustomPos) {
                                        val prev = existingItems.getOrNull(clampedCustomPos - 2)
                                        val next = existingItems.getOrNull(clampedCustomPos - 1)
                                        when {
                                            prev == null && next == null -> {
                                                "列表当前为空，将作为首条插入"
                                            }

                                            prev == null && next != null -> {
                                                "将插入到 #1 [${next.roleLabel}] 之前"
                                            }

                                            next == null && prev != null -> {
                                                "将追加到 #${existingItems.size} [${prev.roleLabel}] 之后"
                                            }

                                            prev != null && next != null -> {
                                                "位于 #${clampedCustomPos - 1} [${prev.roleLabel}] 与原 #$clampedCustomPos [${next.roleLabel}] 之间"
                                            }

                                            else -> {
                                                ""
                                            }
                                        }
                                    }
                                MaiText(
                                    text = neighborHint,
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                val modeOptions: List<MaiSegmentedOption> =
                    if (draft.itemType == "UserMessageItem") {
                        listOf(
                            MaiSegmentedOption(
                                ReplayAddInputMode.Form.name,
                                stringResource(R.string.reasoning_replay_add_mode_plain),
                            ),
                            MaiSegmentedOption(
                                ReplayAddInputMode.MessageBlock.name,
                                stringResource(R.string.reasoning_replay_add_mode_message),
                            ),
                            MaiSegmentedOption(
                                ReplayAddInputMode.RawJson.name,
                                stringResource(R.string.reasoning_replay_mode_json),
                            ),
                        )
                    } else {
                        listOf(
                            MaiSegmentedOption(
                                ReplayAddInputMode.Form.name,
                                stringResource(R.string.reasoning_replay_mode_form),
                            ),
                            MaiSegmentedOption(
                                ReplayAddInputMode.RawJson.name,
                                stringResource(R.string.reasoning_replay_mode_json),
                            ),
                        )
                    }

                MaiSegmentedBar(
                    options = modeOptions,
                    selectedId = inputMode.name,
                    onSelect = { id ->
                        ReplayAddInputMode.entries.firstOrNull { it.name == id }?.let(::switchInputMode)
                    },
                    compact = true,
                )

                dialogError?.let { err ->
                    MaiBanner(title = err, status = MaiStatus.Danger)
                }

                when (inputMode) {
                    ReplayAddInputMode.RawJson -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = "${codeState.text.length} 字符",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                modifier = Modifier.weight(1f),
                            )
                            MaiButton(
                                text = stringResource(R.string.reasoning_replay_format_json),
                                onClick = {
                                    ReasoningSchemaParser
                                        .formatJsonForEditor(codeState.text.toString())
                                        .onSuccess { pretty ->
                                            codeState.setTextAndPlaceCursorAtEnd(pretty)
                                            dialogError = null
                                        }.onFailure { err ->
                                            dialogError = err.message ?: "JSON 语法错误"
                                        }
                                },
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                        MaiRecessedCard {
                            MaiCodeEditor(
                                state = codeState,
                                language = CodeLanguage.Json,
                                readOnly = !enabled,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 260.dp),
                            )
                        }
                    }

                    ReplayAddInputMode.MessageBlock -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MaiTextField(
                                value = msgUser,
                                onValueChange = { msgUser = it },
                                label = stringResource(R.string.reasoning_replay_msg_user),
                                labelPlacement = MaiFieldLabelPlacement.Above,
                                enabled = enabled,
                                modifier = Modifier.weight(1f),
                            )
                            MaiTextField(
                                value = msgTime,
                                onValueChange = { msgTime = it },
                                label = stringResource(R.string.reasoning_replay_msg_time),
                                labelPlacement = MaiFieldLabelPlacement.Above,
                                enabled = enabled,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        MaiTextField(
                            value = msgId,
                            onValueChange = { msgId = it },
                            label = stringResource(R.string.reasoning_replay_msg_id),
                            labelPlacement = MaiFieldLabelPlacement.Above,
                            enabled = enabled,
                        )
                        MaiTextField(
                            value = msgBody,
                            onValueChange = { msgBody = it },
                            label = stringResource(R.string.reasoning_replay_msg_body),
                            labelPlacement = MaiFieldLabelPlacement.Above,
                            minLines = 4,
                            maxLines = 10,
                            enabled = enabled,
                        )
                    }

                    ReplayAddInputMode.Form -> {
                        ReplayItemFormFields(
                            draft = draft,
                            enabled = enabled,
                            onDraftChange = { draft = it },
                            onError = { dialogError = it },
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.reasoning_replay_cancel_edit),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.reasoning_replay_add_item_confirm),
                enabled = enabled,
                style = MaiButtonStyle.Primary,
                onClick = {
                    val targetIndex: Int =
                        when (positionMode) {
                            ReplayInsertPositionMode.Start -> 0
                            ReplayInsertPositionMode.End -> existingItems.size
                            ReplayInsertPositionMode.Custom -> (clampedCustomPos - 1).coerceIn(0, existingItems.size)
                        }
                    when (inputMode) {
                        ReplayAddInputMode.RawJson -> {
                            ReasoningSchemaParser
                                .parseReplayItemFromJson(
                                    rawJson = codeState.text.toString(),
                                    fallbackId = draft.id,
                                    enabled = true,
                                ).onSuccess { parsed ->
                                    onConfirmAdd(parsed.copy(jsonMode = true), targetIndex)
                                }.onFailure { err ->
                                    dialogError = err.message ?: "JSON 语法无效，无法添加"
                                }
                        }

                        ReplayAddInputMode.MessageBlock -> {
                            val updated = draft.copy(textContent = buildStructuredMessageText(), jsonMode = false, jsonError = null)
                            val syncedJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(updated)
                            onConfirmAdd(updated.copy(rawJson = syncedJson), targetIndex)
                        }

                        ReplayAddInputMode.Form -> {
                            val syncedJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(draft)
                            onConfirmAdd(draft.copy(rawJson = syncedJson, jsonMode = false, jsonError = null), targetIndex)
                        }
                    }
                },
            )
        },
    )
}

@Composable
private fun ReplayItemEditDialog(
    initialItem: EditableReplayItem,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (EditableReplayItem) -> Unit,
) {
    var draft by remember(initialItem.id) { mutableStateOf(initialItem) }
    var inJsonMode by remember(initialItem.id) { mutableStateOf(initialItem.jsonMode) }
    var dialogError by remember(initialItem.id) { mutableStateOf<String?>(null) }
    val codeState: TextFieldState = remember(initialItem.id) { TextFieldState(initialItem.rawJson) }

    fun syncFormAndSwitchToJson() {
        val synced =
            draft.copy(
                rawJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(draft),
                jsonMode = true,
            )
        draft = synced
        codeState.setTextAndPlaceCursorAtEnd(synced.rawJson)
        dialogError = null
        inJsonMode = true
    }

    fun switchJsonToForm() {
        val parsed =
            ReasoningSchemaParser.parseReplayItemFromJson(
                rawJson = codeState.text.toString(),
                fallbackId = draft.id,
                enabled = draft.enabled,
            )
        parsed
            .onSuccess { updated ->
                draft = updated.copy(jsonMode = false)
                dialogError = null
                inJsonMode = false
            }.onFailure { err ->
                dialogError = err.message ?: "JSON 语法无效"
            }
    }

    MaiDialogContent(
        title = stringResource(R.string.reasoning_replay_edit_item_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiTag(text = draft.roleLabel, tone = MaiTagTone.Accent)
                    Spacer(modifier = Modifier.weight(1f))
                    MaiButton(
                        text =
                            stringResource(
                                if (inJsonMode) R.string.reasoning_replay_mode_form else R.string.reasoning_replay_mode_json,
                            ),
                        onClick = {
                            if (inJsonMode) switchJsonToForm() else syncFormAndSwitchToJson()
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }

                if (!inJsonMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        REPLAY_ITEM_TYPES.forEach { (typeKey, typeLabel) ->
                            val selected = draft.itemType == typeKey
                            ReplayRoleFilterChip(
                                label = typeLabel,
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        val nextTemplate =
                                            ReasoningSchemaParser.createTemplateReplayItem(typeKey, draft.id)
                                        draft =
                                            draft.copy(
                                                itemType = nextTemplate.itemType,
                                                roleLabel = nextTemplate.roleLabel,
                                                toolCallId = draft.toolCallId.ifBlank { nextTemplate.toolCallId },
                                                toolName = draft.toolName.ifBlank { nextTemplate.toolName },
                                                toolArgsJson =
                                                    if (typeKey == "FunctionCallItem" && draft.toolArgsJson == "{}") {
                                                        nextTemplate.toolArgsJson
                                                    } else {
                                                        draft.toolArgsJson
                                                    },
                                            )
                                    }
                                },
                            )
                        }
                    }
                }

                dialogError?.let { err ->
                    MaiBanner(title = err, status = MaiStatus.Danger)
                }

                if (inJsonMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = "${codeState.text.length} 字符",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.weight(1f),
                        )
                        MaiButton(
                            text = stringResource(R.string.reasoning_replay_format_json),
                            onClick = {
                                ReasoningSchemaParser
                                    .formatJsonForEditor(codeState.text.toString())
                                    .onSuccess { pretty ->
                                        codeState.setTextAndPlaceCursorAtEnd(pretty)
                                        dialogError = null
                                    }.onFailure { err ->
                                        dialogError = err.message ?: "JSON 语法错误"
                                    }
                            },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                        )
                    }
                    MaiRecessedCard {
                        MaiCodeEditor(
                            state = codeState,
                            language = CodeLanguage.Json,
                            readOnly = !enabled,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 300.dp),
                        )
                    }
                } else {
                    ReplayItemFormFields(
                        draft = draft,
                        enabled = enabled,
                        onDraftChange = { draft = it },
                        onError = { dialogError = it },
                    )
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.reasoning_replay_cancel_edit),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.reasoning_replay_save_edit),
                enabled = enabled,
                onClick = {
                    if (inJsonMode) {
                        val raw = codeState.text.toString()
                        val parsed =
                            ReasoningSchemaParser.parseReplayItemFromJson(
                                rawJson = raw,
                                fallbackId = draft.id,
                                enabled = draft.enabled,
                            )
                        parsed
                            .onSuccess { updated ->
                                onSave(updated.copy(jsonMode = true))
                            }.onFailure { err ->
                                dialogError = err.message ?: "JSON 语法无效，无法保存"
                            }
                    } else {
                        val syncedJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(draft)
                        onSave(draft.copy(rawJson = syncedJson, jsonMode = false, jsonError = null))
                    }
                },
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun ReplayItemFormFields(
    draft: EditableReplayItem,
    enabled: Boolean,
    onDraftChange: (EditableReplayItem) -> Unit,
    onError: (String?) -> Unit,
) {
    when (draft.itemType) {
        "FunctionCallItem" -> {
            MaiTextField(
                value = draft.toolCallId,
                onValueChange = { onDraftChange(draft.copy(toolCallId = it)) },
                label = stringResource(R.string.reasoning_replay_tool_call_id),
                labelPlacement = MaiFieldLabelPlacement.Above,
                enabled = enabled,
            )
            MaiTextField(
                value = draft.toolName,
                onValueChange = { onDraftChange(draft.copy(toolName = it)) },
                label = stringResource(R.string.reasoning_replay_tool_name),
                labelPlacement = MaiFieldLabelPlacement.Above,
                enabled = enabled,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                MaiButton(
                    text = stringResource(R.string.reasoning_replay_format_json),
                    onClick = {
                        ReasoningSchemaParser
                            .formatJsonForEditor(draft.toolArgsJson)
                            .onSuccess { pretty ->
                                onDraftChange(draft.copy(toolArgsJson = pretty))
                                onError(null)
                            }.onFailure { err ->
                                onError(err.message ?: "参数 JSON 无效")
                            }
                    },
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
            MaiTextField(
                value = draft.toolArgsJson,
                onValueChange = { onDraftChange(draft.copy(toolArgsJson = it)) },
                label = stringResource(R.string.reasoning_replay_tool_args_json),
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 5,
                maxLines = 12,
                enabled = enabled,
            )
        }

        "FunctionCallOutputItem" -> {
            MaiTextField(
                value = draft.toolCallId,
                onValueChange = { onDraftChange(draft.copy(toolCallId = it)) },
                label = stringResource(R.string.reasoning_replay_tool_call_id),
                labelPlacement = MaiFieldLabelPlacement.Above,
                enabled = enabled,
            )
            MaiTextField(
                value = draft.toolName,
                onValueChange = { onDraftChange(draft.copy(toolName = it)) },
                label = stringResource(R.string.reasoning_replay_tool_name),
                labelPlacement = MaiFieldLabelPlacement.Above,
                enabled = enabled,
            )
            MaiSwitch(
                checked = draft.toolOutputSuccess,
                onCheckedChange = { onDraftChange(draft.copy(toolOutputSuccess = it)) },
                label = stringResource(R.string.reasoning_replay_tool_output_success),
                enabled = enabled,
            )
            MaiTextField(
                value = draft.textContent,
                onValueChange = { onDraftChange(draft.copy(textContent = it)) },
                label = stringResource(R.string.reasoning_replay_item_text_label, draft.textContent.length),
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 5,
                maxLines = 12,
                enabled = enabled,
            )
        }

        else -> {
            if (draft.itemType == "UserMessageItem") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_replay_insert_msg_template),
                        onClick = {
                            val snippet = "<message user=\"用户\" time=\"12:00:00\" msg_id=\"m_${draft.id}\"></message>"
                            val next =
                                if (draft.textContent.isBlank()) snippet else "${draft.textContent}\n$snippet"
                            onDraftChange(draft.copy(textContent = next))
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = enabled,
                    )
                }
            }
            MaiTextField(
                value = draft.textContent,
                onValueChange = { onDraftChange(draft.copy(textContent = it)) },
                label = stringResource(R.string.reasoning_replay_item_text_label, draft.textContent.length),
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 6,
                maxLines = 16,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun ReplayToolsPage(
    state: ReasoningReplayUiState,
    callbacks: ReasoningScreenCallbacks,
    onEditTool: (EditableReplayToolDef) -> Unit,
) {
    MaiScaffold(
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.reasoning_replay_tools_title),
                onBack = { callbacks.onSwitchReplayTab(ReplayWorkbenchTab.Overview) },
            )
        },
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomInset: Dp = padding.calculateBottomPadding()

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(layoutDirection),
                        end = padding.calculateEndPadding(layoutDirection),
                    ),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaiColor.surface)
                        .padding(horizontal = MaiSpacing.page, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaiSegmentedBar(
                    options =
                        listOf(
                            MaiSegmentedOption(
                                ReplayToolMode.InheritSource.name,
                                stringResource(R.string.reasoning_replay_tool_mode_inherit),
                            ),
                            MaiSegmentedOption(
                                ReplayToolMode.Custom.name,
                                stringResource(R.string.reasoning_replay_tool_mode_custom),
                            ),
                            MaiSegmentedOption(
                                ReplayToolMode.Disabled.name,
                                stringResource(R.string.reasoning_replay_tool_mode_disabled),
                            ),
                        ),
                    selectedId = state.toolMode.name,
                    onSelect = { id ->
                        ReplayToolMode.entries.firstOrNull { it.name == id }?.let(callbacks.onUpdateReplayToolMode)
                    },
                    compact = true,
                )
                when (state.toolMode) {
                    ReplayToolMode.InheritSource -> {
                        MaiText(
                            text = stringResource(R.string.reasoning_replay_tool_inherit_hint),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }

                    ReplayToolMode.Disabled -> {
                        MaiText(
                            text = stringResource(R.string.reasoning_replay_tool_disabled_hint),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.WarningText,
                        )
                    }

                    ReplayToolMode.Custom -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MaiText(
                                text = "已启用 ${state.tools.count { it.enabled }} / ${state.tools.size} 个工具",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = stringResource(R.string.reasoning_replay_add_tool),
                                onClick = {
                                    val created = callbacks.onAddBlankReplayTool()
                                    onEditTool(created)
                                },
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                icon = MaiIcons.Action.add,
                                enabled = !state.running,
                            )
                        }
                    }
                }
            }
            MaiDivider()

            if (state.toolMode != ReplayToolMode.Disabled) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding =
                        PaddingValues(
                            start = MaiSpacing.page,
                            top = MaiSpacing.inline,
                            end = MaiSpacing.page,
                            bottom = MaiSpacing.inline + bottomInset,
                        ),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    itemsIndexed(state.tools, key = { _, tool -> tool.id }) { _, tool ->
                        ReplayToolFoldCard(
                            tool = tool,
                            toolMode = state.toolMode,
                            editable = !state.running,
                            onEdit = { onEditTool(tool) },
                            onToggleEnabled = { callbacks.onToggleReplayToolEnabled(tool.id) },
                            onDelete = { callbacks.onRemoveReplayTool(tool.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayToolFoldCard(
    tool: EditableReplayToolDef,
    toolMode: ReplayToolMode,
    editable: Boolean,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by rememberSaveable("replay-tool-${tool.id}") { mutableStateOf(false) }
    val chevronRotation: Float by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "replayToolChevronRotation",
    )
    val visuallyEnabled: Boolean = tool.enabled || toolMode == ReplayToolMode.InheritSource

    MaiCard(
        accentColor = if (tool.enabled && toolMode == ReplayToolMode.Custom) MaiColor.accent else MaiColor.border,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 10.dp),
        contentSpacing = 0.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .alpha(if (visuallyEnabled) 1f else 0.55f)
                    .clip(MaiShape.field)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MaiText(
                    text = tool.name,
                    role = MaiTextRole.Subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (tool.description.isNotBlank()) {
                    MaiText(
                        text = tool.description,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = if (expanded) 4 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (tool.parameters.isNotEmpty()) {
                MaiTag(
                    text = stringResource(R.string.reasoning_detail_tool_params_count, tool.parameters.size),
                    tone = MaiTagTone.Neutral,
                )
            }
            if (!visuallyEnabled) {
                MaiTag(
                    text = stringResource(R.string.reasoning_replay_disabled_badge),
                    tone = MaiTagTone.Status(MaiStatus.Warning),
                )
            }
            MaiIcon(
                ref = MaiIcons.Navigation.expand,
                contentDescription = null,
                tint = MaiColor.contentSecondary,
                modifier = Modifier.size(16.dp).rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiJsonView(jsonText = tool.rawJson)
                MaiDivider(engraved = false)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_replay_action_edit),
                        icon = MaiIcons.Action.edit,
                        onClick = onEdit,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                    MaiButton(
                        text =
                            stringResource(
                                if (tool.enabled) R.string.reasoning_replay_action_disable else R.string.reasoning_replay_action_enable,
                            ),
                        icon = if (tool.enabled) MaiIcons.Action.hide else MaiIcons.Action.show,
                        onClick = onToggleEnabled,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        enabled = editable,
                    )
                    if (toolMode == ReplayToolMode.Custom) {
                        MaiButton(
                            text = stringResource(R.string.reasoning_replay_remove_item),
                            icon = MaiIcons.Action.delete,
                            onClick = onDelete,
                            style = MaiButtonStyle.Danger,
                            size = MaiButtonSize.Small,
                            enabled = editable,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayToolEditDialog(
    initialTool: EditableReplayToolDef,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (EditableReplayToolDef) -> Unit,
) {
    var rawMode by remember(initialTool.id) { mutableStateOf(true) }
    var dialogError by remember(initialTool.id) { mutableStateOf<String?>(null) }
    val codeState: TextFieldState = remember(initialTool.id) { TextFieldState(initialTool.rawJson) }
    var previewJsonText by remember(initialTool.id) { mutableStateOf(initialTool.rawJson) }

    MaiDialogContent(
        title = stringResource(R.string.reasoning_replay_edit_tool_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiText(
                        text = initialTool.name,
                        role = MaiTextRole.Label,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text =
                            stringResource(
                                if (rawMode) R.string.reasoning_replay_mode_preview else R.string.reasoning_replay_mode_json,
                            ),
                        onClick = {
                            if (rawMode) {
                                ReasoningSchemaParser
                                    .formatJsonForEditor(codeState.text.toString())
                                    .onSuccess { pretty ->
                                        previewJsonText = pretty
                                        dialogError = null
                                        rawMode = false
                                    }.onFailure { err ->
                                        dialogError = err.message ?: "JSON 无效"
                                    }
                            } else {
                                rawMode = true
                            }
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                    if (rawMode) {
                        MaiButton(
                            text = stringResource(R.string.reasoning_replay_format_json),
                            onClick = {
                                ReasoningSchemaParser
                                    .formatJsonForEditor(codeState.text.toString())
                                    .onSuccess { pretty ->
                                        codeState.setTextAndPlaceCursorAtEnd(pretty)
                                        dialogError = null
                                    }.onFailure { err ->
                                        dialogError = err.message ?: "JSON 语法错误"
                                    }
                            },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                        )
                    }
                }

                dialogError?.let { err ->
                    MaiBanner(title = err, status = MaiStatus.Danger)
                }

                if (rawMode) {
                    MaiRecessedCard {
                        MaiCodeEditor(
                            state = codeState,
                            language = CodeLanguage.Json,
                            readOnly = !enabled,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 320.dp),
                        )
                    }
                } else {
                    MaiJsonView(jsonText = previewJsonText)
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.reasoning_replay_cancel_edit),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.reasoning_replay_save_edit),
                enabled = enabled,
                onClick = {
                    ReasoningSchemaParser
                        .parseReplayToolDefFromJson(
                            rawJson = codeState.text.toString(),
                            fallbackId = initialTool.id,
                            enabled = initialTool.enabled,
                        ).onSuccess(onSave)
                        .onFailure { err ->
                            dialogError = err.message ?: "工具 JSON 语法无效"
                        }
                },
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun ReplayRoleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(if (selected) MaiColor.accent else MaiColor.surfaceSunken)
                .border(
                    width = 1.dp,
                    color = if (selected) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f),
                    shape = MaiShape.pill,
                ).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (selected) MaiTextTone.Content else MaiTextTone.Secondary,
            maxLines = 1,
        )
    }
}

private fun replayRoleKey(role: String): String =
    when (role.trim().lowercase()) {
        "system" -> "System"
        "user" -> "User"
        "assistant" -> "Assistant"
        "reasoning" -> "思考"
        "function_call", "tool" -> "工具"
        else -> role.ifBlank { "其他" }
    }

@Composable
private fun replayRoleColor(role: String): Color =
    when (role.trim().lowercase()) {
        "system" -> MaiColor.info
        "user" -> MaiColor.success
        "assistant" -> MaiColor.warning
        "reasoning" -> MaiColor.accent
        "function_call", "tool" -> MaiColor.primaryAction
        else -> MaiColor.border
    }

private fun escapeXmlAttr(value: String): String =
    value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
