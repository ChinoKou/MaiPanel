package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.apps.LocalAppLaunchArgs
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.ui.media.BinaryExportResult
import io.github.chinokou.maipanel.core.ui.media.LocalMediaPicker
import io.github.chinokou.maipanel.core.ui.media.MediaPicker
import io.github.chinokou.maipanel.core.ui.secure.rememberSensitiveClipboard
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.domain.PendingChatImage
import kotlinx.coroutines.launch
import java.util.UUID

/** 麦麦聊天应用路由入口（docs/ARCHITECTURE.md §11.1）。 */
@Composable
internal fun ChatRoute(
    onBack: (() -> Unit)?,
    onNavigate: (Destination) -> Unit,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state: ChatUiState by viewModel.state.collectAsStateWithLifecycle()
    val launchArgs: Map<String, String> = LocalAppLaunchArgs.current
    val mediaPicker: MediaPicker = LocalMediaPicker.current
    val clipboard = rememberSensitiveClipboard()
    val scope = rememberCoroutineScope()
    val windowClass = currentMaiWindowClass()
    val isCompact: Boolean = windowClass.width == MaiWidthClass.Compact

    LaunchedEffect(
        launchArgs[AppLaunchKeys.TAB_ID],
        launchArgs[AppLaunchKeys.SESSION_ID],
        launchArgs[AppLaunchKeys.PANEL],
    ) {
        viewModel.applyLaunchArgs(
            tabId = launchArgs[AppLaunchKeys.TAB_ID],
            sessionId = launchArgs[AppLaunchKeys.SESSION_ID],
            panel = launchArgs[AppLaunchKeys.PANEL],
        )
    }

    DisposableEffect(viewModel) {
        viewModel.onScreenVisibilityChanged(true)
        onDispose { viewModel.onScreenVisibilityChanged(false) }
    }

    BackHandler(enabled = isCompact && state.subPage != ChatSubPage.SessionList) {
        viewModel.navigateBackInCompact()
    }

    val callbacks: ChatScreenCallbacks =
        remember(viewModel, onNavigate, mediaPicker, clipboard, scope) {
            ChatScreenCallbacks(
                onSidebarSearchChange = viewModel::updateSidebarSearch,
                onSelectInteractiveTab = viewModel::selectInteractiveTab,
                onSelectObservedStream = viewModel::selectObservedStream,
                onNavigateBackSubPage = { viewModel.navigateBackInCompact() },
                onReconnectRealtime = viewModel::reconnectRealtime,
                onRefreshObservedStreams = viewModel::refreshObservedStreams,
                onPullActiveHistory = viewModel::pullActiveTabHistory,
                onClearActiveHistory = viewModel::clearActiveTabHistory,
                onManageStorage = { viewModel.storageDestination()?.let(onNavigate) },
                onOpenNotifications = { onNavigate(NotificationSettings) },
                onOpenKeepAliveSettings = { onNavigate(RealtimeSettings) },
                onInspectReasoningPromptUri = { uri ->
                    viewModel.buildReasoningDestination(uri)?.let(onNavigate)
                },
                onLoadObserveHistory = viewModel::loadObserveHistory,
                onClearObserveScreen = viewModel::clearObserveScreen,
                onOpenObserveAuxPanel = viewModel::openObserveAuxPanel,
                onOpenSubagentForCall = viewModel::openSubagentForCall,
                onSelectSubagentTask = viewModel::selectSubagentTask,
                onLocateObserveMessage = viewModel::highlightObserveMessage,
                observeMediaSource = viewModel::observeMediaSource,
                onDismissObserveGapForSession = viewModel::dismissObserveGapForSession,
                onDismissObserveGapForever = viewModel::dismissObserveGapForever,
                onRefreshObserveAfterGap = viewModel::refreshObserveAfterGap,
                onDismissGapForSession = viewModel::dismissBackgroundGapForSession,
                onDismissGapForever = viewModel::dismissBackgroundGapForever,
                onRestoreAfterGap = viewModel::restoreAfterGap,
                onComposerTextChange = viewModel::updateComposerText,
                onPickImages = {
                    scope.launch {
                        val picked =
                            mediaPicker.pickImages(
                                maxItems = ChatConstants.MAX_IMAGES_PER_MESSAGE,
                                maxBytesPerItem = ChatConstants.MAX_IMAGE_BYTES,
                            )
                        if (picked.isNotEmpty()) {
                            viewModel.addPendingImages(
                                picked.map { item ->
                                    PendingChatImage(
                                        id = "img-${UUID.randomUUID()}",
                                        fileName = item.fileName,
                                        mimeType = item.mimeType,
                                        bytes = item.bytes,
                                    )
                                },
                            )
                        }
                    }
                },
                onRemovePendingImage = viewModel::removePendingImage,
                onPickFiles = {
                    scope.launch {
                        val picked = mediaPicker.pickFiles(maxItems = ChatConstants.MAX_FILES_PER_MESSAGE)
                        if (picked.isNotEmpty()) {
                            viewModel.uploadAndAttachFiles(picked.map { Triple(it.fileName, it.mimeType, it.bytes) })
                        }
                    }
                },
                onRemovePendingFile = viewModel::removePendingFile,
                onSendMessage = viewModel::sendCurrentMessage,
                onLocateReplyTarget = viewModel::highlightMessageTemporarily,
                onResolveSegmentBytes = viewModel::resolveSegmentBytes,
                onOpenLightbox = viewModel::openLightbox,
                onCloseLightbox = viewModel::closeLightbox,
                onSaveLightboxImage = { target ->
                    val bytes: ByteArray = target.rawBytes ?: return@ChatScreenCallbacks
                    scope.launch {
                        val result =
                            mediaPicker.saveBinaryDocument(
                                suggestedFileName = target.title.ifBlank { "chat_image.png" },
                                mimeType = target.mimeType,
                                bytes = bytes,
                            )
                        when (result) {
                            BinaryExportResult.Exported -> {
                                viewModel.showFeedback("图片已保存")
                            }

                            BinaryExportResult.Failed -> {
                                viewModel.showFeedback("图片保存失败", isError = true)
                            }

                            BinaryExportResult.Cancelled -> {}
                        }
                    }
                },
                onPreviewFileText = viewModel::openFileTextPreview,
                onDismissFileTextPreview = viewModel::dismissFileTextPreview,
                onDownloadFile = { fileName, mimeType, fileRef, inlineBytes ->
                    scope.launch {
                        val bytes: ByteArray? =
                            if (inlineBytes != null) {
                                inlineBytes
                            } else if (!fileRef.isNullOrBlank()) {
                                when (val res = viewModel.downloadFileBytes(fileRef)) {
                                    is ApiResult.Success -> {
                                        res.value
                                    }

                                    is ApiResult.Failure -> {
                                        viewModel.showFeedback("下载附件失败", isError = true)
                                        null
                                    }
                                }
                            } else {
                                null
                            }
                        if (bytes != null) {
                            val saved = mediaPicker.saveBinaryDocument(fileName, mimeType, bytes)
                            when (saved) {
                                BinaryExportResult.Exported -> {
                                    viewModel.showFeedback("文件已保存")
                                }

                                BinaryExportResult.Failed -> {
                                    viewModel.showFeedback("文件保存失败", isError = true)
                                }

                                BinaryExportResult.Cancelled -> {}
                            }
                        }
                    }
                },
                onOpenOwnerIdentitySheet = viewModel::openOwnerIdentitySheet,
                onDismissOwnerIdentitySheet = viewModel::dismissOwnerIdentitySheet,
                onNicknameDraftChange = viewModel::updateNicknameDraft,
                onSaveOwnerNickname = viewModel::saveOwnerNickname,
                onPickAndUploadAvatar = {
                    scope.launch {
                        val picked = mediaPicker.pickSingleImage(maxBytes = ChatConstants.MAX_AVATAR_BYTES)
                        if (picked != null) {
                            viewModel.uploadOwnerAvatar(picked.fileName, picked.mimeType, picked.bytes)
                        }
                    }
                },
                onUpdateHideNotificationPreview = viewModel::updateHideNotificationPreview,
                onUpdateAvatarFetchEnabled = viewModel::updateAvatarFetchEnabled,
                onOpenUserEmojiSheet = viewModel::openUserEmojiSheet,
                onDismissUserEmojiSheet = viewModel::dismissUserEmojiSheet,
                onPickAndUploadUserEmoji = {
                    scope.launch {
                        val picked = mediaPicker.pickSingleImage(maxBytes = ChatConstants.MAX_USER_EMOJI_BYTES)
                        if (picked != null) {
                            viewModel.uploadUserEmoji(picked.fileName, picked.mimeType, picked.bytes)
                        }
                    }
                },
                onDeleteUserEmoji = viewModel::deleteUserEmoji,
                onSendPickedEmojiFile = {
                    scope.launch {
                        val picked = mediaPicker.pickSingleImage(maxBytes = ChatConstants.MAX_USER_EMOJI_BYTES)
                        if (picked != null) {
                            viewModel.sendEmojiDirectly(picked.fileName, picked.mimeType, picked.bytes)
                        }
                    }
                },
                emojiMediaSource = viewModel::emojiMediaSource,
                onOpenVirtualCreator = viewModel::openVirtualTabCreator,
                onDismissVirtualCreator = viewModel::dismissVirtualTabCreator,
                onSelectVirtualPlatform = viewModel::selectVirtualPlatform,
                onVirtualPersonSearchChange = viewModel::updateVirtualPersonSearch,
                onSelectVirtualPerson = viewModel::selectVirtualPerson,
                onVirtualGroupNameChange = viewModel::updateVirtualGroupName,
                onConfirmCreateVirtualTab = viewModel::createVirtualTab,
                onDeleteVirtualTab = viewModel::deleteVirtualTab,
                onOpenStreamSettings = viewModel::openStreamSettings,
                onUpdateStreamAdapterPolicy = viewModel::updateStreamAdapterPolicy,
                onUpdateStreamLearning = viewModel::updateStreamLearning,
                onUpdatePrivateReplyPause = viewModel::updatePrivateReplyPause,
                onSaveTalkFrequency = viewModel::saveTalkFrequencyRule,
                onDeleteTalkFrequency = viewModel::deleteTalkFrequencyRule,
                onSaveStreamPrompt = viewModel::saveStreamPrompt,
                onDeleteStreamPrompt = viewModel::deleteStreamPrompt,
                onDeleteStream = viewModel::deleteCurrentStream,
                onDismissDeleteSummary = viewModel::dismissDeleteSummaryAndExit,
                onCopyText = { label, value ->
                    scope.launch {
                        clipboard.copy(label = label, text = value)
                        viewModel.showFeedback("已复制 $label")
                    }
                },
                onDismissFeedback = viewModel::dismissFeedback,
            )
        }

    ChatScreen(
        state = state,
        callbacks = callbacks,
        onBack = onBack,
    )
}
