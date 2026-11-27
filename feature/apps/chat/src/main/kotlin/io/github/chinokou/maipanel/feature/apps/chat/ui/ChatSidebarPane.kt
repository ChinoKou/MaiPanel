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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.media.MaiAvatarImage
import io.github.chinokou.maipanel.core.ui.platform.BackgroundGapCard
import io.github.chinokou.maipanel.core.ui.template.MaiMonitorTemplate
import io.github.chinokou.maipanel.feature.apps.chat.R

@Composable
internal fun ChatSidebarPane(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showSelectionHighlight: Boolean = true,
) {
    var utilityDrawerExpanded by rememberSaveable { mutableStateOf(false) }

    MaiMonitorTemplate(
        title = stringResource(R.string.chat_title),
        onBack = onBack,
        modifier = modifier,
        flushFilterBar = true,
        topBarActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                ChatStatusCapsule(
                    connectionStatus = state.connectionStatus,
                    receivingActive = state.receivingActive,
                    refreshing = state.loadingObservedStreams,
                    onReconnect = callbacks.onReconnectRealtime,
                    onRefreshStreams = callbacks.onRefreshObservedStreams,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-4).dp),
                ) {
                    MaiIconButton(
                        icon = MaiIcons.Action.add,
                        contentDescription = stringResource(R.string.chat_action_new_virtual),
                        onClick = callbacks.onOpenVirtualCreator,
                        size = MaiButtonSize.Small,
                    )
                    MaiIconButton(
                        icon = MaiIcons.Action.more,
                        contentDescription = stringResource(R.string.chat_more_actions),
                        onClick = { utilityDrawerExpanded = !utilityDrawerExpanded },
                        size = MaiButtonSize.Small,
                        tint = if (utilityDrawerExpanded) MaiColor.accent else null,
                    )
                }
            }
        },
        filterBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(
                    visible = utilityDrawerExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                            ) {
                                MaiTextField(
                                    value = state.sidebarSearchQuery,
                                    onValueChange = callbacks.onSidebarSearchChange,
                                    label = stringResource(R.string.chat_search_sessions_label),
                                    placeholder = stringResource(R.string.chat_search_sessions_hint),
                                    modifier = Modifier.weight(1f),
                                )
                                if (state.sidebarSearchQuery.isNotEmpty()) {
                                    MaiIconButton(
                                        icon = MaiIcons.Navigation.close,
                                        contentDescription = stringResource(R.string.chat_search_clear),
                                        onClick = { callbacks.onSidebarSearchChange("") },
                                        size = MaiButtonSize.Small,
                                    )
                                }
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
                                    text = stringResource(R.string.chat_action_manage_storage),
                                    onClick = callbacks.onManageStorage,
                                    style = MaiButtonStyle.Secondary,
                                    size = MaiButtonSize.Small,
                                    icon = MaiIcons.BotSettings.files,
                                )
                                MaiButton(
                                    text = stringResource(R.string.chat_action_notifications),
                                    onClick = callbacks.onOpenNotifications,
                                    style = MaiButtonStyle.Secondary,
                                    size = MaiButtonSize.Small,
                                    icon = MaiIcons.Action.notifications,
                                )
                            }
                        }
                        MaiDivider(engraved = false)
                    }
                }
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
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            item(key = "header-interactive") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = stringResource(R.string.chat_section_interactive),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            items(state.interactiveTabs, key = { "tab:${it.tabId}" }) { tab ->
                val selected: Boolean =
                    showSelectionHighlight &&
                        (state.activeSelection as? ChatActiveSelection.InteractiveTab)?.tabId == tab.tabId
                InteractiveTabRow(
                    tab = tab,
                    selected = selected,
                    onClick = { callbacks.onSelectInteractiveTab(tab.tabId) },
                    onDelete = if (tab.isVirtual) ({ callbacks.onDeleteVirtualTab(tab.tabId) }) else null,
                )
            }

            item(key = "header-observed") {
                Column(modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.field)) {
                    MaiDivider()
                    Spacer(modifier = Modifier.height(MaiSpacing.inline))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = stringResource(R.string.chat_section_observed, state.observedStreams.size),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
            }

            if (state.observedStreams.isEmpty() && !state.loadingObservedStreams) {
                item(key = "empty-observed") {
                    MaiText(
                        text = stringResource(R.string.chat_observed_empty),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.padding(vertical = MaiSpacing.inline),
                    )
                }
            } else {
                items(state.observedStreams, key = { "obs:${it.stream.sessionId}" }) { item ->
                    val selected: Boolean =
                        showSelectionHighlight &&
                            (state.activeSelection as? ChatActiveSelection.ObservedStream)?.sessionId == item.stream.sessionId
                    ObservedStreamRow(
                        item = item,
                        selected = selected,
                        onClick = { callbacks.onSelectObservedStream(item.stream.sessionId) },
                        onOpenSettings = { callbacks.onOpenStreamSettings(item.stream.sessionId) },
                    )
                }
            }
        }
    }
}

/**
 * 麦麦聊天一级页顶栏状态与刷新胶囊：
 * 沿用麦麦设置、模型管理与麦麦日志的工业键帽双段胶囊样式，左侧显示实时连接状态，竖线分隔右侧聊天流刷新按钮。
 */
@Composable
internal fun ChatStatusCapsule(
    connectionStatus: ChatConnectionUiStatus,
    receivingActive: Boolean,
    refreshing: Boolean,
    onReconnect: () -> Unit,
    onRefreshStreams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "chatStatusSyncSpin")
    val spinRotation: Float by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "chatStatusSpinAngle",
    )

    val isSyncing: Boolean =
        refreshing ||
            connectionStatus == ChatConnectionUiStatus.Connecting ||
            connectionStatus == ChatConnectionUiStatus.Reconnecting
    val isDisconnected: Boolean =
        connectionStatus == ChatConnectionUiStatus.Disconnected ||
            connectionStatus == ChatConnectionUiStatus.Reconnecting ||
            connectionStatus == ChatConnectionUiStatus.Suspended

    val ledColor: Color =
        when (connectionStatus) {
            ChatConnectionUiStatus.Connected -> if (receivingActive) MaiColor.success else MaiColor.warning
            ChatConnectionUiStatus.Connecting, ChatConnectionUiStatus.Reconnecting -> MaiColor.info
            ChatConnectionUiStatus.Suspended -> MaiColor.warning
            ChatConnectionUiStatus.Disconnected -> MaiColor.danger
        }
    val labelRes: Int =
        when (connectionStatus) {
            ChatConnectionUiStatus.Connected -> if (receivingActive) R.string.chat_status_online else R.string.chat_status_paused
            ChatConnectionUiStatus.Connecting -> R.string.chat_status_connecting
            ChatConnectionUiStatus.Reconnecting -> R.string.chat_status_reconnecting
            ChatConnectionUiStatus.Suspended -> R.string.chat_status_suspended
            ChatConnectionUiStatus.Disconnected -> R.string.chat_status_offline
        }
    val labelTone: MaiTextTone =
        when (connectionStatus) {
            ChatConnectionUiStatus.Disconnected -> MaiTextTone.DangerText
            ChatConnectionUiStatus.Reconnecting, ChatConnectionUiStatus.Suspended -> MaiTextTone.WarningText
            ChatConnectionUiStatus.Connecting -> MaiTextTone.InfoText
            ChatConnectionUiStatus.Connected -> if (receivingActive) MaiTextTone.Secondary else MaiTextTone.WarningText
        }
    val borderColor: Color =
        when {
            connectionStatus == ChatConnectionUiStatus.Disconnected -> MaiColor.danger.copy(alpha = 0.85f)

            connectionStatus == ChatConnectionUiStatus.Reconnecting ||
                connectionStatus == ChatConnectionUiStatus.Suspended -> MaiColor.warning.copy(alpha = 0.85f)

            isSyncing -> MaiColor.accent.copy(alpha = 0.65f)

            else -> MaiColor.border.copy(alpha = 0.45f)
        }
    val containerColor: Color =
        when {
            connectionStatus == ChatConnectionUiStatus.Disconnected -> MaiColor.danger.copy(alpha = 0.1f)

            connectionStatus == ChatConnectionUiStatus.Reconnecting ||
                connectionStatus == ChatConnectionUiStatus.Suspended -> MaiColor.warning.copy(alpha = 0.1f)

            else -> MaiColor.surfaceSunken.copy(alpha = 0.45f)
        }
    val statusClickable: Boolean = isDisconnected || !receivingActive

    Row(
        modifier =
            modifier
                .height(34.dp)
                .clip(MaiShape.pill)
                .background(containerColor, MaiShape.pill)
                .border(1.dp, borderColor, MaiShape.pill)
                .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .clip(MaiShape.pill)
                    .then(if (statusClickable) Modifier.clickable(role = Role.Button, onClick = onReconnect) else Modifier)
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            MaiStatusLed(
                active = connectionStatus == ChatConnectionUiStatus.Connected && receivingActive,
                activeColor = ledColor,
            )
            MaiText(
                text = stringResource(labelRes),
                role = MaiTextRole.Caption,
                tone = labelTone,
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
                        enabled = !refreshing,
                        role = Role.Button,
                        onClick = {
                            if (isDisconnected) {
                                onReconnect()
                            }
                            onRefreshStreams()
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = MaiIcons.Action.refresh,
                contentDescription = stringResource(R.string.chat_action_refresh_streams),
                tint = if (isSyncing) MaiColor.accent else MaiColor.contentSecondary,
                modifier =
                    Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = if (isSyncing) spinRotation else 0f },
            )
        }
    }
}

@Composable
private fun InteractiveTabRow(
    tab: ChatTabSummaryUi,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val bgColor: Color = if (selected) MaiColor.accent.copy(alpha = 0.12f) else MaiColor.surface
    val borderColor: Color = if (selected) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.card)
                .background(bgColor)
                .border(if (selected) 1.5.dp else 1.dp, borderColor, MaiShape.card)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiAvatarImage(
            source = tab.avatarSource,
            fallbackLabel = tab.title,
            size = 40.dp,
            fallbackIcon = MaiIcons.Domain.chat,
            statusLedActive = tab.isTyping || tab.liveStageLabel != null,
            statusLedColor = if (tab.isTyping) MaiColor.info else MaiColor.success,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(
                    text = tab.title,
                    role = MaiTextRole.Label,
                    tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (tab.lastTimeLabel.isNotBlank()) {
                    MaiText(
                        text = tab.lastTimeLabel,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            val secondaryText: String =
                tab.liveStageLabel
                    ?: if (tab.isTyping) stringResource(R.string.chat_typing_indicator) else tab.lastMessagePreview
            MaiText(
                text = secondaryText,
                role = MaiTextRole.Caption,
                tone = if (tab.liveStageLabel != null || tab.isTyping) MaiTextTone.InfoText else MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onDelete != null) {
            MaiCompactActionButton(
                icon = MaiIcons.Action.delete,
                contentDescription = stringResource(R.string.chat_action_delete_virtual),
                onClick = onDelete,
                tint = MaiColor.danger,
            )
        }
    }
}

@Composable
private fun ObservedStreamRow(
    item: ObservedStreamSummaryUi,
    selected: Boolean,
    onClick: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val bgColor: Color = if (selected) MaiColor.accent.copy(alpha = 0.12f) else MaiColor.surface
    val borderColor: Color = if (selected) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.card)
                .background(bgColor)
                .border(if (selected) 1.5.dp else 1.dp, borderColor, MaiShape.card)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiAvatarImage(
            source = item.avatarSource,
            fallbackLabel = item.stream.displayName,
            size = 38.dp,
            fallbackIcon = if (item.stream.isGroupChat) MaiIcons.Domain.chat else MaiIcons.Domain.user,
            statusLedActive = if (item.liveStageActive) true else null,
            statusLedColor = MaiColor.info,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(
                    text = item.stream.displayName,
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.lastTimeLabel.isNotBlank()) {
                    MaiText(
                        text = item.lastTimeLabel,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                MaiTag(text = item.stream.platform.ifBlank { "unknown" }, tone = MaiTagTone.Neutral)
                MaiTag(
                    text = stringResource(if (item.stream.isGroupChat) R.string.chat_type_group else R.string.chat_type_private),
                    tone = MaiTagTone.Neutral,
                )
                item.runtimeStageLabel?.let { stageLabel ->
                    val (stageTone, dotColor) =
                        when (item.runtimeStageTone) {
                            ObservedStageBadgeTone.Idle -> MaiTagTone.Status(MaiStatus.Success) to MaiColor.success
                            ObservedStageBadgeTone.Active -> MaiTagTone.Status(MaiStatus.Info) to MaiColor.info
                            ObservedStageBadgeTone.Warning -> MaiTagTone.Status(MaiStatus.Warning) to MaiColor.warning
                            ObservedStageBadgeTone.Error -> MaiTagTone.Status(MaiStatus.Danger) to MaiColor.danger
                        }
                    MaiTag(
                        text = stageLabel,
                        tone = stageTone,
                        leadingDotColor = dotColor,
                    )
                }
                if (item.stream.adapterAllowed == false) {
                    MaiTag(text = stringResource(R.string.chat_adapter_blocked), tone = MaiTagTone.Status(MaiStatus.Danger))
                }
            }
            val sub: String? = item.livePreview?.takeIf(String::isNotBlank)
            if (sub != null) {
                MaiText(
                    text = sub,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MaiCompactActionButton(
            icon = MaiIcons.Navigation.settings,
            contentDescription = stringResource(R.string.chat_action_stream_settings),
            onClick = onOpenSettings,
        )
    }
}
