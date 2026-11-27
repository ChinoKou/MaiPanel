package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToBottomButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.list.rememberScrollToBottomMetrics
import io.github.chinokou.maipanel.core.ui.platform.BackgroundGapCard
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.chat.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** 外部聊天流的实时观察界面（四元素顶栏、展开抽屉与回合聚合时间线）。 */
@Composable
internal fun ChatObservePane(
    sessionId: String,
    streamUi: ObservedStreamSummaryUi?,
    observe: ChatObservePanelState,
    connectionStatus: ChatConnectionUiStatus,
    feedback: ChatFeedbackUi?,
    callbacks: ChatScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val windowClass = currentMaiWindowClass()
    val isExpanded: Boolean = windowClass.width == MaiWidthClass.Expanded
    var tickMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var moreDrawerExpanded by rememberSaveable(sessionId) { mutableStateOf(false) }

    val initialStageDisplay: ObserveStageDisplayUi =
        resolveObserveStageDisplay(
            stage = observe.activeStage,
            connectionStatus = connectionStatus,
            receivingActive = observe.observeReceivingActive,
            nowMillis = tickMillis,
        )

    LaunchedEffect(initialStageDisplay.needsSecondTicker, observe.runningSubagentCount) {
        if (initialStageDisplay.needsSecondTicker || observe.runningSubagentCount > 0) {
            while (true) {
                tickMillis = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    val stageDisplay: ObserveStageDisplayUi =
        resolveObserveStageDisplay(
            stage = observe.activeStage,
            connectionStatus = connectionStatus,
            receivingActive = observe.observeReceivingActive,
            nowMillis = tickMillis,
        )

    val title: String =
        streamUi?.stream?.displayName
            ?: observe.sessionInfo?.sessionName
            ?: stringResource(R.string.chat_observed_detail_title)

    val isDisconnected: Boolean =
        connectionStatus == ChatConnectionUiStatus.Disconnected ||
            connectionStatus == ChatConnectionUiStatus.Reconnecting ||
            connectionStatus == ChatConnectionUiStatus.Suspended
    val isSyncing: Boolean =
        connectionStatus == ChatConnectionUiStatus.Connecting ||
            observe.sessionInfo?.loadingHistory == true

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = title,
                onBack = onBack,
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        ObserveStatusCapsule(
                            stageDisplay = stageDisplay,
                            isDisconnected = isDisconnected,
                            isSyncing = isSyncing,
                            onStatusClick = {
                                val next: ChatObserveAuxPanel =
                                    if (observe.activeAuxPanel == ChatObserveAuxPanel.Stats) {
                                        ChatObserveAuxPanel.None
                                    } else {
                                        ChatObserveAuxPanel.Stats
                                    }
                                callbacks.onOpenObserveAuxPanel(next)
                            },
                            onRefreshOrReconnect = {
                                if (isDisconnected || !observe.observeReceivingActive) {
                                    callbacks.onReconnectRealtime()
                                } else {
                                    callbacks.onLoadObserveHistory(sessionId, false)
                                }
                            },
                        )
                        MaiIconButton(
                            icon = MaiIcons.Action.more,
                            contentDescription = stringResource(R.string.chat_more_actions),
                            onClick = { moreDrawerExpanded = !moreDrawerExpanded },
                            size = MaiButtonSize.Small,
                            tint = if (moreDrawerExpanded) MaiColor.accent else null,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
            ObserveTimelineColumn(
                sessionId = sessionId,
                observe = observe,
                stageDisplay = stageDisplay,
                moreDrawerExpanded = moreDrawerExpanded,
                onCloseMoreDrawer = { moreDrawerExpanded = false },
                feedback = feedback,
                callbacks = callbacks,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            if (isExpanded && observe.activeAuxPanel != ChatObserveAuxPanel.None) {
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(MaiColor.divider))
                MaiSurface(
                    kind = MaiSurfaceKind.Panel,
                    modifier = Modifier.width(360.dp).fillMaxHeight(),
                ) {
                    ChatObserveAuxPanelContent(
                        state = observe,
                        nowMillis = tickMillis,
                        callbacks = callbacks,
                        showTabSelector = true,
                    )
                }
            }
        }
    }

    if (!isExpanded && observe.activeAuxPanel != ChatObserveAuxPanel.None) {
        ChatObserveAuxModalDialog(
            state = observe,
            nowMillis = tickMillis,
            callbacks = callbacks,
        )
    }
}

/**
 * 麦麦聊天观察页顶栏右侧工业键帽胶囊：
 * 左侧为呼吸点 + 极短状态词（点击打开统计面板），中间竖线分隔，右侧为刷新或重连按钮。
 */
@Composable
private fun ObserveStatusCapsule(
    stageDisplay: ObserveStageDisplayUi,
    isDisconnected: Boolean,
    isSyncing: Boolean,
    onStatusClick: () -> Unit,
    onRefreshOrReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "observeSyncSpin")
    val spinRotation: Float by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "observeSyncRotation",
    )

    val ledColor: Color =
        when {
            stageDisplay.isError -> MaiColor.danger
            stageDisplay.isWarning -> MaiColor.warning
            stageDisplay.isActive -> MaiColor.info
            stageDisplay.isIdle -> MaiColor.success
            else -> MaiColor.contentSecondary
        }

    val borderColor: Color =
        when {
            stageDisplay.isError -> MaiColor.danger.copy(alpha = 0.85f)
            stageDisplay.isWarning -> MaiColor.warning.copy(alpha = 0.85f)
            stageDisplay.isActive || isSyncing -> MaiColor.info.copy(alpha = 0.7f)
            else -> MaiColor.border.copy(alpha = 0.45f)
        }

    val bgColor: Color =
        when {
            stageDisplay.isError -> MaiColor.danger.copy(alpha = 0.1f)
            stageDisplay.isWarning -> MaiColor.warning.copy(alpha = 0.1f)
            stageDisplay.isActive -> MaiColor.info.copy(alpha = 0.08f)
            else -> MaiColor.surfaceSunken.copy(alpha = 0.5f)
        }

    val rightIcon =
        if (isDisconnected) {
            MaiIcons.Status.warning
        } else {
            MaiIcons.Action.refresh
        }
    val rightIconTint: Color =
        when {
            isDisconnected -> MaiColor.warning
            isSyncing -> MaiColor.accent
            else -> MaiColor.contentSecondary
        }

    Row(
        modifier =
            modifier
                .height(34.dp)
                .clip(MaiShape.pill)
                .background(bgColor, MaiShape.pill)
                .border(1.dp, borderColor, MaiShape.pill)
                .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .clip(MaiShape.pill)
                    .clickable(role = Role.Button, onClick = onStatusClick)
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            MaiStatusLed(
                active = stageDisplay.isActive || stageDisplay.isIdle,
                activeColor = ledColor,
            )
            MaiText(
                text = stageDisplay.shortLabel,
                role = MaiTextRole.Caption,
                tone =
                    when {
                        stageDisplay.isError -> MaiTextTone.DangerText
                        stageDisplay.isWarning -> MaiTextTone.WarningText
                        stageDisplay.isActive -> MaiTextTone.InfoText
                        else -> MaiTextTone.Secondary
                    },
                maxLines = 1,
            )
        }

        Box(
            modifier =
                Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(borderColor.copy(alpha = borderColor.alpha * 0.85f)),
        )

        Box(
            modifier =
                Modifier
                    .size(26.dp)
                    .clip(MaiShape.pill)
                    .clickable(
                        role = Role.Button,
                        onClick = onRefreshOrReconnect,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = rightIcon,
                contentDescription =
                    stringResource(
                        if (isDisconnected) R.string.chat_action_retry else R.string.chat_observe_load_latest,
                    ),
                tint = rightIconTint,
                modifier =
                    Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = if (isSyncing) spinRotation else 0f },
            )
        }
    }
}

/**
 * 点击顶栏「更多」展开的信息仪表抽屉：
 * 直接平铺展示 Token/缓存/轮次指标、当前上下文与子代理实时信息，右上角单图标提示点击展开详情弹窗。
 */
@Composable
private fun ObserveUtilityDrawerBar(
    sessionId: String,
    observe: ChatObservePanelState,
    stageDisplay: ObserveStageDisplayUi,
    onCloseDrawer: () -> Unit,
    onJumpPrevReply: () -> Unit,
    callbacks: ChatScreenCallbacks,
) {
    val stats = observe.stats
    val cacheRatio: Double? = stats.cacheHitRatioPercent
    val cacheTone: MaiTextTone =
        cacheRatio?.let { r ->
            when {
                r >= 60.0 -> MaiTextTone.SuccessText
                r >= 30.0 -> MaiTextTone.WarningText
                else -> MaiTextTone.DangerText
            }
        } ?: MaiTextTone.ScreenContent
    val cacheText: String = cacheRatio?.let { "${"%.1f".format(it)}%" } ?: "--"

    val activeCtx = observe.activeContext
    val latestSubagent = observe.subagents.firstOrNull()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaiColor.surface),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            if (stageDisplay.fullDetail.isNotBlank() && !stageDisplay.isIdle) {
                MaiText(
                    text = stageDisplay.fullDetail,
                    role = MaiTextRole.Caption,
                    tone = if (stageDisplay.isError) MaiTextTone.DangerText else MaiTextTone.InfoText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            MaiSurface(
                kind = MaiSurfaceKind.Screen,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) {
                            onCloseDrawer()
                            callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.Stats)
                        },
                contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 8.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Domain.statistics,
                            contentDescription = null,
                            tint = MaiColor.accentText,
                            modifier = Modifier.size(14.dp),
                        )
                        MaiText(
                            text = stringResource(R.string.chat_observe_toolbar_stats),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.ScreenSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        MaiIcon(
                            ref = MaiIcons.Action.openExternal,
                            contentDescription = stringResource(R.string.chat_observe_toolbar_stats),
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_prompt_short),
                            value = formatCompactCount(stats.totalPromptTokens),
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                        ObserveDrawerVerticalDivider()
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_completion_short),
                            value = formatCompactCount(stats.totalCompletionTokens),
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                        ObserveDrawerVerticalDivider()
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_cache_short),
                            value = cacheText,
                            valueTone = cacheTone,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    MaiDivider(engraved = false)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_messages),
                            value = stats.messageCount.toString(),
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                        ObserveDrawerVerticalDivider()
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_cycles),
                            value = stats.cycleCount.toString(),
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                        ObserveDrawerVerticalDivider()
                        ObserveDrawerMetricCell(
                            label = stringResource(R.string.chat_observe_stat_tools),
                            value = stats.toolCallCount.toString(),
                            valueTone = MaiTextTone.ScreenContent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ObserveDrawerInfoTile(
                    title = stringResource(R.string.chat_observe_toolbar_context),
                    leading = {
                        MaiStatusLed(
                            active = activeCtx?.runtimeActive == true,
                            activeColor = if (activeCtx?.runtimeActive == true) MaiColor.success else MaiColor.contentSecondary,
                        )
                    },
                    primaryLine =
                        if (activeCtx != null) {
                            "记忆 ${activeCtx.memory.size} · 表达 ${activeCtx.expressions.size}"
                        } else {
                            stringResource(R.string.chat_observe_context_idle)
                        },
                    secondaryLine =
                        if (activeCtx != null) {
                            "黑话 ${activeCtx.jargons.size} · 工具 ${activeCtx.tools.size}"
                        } else {
                            "点击查看上下文详情"
                        },
                    onClick = {
                        onCloseDrawer()
                        callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.ActiveContext)
                    },
                    modifier = Modifier.weight(1f),
                )

                ObserveDrawerInfoTile(
                    title = stringResource(R.string.chat_observe_panel_subagents),
                    leading = {
                        MaiIcon(
                            ref = MaiIcons.Domain.tools,
                            contentDescription = null,
                            tint = if (observe.runningSubagentCount > 0) MaiColor.info else MaiColor.contentSecondary,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                    primaryLine =
                        when {
                            observe.runningSubagentCount > 0 -> "${observe.runningSubagentCount} 运行中 · 共 ${observe.subagents.size}"
                            observe.subagents.isNotEmpty() -> "共 ${observe.subagents.size} 项任务"
                            else -> "暂无任务"
                        },
                    secondaryLine =
                        latestSubagent?.let { task ->
                            task.description.ifBlank { task.taskId }
                        } ?: "点击查看任务列表",
                    onClick = {
                        onCloseDrawer()
                        callbacks.onOpenObserveAuxPanel(ChatObserveAuxPanel.Subagents)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiButton(
                    text = stringResource(R.string.chat_observe_toolbar_prev_reply),
                    onClick = {
                        onCloseDrawer()
                        onJumpPrevReply()
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.reply,
                )
                MaiButton(
                    text = stringResource(R.string.chat_observe_action_clear_screen),
                    onClick = {
                        onCloseDrawer()
                        callbacks.onClearObserveScreen()
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.delete,
                )
                MaiButton(
                    text = stringResource(R.string.chat_action_stream_settings),
                    onClick = {
                        onCloseDrawer()
                        callbacks.onOpenStreamSettings(sessionId)
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Navigation.settings,
                )
            }
        }
        MaiDivider(engraved = false)
    }
}

@Composable
private fun ObserveDrawerMetricCell(
    label: String,
    value: String,
    valueTone: MaiTextTone,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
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
            role = MaiTextRole.Label,
            tone = valueTone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ObserveDrawerVerticalDivider() {
    Box(
        modifier =
            Modifier
                .width(1.dp)
                .height(22.dp)
                .background(MaiColor.divider),
    )
}

@Composable
private fun ObserveDrawerInfoTile(
    title: String,
    leading: @Composable () -> Unit,
    primaryLine: String,
    secondaryLine: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        modifier =
            modifier
                .clip(MaiShape.field)
                .clickable(role = Role.Button, onClick = onClick),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                leading()
                MaiText(
                    text = title,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.ScreenSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                MaiIcon(
                    ref = MaiIcons.Action.openExternal,
                    contentDescription = title,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
            MaiText(
                text = primaryLine,
                role = MaiTextRole.Label,
                tone = MaiTextTone.ScreenContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MaiText(
                text = secondaryLine,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.ScreenSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ObserveTimelineColumn(
    sessionId: String,
    observe: ChatObservePanelState,
    stageDisplay: ObserveStageDisplayUi,
    moreDrawerExpanded: Boolean,
    onCloseMoreDrawer: () -> Unit,
    feedback: ChatFeedbackUi?,
    callbacks: ChatScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollMetrics by rememberScrollToBottomMetrics(
        listState = listState,
        startOffsetItems = 2f,
        fullOffsetItems = 10f,
    )
    val scope = rememberCoroutineScope()
    var autoScroll by rememberSaveable(sessionId) { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val entries: List<ObserveTimelineEntry> =
        remember(observe.timeline) {
            buildObserveTimelineEntries(observe.timeline)
        }

    LaunchedEffect(entries.size, autoScroll, sessionId) {
        if (autoScroll && entries.isNotEmpty()) {
            isProgrammaticScroll = true
            try {
                // index 0 为历史加载头部，时间线条目从 index 1 开始。
                listState.scrollToItem(entries.size)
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

    Column(modifier = modifier) {
        AnimatedVisibility(
            visible = moreDrawerExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            ObserveUtilityDrawerBar(
                sessionId = sessionId,
                observe = observe,
                stageDisplay = stageDisplay,
                onCloseDrawer = onCloseMoreDrawer,
                onJumpPrevReply = {
                    val lastBotEntryIdx: Int =
                        entries.indexOfLast { entry ->
                            entry is ObserveTimelineEntry.MessageEntry && entry.item.isBot
                        }
                    if (lastBotEntryIdx >= 0) {
                        autoScroll = false
                        val item = (entries[lastBotEntryIdx] as ObserveTimelineEntry.MessageEntry).item
                        if (item.messageId.isNotBlank()) {
                            callbacks.onLocateObserveMessage(item.messageId)
                        }
                        scope.launch { listState.animateScrollToItem(lastBotEntryIdx + 1) }
                    }
                },
                callbacks = callbacks,
            )
        }

        if (feedback != null || observe.showObserveGapBanner) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                feedback?.let { fb ->
                    MaiBanner(
                        title = fb.message,
                        status = if (fb.isError) MaiStatus.Danger else MaiStatus.Info,
                        actionLabel = stringResource(R.string.chat_action_dismiss),
                        onAction = callbacks.onDismissFeedback,
                    )
                }
                if (observe.showObserveGapBanner) {
                    BackgroundGapCard(
                        title = stringResource(R.string.chat_observe_bg_gap_title),
                        message = stringResource(R.string.chat_observe_bg_gap_message),
                        primaryActionText = stringResource(R.string.chat_observe_bg_gap_refresh),
                        onPrimaryAction = { callbacks.onRefreshObserveAfterGap(sessionId) },
                        onEnableKeepAlive = callbacks.onOpenKeepAliveSettings,
                        onDismissForSession = callbacks.onDismissObserveGapForSession,
                        onDismissForever = callbacks.onDismissObserveGapForever,
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MaiEmptyState(
                        title = stringResource(R.string.chat_observe_empty_title),
                        description = stringResource(R.string.chat_observe_empty_desc),
                        actionLabel = stringResource(R.string.chat_observe_load_latest),
                        onAction = { callbacks.onLoadObserveHistory(sessionId, false) },
                        icon = MaiIcons.Domain.monitor,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            start = MaiSpacing.page,
                            end = MaiSpacing.page,
                            top = MaiSpacing.inline,
                            bottom = 72.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    item(key = "observe-history-header") {
                        val info = observe.sessionInfo
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            when {
                                info?.loadingHistory == true -> {
                                    MaiText(
                                        text = stringResource(R.string.chat_observe_loading_older),
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }

                                info == null || info.hasMoreHistory -> {
                                    MaiButton(
                                        text = stringResource(R.string.chat_observe_load_older),
                                        onClick = { callbacks.onLoadObserveHistory(sessionId, true) },
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                }

                                else -> {
                                    MaiText(
                                        text = stringResource(R.string.chat_observe_no_more_history),
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                            }
                        }
                    }

                    items(entries, key = { it.stableKey }) { entry ->
                        ObserveTimelineEntryRow(
                            entry = entry,
                            defaultExpanded = false,
                            highlightedObserveMessageId = observe.highlightedObserveMessageId,
                            callbacks = callbacks,
                            onLocateMessage = { targetId ->
                                callbacks.onLocateObserveMessage(targetId)
                                val entryIdx: Int =
                                    entries.indexOfFirst { e ->
                                        e is ObserveTimelineEntry.MessageEntry && e.item.messageId == targetId
                                    }
                                if (entryIdx >= 0) {
                                    autoScroll = false
                                    scope.launch { listState.animateScrollToItem(entryIdx + 1) }
                                }
                            },
                        )
                    }
                }
            }

            MaiScrollToBottomButton(
                progress = scrollMetrics.progress,
                onClick = {
                    autoScroll = true
                    if (entries.isNotEmpty()) {
                        scope.launch { listState.animateScrollToItem(entries.size) }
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
}
