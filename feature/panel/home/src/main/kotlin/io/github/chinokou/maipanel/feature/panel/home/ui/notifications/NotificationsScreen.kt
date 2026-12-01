package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationCenterTab
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.NewsEntry
import io.github.chinokou.maipanel.feature.panel.home.domain.UPDATE_NOTICE_ID
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNotice
import io.github.chinokou.maipanel.feature.panel.home.ui.home.newsSubtitle
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 通知中心页面的全部交互回调。 */
internal class NotificationsCallbacks(
    val onBack: () -> Unit,
    val onOpenNotice: (noticeId: String) -> Unit,
    val onRetry: () -> Unit,
    val onOpenNotificationSettings: () -> Unit = {},
    val onMarkInboxRead: (entryId: String) -> Unit = {},
    val onMarkAllInboxRead: () -> Unit = {},
    val onDeleteInboxEntry: (entryId: String) -> Unit = {},
    val onClearReadInbox: () -> Unit = {},
    val onNavigateInboxEntry: (entryId: String) -> Unit = {},
)

/**
 * 通知中心界面（docs/ARCHITECTURE.md §11.2、§12）。
 *
 * 顶部以「通知」与「公告」双页签分离本机提醒收件箱与服务端官方公告/更新提示；
 * 本机收件箱为空时明确呈现空态并引导前往通知设置。
 */
@Composable
internal fun NotificationsScreen(
    state: NotificationsUiState,
    callbacks: NotificationsCallbacks,
    initialTab: NotificationCenterTab = NotificationCenterTab.Inbox,
    modifier: Modifier = Modifier,
) {
    val notice: UpdateNotice? = (state.updateNotice.notice as? ContentState.Content)?.value
    val hasReadInbox: Boolean = state.inboxEntries.any { item -> item.read }
    var selectedTab: NotificationCenterTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var inspectingItem: InboxNotificationItem? by remember { mutableStateOf(null) }
    var copiedDetail: Boolean by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    inspectingItem?.let { detailItem ->
        val timeText: String = remember(detailItem.timestampEpochMillis) { formatInboxTime(detailItem.timestampEpochMillis) }
        val payloadText: String = detailItem.details.ifBlank { detailItem.body }
        MaiDialogContent(
            title = detailItem.title,
            onDismiss = {
                inspectingItem = null
                copiedDetail = false
            },
            body = {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiTag(
                            text = channelLabel(detailItem.channelId),
                            tone = toneOf(detailItem.channelId, detailItem.severity),
                        )
                        MaiText(
                            text = timeText,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                    if (detailItem.body.isNotBlank()) {
                        MaiText(
                            text = detailItem.body,
                            role = MaiTextRole.Body,
                        )
                    }
                    if (detailItem.details.isNotBlank()) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 80.dp, max = 240.dp)
                                    .clip(MaiShape.field)
                                    .background(MaiColor.screen)
                                    .border(1.dp, MaiColor.border, MaiShape.field)
                                    .padding(MaiSpacing.listItem)
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState()),
                        ) {
                            MaiText(
                                text = detailItem.details,
                                role = MaiTextRole.Code,
                                tone = MaiTextTone.ScreenContent,
                            )
                        }
                    }
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(if (copiedDetail) R.string.home_notifications_copied else R.string.home_notifications_copy),
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText(detailItem.title, payloadText)),
                            )
                            copiedDetail = true
                        }
                    },
                )
                if (detailItem.hasNavigationTarget) {
                    MaiButton(
                        text = stringResource(R.string.home_notifications_action_open_target),
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        onClick = {
                            val targetId: String = detailItem.id
                            inspectingItem = null
                            copiedDetail = false
                            callbacks.onNavigateInboxEntry(targetId)
                        },
                    )
                } else {
                    MaiButton(
                        text = stringResource(R.string.home_action_close),
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        onClick = {
                            inspectingItem = null
                            copiedDetail = false
                        },
                    )
                }
            },
        )
    }

    val inboxTabLabel: String =
        if (state.unreadInboxCount > 0) {
            stringResource(R.string.home_notifications_tab_inbox_count, state.unreadInboxCount)
        } else {
            stringResource(R.string.home_notifications_tab_inbox)
        }
    val announcementsTabLabel: String =
        if (notice != null) {
            stringResource(R.string.home_notifications_tab_announcements_badge)
        } else {
            stringResource(R.string.home_notifications_tab_announcements)
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.home_notifications_title),
                onBack = callbacks.onBack,
                actions = {
                    MaiIconButton(
                        icon = MaiIcons.Navigation.settings,
                        contentDescription = stringResource(R.string.home_notifications_open_settings),
                        onClick = callbacks.onOpenNotificationSettings,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            MaiFilterBar(
                options =
                    listOf(
                        MaiFilterOption(
                            id = NotificationCenterTab.Inbox.name,
                            label = inboxTabLabel,
                        ),
                        MaiFilterOption(
                            id = NotificationCenterTab.Announcements.name,
                            label = announcementsTabLabel,
                        ),
                    ),
                selectedId = selectedTab.name,
                onSelect = { id -> selectedTab = NotificationCenterTab.valueOf(id) },
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            )
            MaiDivider(engraved = false)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                when (selectedTab) {
                    NotificationCenterTab.Inbox -> {
                        if (state.inboxEntries.isEmpty()) {
                            item(key = "notifications-inbox-empty") {
                                MaiCard(modifier = Modifier.fillMaxWidth()) {
                                    MaiEmptyState(
                                        title = stringResource(R.string.home_notifications_inbox_empty_title),
                                        description = stringResource(R.string.home_notifications_inbox_empty_desc),
                                        icon = MaiIcons.Action.notifications,
                                        actionLabel = stringResource(R.string.home_notifications_open_settings),
                                        onAction = callbacks.onOpenNotificationSettings,
                                    )
                                }
                            }
                        } else {
                            item(key = "notifications-inbox-toolbar") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    MaiText(
                                        text =
                                            stringResource(
                                                R.string.home_notifications_inbox_summary,
                                                state.inboxEntries.size,
                                                state.unreadInboxCount,
                                            ),
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                                        if (state.unreadInboxCount > 0) {
                                            MaiButton(
                                                text = stringResource(R.string.home_notifications_mark_all_read),
                                                style = MaiButtonStyle.Text,
                                                size = MaiButtonSize.Small,
                                                onClick = callbacks.onMarkAllInboxRead,
                                            )
                                        }
                                        if (hasReadInbox) {
                                            MaiButton(
                                                text = stringResource(R.string.home_notifications_clear_read),
                                                style = MaiButtonStyle.Text,
                                                size = MaiButtonSize.Small,
                                                onClick = callbacks.onClearReadInbox,
                                            )
                                        }
                                    }
                                }
                            }
                            items(
                                items = state.inboxEntries,
                                key = { entry -> "inbox-${entry.id}" },
                            ) { entry ->
                                InboxNotificationCard(
                                    item = entry,
                                    onOpen = {
                                        callbacks.onMarkInboxRead(entry.id)
                                        copiedDetail = false
                                        inspectingItem = entry
                                    },
                                    onDelete = { callbacks.onDeleteInboxEntry(entry.id) },
                                )
                            }
                        }
                    }

                    NotificationCenterTab.Announcements -> {
                        if (!state.isSignedIn) {
                            item(key = "notifications-signed-out") {
                                MaiCard(modifier = Modifier.fillMaxWidth()) {
                                    MaiEmptyState(
                                        title = stringResource(R.string.home_notifications_signed_out_title),
                                        description = stringResource(R.string.home_notifications_signed_out_desc),
                                        icon = MaiIcons.Domain.connection,
                                    )
                                }
                            }
                        } else {
                            if (notice != null) {
                                item(key = "notifications-update-notice") {
                                    MaiCard(
                                        title = stringResource(R.string.home_update_title),
                                        icon = MaiIcons.Status.warning,
                                        accentColor = MaiColor.warning,
                                        headerTrailing = {
                                            MaiTag(
                                                text = stringResource(R.string.home_notifications_unread),
                                                tone = MaiTagTone.Status(MaiStatus.Warning),
                                            )
                                        },
                                        onClick = { callbacks.onOpenNotice(UPDATE_NOTICE_ID) },
                                    ) {
                                        MaiBanner(
                                            title =
                                                stringResource(
                                                    R.string.home_update_versions,
                                                    notice.versions.joinToString(),
                                                ),
                                            status = MaiStatus.Warning,
                                            actionLabel = stringResource(R.string.home_action_view_detail),
                                            onAction = { callbacks.onOpenNotice(UPDATE_NOTICE_ID) },
                                        )
                                    }
                                }
                            }

                            item(key = "notifications-news") {
                                NewsStateBlock(state = state, callbacks = callbacks)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsStateBlock(
    state: NotificationsUiState,
    callbacks: NotificationsCallbacks,
) {
    MaiStateContainer(
        state = state.news,
        onRetry = callbacks.onRetry,
        empty = {
            MaiCard(modifier = Modifier.fillMaxWidth()) {
                MaiEmptyState(
                    title = stringResource(R.string.home_news_empty),
                    description = stringResource(R.string.home_news_empty_desc),
                    icon = MaiIcons.Status.info,
                )
            }
        },
    ) { entries: List<NewsEntry> ->
        MaiCard(
            title = stringResource(R.string.home_news_title),
            icon = MaiIcons.Status.info,
            modifier = Modifier.fillMaxWidth(),
        ) {
            entries.forEachIndexed { index, entry ->
                MaiListRow(
                    title = entry.title,
                    subtitle = newsSubtitle(entry),
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            if (entry.pinned) {
                                MaiTag(
                                    text = stringResource(R.string.home_news_pinned),
                                    tone = MaiTagTone.Status(MaiStatus.Info),
                                )
                            }
                            MaiIcon(
                                ref = MaiIcons.Navigation.forward,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    onClick = { callbacks.onOpenNotice(entry.id) },
                )
                if (index < entries.lastIndex) {
                    MaiDivider()
                }
            }
        }
    }
}

@Composable
private fun InboxNotificationCard(
    item: InboxNotificationItem,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeText: String = remember(item.timestampEpochMillis) { formatInboxTime(item.timestampEpochMillis) }
    val tone: MaiTagTone = toneOf(item.channelId, item.severity)
    MaiCard(
        modifier = modifier.fillMaxWidth(),
        title = item.title,
        subtitle = "${channelLabel(item.channelId)} · $timeText",
        icon =
            when (item.channelId) {
                CoreAlertChannels.SYSTEM_CRASH -> MaiIcons.BotSettings.debug
                CoreAlertChannels.DEV_TEST -> MaiIcons.Domain.expert
                else -> MaiIcons.Action.notifications
            },
        accentColor =
            when (tone) {
                MaiTagTone.Status(MaiStatus.Danger) -> MaiColor.danger
                MaiTagTone.Status(MaiStatus.Warning) -> MaiColor.warning
                else -> if (!item.read) MaiColor.accent else null
            },
        headerTrailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (!item.read) {
                    MaiTag(
                        text = stringResource(R.string.home_notifications_unread),
                        tone = tone,
                    )
                }
                MaiIconButton(
                    icon = MaiIcons.Action.delete,
                    contentDescription = stringResource(R.string.home_notifications_delete),
                    onClick = onDelete,
                    size = MaiButtonSize.Small,
                    style = MaiButtonStyle.Text,
                )
            }
        },
        onClick = onOpen,
    ) {
        if (item.body.isNotBlank()) {
            MaiText(
                text = item.body,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun channelLabel(channelId: String): String =
    when (channelId) {
        CoreAlertChannels.SYSTEM_CRASH -> stringResource(R.string.home_notifications_channel_crash)
        CoreAlertChannels.LOGS_ERROR -> stringResource(R.string.home_notifications_channel_logs)
        CoreAlertChannels.DEV_TEST -> stringResource(R.string.home_notifications_channel_dev_test)
        else -> channelId
    }

private fun toneOf(
    channelId: String,
    severity: String,
): MaiTagTone =
    when {
        channelId == CoreAlertChannels.SYSTEM_CRASH -> MaiTagTone.Status(MaiStatus.Danger)
        channelId == CoreAlertChannels.DEV_TEST -> MaiTagTone.Status(MaiStatus.Info)
        severity.equals("High", ignoreCase = true) -> MaiTagTone.Status(MaiStatus.Danger)
        severity.equals("Default", ignoreCase = true) -> MaiTagTone.Status(MaiStatus.Warning)
        else -> MaiTagTone.Neutral
    }

private fun formatInboxTime(epochMillis: Long): String =
    runCatching {
        DateTimeFormatter
            .ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(epochMillis))
    }.getOrDefault(epochMillis.toString())
