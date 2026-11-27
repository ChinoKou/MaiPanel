package io.github.chinokou.maipanel.feature.apps.chat.ui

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToBottomButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.conversation.MaiMessageBubble
import io.github.chinokou.maipanel.core.ui.conversation.MaiReplyQuoteBlock
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToBottomMetrics
import io.github.chinokou.maipanel.core.ui.media.MaiAvatarImage
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MaiVoicePlayer
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.platform.BackgroundGapCard
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatRichSegment
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
internal fun ChatRoomPane(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollMetrics by rememberScrollToBottomMetrics(
        listState = listState,
        startOffsetItems = 2f,
        fullOffsetItems = 10f,
    )
    val scope = rememberCoroutineScope()
    val riskConfirmation = rememberRiskConfirmation()
    var autoScroll by rememberSaveable { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var tickMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val activeStage = state.observe.activeStage
    val hasActiveStage: Boolean = isObserveStageRunning(activeStage)
    val hasRunningPlanner: Boolean =
        state.activeRoomEntries.any { entry ->
            entry is ChatRoomTimelineEntry.Reaction &&
                entry.item is ChatObserveTimelineItem.PlannerCycle &&
                !entry.item.finalized
        }
    val initialStageDisplay: ObserveStageDisplayUi =
        resolveObserveStageDisplay(
            stage = activeStage,
            connectionStatus = state.connectionStatus,
            receivingActive = state.receivingActive,
            nowMillis = tickMillis,
        )

    LaunchedEffect(initialStageDisplay.needsSecondTicker, state.observe.runningSubagentCount) {
        if (initialStageDisplay.needsSecondTicker || state.observe.runningSubagentCount > 0) {
            while (true) {
                tickMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    LaunchedEffect(state.activeRoomEntries.size, hasActiveStage, autoScroll) {
        val totalItems: Int = state.activeRoomEntries.size + if (hasActiveStage && !hasRunningPlanner) 1 else 0
        if (autoScroll && totalItems > 0) {
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(totalItems - 1)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to scrollMetrics }
            .distinctUntilChanged()
            .collect { (scrolling, metrics) ->
                if (scrolling && !isProgrammaticScroll) {
                    if (autoScroll && metrics.distanceItems > 1.2f) {
                        autoScroll = false
                    } else if (!autoScroll && metrics.isNearBottom) {
                        autoScroll = true
                    }
                }
            }
    }

    val clearTitle: String = stringResource(R.string.chat_clear_confirm_title)
    val clearSummary: String = stringResource(R.string.chat_clear_confirm_summary)
    val clearLabel: String = stringResource(R.string.chat_action_clear_history)

    MaiScaffold(
        modifier = modifier,
        topBar = {
            val stageDisplay: ObserveStageDisplayUi =
                resolveObserveStageDisplay(
                    stage = activeStage,
                    connectionStatus = state.connectionStatus,
                    receivingActive = state.receivingActive,
                    nowMillis = tickMillis,
                )
            val subtitleText: String =
                when {
                    stageDisplay.isActive || stageDisplay.isError || stageDisplay.isWarning -> stageDisplay.shortLabel
                    state.activeTabIsTyping -> "回复中"
                    else -> state.activeTabSubtitle
                }
            MaiTopBar(
                title = state.activeTabTitle,
                onBack = onBack,
                titleSuffix = {
                    if (subtitleText.isNotBlank()) {
                        MaiTag(
                            text = subtitleText,
                            tone =
                                if (stageDisplay.isActive || state.activeTabIsTyping) {
                                    MaiTagTone.Status(MaiStatus.Info)
                                } else {
                                    MaiTagTone.Neutral
                                },
                        )
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.refresh,
                            contentDescription = stringResource(R.string.chat_action_pull_history),
                            onClick = callbacks.onPullActiveHistory,
                            loading = state.pullingHistory,
                        )
                        if (state.observe.observeSessionId != null) {
                            MaiCompactActionButton(
                                icon = MaiIcons.Domain.statistics,
                                contentDescription = stringResource(R.string.chat_observe_toolbar_stats),
                                onClick = { callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.Stats) },
                            )
                            MaiCompactActionButton(
                                icon = MaiIcons.Domain.memory,
                                contentDescription = stringResource(R.string.chat_observe_toolbar_context),
                                onClick = { callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.ActiveContext) },
                            )
                            if (state.observe.subagents.isNotEmpty()) {
                                MaiCompactActionButton(
                                    icon = MaiIcons.Domain.tools,
                                    contentDescription = stringResource(R.string.chat_observe_panel_subagents),
                                    onClick = { callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.Subagents) },
                                    tint = if (state.observe.runningSubagentCount > 0) MaiColor.info else MaiColor.accent,
                                )
                            }
                        }
                        MaiCompactActionButton(
                            icon = MaiIcons.Action.delete,
                            contentDescription = clearLabel,
                            onClick = {
                                riskConfirmation.request(
                                    action =
                                        RiskAction(
                                            level = MaiRiskLevel.Irreversible,
                                            title = clearTitle,
                                            summary = clearSummary,
                                            confirmLabel = clearLabel,
                                        ),
                                    onConfirmed = callbacks.onClearActiveHistory,
                                )
                            },
                            tint = MaiColor.danger,
                        )
                    }
                },
            )
        },
        bottomBar = {
            ChatComposerBar(state = state, callbacks = callbacks)
        },
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.feedback != null || state.showBackgroundGapBanner) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        state.feedback?.let { fb ->
                            MaiBanner(
                                title = fb.message,
                                status = if (fb.isError) MaiStatus.Danger else MaiStatus.Info,
                                actionLabel = stringResource(R.string.chat_action_dismiss),
                                onAction = callbacks.onDismissFeedback,
                            )
                        }
                        if (state.showBackgroundGapBanner) {
                            BackgroundGapCard(
                                title = stringResource(R.string.chat_bg_gap_title),
                                message = stringResource(R.string.chat_bg_gap_message),
                                primaryActionText = stringResource(R.string.chat_bg_gap_restore),
                                onPrimaryAction = callbacks.onRestoreAfterGap,
                                onEnableKeepAlive = callbacks.onOpenKeepAliveSettings,
                                onDismissForSession = callbacks.onDismissGapForSession,
                                onDismissForever = callbacks.onDismissGapForever,
                            )
                        }
                    }
                }

                if (state.activeRoomEntries.isEmpty() && !hasActiveStage) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        MaiEmptyState(
                            title = stringResource(R.string.chat_messages_empty_title),
                            description = stringResource(R.string.chat_messages_empty_desc),
                            icon = MaiIcons.Domain.chat,
                            actionLabel = stringResource(R.string.chat_action_pull_history),
                            onAction = callbacks.onPullActiveHistory,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding =
                            PaddingValues(
                                start = MaiSpacing.page,
                                end = MaiSpacing.page,
                                top = MaiSpacing.field,
                                bottom = 72.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        items(state.activeRoomEntries, key = { it.stableKey }) { entry ->
                            when (entry) {
                                is ChatRoomTimelineEntry.Message -> {
                                    val item: ChatMessageItemUi = entry.item
                                    val highlighted: Boolean =
                                        !state.highlightedMessageId.isNullOrBlank() &&
                                            state.highlightedMessageId == item.serverMessageId
                                    ChatMessageRow(
                                        item = item,
                                        highlighted = highlighted,
                                        callbacks = callbacks,
                                        onReplyClick = { targetId ->
                                            val targetIndex: Int? = callbacks.onLocateReplyTarget(targetId)
                                            if (targetIndex != null) {
                                                autoScroll = false
                                                scope.launch { listState.animateScrollToItem(targetIndex) }
                                            }
                                        },
                                    )
                                }

                                is ChatRoomTimelineEntry.Reaction -> {
                                    val mapped: List<ObserveTimelineEntry> =
                                        remember(entry.item) { buildObserveTimelineEntries(listOf(entry.item)) }
                                    mapped.forEach { reactionEntry ->
                                        AgentInlineReactionEntry(
                                            entry = reactionEntry,
                                            defaultExpanded = false,
                                            callbacks = callbacks,
                                        )
                                    }
                                }
                            }
                        }
                        if (activeStage != null && hasActiveStage && !hasRunningPlanner) {
                            item(key = "agent-live-stage-pulse") {
                                AgentLiveStagePulseBar(
                                    stage = activeStage,
                                    nowMillis = tickMillis,
                                )
                            }
                        }
                    }
                }
            }

            MaiScrollToBottomButton(
                progress = scrollMetrics.progress,
                onClick = {
                    autoScroll = true
                    val total: Int = state.activeRoomEntries.size + if (hasActiveStage && !hasRunningPlanner) 1 else 0
                    if (total > 0) {
                        scope.launch { listState.animateScrollToItem(total - 1) }
                    }
                },
                contentDescription = stringResource(R.string.chat_scroll_to_bottom),
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = MaiSpacing.page, bottom = MaiSpacing.field),
            )
        }
    }

    if (state.observe.activeAuxPanel != ChatObserveAuxPanel.None) {
        ChatObserveAuxModalDialog(
            state = state.observe,
            nowMillis = tickMillis,
            callbacks = callbacks,
        )
    }

    riskConfirmation.Host()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageRow(
    item: ChatMessageItemUi,
    highlighted: Boolean,
    callbacks: ChatScreenCallbacks,
    onReplyClick: (String) -> Unit,
) {
    if (item.isSystem || item.isError) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MaiTag(
                text = item.content,
                tone = if (item.isError) MaiTagTone.Status(MaiStatus.Danger) else MaiTagTone.Neutral,
                icon = if (item.isError) MaiIcons.Status.error else MaiIcons.Status.info,
            )
        }
        return
    }

    val replySegment: ChatRichSegment.Reply? =
        item.segments.firstOrNull { it is ChatRichSegment.Reply } as? ChatRichSegment.Reply
    val bodySegments: List<ChatRichSegment> = item.segments.filterNot { it is ChatRichSegment.Reply }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (item.isOutgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!item.isOutgoing) {
            MaiAvatarImage(
                source = item.avatarSource,
                fallbackLabel = item.senderName,
                size = 34.dp,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
        }
        Column(
            horizontalAlignment = if (item.isOutgoing) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!item.isOutgoing) {
                    MaiText(text = item.senderName, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                if (item.timeLabel.isNotBlank()) {
                    MaiText(text = item.timeLabel, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                if (item.isOutgoing) {
                    MaiText(text = item.senderName, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
            }

            MaiMessageBubble(
                isOutgoing = item.isOutgoing,
                highlightBorderColor = if (highlighted) MaiColor.info else null,
                modifier =
                    if (highlighted) {
                        Modifier.maiHighlightBorder(MaiHighlightState.Running, shape = MaiShape.card)
                    } else {
                        Modifier
                    },
            ) {
                if (replySegment != null) {
                    MaiReplyQuoteBlock(
                        senderName = replySegment.senderName,
                        contentPreview = replySegment.preview.ifBlank { stringResource(R.string.chat_reply_placeholder) },
                        onClick =
                            if (replySegment.targetMessageId.isNotBlank()) {
                                { onReplyClick(replySegment.targetMessageId) }
                            } else {
                                null
                            },
                    )
                }

                if (bodySegments.isEmpty()) {
                    if (item.content.isNotBlank()) {
                        MaiText(text = item.content, role = MaiTextRole.Body)
                    }
                } else {
                    bodySegments.forEach { segment ->
                        when (segment) {
                            is ChatRichSegment.Text -> {
                                if (segment.text.isNotBlank()) {
                                    MaiText(text = segment.text, role = MaiTextRole.Body)
                                }
                            }

                            is ChatRichSegment.At -> {
                                MaiTag(text = "@${segment.displayName}", tone = MaiTagTone.Accent)
                            }

                            is ChatRichSegment.Image -> {
                                val bytes: ByteArray? =
                                    remember(segment.inlineBase64, segment.cacheKey) {
                                        callbacks.onResolveSegmentBytes(segment.inlineBase64, segment.cacheKey)
                                    }
                                if (bytes != null) {
                                    val source = MediaSource.Inline(bytes = bytes, contentType = segment.mimeType)
                                    MaiMediaThumbnail(
                                        source = source,
                                        contentDescription = segment.fileName.ifBlank { null },
                                        contentScale = ContentScale.Crop,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 120.dp, max = 220.dp)
                                                .clip(MaiShape.field)
                                                .clickable(role = Role.Button) {
                                                    callbacks.onOpenLightbox(
                                                        ChatLightboxTargetUi(
                                                            source = source,
                                                            title = segment.fileName.ifBlank { "image.png" },
                                                            rawBytes = bytes,
                                                            mimeType = segment.mimeType,
                                                        ),
                                                    )
                                                },
                                    )
                                } else {
                                    MaiTag(text = stringResource(R.string.chat_media_unavailable), tone = MaiTagTone.Muted)
                                }
                            }

                            is ChatRichSegment.Emoji -> {
                                val bytes: ByteArray? =
                                    remember(segment.inlineBase64, segment.cacheKey) {
                                        callbacks.onResolveSegmentBytes(segment.inlineBase64, segment.cacheKey)
                                    }
                                if (bytes != null) {
                                    val source = MediaSource.Inline(bytes = bytes, contentType = segment.mimeType)
                                    MaiMediaThumbnail(
                                        source = source,
                                        contentScale = ContentScale.Fit,
                                        modifier =
                                            Modifier
                                                .size(96.dp)
                                                .clip(MaiShape.field)
                                                .clickable(role = Role.Button) {
                                                    callbacks.onOpenLightbox(
                                                        ChatLightboxTargetUi(
                                                            source = source,
                                                            title = segment.fileName.ifBlank { "emoji.png" },
                                                            rawBytes = bytes,
                                                            mimeType = segment.mimeType,
                                                        ),
                                                    )
                                                },
                                    )
                                } else {
                                    MaiTag(text = stringResource(R.string.chat_emoji_placeholder), tone = MaiTagTone.Muted)
                                }
                            }

                            is ChatRichSegment.Voice -> {
                                val bytes: ByteArray? =
                                    remember(segment.inlineBase64, segment.cacheKey) {
                                        callbacks.onResolveSegmentBytes(segment.inlineBase64, segment.cacheKey)
                                    }
                                if (bytes != null) {
                                    MaiVoicePlayer(audioBytes = bytes, mimeType = segment.mimeType)
                                } else {
                                    MaiTag(text = stringResource(R.string.chat_voice_unavailable), tone = MaiTagTone.Muted)
                                }
                            }

                            is ChatRichSegment.FileAttachment -> {
                                val inlineBytes: ByteArray? =
                                    remember(segment.inlineBase64, segment.cacheKey) {
                                        callbacks.onResolveSegmentBytes(segment.inlineBase64, segment.cacheKey)
                                    }
                                ChatFileAttachmentCard(
                                    segment = segment,
                                    onPreviewText =
                                        if (!segment.fileRef.isNullOrBlank()) {
                                            { callbacks.onPreviewFileText(segment.name, segment.fileRef) }
                                        } else {
                                            null
                                        },
                                    onDownload = {
                                        callbacks.onDownloadFile(segment.name, segment.mimeType, segment.fileRef, inlineBytes)
                                    },
                                )
                            }

                            is ChatRichSegment.Forward -> {
                                var expanded by rememberSaveable { mutableStateOf(false) }
                                MaiFoldCard(
                                    title = stringResource(R.string.chat_forward_title, segment.nodes.size),
                                    expanded = expanded,
                                    onToggle = { expanded = !expanded },
                                    compact = true,
                                ) {
                                    segment.nodes.forEach { node ->
                                        MaiText(
                                            text = "${node.senderName}: ${node.content}",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }

                            is ChatRichSegment.Unknown -> {
                                MaiTag(text = segment.fallbackText, tone = MaiTagTone.Muted)
                            }

                            is ChatRichSegment.Reply -> {}
                        }
                    }
                }
            }
        }
        if (item.isOutgoing) {
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiAvatarImage(
                source = item.avatarSource,
                fallbackLabel = item.senderName,
                size = 34.dp,
            )
        }
    }
}

@Composable
private fun ChatFileAttachmentCard(
    segment: ChatRichSegment.FileAttachment,
    onPreviewText: (() -> Unit)?,
    onDownload: () -> Unit,
) {
    MaiSurface(kind = MaiSurfaceKind.Screen, shape = MaiShape.field, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.inline, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MaiIcon(
                    ref = MaiIcons.Action.attachFile,
                    contentDescription = null,
                    tint = MaiColor.accent,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    MaiText(text = segment.name, role = MaiTextRole.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    MaiText(
                        text = formatFileSize(segment.sizeBytes),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onPreviewText != null) {
                    MaiButton(
                        text = stringResource(R.string.chat_file_preview_text),
                        onClick = onPreviewText,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
                MaiButton(
                    text = stringResource(R.string.chat_file_download),
                    onClick = onDownload,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.download,
                )
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
) {
    val canSend: Boolean =
        !state.sending &&
            (
                state.composerText.isNotBlank() ||
                    state.pendingImages.isNotEmpty() ||
                    state.pendingFiles.any { !it.uploading && !it.fileRef.isNullOrBlank() }
            )

    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            if (state.pendingImages.isNotEmpty() || state.pendingFiles.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.pendingImages.forEach { img ->
                        Box(modifier = Modifier.size(56.dp)) {
                            MaiMediaThumbnail(
                                source = MediaSource.Inline(bytes = img.bytes, contentType = img.mimeType),
                                modifier = Modifier.fillMaxSize().clip(MaiShape.field),
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                        .clip(MaiShape.pill)
                                        .background(MaiColor.surface)
                                        .clickable(role = Role.Button) { callbacks.onRemovePendingImage(img.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                MaiIcon(ref = MaiIcons.Navigation.close, contentDescription = null, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                    state.pendingFiles.forEach { file ->
                        Row(
                            modifier =
                                Modifier
                                    .clip(MaiShape.field)
                                    .background(MaiColor.surfaceSunken)
                                    .border(1.dp, MaiColor.border, MaiShape.field)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MaiText(
                                text =
                                    if (file.uploading) {
                                        "${file.fileName}…"
                                    } else {
                                        file.fileName
                                    },
                                role = MaiTextRole.Caption,
                                maxLines = 1,
                            )
                            MaiIcon(
                                ref = MaiIcons.Navigation.close,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(14.dp)
                                        .clickable(role = Role.Button) { callbacks.onRemovePendingFile(file.id) },
                            )
                        }
                    }
                }
            }

            MaiTextField(
                value = state.composerText,
                onValueChange = callbacks.onComposerTextChange,
                label = stringResource(R.string.chat_composer_label),
                placeholder = stringResource(R.string.chat_composer_placeholder),
                labelPlacement = MaiFieldLabelPlacement.Above,
                minLines = 1,
                maxLines = 4,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiCompactActionButton(
                    icon = MaiIcons.Action.imageAdd,
                    contentDescription = stringResource(R.string.chat_composer_add_image),
                    onClick = callbacks.onPickImages,
                )
                if (state.filesFeatureEnabled) {
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.attachFile,
                        contentDescription = stringResource(R.string.chat_composer_add_file),
                        onClick = callbacks.onPickFiles,
                    )
                }
                MaiCompactActionButton(
                    icon = MaiIcons.BotSettings.emoji,
                    contentDescription = stringResource(R.string.chat_composer_emojis),
                    onClick = callbacks.onOpenUserEmojiSheet,
                )
                Row(
                    modifier =
                        Modifier
                            .clip(MaiShape.pill)
                            .background(MaiColor.surfaceSunken)
                            .border(1.dp, MaiColor.border.copy(alpha = 0.6f), MaiShape.pill)
                            .clickable(role = Role.Button, onClick = callbacks.onOpenOwnerIdentitySheet)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    MaiAvatarImage(
                        source = state.ownerAvatarSource,
                        fallbackLabel = state.ownerUserName,
                        size = 18.dp,
                    )
                    MaiText(
                        text = stringResource(R.string.chat_send_as_label, state.ownerUserName.ifBlank { "我" }),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                MaiButton(
                    text = stringResource(R.string.chat_action_send),
                    onClick = callbacks.onSendMessage,
                    enabled = canSend,
                    icon = MaiIcons.Action.send,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

internal fun formatFileSize(bytes: Long): String =
    when {
        bytes < 1024L -> "${bytes}B"
        bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)}KB"
        else -> "${"%.1f".format(bytes / (1024.0 * 1024.0))}MB"
    }
