package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToTopButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToTopMetrics
import io.github.chinokou.maipanel.core.ui.webhost.MaiSandboxedHtmlView
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedSelectionSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedStructuredPrompt
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.PromptRecordTarget
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningAvatarInfo
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningContextItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningGenerationAttempt
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningOverviewSpec
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSchemaParser
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningToolDefinitionView
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningDetailTab
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningRecordsUiState
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningScreenCallbacks
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.availableReasoningDetailTabs
import kotlinx.coroutines.launch
import io.github.chinokou.maipanel.core.ui.R as CoreUiR

private enum class ToolDefViewMode {
    Params,
    Raw,
}

private const val METRIC_DIVIDER_HEIGHT_DP: Int = 28
private const val SPEC_DIVIDER_HEIGHT_DP: Int = 18

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReasoningDetailPane(
    state: ReasoningRecordsUiState,
    callbacks: ReasoningScreenCallbacks,
    bottomInset: Dp = 0.dp,
    showInlineActionBar: Boolean = false,
    onOpenExportDialog: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val record = state.selectedRecord ?: return
    val tabs: List<ReasoningDetailTab> =
        remember(state.parsedPrompt, record.textPath, record.htmlPath) {
            availableReasoningDetailTabs(state)
        }
    val activeTab: ReasoningDetailTab =
        if (tabs.isNotEmpty() && state.detailTab !in tabs) {
            tabs.first()
        } else {
            state.detailTab
        }
    val contentBottomPadding: Dp = MaiSpacing.inline + bottomInset

    Column(modifier = modifier.fillMaxSize()) {
        if (showInlineActionBar) {
            FlowRow(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.returnTarget != null) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_action_return_chat),
                        onClick = callbacks.onReturnToCaller,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                if (onOpenExportDialog != null && state.parsedPrompt != null) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_action_export_json),
                        onClick = onOpenExportDialog,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        icon = MaiIcons.Action.download,
                    )
                }
                if (state.parsedPrompt != null) {
                    MaiButton(
                        text = stringResource(R.string.reasoning_action_replay),
                        onClick = callbacks.onOpenReplayWorkbench,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        icon = MaiIcons.Action.play,
                    )
                }
            }
            MaiDivider()
        }

        if (state.loadingDetail) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MaiText(text = stringResource(R.string.reasoning_loading_detail), tone = MaiTextTone.Secondary)
            }
            return
        }

        if (state.detailError != null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(MaiSpacing.page), contentAlignment = Alignment.Center) {
                MaiText(text = state.detailError, tone = MaiTextTone.DangerText)
            }
            return
        }

        if (tabs.size > 1) {
            ReasoningDetailTopTabBar(
                tabs = tabs,
                activeTab = activeTab,
                state = state,
                onSelectTab = callbacks.onSwitchDetailTab,
            )
            MaiDivider()
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                ReasoningDetailTab.Overview -> {
                    val prompt = state.parsedPrompt
                    if (prompt == null) {
                        Box(modifier = Modifier.fillMaxSize().padding(MaiSpacing.page), contentAlignment = Alignment.Center) {
                            MaiText(text = stringResource(R.string.reasoning_detail_no_structured), tone = MaiTextTone.Secondary)
                        }
                    } else {
                        OverviewTabContent(
                            state = state,
                            record = record,
                            prompt = prompt,
                            callbacks = callbacks,
                            bottomPadding = contentBottomPadding,
                        )
                    }
                }

                ReasoningDetailTab.Context -> {
                    val prompt = state.parsedPrompt
                    if (prompt != null) {
                        ContextTabContent(
                            stem = record.stem,
                            items = prompt.requestItems,
                            outputItems = prompt.outputItems,
                            avatars = state.messageAvatars,
                            toolCallTargets = state.toolCallTargets,
                            callbacks = callbacks,
                            bottomPadding = contentBottomPadding,
                        )
                    }
                }

                ReasoningDetailTab.Tools -> {
                    val prompt = state.parsedPrompt
                    if (prompt != null) {
                        ToolsTabContent(
                            stem = record.stem,
                            definitions = prompt.toolDefinitions,
                            callbacks = callbacks,
                            bottomPadding = contentBottomPadding,
                        )
                    }
                }

                ReasoningDetailTab.PlainText -> {
                    PlainTextTabContent(
                        stem = record.stem,
                        content = state.plainTextContent.orEmpty(),
                        callbacks = callbacks,
                        bottomPadding = contentBottomPadding,
                    )
                }

                ReasoningDetailTab.HtmlSnapshot -> {
                    val html: String? = state.htmlSnapshotContent
                    if (state.loadingHtml || html == null) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(bottom = contentBottomPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiText(text = stringResource(R.string.reasoning_loading_html), tone = MaiTextTone.Secondary)
                        }
                    } else {
                        MaiSandboxedHtmlView(
                            html = html,
                            onExternalLink = callbacks.onOpenExternalLink,
                            modifier = Modifier.fillMaxSize().padding(bottom = bottomInset),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasoningDetailTopTabBar(
    tabs: List<ReasoningDetailTab>,
    activeTab: ReasoningDetailTab,
    state: ReasoningRecordsUiState,
    onSelectTab: (ReasoningDetailTab) -> Unit,
) {
    val prompt: ParsedStructuredPrompt? = state.parsedPrompt
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val rowModifier: Modifier =
            Modifier
                .fillMaxWidth()
                .let { base -> if (tabs.size > 5) base.horizontalScroll(rememberScrollState()) else base }
                .padding(horizontal = 8.dp, vertical = 6.dp)

        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected: Boolean = tab == activeTab
                val label: String =
                    when (tab) {
                        ReasoningDetailTab.Overview -> {
                            stringResource(R.string.reasoning_detail_tab_overview)
                        }

                        ReasoningDetailTab.Context -> {
                            val count: Int = prompt?.requestItems?.size ?: 0
                            if (count > 0) {
                                stringResource(R.string.reasoning_detail_tab_context_count, count)
                            } else {
                                stringResource(R.string.reasoning_detail_tab_context)
                            }
                        }

                        ReasoningDetailTab.Tools -> {
                            val count: Int = prompt?.toolDefinitions?.size ?: 0
                            if (count > 0) {
                                stringResource(R.string.reasoning_detail_tab_tools_count, count)
                            } else {
                                stringResource(R.string.reasoning_detail_tab_tools)
                            }
                        }

                        ReasoningDetailTab.PlainText -> {
                            stringResource(R.string.reasoning_detail_tab_text)
                        }

                        ReasoningDetailTab.HtmlSnapshot -> {
                            stringResource(R.string.reasoning_detail_tab_html_short)
                        }
                    }

                val itemModifier: Modifier =
                    if (tabs.size <= 5) Modifier.weight(1f) else Modifier

                Box(
                    modifier =
                        itemModifier
                            .clip(MaiShape.field)
                            .background(if (selected) MaiColor.accent.copy(alpha = 0.14f) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (selected) MaiColor.accent else Color.Transparent,
                                shape = MaiShape.field,
                            ).clickable(role = Role.Tab) { onSelectTab(tab) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = label,
                        role = MaiTextRole.Caption,
                        tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewTabContent(
    state: ReasoningRecordsUiState,
    record: ReasoningRecordSummary,
    prompt: ParsedStructuredPrompt,
    callbacks: ReasoningScreenCallbacks,
    bottomPadding: Dp,
) {
    val isLlmErrorStage: Boolean = record.stage.equals("llm_error", ignoreCase = true)
    val failedAttempts: List<ReasoningGenerationAttempt> =
        remember(prompt.generationAttempts) {
            prompt.generationAttempts.filter { !isAttemptSucceeded(it.status) || !it.errorMessage.isNullOrBlank() }
        }

    var attemptsExpanded by rememberSaveable(record.stem, "attempts-section") { mutableStateOf(false) }
    var jargonExpanded by rememberSaveable(record.stem, "jargon-section") { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = MaiSpacing.page,
                top = MaiSpacing.inline,
                end = MaiSpacing.page,
                bottom = bottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        item(key = "overview-summary-card") {
            OverviewSummaryCard(
                state = state,
                record = record,
                prompt = prompt,
                isLlmErrorStage = isLlmErrorStage,
            )
        }

        if (prompt.outputItems.isNotEmpty() || state.sourceRecordTarget != null || state.returnTarget != null ||
            record.selectedExpressions.isNotEmpty()
        ) {
            item(key = "overview-output-header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiText(
                        text = prompt.outputTitle.ifBlank { stringResource(R.string.reasoning_detail_output_section) },
                        role = MaiTextRole.Subtitle,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.returnTarget != null) {
                        MaiCompactActionButton(
                            icon = MaiIcons.Navigation.back,
                            contentDescription = stringResource(R.string.reasoning_action_return_chat),
                            label = stringResource(R.string.reasoning_action_return_chat),
                            tint = MaiColor.accentText,
                            onClick = callbacks.onReturnToCaller,
                        )
                    }
                    state.sourceRecordTarget?.let { target ->
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.openExternal,
                            contentDescription = stringResource(R.string.reasoning_action_goto_source),
                            label = stringResource(R.string.reasoning_action_goto_source),
                            tint = MaiColor.infoText,
                            onClick = { callbacks.onJumpToPromptRecord(target) },
                        )
                    }
                }
            }
        }

        if (record.selectedExpressions.isNotEmpty()) {
            item(key = "overview-selected-expressions") {
                MaiCard(
                    accentColor = MaiColor.accent,
                    contentPadding = PaddingValues(MaiSpacing.card),
                    contentSpacing = 6.dp,
                ) {
                    MaiText(
                        text = stringResource(R.string.reasoning_detail_selected_expressions),
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.Secondary,
                    )
                    record.selectedExpressions.forEachIndexed { idx, pair ->
                        if (idx > 0) {
                            MaiDivider(engraved = false)
                        }
                        MaiText(
                            text = "${pair.situation} → ${pair.style}",
                            role = MaiTextRole.Body,
                        )
                    }
                }
            }
        }

        if (prompt.outputItems.isNotEmpty()) {
            itemsIndexed(prompt.outputItems, key = { idx, it -> "out:${it.itemId}:$idx" }) { idx, item ->
                ContextItemCard(
                    index = idx + 1,
                    item = item,
                    avatars = state.messageAvatars,
                    toolCallTargets = state.toolCallTargets,
                    callbacks = callbacks,
                    collapsible = true,
                    defaultCollapsed = false,
                )
            }
        } else if (failedAttempts.isNotEmpty()) {
            item(key = "overview-error-fallback") {
                GenerationAttemptCard(
                    index = 1,
                    attempt = failedAttempts.first(),
                )
            }
        }

        if (prompt.generationAttempts.isNotEmpty()) {
            item(key = "overview-generation-attempts") {
                MaiFoldCard(
                    title = stringResource(R.string.reasoning_detail_attempts_title),
                    expanded = attemptsExpanded,
                    onToggle = { attemptsExpanded = !attemptsExpanded },
                    compact = true,
                    accentColor = if (failedAttempts.isNotEmpty()) MaiColor.danger else MaiColor.contentSecondary,
                    trailing = {
                        MaiTag(
                            text = stringResource(R.string.reasoning_detail_attempt_count, prompt.generationAttempts.size),
                            tone = MaiTagTone.Neutral,
                        )
                        if (failedAttempts.isNotEmpty()) {
                            MaiTag(
                                text = stringResource(R.string.reasoning_detail_attempt_failed_count, failedAttempts.size),
                                tone = MaiTagTone.Status(MaiStatus.Danger),
                            )
                        }
                    },
                ) {
                    prompt.generationAttempts.forEachIndexed { idx, att ->
                        EmbeddedGenerationAttemptItem(
                            index = idx + 1,
                            attempt = att,
                        )
                    }
                }
            }
        }

        if (prompt.jargonLearningCalls.isNotEmpty()) {
            item(key = "overview-jargon-calls") {
                MaiFoldCard(
                    title = stringResource(R.string.reasoning_detail_jargon_calls, prompt.jargonLearningCalls.size),
                    expanded = jargonExpanded,
                    onToggle = { jargonExpanded = !jargonExpanded },
                    compact = true,
                    accentColor = MaiColor.contentSecondary,
                ) {
                    prompt.jargonLearningCalls.forEachIndexed { idx, sub ->
                        var subExpanded by rememberSaveable(record.stem, "jc-$idx-${sub.inferenceStage}") { mutableStateOf(false) }
                        val subMeta: String =
                            listOfNotNull(
                                formatShortModelName(sub.modelName).takeIf(String::isNotBlank),
                                sub.durationMs?.let(::formatReasoningDuration),
                            ).joinToString(" · ")
                        MaiFoldCard(
                            title = "${idx + 1}. ${sub.inferenceStage}",
                            subtitle = subMeta.takeIf(String::isNotBlank),
                            expanded = subExpanded,
                            onToggle = { subExpanded = !subExpanded },
                            compact = true,
                        ) {
                            sub.requestItems.forEachIndexed { rIdx, reqItem ->
                                ContextItemCard(
                                    index = rIdx + 1,
                                    item = reqItem,
                                    avatars = state.messageAvatars,
                                    toolCallTargets = emptyMap(),
                                    callbacks = callbacks,
                                    collapsible = true,
                                    defaultCollapsed = true,
                                )
                            }
                            sub.outputItems.forEachIndexed { oIdx, outItem ->
                                ContextItemCard(
                                    index = oIdx + 1,
                                    item = outItem,
                                    avatars = state.messageAvatars,
                                    toolCallTargets = emptyMap(),
                                    callbacks = callbacks,
                                    collapsible = true,
                                    defaultCollapsed = false,
                                )
                            }
                            sub.attempts.forEachIndexed { aIdx, att ->
                                EmbeddedGenerationAttemptItem(
                                    index = aIdx + 1,
                                    attempt = att,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSummaryCard(
    state: ReasoningRecordsUiState,
    record: ReasoningRecordSummary,
    prompt: ParsedStructuredPrompt,
    isLlmErrorStage: Boolean,
) {
    val lastAttempt: ReasoningGenerationAttempt? = prompt.generationAttempts.lastOrNull()
    val resolvedModel: String =
        prompt.modelName
            .ifBlank { record.modelName }
            .ifBlank { lastAttempt?.model.orEmpty() }
    val resolvedTime: String =
        remember(prompt, record.timestampMillis) {
            resolveDetailHeaderTime(prompt, record.timestampMillis)
        }
    val resolvedDurationMs: Double? =
        remember(prompt.durationMs, record.durationMs, prompt.generationAttempts) {
            prompt.durationMs
                ?: record.durationMs
                ?: prompt.generationAttempts
                    .map { it.durationMs }
                    .filter { it > 0.0 }
                    .takeIf { it.isNotEmpty() }
                    ?.sum()
        }
    val promptTokens: Int? = state.detailPromptTokens
    val completionTokens: Int? = state.detailCompletionTokens
    val totalTokens: Int? =
        state.detailTotalTokens
            ?: if (promptTokens != null && completionTokens != null) promptTokens + completionTokens else null
    val outputSpeed: String? =
        remember(completionTokens, resolvedDurationMs) {
            formatTokensPerSecond(completionTokens, resolvedDurationMs)
        }

    val cachePair: Pair<Float, String>? = formatCacheHitPercent(state.detailCacheHitTokens, state.detailCacheMissTokens)
    val cacheColor: Color? =
        cachePair?.first?.let { ratio ->
            when {
                ratio >= 0.6f -> MaiColor.success
                ratio >= 0.3f -> MaiColor.warning
                else -> MaiColor.danger
            }
        }

    val resolvedProvider: String = prompt.providerName.ifBlank { lastAttempt?.provider.orEmpty() }
    val resolvedProtocol: String =
        lastAttempt
            ?.wireProtocol
            ?.ifBlank { lastAttempt.clientType }
            .orEmpty()
            .ifBlank { prompt.clientType }

    val subtitleLine: String =
        remember(record.sessionDisplayName, resolvedModel, resolvedProvider, resolvedProtocol) {
            buildList {
                if (record.sessionDisplayName.isNotBlank()) {
                    add(record.sessionDisplayName)
                }
                val providerAlreadyInModel: Boolean =
                    resolvedProvider.isNotBlank() &&
                        resolvedModel.startsWith("$resolvedProvider/", ignoreCase = true)
                if (resolvedProvider.isNotBlank() && !providerAlreadyInModel) {
                    add(resolvedProvider)
                }
                if (resolvedProtocol.isNotBlank()) {
                    add(resolvedProtocol)
                }
            }.distinct().joinToString(" · ")
        }

    val selectionSummary: ParsedSelectionSummary =
        remember(prompt.selectionReason, resolvedModel) {
            ReasoningSchemaParser.parseOverviewSelectionInfo(prompt.selectionReason, resolvedModel)
        }

    val totalTokenLabel: String = stringResource(R.string.reasoning_detail_total_tokens)
    val outputSpeedLabel: String = stringResource(R.string.reasoning_detail_output_speed)
    val availableToolsLabel: String = stringResource(R.string.reasoning_detail_available_tools)
    val requestItemsLabel: String = stringResource(R.string.reasoning_detail_request_items)
    val outputItemsLabel: String = stringResource(R.string.reasoning_detail_output_items)

    val specCells: List<ReasoningOverviewSpec> =
        remember(
            selectionSummary.specs,
            totalTokens,
            outputSpeed,
            prompt.toolDefinitions.size,
            prompt.requestItems.size,
            prompt.outputItems.size,
            prompt.toolChoice,
            prompt.requestSource,
            totalTokenLabel,
            outputSpeedLabel,
            availableToolsLabel,
            requestItemsLabel,
            outputItemsLabel,
        ) {
            val map: LinkedHashMap<String, String> = LinkedHashMap()
            selectionSummary.specs.forEach { spec ->
                map.putIfAbsent(spec.label, spec.value)
            }
            if ("发送上下文" !in map && prompt.requestItems.isNotEmpty()) {
                map.putIfAbsent(requestItemsLabel, "${prompt.requestItems.size} 条")
            }
            if (prompt.toolDefinitions.isNotEmpty()) {
                map.putIfAbsent(availableToolsLabel, "${prompt.toolDefinitions.size} 个")
            }
            if (totalTokens != null && totalTokens > 0) {
                map.putIfAbsent(totalTokenLabel, formatCompactTokens(totalTokens))
            }
            if (!outputSpeed.isNullOrBlank()) {
                map.putIfAbsent(outputSpeedLabel, outputSpeed)
            }
            if (prompt.toolChoice.isNotBlank()) {
                map.putIfAbsent("tool_choice", prompt.toolChoice)
            }
            if (prompt.requestSource.isNotBlank()) {
                map.putIfAbsent("快照来源", prompt.requestSource)
            }
            if (map.size < 2 && prompt.outputItems.isNotEmpty()) {
                map.putIfAbsent(outputItemsLabel, "${prompt.outputItems.size} 项")
            }
            map.entries.map { (k, v) -> ReasoningOverviewSpec(label = k, value = v) }
        }

    val errorStatus: MaiStatus =
        when (prompt.status.trim().lowercase()) {
            "succeeded", "succeeded_after_retry" -> MaiStatus.Success
            "retrying", "switching_model" -> MaiStatus.Warning
            else -> MaiStatus.Danger
        }

    MaiCard(
        accentColor = if (isLlmErrorStage && errorStatus != MaiStatus.Success) MaiColor.danger else MaiColor.accent,
        contentPadding = PaddingValues(MaiSpacing.card),
        contentSpacing = MaiSpacing.inline,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaiText(
                    text = resolvedModel.ifBlank { stringResource(R.string.reasoning_detail_meta_title) },
                    role = MaiTextRole.Subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLlmErrorStage && prompt.status.isNotBlank()) {
                    MaiTag(
                        text = formatLlmStatusLabel(prompt.status),
                        tone = MaiTagTone.Status(errorStatus),
                    )
                }
                if (resolvedTime.isNotBlank()) {
                    MaiText(
                        text = resolvedTime,
                        role = MaiTextRole.Number,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                    )
                }
            }
            if (subtitleLine.isNotBlank()) {
                MaiText(
                    text = subtitleLine,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OverviewScreenMetricCell(
                        label = stringResource(R.string.reasoning_detail_duration),
                        value = resolvedDurationMs?.let(::formatReasoningDuration) ?: "--",
                        modifier = Modifier.weight(1f),
                    )
                    OverviewVerticalDivider(heightDp = METRIC_DIVIDER_HEIGHT_DP)
                    OverviewScreenMetricCell(
                        label = stringResource(R.string.reasoning_detail_prompt_tokens),
                        value = promptTokens?.let(::formatCompactTokens) ?: "--",
                        modifier = Modifier.weight(1f),
                    )
                    OverviewVerticalDivider(heightDp = METRIC_DIVIDER_HEIGHT_DP)
                    OverviewScreenMetricCell(
                        label = stringResource(R.string.reasoning_detail_completion_tokens),
                        value = completionTokens?.let(::formatCompactTokens) ?: "--",
                        modifier = Modifier.weight(1f),
                    )
                }

                if (cachePair != null) {
                    MaiDivider(engraved = false)
                    MaiMeter(
                        fraction = cachePair.first,
                        label = stringResource(R.string.reasoning_detail_cache_hit),
                        valueText = cachePair.second,
                        accentColor = cacheColor,
                    )
                }
            }
        }

        if (specCells.isNotEmpty()) {
            OverviewSpecGrid(specs = specCells)
        }

        if (isLlmErrorStage || prompt.requestParameters.isNotEmpty()) {
            val errorRows: List<Pair<String, String>> =
                remember(prompt.taskName, prompt.requestKind, prompt.requestId, prompt.requestParameters) {
                    buildList {
                        if (isLlmErrorStage) {
                            if (prompt.taskName.isNotBlank()) add("任务" to prompt.taskName)
                            if (prompt.requestKind.isNotBlank()) add("请求类型" to prompt.requestKind)
                            if (prompt.requestId.isNotBlank()) add("请求 ID" to prompt.requestId)
                        }
                        prompt.requestParameters.forEach { (k, v) -> add(k to v) }
                    }
                }
            if (errorRows.isNotEmpty()) {
                MaiRecessedCard(
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 8.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        errorRows.forEach { (k, v) ->
                            MaiKeyValueRow(label = k, value = v, monospaceValue = true)
                        }
                    }
                }
            }
        }

        if (selectionSummary.notes.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                selectionSummary.notes.forEach { note ->
                    MaiText(
                        text = note,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewScreenMetricCell(
    label: String,
    value: String,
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
            tone = MaiTextTone.ScreenContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverviewSpecGrid(specs: List<ReasoningOverviewSpec>) {
    val rows: List<List<ReasoningOverviewSpec>> = remember(specs) { specs.chunked(2) }
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIdx, rowSpecs ->
                if (rowIdx > 0) {
                    MaiDivider(engraved = false)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (rowSpecs.size == 1) {
                        OverviewSpecCell(
                            spec = rowSpecs[0],
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OverviewSpecCell(
                            spec = rowSpecs[0],
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        OverviewVerticalDivider(heightDp = SPEC_DIVIDER_HEIGHT_DP)
                        OverviewSpecCell(
                            spec = rowSpecs[1],
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSpecCell(
    spec: ReasoningOverviewSpec,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MaiText(
            text = spec.label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.ScreenSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MaiText(
            text = spec.value,
            role = MaiTextRole.Number,
            tone = MaiTextTone.ScreenContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverviewVerticalDivider(heightDp: Int) {
    Box(
        modifier =
            Modifier
                .width(1.dp)
                .height(heightDp.dp)
                .background(MaiColor.divider),
    )
}

@Composable
private fun ContextTabContent(
    stem: String,
    items: List<ReasoningContextItem>,
    outputItems: List<ReasoningContextItem>,
    avatars: Map<String, ReasoningAvatarInfo>,
    toolCallTargets: Map<String, PromptRecordTarget>,
    callbacks: ReasoningScreenCallbacks,
    bottomPadding: Dp,
) {
    val listState = rememberLazyListState()
    val scrollTopMetrics by rememberScrollToTopMetrics(listState)
    val scope = rememberCoroutineScope()

    var selectedRole by rememberSaveable(stem) { mutableStateOf("all") }
    var searchOpen by rememberSaveable(stem) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(stem) { mutableStateOf("") }
    var bulkExpandedState by rememberSaveable(stem) { mutableStateOf<Boolean?>(null) }
    var expandedOverrides by remember(stem) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    val availableRoles: List<Pair<String, Int>> =
        remember(items) {
            val counts: LinkedHashMap<String, Int> = LinkedHashMap()
            items.forEach { item ->
                val canonical: String = canonicalContextRole(item.role)
                counts[canonical] = (counts[canonical] ?: 0) + 1
            }
            counts.entries.map { it.key to it.value }
        }

    val filteredItems: List<Pair<Int, ReasoningContextItem>> =
        remember(items, selectedRole, searchQuery) {
            if (selectedRole == "output") return@remember emptyList()
            val kw: String = searchQuery.trim()
            items.mapIndexedNotNull { originalIdx, item ->
                val canonical: String = canonicalContextRole(item.role)
                val matchRole: Boolean = selectedRole == "all" || canonical == selectedRole
                val matchKeyword: Boolean = matchesContextSearch(item, kw)
                if (matchRole && matchKeyword) (originalIdx + 1) to item else null
            }
        }

    val filteredOutputItems: List<Pair<Int, ReasoningContextItem>> =
        remember(outputItems, selectedRole, searchQuery) {
            if (selectedRole != "all" && selectedRole != "output") return@remember emptyList()
            val kw: String = searchQuery.trim()
            outputItems.mapIndexedNotNull { originalIdx, item ->
                if (matchesContextSearch(item, kw)) (originalIdx + 1) to item else null
            }
        }

    val totalCount: Int = items.size + outputItems.size
    val totalVisibleListItems: Int =
        filteredItems.size + if (filteredOutputItems.isNotEmpty()) filteredOutputItems.size + 1 else 0

    fun isItemExpanded(
        key: String,
        defaultCollapsed: Boolean,
    ): Boolean = expandedOverrides[key] ?: bulkExpandedState ?: !defaultCollapsed

    val allVisibleCollapsed: Boolean =
        remember(filteredItems, filteredOutputItems, bulkExpandedState, expandedOverrides) {
            val reqAllCollapsed: Boolean =
                filteredItems.all { (origIdx, item) ->
                    val key = "ctx:${item.itemId}:$origIdx"
                    val defaultCollapsed = item.role.equals("system", ignoreCase = true)
                    !(expandedOverrides[key] ?: bulkExpandedState ?: !defaultCollapsed)
                }
            val outAllCollapsed: Boolean =
                filteredOutputItems.all { (origIdx, outItem) ->
                    val key = "ctx-out:${outItem.itemId}:$origIdx"
                    !(expandedOverrides[key] ?: bulkExpandedState ?: true)
                }
            reqAllCollapsed && outAllCollapsed
        }
    val nextActionIsExpand: Boolean = allVisibleCollapsed

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ContextRoleChip(
                        label = "全部 $totalCount",
                        selected = selectedRole == "all",
                        onClick = { selectedRole = "all" },
                    )
                    availableRoles.forEach { (role, count) ->
                        ContextRoleChip(
                            label = "${roleDisplayLabel(role)} $count",
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                        )
                    }
                    if (outputItems.isNotEmpty()) {
                        ContextRoleChip(
                            label = "输出 ${outputItems.size}",
                            selected = selectedRole == "output",
                            onClick = { selectedRole = "output" },
                        )
                    }
                }
                MaiCompactActionButton(
                    icon = MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.reasoning_filter_search),
                    tint = if (searchOpen || searchQuery.isNotBlank()) MaiColor.accentText else MaiColor.contentSecondary,
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                )
                MaiCompactActionButton(
                    icon =
                        if (nextActionIsExpand) {
                            MaiIcons.Navigation.expand
                        } else {
                            MaiIcons.Navigation.collapse
                        },
                    contentDescription =
                        stringResource(
                            if (nextActionIsExpand) R.string.reasoning_detail_expand_all else R.string.reasoning_detail_collapse_all,
                        ),
                    onClick = {
                        bulkExpandedState = nextActionIsExpand
                        expandedOverrides = emptyMap()
                    },
                )
                MaiCompactActionButton(
                    icon = MaiIcons.Navigation.scrollToBottom,
                    contentDescription = stringResource(R.string.reasoning_detail_jump_bottom),
                    onClick = {
                        if (totalVisibleListItems > 0) {
                            scope.launch { listState.animateScrollToItem(totalVisibleListItems - 1) }
                        }
                    },
                )
            }

            AnimatedVisibility(visible = searchOpen) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = MaiSpacing.page, end = MaiSpacing.page, bottom = 8.dp),
                ) {
                    MaiTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = stringResource(R.string.reasoning_filter_search),
                        placeholder = stringResource(R.string.reasoning_detail_context_search_hint),
                    )
                }
            }
            MaiDivider()
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = MaiSpacing.page,
                        top = MaiSpacing.inline,
                        end = MaiSpacing.page,
                        bottom = bottomPadding + 64.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                itemsIndexed(filteredItems, key = { _, (origIdx, it) -> "ctx:${it.itemId}:$origIdx" }) { _, (origIdx, item) ->
                    val itemKey = "ctx:${item.itemId}:$origIdx"
                    val defaultCollapsed: Boolean = item.role.equals("system", ignoreCase = true)
                    val expanded: Boolean = isItemExpanded(key = itemKey, defaultCollapsed = defaultCollapsed)
                    ContextItemCard(
                        index = origIdx,
                        item = item,
                        avatars = avatars,
                        toolCallTargets = emptyMap(),
                        callbacks = callbacks,
                        collapsible = true,
                        defaultCollapsed = defaultCollapsed,
                        expanded = expanded,
                        onToggleExpanded = {
                            expandedOverrides = expandedOverrides + (itemKey to !expanded)
                        },
                    )
                }
                if (filteredOutputItems.isNotEmpty()) {
                    item(key = "ctx-output-divider") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MaiDivider()
                            MaiText(
                                text = stringResource(R.string.reasoning_detail_context_output_section, filteredOutputItems.size),
                                role = MaiTextRole.Subtitle,
                                tone = MaiTextTone.AccentText,
                            )
                        }
                    }
                    itemsIndexed(filteredOutputItems, key = {
                        _,
                        (origIdx, it),
                        ->
                        "ctx-out:${it.itemId}:$origIdx"
                    }) { _, (origIdx, outItem) ->
                        val itemKey = "ctx-out:${outItem.itemId}:$origIdx"
                        val expanded: Boolean = isItemExpanded(key = itemKey, defaultCollapsed = false)
                        ContextItemCard(
                            index = origIdx,
                            item = outItem,
                            avatars = avatars,
                            toolCallTargets = toolCallTargets,
                            callbacks = callbacks,
                            collapsible = true,
                            defaultCollapsed = false,
                            expanded = expanded,
                            onToggleExpanded = {
                                expandedOverrides = expandedOverrides + (itemKey to !expanded)
                            },
                        )
                    }
                }
            }

            MaiScrollToTopButton(
                progress = scrollTopMetrics.progress,
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                contentDescription = stringResource(CoreUiR.string.mai_scroll_to_top),
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = MaiSpacing.page, bottom = bottomPadding + MaiSpacing.field),
            )
        }
    }
}

@Composable
private fun ContextRoleChip(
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

@Composable
private fun ToolsTabContent(
    stem: String,
    definitions: List<ReasoningToolDefinitionView>,
    callbacks: ReasoningScreenCallbacks,
    bottomPadding: Dp,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = MaiSpacing.page,
                top = MaiSpacing.inline,
                end = MaiSpacing.page,
                bottom = bottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        itemsIndexed(definitions, key = { idx, def -> "tool:${def.name}:$idx" }) { idx, def ->
            var expanded by rememberSaveable("tool-$stem-$idx-${def.name}") { mutableStateOf(false) }
            var viewModeName by rememberSaveable("tool-mode-$stem-$idx-${def.name}") {
                mutableStateOf(ToolDefViewMode.Params.name)
            }
            val viewMode: ToolDefViewMode =
                ToolDefViewMode.entries.firstOrNull { it.name == viewModeName } ?: ToolDefViewMode.Params

            MaiFoldCard(
                title = def.name,
                subtitle = def.description.takeIf(String::isNotBlank),
                expanded = expanded,
                onToggle = { expanded = !expanded },
                compact = true,
                trailing = {
                    if (def.parameters.isNotEmpty()) {
                        MaiTag(
                            text = stringResource(R.string.reasoning_detail_tool_params_count, def.parameters.size),
                            tone = MaiTagTone.Neutral,
                        )
                    }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .clip(MaiShape.field)
                                .background(MaiColor.surfaceSunken)
                                .border(1.dp, MaiColor.border.copy(alpha = 0.5f), MaiShape.field)
                                .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ToolModeSegment(
                            label = stringResource(R.string.reasoning_detail_tool_mode_params),
                            selected = viewMode == ToolDefViewMode.Params,
                            onClick = { viewModeName = ToolDefViewMode.Params.name },
                        )
                        ToolModeSegment(
                            label = stringResource(R.string.reasoning_detail_tool_mode_raw),
                            selected = viewMode == ToolDefViewMode.Raw,
                            onClick = { viewModeName = ToolDefViewMode.Raw.name },
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    ToolCopyIconButton(
                        onClick = { callbacks.onCopyText(def.name, def.rawJson) },
                    )
                }

                when (viewMode) {
                    ToolDefViewMode.Params -> {
                        MaiRecessedCard(
                            surfaceColor = MaiColor.surfaceSunken,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            if (def.parameters.isEmpty()) {
                                MaiText(
                                    text = stringResource(R.string.reasoning_detail_tool_no_params),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    def.parameters.forEachIndexed { paramIdx, param ->
                                        if (paramIdx > 0) {
                                            MaiDivider(engraved = false)
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    MaiText(
                                                        text = param.name,
                                                        role = MaiTextRole.Code,
                                                        tone = MaiTextTone.AccentText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    if (param.type.isNotBlank()) {
                                                        MaiText(
                                                            text = param.type,
                                                            role = MaiTextRole.Caption,
                                                            tone = MaiTextTone.Secondary,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                                if (param.required) {
                                                    MaiTag(
                                                        text = stringResource(R.string.reasoning_detail_tool_required),
                                                        tone = MaiTagTone.Status(MaiStatus.Warning),
                                                    )
                                                }
                                            }
                                            if (param.description.isNotBlank()) {
                                                MaiText(
                                                    text = param.description,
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

                    ToolDefViewMode.Raw -> {
                        MaiJsonView(
                            document = def.schemaDoc,
                            showToolbar = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolModeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(MaiShape.field)
                .background(if (selected) MaiColor.accent.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(role = Role.Tab, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Secondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ToolCopyIconButton(onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(28.dp)
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(1.dp, MaiColor.border.copy(alpha = 0.5f), MaiShape.field)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = MaiIcons.Action.copy,
            contentDescription = stringResource(R.string.reasoning_action_copy),
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun PlainTextTabContent(
    stem: String,
    content: String,
    callbacks: ReasoningScreenCallbacks,
    bottomPadding: Dp,
) {
    val chunks: List<String> = remember(content) { content.chunked(4_096) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.weight(1f))
            MaiButton(
                text = stringResource(R.string.reasoning_action_copy),
                onClick = { callbacks.onCopyText("$stem.txt", content) },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                icon = MaiIcons.Action.copy,
            )
        }
        MaiDivider()
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    top = MaiSpacing.inline,
                    end = MaiSpacing.page,
                    bottom = bottomPadding,
                ),
        ) {
            itemsIndexed(chunks, key = { idx, _ -> "txt-$idx" }) { _, chunk ->
                MaiText(text = chunk, role = MaiTextRole.Code)
            }
        }
    }
}

@Composable
private fun EmbeddedGenerationAttemptItem(
    index: Int,
    attempt: ReasoningGenerationAttempt,
) {
    var expanded by rememberSaveable(attempt.attemptId, index, "embedded") { mutableStateOf(false) }
    val succeeded: Boolean = isAttemptSucceeded(attempt.status) && attempt.errorMessage.isNullOrBlank()
    val metaLine: String =
        listOfNotNull(
            attempt.durationMs.takeIf { it > 0.0 }?.let(::formatReasoningDuration),
            attempt.totalTokens.takeIf { it > 0 }?.let { "${formatCompactTokens(it)} tok" },
            attempt.errorStatusCode?.let { "HTTP $it" },
            attempt.wireProtocol.takeIf(String::isNotBlank),
        ).joinToString(" · ")

    MaiRecessedCard(
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    MaiText(
                        text = "#$index · ${attempt.model.ifBlank { attempt.provider }}",
                        role = MaiTextRole.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (metaLine.isNotBlank()) {
                        MaiText(
                            text = metaLine,
                            role = MaiTextRole.Caption,
                            tone = if (succeeded) MaiTextTone.Secondary else MaiTextTone.DangerText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!succeeded) {
                    MaiTag(
                        text = formatLlmStatusLabel(attempt.status),
                        tone = MaiTagTone.Status(MaiStatus.Danger),
                    )
                }
                MaiIcon(
                    ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiDivider(engraved = false)
                    GenerationAttemptDetailsBody(attempt = attempt)
                }
            }
        }
    }
}

@Composable
internal fun GenerationAttemptCard(
    index: Int,
    attempt: ReasoningGenerationAttempt,
) {
    var expanded by rememberSaveable(attempt.attemptId, index) { mutableStateOf(false) }
    val succeeded: Boolean = isAttemptSucceeded(attempt.status) && attempt.errorMessage.isNullOrBlank()
    val subtitleText: String =
        listOfNotNull(
            attempt.durationMs.takeIf { it > 0.0 }?.let(::formatReasoningDuration),
            attempt.totalTokens.takeIf { it > 0 }?.let { "${formatCompactTokens(it)} tok" },
            attempt.errorStatusCode?.let { "HTTP $it" },
            attempt.wireProtocol.takeIf { it.isNotBlank() && attempt.totalTokens <= 0 },
            attempt.operation.takeIf { it.isNotBlank() && attempt.wireProtocol.isBlank() && attempt.totalTokens <= 0 },
        ).joinToString(" · ")

    MaiFoldCard(
        title = "#$index · ${attempt.model.ifBlank { attempt.provider }}",
        subtitle = subtitleText.takeIf(String::isNotBlank),
        expanded = expanded,
        onToggle = { expanded = !expanded },
        compact = true,
        accentColor = if (succeeded) MaiColor.success else MaiColor.danger,
        trailing =
            if (!succeeded) {
                {
                    MaiTag(
                        text = formatLlmStatusLabel(attempt.status),
                        tone = MaiTagTone.Status(MaiStatus.Danger),
                    )
                }
            } else {
                null
            },
    ) {
        GenerationAttemptDetailsBody(attempt = attempt)
    }
}

@Composable
private fun GenerationAttemptDetailsBody(attempt: ReasoningGenerationAttempt) {
    if (!attempt.requestItemDiffSummary.isNullOrBlank()) {
        MaiTag(text = attempt.requestItemDiffSummary, tone = MaiTagTone.Status(MaiStatus.Warning))
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MaiKeyValueRow(
            label = "调度轮次",
            value =
                stringResource(
                    R.string.reasoning_detail_attempt_round,
                    attempt.workflowAttempt,
                    attempt.providerAttempt,
                    attempt.modelAttempt,
                ),
        )
        if (attempt.workflowPurpose.isNotBlank() && attempt.workflowPurpose != "default") {
            MaiKeyValueRow(label = "流程目标", value = attempt.workflowPurpose)
        }
        if (attempt.provider.isNotBlank()) {
            MaiKeyValueRow(label = "提供商", value = attempt.provider)
        }
        if (attempt.clientType.isNotBlank()) {
            MaiKeyValueRow(label = "客户端", value = attempt.clientType, monospaceValue = true)
        }
        if (attempt.operation.isNotBlank()) {
            MaiKeyValueRow(label = "操作类型", value = attempt.operation, monospaceValue = true)
        }
        if (attempt.wireProtocol.isNotBlank()) {
            MaiKeyValueRow(label = "传输协议", value = attempt.wireProtocol, monospaceValue = true)
        }
        val startTime: String = formatContextItemTimestamp(attempt.startedAt)
        if (startTime.isNotBlank()) {
            MaiKeyValueRow(label = "开始时间", value = startTime, monospaceValue = true)
        }
        if (attempt.endpoint.isNotBlank()) {
            MaiKeyValueRow(label = "接口路径", value = attempt.endpoint, monospaceValue = true)
        }
        if (!attempt.requestParametersSummary.isNullOrBlank()) {
            MaiKeyValueRow(label = "调用参数", value = attempt.requestParametersSummary, monospaceValue = true)
        }
    }

    if (!attempt.errorType.isNullOrBlank() ||
        attempt.errorStatusCode != null ||
        !attempt.errorMessage.isNullOrBlank() ||
        attempt.retryIntervalSec != null
    ) {
        MaiRecessedCard {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    attempt.errorType?.let { MaiTag(text = it, tone = MaiTagTone.Status(MaiStatus.Danger)) }
                    attempt.errorStatusCode?.let { MaiTag(text = "HTTP $it", tone = MaiTagTone.Status(MaiStatus.Danger)) }
                    attempt.retryIntervalSec?.let { sec ->
                        MaiTag(
                            text = stringResource(R.string.reasoning_detail_attempt_retry, formatReasoningDuration(sec * 1_000.0)),
                            tone = MaiTagTone.Status(MaiStatus.Warning),
                        )
                    }
                }
                if (!attempt.errorMessage.isNullOrBlank()) {
                    MaiText(text = attempt.errorMessage, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                }
            }
        }
    }

    if (attempt.promptTokens > 0 ||
        attempt.completionTokens > 0 ||
        attempt.cacheHitTokens > 0 ||
        attempt.cacheMissTokens > 0
    ) {
        val tokenLine: String =
            buildString {
                if (attempt.promptTokens > 0 || attempt.completionTokens > 0) {
                    append("输入 ${attempt.promptTokens} / 输出 ${attempt.completionTokens}")
                }
                if (attempt.cacheHitTokens > 0 || attempt.cacheMissTokens > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("缓存命中 ${attempt.cacheHitTokens} / 未命中 ${attempt.cacheMissTokens}")
                }
            }
        MaiText(
            text = tokenLine,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }

    attempt.wireRequestDoc?.let { doc ->
        MaiJsonView(
            document = doc,
            title = "Wire Request",
        )
    } ?: attempt.wireRequestPreview?.let { req ->
        MaiJsonView(
            jsonText = req,
            title = "Wire Request",
        )
    }

    attempt.wireResponseDoc?.let { doc ->
        MaiJsonView(
            document = doc,
            title = "Wire Response",
        )
    } ?: attempt.wireResponsePreview?.let { resp ->
        MaiJsonView(
            jsonText = resp,
            title = "Wire Response",
        )
    }
}

private fun isAttemptSucceeded(status: String): Boolean =
    status.contains("succeed", ignoreCase = true) ||
        status.equals("ok", ignoreCase = true) ||
        status.equals("success", ignoreCase = true)

private fun matchesContextSearch(
    item: ReasoningContextItem,
    kw: String,
): Boolean {
    if (kw.isEmpty()) return true
    return item.readableText.contains(kw, ignoreCase = true) ||
        item.toolOutputName.contains(kw, ignoreCase = true) ||
        (item.toolCall?.name?.contains(kw, ignoreCase = true) == true) ||
        (item.toolCall?.argumentsFormatted?.contains(kw, ignoreCase = true) == true)
}

private fun canonicalContextRole(rawRole: String): String =
    when (rawRole.trim().lowercase()) {
        "system" -> "system"
        "user" -> "user"
        "assistant" -> "assistant"
        "reasoning" -> "reasoning"
        "function_call", "tool" -> "tool"
        else -> "other"
    }

private fun roleDisplayLabel(canonical: String): String =
    when (canonical) {
        "system" -> "System"
        "user" -> "User"
        "assistant" -> "Assistant"
        "reasoning" -> "思考"
        "tool" -> "工具"
        else -> "其他"
    }
