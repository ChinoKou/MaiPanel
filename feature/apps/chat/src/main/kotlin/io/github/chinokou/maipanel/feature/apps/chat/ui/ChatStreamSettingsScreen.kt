package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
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
import kotlin.math.roundToInt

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

@Composable
private fun TalkFrequencySettingsCard(
    detail: ChatStreamDetail,
    mutating: Boolean,
    onSaveRule: (String?, String, Double) -> Unit,
    onDeleteRule: (String?) -> Unit,
) {
    val tf = detail.talkFrequency
    val exactRules: List<ChatTalkFrequencyRule> = remember(tf.matchedRules) { tf.matchedRules.filter { it.isExactTarget } }
    var editMode by rememberSaveable { mutableStateOf("timeline") }
    var newTimeText by rememberSaveable(detail.sessionId) { mutableStateOf("*") }
    var newValueSlider by remember(detail.sessionId) { mutableFloatStateOf(tf.baseValue.toFloat().coerceIn(0f, 1f)) }
    var newValueText by rememberSaveable(detail.sessionId) { mutableStateOf("%.2f".format(tf.baseValue.coerceIn(0.0, 1.0))) }
    var startHour by remember(detail.sessionId) { mutableFloatStateOf(9f) }
    var endHour by remember(detail.sessionId) { mutableFloatStateOf(23f) }

    MaiCard(
        title = stringResource(R.string.chat_settings_talk_freq_title),
        contentSpacing = MaiSpacing.field,
    ) {
        MaiCompactMetricStrip(
            items =
                listOf(
                    MaiCompactMetricItem(label = stringResource(R.string.chat_freq_base), value = tf.baseValueLabel),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.chat_freq_effective),
                        value = tf.effectiveValueLabel,
                        accentColor = MaiColor.accent,
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.chat_freq_server_time),
                        value = tf.currentTime.ifBlank { "--:--" },
                    ),
                ),
        )

        // 24 小时分段轨道可视化
        TalkFrequencyTimelineTrack(rules = tf.matchedRules, baseValue = tf.baseValue)

        if (tf.matchedRules.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MaiText(
                    text = stringResource(R.string.chat_freq_matched_rules),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                tf.matchedRules.forEach { rule ->
                    MaiRecessedCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MaiText(text = rule.timeRange.ifBlank { "*" }, role = MaiTextRole.Code)
                                    MaiTag(
                                        text = rule.valueLabel,
                                        tone = if (rule.isEffective) MaiTagTone.Accent else MaiTagTone.Neutral,
                                    )
                                    if (!rule.isEffective && !rule.timeActive) {
                                        MaiTag(text = stringResource(R.string.chat_freq_inactive), tone = MaiTagTone.Muted)
                                    }
                                }
                                MaiText(
                                    text = "${rule.platform}:${rule.itemId}",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (rule.isExactTarget) {
                                MaiCompactActionButton(
                                    icon = MaiIcons.Action.delete,
                                    contentDescription = stringResource(R.string.chat_action_delete_rule),
                                    onClick = { onDeleteRule(rule.timeRange) },
                                    enabled = !mutating,
                                    tint = MaiColor.danger,
                                )
                            }
                        }
                    }
                }
            }
        }

        MaiDivider()

        MaiSegmentedBar(
            options =
                listOf(
                    MaiSegmentedOption("timeline", stringResource(R.string.chat_freq_mode_timeline)),
                    MaiSegmentedOption("input", stringResource(R.string.chat_freq_mode_input)),
                ),
            selectedId = editMode,
            onSelect = { editMode = it },
            compact = true,
        )

        if (editMode == "timeline") {
            val rangeStr: String =
                "${TalkFrequencyTimeUtils.formatMinute(
                    startHour.roundToInt() * 60,
                )}-${TalkFrequencyTimeUtils.formatMinute(endHour.roundToInt() * 60)}"
            MaiSlider(
                value = startHour,
                onValueChange = { next ->
                    startHour = next
                    if (endHour <= next) endHour = (next + 1f).coerceAtMost(24f)
                },
                range = 0f..23f,
                steps = 22,
                label = stringResource(R.string.chat_freq_start_hour),
                valueText = TalkFrequencyTimeUtils.formatMinute(startHour.roundToInt() * 60),
                framed = false,
            )
            MaiSlider(
                value = endHour,
                onValueChange = { next -> endHour = next.coerceAtLeast(startHour + 1f) },
                range = 1f..24f,
                steps = 22,
                label = stringResource(R.string.chat_freq_end_hour),
                valueText = TalkFrequencyTimeUtils.formatMinute(endHour.roundToInt() * 60),
                framed = false,
            )
            MaiSlider(
                value = newValueSlider,
                onValueChange = { newValueSlider = it },
                range = 0f..1f,
                steps = 19,
                label = stringResource(R.string.chat_freq_value_label),
                valueText = "%.2f".format(newValueSlider),
                framed = false,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiButton(
                    text = stringResource(R.string.chat_freq_save_segment, rangeStr),
                    onClick = { onSaveRule(null, rangeStr, newValueSlider.toDouble()) },
                    size = MaiButtonSize.Small,
                    enabled = !mutating,
                )
                MaiButton(
                    text = stringResource(R.string.chat_freq_add_all_day),
                    onClick = { onSaveRule(null, "*", newValueSlider.toDouble()) },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    enabled = !mutating && exactRules.none { it.timeRange == "*" || it.timeRange.isBlank() },
                )
            }
        } else {
            val timeValid: Boolean = TalkFrequencyTimeUtils.isValidTimeRange(newTimeText)
            val parsedVal: Double? = newValueText.toDoubleOrNull()?.takeIf { it in 0.0..1.0 }
            MaiTextField(
                value = newTimeText,
                onValueChange = { newTimeText = it },
                label = stringResource(R.string.chat_freq_time_range_label),
                placeholder = "* 或 09:00-23:00",
                errorText = if (!timeValid) stringResource(R.string.chat_freq_time_invalid) else null,
            )
            MaiTextField(
                value = newValueText,
                onValueChange = { newValueText = it },
                label = stringResource(R.string.chat_freq_value_label),
                placeholder = "0.00 - 1.00",
                errorText = if (parsedVal == null) stringResource(R.string.chat_freq_value_invalid) else null,
            )
            MaiButton(
                text = stringResource(R.string.chat_freq_save_rule),
                onClick = {
                    if (timeValid && parsedVal != null) {
                        onSaveRule(null, newTimeText.trim(), parsedVal)
                    }
                },
                size = MaiButtonSize.Small,
                enabled = !mutating && timeValid && parsedVal != null,
            )
        }
    }
}

@Composable
private fun TalkFrequencyTimelineTrack(
    rules: List<ChatTalkFrequencyRule>,
    baseValue: Double,
) {
    val highColor: Color = MaiColor.success
    val midColor: Color = MaiColor.warning
    val lowColor: Color = MaiColor.info
    val trackBg: Color = MaiColor.surfaceSunken
    val borderColor: Color = MaiColor.border

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(MaiShape.field)
                    .background(trackBg)
                    .border(1.dp, borderColor, MaiShape.field),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseColor: Color =
                    when {
                        baseValue >= 0.75 -> highColor.copy(alpha = 0.25f)
                        baseValue >= 0.45 -> midColor.copy(alpha = 0.25f)
                        else -> lowColor.copy(alpha = 0.25f)
                    }
                drawRect(color = baseColor, size = size)
                val dayMinutes = 24f * 60f
                rules.forEach { rule ->
                    val parsed = TalkFrequencyTimeUtils.parseRange(rule.timeRange) ?: return@forEach
                    val segColor: Color =
                        when {
                            rule.value >= 0.75 -> highColor
                            rule.value >= 0.45 -> midColor
                            else -> lowColor
                        }
                    if (parsed.isAllDay) {
                        drawRect(color = segColor.copy(alpha = 0.55f), size = size)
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
