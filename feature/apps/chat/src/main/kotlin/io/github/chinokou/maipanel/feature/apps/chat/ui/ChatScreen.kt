package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.PageChange
import io.github.chinokou.maipanel.core.navigation.ShellBottomBarEffect
import io.github.chinokou.maipanel.core.ui.media.MaiImageLightboxDialog
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatAdapterOverrideAction
import io.github.chinokou.maipanel.feature.apps.chat.domain.UserEmojiItem

internal data class ChatScreenCallbacks(
    val onSidebarSearchChange: (String) -> Unit,
    val onSelectInteractiveTab: (String) -> Unit,
    val onSelectObservedStream: (String) -> Unit,
    val onNavigateBackSubPage: () -> Unit,
    val onReconnectRealtime: () -> Unit,
    val onRefreshObservedStreams: () -> Unit,
    val onPullActiveHistory: () -> Unit,
    val onClearActiveHistory: () -> Unit,
    val onManageStorage: () -> Unit,
    val onOpenNotifications: () -> Unit,
    val onOpenKeepAliveSettings: () -> Unit,
    val onInspectReasoningPromptUri: (String?) -> Unit,
    val onLoadObserveHistory: (String, Boolean) -> Unit,
    val onClearObserveScreen: () -> Unit,
    val onOpenObserveAuxPanel: (ChatObserveAuxPanel) -> Unit,
    val onOpenSubagentForCall: (String) -> Unit,
    val onSelectSubagentTask: (String) -> Unit,
    val onLocateObserveMessage: (String) -> Int?,
    val observeMediaSource: (String, String) -> MediaSource.SessionPath,
    val onDismissObserveGapForSession: () -> Unit,
    val onDismissObserveGapForever: () -> Unit,
    val onRefreshObserveAfterGap: (String) -> Unit,
    val onDismissGapForSession: () -> Unit,
    val onDismissGapForever: () -> Unit,
    val onRestoreAfterGap: () -> Unit,
    val onComposerTextChange: (String) -> Unit,
    val onPickImages: () -> Unit,
    val onRemovePendingImage: (String) -> Unit,
    val onPickFiles: () -> Unit,
    val onRemovePendingFile: (String) -> Unit,
    val onSendMessage: () -> Unit,
    val onLocateReplyTarget: (String) -> Int?,
    val onResolveSegmentBytes: (String?, String?) -> ByteArray?,
    val onOpenLightbox: (ChatLightboxTargetUi) -> Unit,
    val onCloseLightbox: () -> Unit,
    val onSaveLightboxImage: (ChatLightboxTargetUi) -> Unit,
    val onPreviewFileText: (String, String) -> Unit,
    val onDismissFileTextPreview: () -> Unit,
    val onDownloadFile: (String, String, String?, ByteArray?) -> Unit,
    val onOpenOwnerIdentitySheet: () -> Unit,
    val onDismissOwnerIdentitySheet: () -> Unit,
    val onNicknameDraftChange: (String) -> Unit,
    val onSaveOwnerNickname: () -> Unit,
    val onPickAndUploadAvatar: () -> Unit,
    val onUpdateHideNotificationPreview: (Boolean) -> Unit,
    val onUpdateAvatarFetchEnabled: (Boolean) -> Unit,
    val onOpenUserEmojiSheet: () -> Unit,
    val onDismissUserEmojiSheet: () -> Unit,
    val onPickAndUploadUserEmoji: () -> Unit,
    val onDeleteUserEmoji: (UserEmojiItem) -> Unit,
    val onSendPickedEmojiFile: () -> Unit,
    val emojiMediaSource: (String) -> MediaSource.SessionPath,
    val onOpenVirtualCreator: () -> Unit,
    val onDismissVirtualCreator: () -> Unit,
    val onSelectVirtualPlatform: (String) -> Unit,
    val onVirtualPersonSearchChange: (String) -> Unit,
    val onSelectVirtualPerson: (String) -> Unit,
    val onVirtualGroupNameChange: (String) -> Unit,
    val onConfirmCreateVirtualTab: () -> Unit,
    val onDeleteVirtualTab: (String) -> Unit,
    val onOpenStreamSettings: (String) -> Unit,
    val onUpdateStreamAdapterPolicy: (String, ChatAdapterOverrideAction) -> Unit,
    val onUpdateStreamLearning: (String, Boolean, Boolean) -> Unit,
    val onUpdatePrivateReplyPause: (Boolean?) -> Unit,
    val onSaveTalkFrequency: (String?, String, Double) -> Unit,
    val onDeleteTalkFrequency: (String?) -> Unit,
    val onSaveStreamPrompt: (Int?, String) -> Unit,
    val onDeleteStreamPrompt: (Int) -> Unit,
    val onDeleteStream: () -> Unit,
    val onDismissDeleteSummary: () -> Unit,
    val onCopyText: (String, String) -> Unit,
    val onDismissFeedback: () -> Unit,
)

@Composable
internal fun ChatScreen(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (!state.hasActiveProfile) {
        MaiScaffold(
            modifier = modifier,
            topBar = { MaiTopBar(title = stringResource(R.string.chat_title), onBack = onBack) },
        ) {
            MaiEmptyState(
                title = stringResource(R.string.chat_empty_no_profile_title),
                description = stringResource(R.string.chat_empty_no_profile_desc),
                icon = MaiIcons.Domain.chat,
            )
        }
        return
    }

    val windowClass = currentMaiWindowClass()
    val isWide: Boolean = windowClass.width != MaiWidthClass.Compact

    // 手机端进入会话、实时观察或聊天流设置二级子页时自动收起宿主底栏，保留充足垂直空间。
    ShellBottomBarEffect(hidden = !isWide && state.subPage != ChatSubPage.SessionList)

    if (isWide) {
        Row(modifier = modifier.fillMaxSize()) {
            ChatSidebarPane(
                state = state,
                callbacks = callbacks,
                onBack = onBack,
                showSelectionHighlight = true,
                modifier = Modifier.width(320.dp).fillMaxHeight(),
            )
            Box(
                modifier =
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaiColor.divider),
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                MaiPageHost(
                    targetState = state.subPage == ChatSubPage.StreamSettings,
                    label = "chatWideDetailHost",
                    direction = { from, to -> if (to && !from) PageChange.Enter else PageChange.Return },
                ) { inSettings ->
                    if (inSettings) {
                        ChatStreamSettingsScreen(
                            state = state.streamSettings,
                            feedback = state.feedback,
                            callbacks = callbacks,
                            onBack = callbacks.onNavigateBackSubPage,
                        )
                    } else {
                        ActiveConversationOrObservedHost(
                            state = state,
                            callbacks = callbacks,
                            onBack = null,
                        )
                    }
                }
            }
        }
    } else {
        MaiPageHost(
            targetState = state.subPage,
            label = "chatCompactHost",
            direction = { from, to ->
                when {
                    to.ordinal > from.ordinal -> PageChange.Enter
                    to.ordinal < from.ordinal -> PageChange.Return
                    else -> PageChange.Replace
                }
            },
        ) { page ->
            when (page) {
                ChatSubPage.SessionList -> {
                    ChatSidebarPane(
                        state = state,
                        callbacks = callbacks,
                        onBack = onBack,
                        showSelectionHighlight = false,
                        modifier = modifier.fillMaxSize(),
                    )
                }

                ChatSubPage.Conversation -> {
                    ActiveConversationOrObservedHost(
                        state = state,
                        callbacks = callbacks,
                        onBack = callbacks.onNavigateBackSubPage,
                        modifier = modifier.fillMaxSize(),
                    )
                }

                ChatSubPage.StreamSettings -> {
                    ChatStreamSettingsScreen(
                        state = state.streamSettings,
                        feedback = state.feedback,
                        callbacks = callbacks,
                        onBack = callbacks.onNavigateBackSubPage,
                        modifier = modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    state.lightboxTarget?.let { target ->
        MaiImageLightboxDialog(
            source = target.source,
            title = target.title,
            onDismiss = callbacks.onCloseLightbox,
            onSave = if (target.rawBytes != null) ({ callbacks.onSaveLightboxImage(target) }) else null,
        )
    }

    ChatOverlaysHost(state = state, callbacks = callbacks)
}

@Composable
private fun ActiveConversationOrObservedHost(
    state: ChatUiState,
    callbacks: ChatScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    when (val sel = state.activeSelection) {
        is ChatActiveSelection.InteractiveTab -> {
            ChatRoomPane(
                state = state,
                callbacks = callbacks,
                onBack = onBack,
                modifier = modifier,
            )
        }

        is ChatActiveSelection.ObservedStream -> {
            val streamUi: ObservedStreamSummaryUi? =
                state.observedStreams.firstOrNull { it.stream.sessionId == sel.sessionId }
            ChatObservePane(
                sessionId = sel.sessionId,
                streamUi = streamUi,
                observe = state.observe,
                connectionStatus = state.connectionStatus,
                feedback = state.feedback,
                callbacks = callbacks,
                onBack = onBack,
                modifier = modifier,
            )
        }
    }
}
