package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterChip
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatAdapterOverrideAction
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatStreamDetail
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatTalkFrequencyRule
import io.github.chinokou.maipanel.feature.apps.chat.domain.TalkFrequencyTimeUtils

/** 单条聊天流的完整管理页面（基础信息、适配器规则、私聊暂停/群聊调频、Prompt、学习与删除）。 */
@Composable
internal fun ChatStreamSettingsScreen(
    state: ChatStreamSettingsUi,
    feedback: ChatFeedbackUi?,
    callbacks: ChatScreenCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val riskConfirmation = rememberRiskConfirmation()

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = state.detail?.displayName ?: stringResource(R.string.chat_stream_settings_title),
                onBack = onBack,
                actions = {
                    if (state.sessionId.isNotBlank()) {
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.refresh,
                            contentDescription = stringResource(R.string.chat_action_refresh_streams),
                            onClick = { callbacks.onOpenStreamSettings(state.sessionId) },
                            loading = state.loading,
                        )
                    }
                },
            )
        },
    ) { padding ->
        val detail: ChatStreamDetail? = state.detail
        if (state.loading && detail == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(text = stringResource(R.string.chat_loading_stream_detail), tone = MaiTextTone.Secondary)
            }
            return@MaiScaffold
        }
        if (detail == null) {
            MaiEmptyState(
                title = stringResource(R.string.chat_stream_settings_error_title),
                description = state.errorMessage ?: stringResource(R.string.chat_stream_settings_error_desc),
                icon = MaiIcons.Status.warning,
                actionLabel = stringResource(R.string.chat_action_retry),
                onAction = { callbacks.onOpenStreamSettings(state.sessionId) },
                modifier = Modifier.padding(padding),
            )
            return@MaiScaffold
        }

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            feedback?.let { fb ->
                MaiBanner(
                    title = fb.message,
                    status = if (fb.isError) MaiStatus.Danger else MaiStatus.Info,
                    actionLabel = stringResource(R.string.chat_action_dismiss),
                    onAction = callbacks.onDismissFeedback,
                )
            }

            // 1. 基础信息卡
            MaiCard(
                title = stringResource(R.string.chat_settings_basic_title),
                headerTrailing = {
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.copy,
                        contentDescription = stringResource(R.string.chat_copy_session_id),
                        onClick = { callbacks.onCopyText("Session ID", detail.sessionId) },
                    )
                },
            ) {
                MaiKeyValueRow(label = "Session ID", value = detail.sessionId, monospaceValue = true)
                MaiKeyValueRow(label = stringResource(R.string.chat_field_platform), value = detail.platform)
                MaiKeyValueRow(
                    label = stringResource(R.string.chat_field_type),
                    value = stringResource(if (detail.isGroupChat) R.string.chat_type_group else R.string.chat_type_private),
                )
                MaiKeyValueRow(label = stringResource(R.string.chat_field_target_id), value = detail.targetId, monospaceValue = true)
            }

            // 2. 适配器放行规则卡
            MaiCard(
                title = stringResource(R.string.chat_settings_adapters_title),
                subtitle =
                    stringResource(
                        R.string.chat_settings_adapters_defaults,
                        state.defaultGroupAction,
                        state.defaultPrivateAction,
                    ),
                contentSpacing = MaiSpacing.inline,
            ) {
                if (detail.adapters.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.chat_settings_adapters_empty),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                } else {
                    val options =
                        listOf(
                            MaiSegmentedOption("allow", stringResource(R.string.chat_policy_allow)),
                            MaiSegmentedOption("block", stringResource(R.string.chat_policy_block)),
                            MaiSegmentedOption("inherit", stringResource(R.string.chat_policy_inherit)),
                        )
                    detail.adapters.forEach { adapter ->
                        MaiRecessedCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    MaiText(text = adapter.gatewayName, role = MaiTextRole.Label)
                                    MaiTag(
                                        text =
                                            stringResource(
                                                if (adapter.allowed) R.string.chat_adapter_allowed else R.string.chat_adapter_blocked,
                                            ),
                                        tone = MaiTagTone.Status(if (adapter.allowed) MaiStatus.Success else MaiStatus.Danger),
                                    )
                                }
                                if (adapter.reason.isNotBlank()) {
                                    MaiText(text = adapter.reason, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                                }
                                MaiSegmentedBar(
                                    options = options,
                                    selectedId = adapter.overrideAction.name.lowercase(),
                                    enabled = !state.mutating,
                                    compact = true,
                                    onSelect = { selected ->
                                        val action =
                                            when (selected) {
                                                "allow" -> ChatAdapterOverrideAction.Allow
                                                "block" -> ChatAdapterOverrideAction.Block
                                                else -> ChatAdapterOverrideAction.Inherit
                                            }
                                        callbacks.onUpdateStreamAdapterPolicy(adapter.adapterId, action)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 3. 回复控制卡（私聊暂停 / 群聊动态发言频率）
            if (!detail.isGroupChat && detail.privateReply != null) {
                val pr = detail.privateReply
                MaiCard(
                    title = stringResource(R.string.chat_settings_private_reply_title),
                    subtitle =
                        stringResource(
                            if (pr.hasOverride) R.string.chat_private_override_active else R.string.chat_private_follow_global,
                        ),
                    contentSpacing = MaiSpacing.inline,
                ) {
                    MaiSettingSwitch(
                        title = stringResource(R.string.chat_private_pause_switch),
                        subtitle =
                            stringResource(
                                if (pr.globalPaused) R.string.chat_private_global_paused_hint else R.string.chat_private_global_active_hint,
                            ),
                        checked = pr.paused,
                        enabled = !state.mutating,
                        onCheckedChange = { paused -> callbacks.onUpdatePrivateReplyPause(paused) },
                    )
                    if (pr.hasOverride) {
                        MaiButton(
                            text = stringResource(R.string.chat_private_restore_global),
                            onClick = { callbacks.onUpdatePrivateReplyPause(null) },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            enabled = !state.mutating,
                        )
                    }
                }
            } else {
                TalkFrequencySettingsCard(
                    detail = detail,
                    mutating = state.mutating,
                    onSaveRule = callbacks.onSaveTalkFrequency,
                    onDeleteRule = callbacks.onDeleteTalkFrequency,
                )
            }

            // 4. 聊天 Prompt 卡
            StreamPromptsCard(
                detail = detail,
                mutating = state.mutating,
                onSavePrompt = callbacks.onSaveStreamPrompt,
                onDeletePrompt = callbacks.onDeleteStreamPrompt,
            )

            // 5. 学习配置卡
            MaiCard(
                title = stringResource(R.string.chat_settings_learning_title),
                contentSpacing = MaiSpacing.inline,
            ) {
                LearningSectionBlock(
                    title = stringResource(R.string.chat_learning_expression),
                    use = detail.expression.use,
                    learn = detail.expression.learn,
                    matchedTarget = detail.expression.matchedRuleTarget,
                    enabled = !state.mutating,
                    onUpdate = { use, learn -> callbacks.onUpdateStreamLearning("expression", use, learn) },
                )
                MaiDivider()
                LearningSectionBlock(
                    title = stringResource(R.string.chat_learning_jargon),
                    use = detail.jargon.use,
                    learn = detail.jargon.learn,
                    matchedTarget = detail.jargon.matchedRuleTarget,
                    enabled = !state.mutating,
                    onUpdate = { use, learn -> callbacks.onUpdateStreamLearning("jargon", use, learn) },
                )
            }

            // 6. 危险操作卡
            val deleteTitle: String = stringResource(R.string.chat_delete_stream_title)
            val deleteSummary: String = stringResource(R.string.chat_delete_stream_summary, detail.displayName, detail.sessionId)
            MaiCard(
                title = stringResource(R.string.chat_settings_danger_title),
                accentColor = MaiColor.danger,
                contentSpacing = MaiSpacing.inline,
            ) {
                MaiText(
                    text = stringResource(R.string.chat_settings_danger_desc),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiButton(
                    text = stringResource(R.string.chat_action_delete_stream),
                    onClick = {
                        riskConfirmation.request(
                            action =
                                RiskAction(
                                    level = MaiRiskLevel.Destructive,
                                    title = deleteTitle,
                                    summary = deleteSummary,
                                    confirmLabel = detail.sessionId,
                                ),
                            onConfirmed = callbacks.onDeleteStream,
                        )
                    },
                    style = MaiButtonStyle.Danger,
                    enabled = !state.mutating,
                )
            }
        }
    }

    riskConfirmation.Host()

    state.deleteSummary?.let { summary ->
        MaiDialogContent(
            title = stringResource(R.string.chat_delete_summary_title),
            onDismiss = callbacks.onDismissDeleteSummary,
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MaiText(
                        text = stringResource(R.string.chat_delete_summary_total, summary.deletedTotal),
                        role = MaiTextRole.Body,
                    )
                    MaiText(
                        text = stringResource(R.string.chat_delete_summary_jargon, summary.jargonDeleted, summary.jargonUnlinked),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    summary.items.forEach { item ->
                        MaiKeyValueRow(label = item.label, value = item.count.toString(), monospaceValue = true)
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.chat_action_done),
                    onClick = callbacks.onDismissDeleteSummary,
                )
            },
        )
    }
}

private data class TalkFrequencyRuleEditorState(
    val editingRule: ChatTalkFrequencyRule?,
)

@Composable
private fun TalkFrequencySettingsCard(
    detail: ChatStreamDetail,
    mutating: Boolean,
    onSaveRule: (String?, String, Double) -> Unit,
    onDeleteRule: (String?) -> Unit,
) {
    val tf = detail.talkFrequency
    val currentClockMinute: Int? = remember(tf.currentTime) { TalkFrequencyTimeUtils.parseClockMinute(tf.currentTime) }
    var editorState by remember(detail.sessionId) { mutableStateOf<TalkFrequencyRuleEditorState?>(null) }

    MaiCard(
        title = stringResource(R.string.chat_settings_talk_freq_title),
        contentSpacing = MaiSpacing.field,
    ) {
        MaiCompactMetricStrip(
            items =
                listOf(
                    MaiCompactMetricItem(
                        label = stringResource(R.string.chat_freq_base),
                        value = TalkFrequencyTimeUtils.formatCleanFrequency(tf.baseValue),
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.chat_freq_effective),
                        value = TalkFrequencyTimeUtils.formatCleanFrequency(tf.effectiveValue),
                        accentColor = MaiColor.accent,
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.chat_freq_server_time),
                        value = tf.currentTime.ifBlank { "--:--" },
                    ),
                ),
        )

        // 24 小时分段轨道可视化（含当前服务端时刻竖标）
        TalkFrequencyTimelineTrack(
            rules = tf.matchedRules,
            baseValue = tf.baseValue,
            currentClockMinute = currentClockMinute,
        )

        if (tf.matchedRules.isEmpty()) {
            MaiText(
                text = stringResource(R.string.chat_freq_empty_hint),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MaiText(
                    text = stringResource(R.string.chat_freq_matched_rules),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                tf.matchedRules.forEach { rule ->
                    TalkFrequencyRuleRow(
                        rule = rule,
                        mutating = mutating,
                        onEdit = {
                            if (rule.isExactTarget) {
                                editorState = TalkFrequencyRuleEditorState(editingRule = rule)
                            }
                        },
                        onDelete = { onDeleteRule(rule.timeRange) },
                    )
                }
            }
        }

        MaiButton(
            text = stringResource(R.string.chat_freq_add_rule),
            onClick = { editorState = TalkFrequencyRuleEditorState(editingRule = null) },
            icon = MaiIcons.Action.add,
            style = MaiButtonStyle.Secondary,
            size = MaiButtonSize.Small,
            enabled = !mutating,
        )
    }

    editorState?.let { activeEditor ->
        TalkFrequencyRuleEditorDialog(
            editingRule = activeEditor.editingRule,
            baseValue = tf.baseValue,
            existingRules = tf.matchedRules,
            currentClockMinute = currentClockMinute,
            mutating = mutating,
            onDismiss = { editorState = null },
            onConfirm = { previousTime, nextTime, nextValue ->
                editorState = null
                onSaveRule(previousTime, nextTime, nextValue)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TalkFrequencyRuleRow(
    rule: ChatTalkFrequencyRule,
    mutating: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val parsedRange = remember(rule.timeRange) { TalkFrequencyTimeUtils.parseRange(rule.timeRange) }
    val trimmedRange: String = rule.timeRange.trim()
    val rangeTitle: String =
        when (trimmedRange) {
            "*" -> stringResource(R.string.chat_freq_all_day_label)
            "" -> stringResource(R.string.chat_freq_fallback_label)
            else -> trimmedRange
        }
    val scopeTarget: String =
        listOf(rule.platform, rule.itemId)
            .filter(String::isNotBlank)
            .joinToString(":")
            .ifBlank { "*" }

    MaiRecessedCard(
        modifier =
            if (rule.isExactTarget && !mutating) {
                Modifier.clickable(role = Role.Button, onClick = onEdit)
            } else {
                Modifier
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(text = rangeTitle, role = MaiTextRole.Code)
                    MaiTag(
                        text = TalkFrequencyTimeUtils.formatCleanFrequency(rule.value),
                        tone = if (rule.isEffective) MaiTagTone.Accent else MaiTagTone.Neutral,
                    )
                    if (parsedRange?.isCrossMidnight == true) {
                        MaiTag(text = stringResource(R.string.chat_freq_cross_midnight_tag), tone = MaiTagTone.Neutral)
                    }
                    if (!rule.isEffective && !rule.timeActive) {
                        MaiTag(text = stringResource(R.string.chat_freq_inactive), tone = MaiTagTone.Muted)
                    }
                }
                MaiText(
                    text =
                        if (rule.isExactTarget) {
                            stringResource(R.string.chat_freq_scope_exact)
                        } else {
                            stringResource(R.string.chat_freq_scope_inherited, scopeTarget)
                        },
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            if (rule.isExactTarget) {
                MaiCompactActionButton(
                    icon = MaiIcons.Action.edit,
                    contentDescription = stringResource(R.string.chat_freq_edit_rule),
                    onClick = onEdit,
                    enabled = !mutating,
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Action.delete,
                    contentDescription = stringResource(R.string.chat_action_delete_rule),
                    onClick = onDelete,
                    enabled = !mutating,
                    tint = MaiColor.danger,
                )
            }
        }
    }
}

private enum class TalkRuleKind(
    val id: String,
) {
    Range("range"),
    AllDay("all_day"),
    Fallback("fallback"),
}

private data class TalkTimePreset(
    val labelRes: Int,
    val startMinute: Int,
    val endMinute: Int,
)

private val TALK_TIME_PRESETS: List<TalkTimePreset> =
    listOf(
        TalkTimePreset(R.string.chat_freq_preset_full_day, 0, 23 * 60 + 59),
        TalkTimePreset(R.string.chat_freq_preset_daytime, 8 * 60, 22 * 60),
        TalkTimePreset(R.string.chat_freq_preset_night, 22 * 60, 8 * 60),
        TalkTimePreset(R.string.chat_freq_preset_morning, 6 * 60, 12 * 60),
        TalkTimePreset(R.string.chat_freq_preset_evening, 18 * 60, 23 * 60 + 59),
    )

private val TALK_VALUE_PRESETS: List<Double> = listOf(0.0, 0.05, 0.2, 0.5, 0.8, 1.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TalkFrequencyRuleEditorDialog(
    editingRule: ChatTalkFrequencyRule?,
    baseValue: Double,
    existingRules: List<ChatTalkFrequencyRule>,
    currentClockMinute: Int?,
    mutating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (previousTime: String?, nextTime: String, nextValue: Double) -> Unit,
) {
    val initialRaw: String = editingRule?.timeRange?.trim() ?: "00:00-23:59"
    val initialKind: TalkRuleKind =
        when {
            editingRule == null -> TalkRuleKind.Range
            initialRaw == "*" -> TalkRuleKind.AllDay
            initialRaw.isEmpty() -> TalkRuleKind.Fallback
            else -> TalkRuleKind.Range
        }
    val initialParsed = remember(initialRaw) { TalkFrequencyTimeUtils.parseRange(initialRaw) }
    val initialStartMinute: Int =
        if (initialParsed != null && !initialParsed.isAllDay) initialParsed.startMinute else 0
    val initialEndMinute: Int =
        if (initialParsed != null && !initialParsed.isAllDay) initialParsed.endMinute.coerceAtMost(23 * 60 + 59) else 23 * 60 + 59
    val initialValue: Double = (editingRule?.value ?: baseValue).coerceIn(0.0, 1.0)

    var ruleKind by remember(editingRule) { mutableStateOf(initialKind) }
    var startMinute by remember(editingRule) { mutableIntStateOf(initialStartMinute) }
    var endMinute by remember(editingRule) { mutableIntStateOf(initialEndMinute) }
    var manualInput by remember(editingRule) { mutableStateOf(false) }
    var manualTimeText by remember(editingRule) { mutableStateOf(initialRaw) }
    var sliderValue by remember(editingRule) { mutableFloatStateOf(initialValue.toFloat()) }

    val cleanFrequency: Double = TalkFrequencyTimeUtils.roundFrequency(sliderValue)
    val composedRange: String =
        when (ruleKind) {
            TalkRuleKind.AllDay -> {
                "*"
            }

            TalkRuleKind.Fallback -> {
                ""
            }

            TalkRuleKind.Range -> {
                if (manualInput) {
                    manualTimeText.trim()
                } else {
                    "${TalkFrequencyTimeUtils.formatMinute(startMinute)}-${TalkFrequencyTimeUtils.formatMinute(endMinute)}"
                }
            }
        }
    val rangeValid: Boolean =
        when (ruleKind) {
            TalkRuleKind.AllDay, TalkRuleKind.Fallback -> true
            TalkRuleKind.Range -> !manualInput || TalkFrequencyTimeUtils.isValidTimeRange(manualTimeText)
        }
    val previewRule =
        remember(composedRange, cleanFrequency, rangeValid) {
            if (!rangeValid) {
                null
            } else {
                ChatTalkFrequencyRule(
                    platform = "",
                    itemId = "",
                    timeRange = composedRange,
                    value = cleanFrequency,
                    valueLabel = TalkFrequencyTimeUtils.formatCleanFrequency(cleanFrequency),
                    targetPriority = 5,
                    timeActive = true,
                    isEffective = true,
                    isExactTarget = true,
                )
            }
        }
    val previewRules: List<ChatTalkFrequencyRule> =
        remember(existingRules, editingRule, previewRule) {
            val base =
                if (editingRule != null) {
                    existingRules.filterNot { it.isExactTarget && it.timeRange == editingRule.timeRange }
                } else {
                    existingRules
                }
            if (previewRule != null) base + previewRule else base
        }

    MaiDialogContent(
        title =
            stringResource(
                if (editingRule == null) R.string.chat_freq_dialog_add_title else R.string.chat_freq_dialog_edit_title,
            ),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                TalkFrequencyTimelineTrack(
                    rules = previewRules,
                    baseValue = baseValue,
                    currentClockMinute = currentClockMinute,
                    highlightRange = previewRule?.timeRange,
                )

                MaiSegmentedBar(
                    options =
                        listOf(
                            MaiSegmentedOption(TalkRuleKind.Range.id, stringResource(R.string.chat_freq_type_range)),
                            MaiSegmentedOption(TalkRuleKind.AllDay.id, stringResource(R.string.chat_freq_type_all_day)),
                            MaiSegmentedOption(TalkRuleKind.Fallback.id, stringResource(R.string.chat_freq_type_fallback)),
                        ),
                    selectedId = ruleKind.id,
                    onSelect = { selected ->
                        ruleKind = TalkRuleKind.entries.firstOrNull { it.id == selected } ?: TalkRuleKind.Range
                    },
                    compact = true,
                )

                when (ruleKind) {
                    TalkRuleKind.AllDay -> {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.chat_freq_all_day_desc),
                            status = MaiStatus.Info,
                        )
                    }

                    TalkRuleKind.Fallback -> {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.chat_freq_fallback_desc),
                            status = MaiStatus.Neutral,
                        )
                    }

                    TalkRuleKind.Range -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MaiText(
                                text = stringResource(R.string.chat_freq_presets_label),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text =
                                    stringResource(
                                        if (manualInput) R.string.chat_freq_picker_input else R.string.chat_freq_manual_input,
                                    ),
                                onClick = {
                                    if (!manualInput) {
                                        manualTimeText =
                                            "${TalkFrequencyTimeUtils.formatMinute(startMinute)}-${
                                                TalkFrequencyTimeUtils.formatMinute(endMinute)
                                            }"
                                    } else {
                                        val parsed = TalkFrequencyTimeUtils.parseRange(manualTimeText)
                                        if (parsed != null && !parsed.isAllDay) {
                                            startMinute = parsed.startMinute
                                            endMinute = parsed.endMinute.coerceAtMost(23 * 60 + 59)
                                        }
                                    }
                                    manualInput = !manualInput
                                },
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TALK_TIME_PRESETS.forEach { preset ->
                                val selected: Boolean =
                                    !manualInput &&
                                        startMinute == preset.startMinute &&
                                        endMinute == preset.endMinute
                                MaiFilterChip(
                                    label = stringResource(preset.labelRes),
                                    selected = selected,
                                    onClick = {
                                        manualInput = false
                                        startMinute = preset.startMinute
                                        endMinute = preset.endMinute
                                        manualTimeText =
                                            "${TalkFrequencyTimeUtils.formatMinute(preset.startMinute)}-${
                                                TalkFrequencyTimeUtils.formatMinute(preset.endMinute)
                                            }"
                                    },
                                )
                            }
                        }

                        if (manualInput) {
                            MaiTextField(
                                value = manualTimeText,
                                onValueChange = { manualTimeText = it },
                                label = stringResource(R.string.chat_freq_time_range_label),
                                placeholder = "08:00-22:00",
                                errorText = if (!rangeValid) stringResource(R.string.chat_freq_time_invalid) else null,
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                ClockMinuteStepperCard(
                                    label = stringResource(R.string.chat_freq_start_hour),
                                    minute = startMinute,
                                    onMinuteChange = { startMinute = it },
                                    modifier = Modifier.weight(1f),
                                )
                                ClockMinuteStepperCard(
                                    label = stringResource(R.string.chat_freq_end_hour),
                                    minute = endMinute,
                                    onMinuteChange = { endMinute = it },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (startMinute > endMinute) {
                                MaiInlineFeedbackStrip(
                                    text =
                                        stringResource(
                                            R.string.chat_freq_cross_midnight_hint,
                                            TalkFrequencyTimeUtils.formatMinute(startMinute),
                                            TalkFrequencyTimeUtils.formatMinute(endMinute),
                                        ),
                                    status = MaiStatus.Info,
                                )
                            }
                        }
                    }
                }

                MaiSlider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    range = 0f..1f,
                    steps = 99,
                    label = stringResource(R.string.chat_freq_value_label),
                    valueText = TalkFrequencyTimeUtils.formatCleanFrequency(cleanFrequency),
                    minLabel = "0",
                    maxLabel = "1",
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TALK_VALUE_PRESETS.forEach { presetValue ->
                        MaiFilterChip(
                            label = TalkFrequencyTimeUtils.formatCleanFrequency(presetValue),
                            selected = cleanFrequency == presetValue,
                            onClick = { sliderValue = presetValue.toFloat() },
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.chat_action_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.chat_freq_save_rule),
                onClick = {
                    if (rangeValid) {
                        onConfirm(editingRule?.timeRange, composedRange, cleanFrequency)
                    }
                },
                style = MaiButtonStyle.Primary,
                enabled = !mutating && rangeValid,
            )
        },
    )
}

/** 面向手机触控的单时刻调节格：清晰显示 `HH:MM`，支持 ±30m 与 ±5m 点按步进。 */
@Composable
private fun ClockMinuteStepperCard(
    label: String,
    minute: Int,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiRecessedCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiText(
                text = label,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            MaiText(
                text = TalkFrequencyTimeUtils.formatMinute(minute),
                role = MaiTextRole.Number,
                tone = MaiTextTone.AccentText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ClockStepChip(
                    text = "-30m",
                    onClick = { onMinuteChange(TalkFrequencyTimeUtils.shiftClockMinute(minute, -30)) },
                    modifier = Modifier.weight(1f),
                )
                ClockStepChip(
                    text = "+30m",
                    onClick = { onMinuteChange(TalkFrequencyTimeUtils.shiftClockMinute(minute, 30)) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ClockStepChip(
                    text = "-5m",
                    onClick = { onMinuteChange(TalkFrequencyTimeUtils.shiftClockMinute(minute, -5)) },
                    modifier = Modifier.weight(1f),
                )
                ClockStepChip(
                    text = "+5m",
                    onClick = { onMinuteChange(TalkFrequencyTimeUtils.shiftClockMinute(minute, 5)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ClockStepChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(1.dp, MaiColor.border.copy(alpha = 0.7f), MaiShape.field)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Content,
        )
    }
}

@Composable
private fun TalkFrequencyTimelineTrack(
    rules: List<ChatTalkFrequencyRule>,
    baseValue: Double,
    currentClockMinute: Int? = null,
    highlightRange: String? = null,
) {
    val highColor: Color = MaiColor.success
    val midColor: Color = MaiColor.warning
    val lowColor: Color = MaiColor.info
    val trackBg: Color = MaiColor.surfaceSunken
    val borderColor: Color = MaiColor.border
    val markerColor: Color = MaiColor.content
    val highlightColor: Color = MaiColor.primaryAction

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(MaiShape.field)
                    .background(trackBg)
                    .border(1.dp, borderColor, MaiShape.field),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseColor: Color =
                    when {
                        baseValue >= 0.75 -> highColor.copy(alpha = 0.22f)
                        baseValue >= 0.45 -> midColor.copy(alpha = 0.22f)
                        else -> lowColor.copy(alpha = 0.22f)
                    }
                drawRect(color = baseColor, size = size)
                val dayMinutes = 24f * 60f
                val ordered = rules.sortedBy { it.isExactTarget }
                ordered.forEach { rule ->
                    val parsed = TalkFrequencyTimeUtils.parseRange(rule.timeRange) ?: return@forEach
                    val baseSegColor: Color =
                        when {
                            rule.value >= 0.75 -> highColor
                            rule.value >= 0.45 -> midColor
                            else -> lowColor
                        }
                    val segAlpha: Float = if (rule.isExactTarget) 0.88f else 0.45f
                    val segColor: Color =
                        if (highlightRange != null && rule.isExactTarget && rule.timeRange == highlightRange) {
                            highlightColor.copy(alpha = 0.92f)
                        } else {
                            baseSegColor.copy(alpha = segAlpha)
                        }
                    if (parsed.isAllDay) {
                        drawRect(color = segColor.copy(alpha = 0.45f), size = size)
                    } else if (parsed.startMinute <= parsed.endMinute) {
                        val x1: Float = (parsed.startMinute / dayMinutes) * size.width
                        val x2: Float = (parsed.endMinute / dayMinutes) * size.width
                        drawRect(color = segColor, topLeft = Offset(x1, 0f), size = Size((x2 - x1).coerceAtLeast(2f), size.height))
                    } else {
                        val x1: Float = (parsed.startMinute / dayMinutes) * size.width
                        val x2: Float = (parsed.endMinute / dayMinutes) * size.width
                        drawRect(color = segColor, topLeft = Offset(x1, 0f), size = Size((size.width - x1).coerceAtLeast(2f), size.height))
                        drawRect(color = segColor, topLeft = Offset(0f, 0f), size = Size(x2.coerceAtLeast(2f), size.height))
                    }
                }
                if (currentClockMinute != null) {
                    val nowX: Float = (currentClockMinute.coerceIn(0, 24 * 60) / dayMinutes) * size.width
                    drawLine(
                        color = markerColor,
                        start = Offset(nowX, 0f),
                        end = Offset(nowX, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { tick ->
                MaiText(text = tick, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
    }
}

@Composable
private fun StreamPromptsCard(
    detail: ChatStreamDetail,
    mutating: Boolean,
    onSavePrompt: (Int?, String) -> Unit,
    onDeletePrompt: (Int) -> Unit,
) {
    var baseExpanded by rememberSaveable(detail.sessionId) { mutableStateOf(false) }
    var newPromptDraft by rememberSaveable(detail.sessionId) { mutableStateOf("") }

    MaiCard(
        title = stringResource(R.string.chat_settings_prompts_title),
        contentSpacing = MaiSpacing.inline,
    ) {
        if (detail.prompts.basePrompt.isNotBlank()) {
            MaiFoldCard(
                title = detail.prompts.basePromptTitle.ifBlank { stringResource(R.string.chat_base_prompt_title) },
                expanded = baseExpanded,
                onToggle = { baseExpanded = !baseExpanded },
                compact = true,
            ) {
                MaiText(
                    text = detail.prompts.basePrompt,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }

        detail.prompts.chatPrompts.forEach { item ->
            var draft by remember(item.globalIndex, item.prompt) { mutableStateOf(item.prompt) }
            MaiRecessedCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaiTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = stringResource(R.string.chat_exclusive_prompt_label, item.globalIndex + 1),
                        minLines = 2,
                        maxLines = 6,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaiButton(
                            text = stringResource(R.string.chat_action_save),
                            onClick = { onSavePrompt(item.globalIndex, draft) },
                            size = MaiButtonSize.Small,
                            enabled = !mutating && draft.isNotBlank() && draft != item.prompt,
                        )
                        MaiButton(
                            text = stringResource(R.string.chat_action_delete),
                            onClick = { onDeletePrompt(item.globalIndex) },
                            style = MaiButtonStyle.Danger,
                            size = MaiButtonSize.Small,
                            enabled = !mutating,
                        )
                    }
                }
            }
        }

        MaiTextField(
            value = newPromptDraft,
            onValueChange = { newPromptDraft = it },
            label = stringResource(R.string.chat_new_prompt_label),
            placeholder = stringResource(R.string.chat_new_prompt_hint),
            minLines = 2,
            maxLines = 5,
        )
        MaiButton(
            text = stringResource(R.string.chat_action_add_prompt),
            onClick = {
                onSavePrompt(null, newPromptDraft)
                newPromptDraft = ""
            },
            style = MaiButtonStyle.Secondary,
            size = MaiButtonSize.Small,
            enabled = !mutating && newPromptDraft.isNotBlank(),
        )
    }
}

@Composable
private fun LearningSectionBlock(
    title: String,
    use: Boolean,
    learn: Boolean,
    matchedTarget: String,
    enabled: Boolean,
    onUpdate: (Boolean, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiText(text = title, role = MaiTextRole.Label)
            MaiTag(text = matchedTarget, tone = MaiTagTone.Neutral)
        }
        MaiSettingSwitch(
            title = stringResource(R.string.chat_learning_use),
            checked = use,
            enabled = enabled,
            onCheckedChange = { nextUse -> onUpdate(nextUse, learn) },
        )
        MaiSettingSwitch(
            title = stringResource(R.string.chat_learning_learn),
            checked = learn,
            enabled = enabled,
            onCheckedChange = { nextLearn -> onUpdate(use, nextLearn) },
        )
    }
}
