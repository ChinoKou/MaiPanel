package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.avatarEmoji.ImageEndpoints
import io.github.chinokou.maipanel.core.contract.reasoning.PromptHtmlUriParser
import io.github.chinokou.maipanel.core.contract.reasoning.PromptHtmlUriTarget
import io.github.chinokou.maipanel.core.contract.system.MaisakaMonitorMediaEndpoint
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfig
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionState
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatMediaCacheStore
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatActiveContextSnapshot
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatAdapterOverrideAction
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatCollector
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveCollector
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveLatestPreview
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveLiveSnapshot
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionInfo
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionMatcher
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveStageStatus
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatRepository
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatSegmentCodec
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatSubagentTaskInfo
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatTabRuntimeState
import io.github.chinokou.maipanel.feature.apps.chat.domain.ObservedChatStream
import io.github.chinokou.maipanel.feature.apps.chat.domain.PendingChatFile
import io.github.chinokou.maipanel.feature.apps.chat.domain.PendingChatImage
import io.github.chinokou.maipanel.feature.apps.chat.domain.UserEmojiItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.parsedSegments
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

/**
 * 麦麦聊天应用主视图模型（docs/ARCHITECTURE.md §11.1）。
 *
 * 汇聚当前实例的持久化聊天记录、虚拟身份会话、外部真实聊天流列表以及 `maisaka_monitor`
 * 实时观察数据，驱动互动聊天室（含 Agent 风格内联反应反馈）、外部聊天流实时观察、
 * 统计/当前上下文/子代理抽屉与单流设置页。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
public class ChatViewModel
    @Inject
    constructor(
        private val profileStore: ProfileStore,
        private val preferencesStore: PreferencesStore,
        private val chatMessageStore: AppChatMessageStore,
        private val chatConfigStore: AppChatConfigStore,
        private val mediaCacheStore: ChatMediaCacheStore,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val chatCollector: ChatCollector,
        private val chatObserveCollector: ChatObserveCollector,
        private val chatRepository: ChatRepository,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val zoneId: ZoneId = ZoneId.systemDefault()
        private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        private val subPageFlow: MutableStateFlow<ChatSubPage> = MutableStateFlow(ChatSubPage.SessionList)
        private val activeSelectionFlow: MutableStateFlow<ChatActiveSelection> =
            MutableStateFlow(ChatActiveSelection.InteractiveTab(ChatConstants.DEFAULT_TAB_ID))
        private val sidebarSearchFlow: MutableStateFlow<String> = MutableStateFlow("")
        private val observedStreamsFlow: MutableStateFlow<List<ObservedChatStream>> = MutableStateFlow(emptyList())
        private val loadingObservedFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val filesEnabledFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val botInfoNameFlow: MutableStateFlow<String> = MutableStateFlow("麦麦")
        private val composerTextFlow: MutableStateFlow<String> = MutableStateFlow("")
        private val pendingImagesFlow: MutableStateFlow<List<PendingChatImage>> = MutableStateFlow(emptyList())
        private val pendingFilesFlow: MutableStateFlow<List<PendingChatFile>> = MutableStateFlow(emptyList())
        private val sendingFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val pullingHistoryFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val highlightedMessageIdFlow: MutableStateFlow<String?> = MutableStateFlow(null)

        private val observeAuxPanelFlow: MutableStateFlow<ChatObserveAuxPanel> = MutableStateFlow(ChatObserveAuxPanel.None)
        private val selectedSubagentKeyFlow: MutableStateFlow<String?> = MutableStateFlow(null)
        private val activeContextCarrierFlow: MutableStateFlow<ActiveContextCarrier> = MutableStateFlow(ActiveContextCarrier())
        private val highlightedObserveMessageIdFlow: MutableStateFlow<String?> = MutableStateFlow(null)

        private val feedbackFlow: MutableStateFlow<ChatFeedbackUi?> = MutableStateFlow(null)
        private val filePreviewFlow: MutableStateFlow<ChatFilePreviewDialogUi?> = MutableStateFlow(null)
        private val lightboxTargetFlow: MutableStateFlow<ChatLightboxTargetUi?> = MutableStateFlow(null)
        private val userEmojiSheetFlow: MutableStateFlow<UserEmojiSheetUi> = MutableStateFlow(UserEmojiSheetUi())
        private val virtualCreatorFlow: MutableStateFlow<VirtualTabCreatorUi> = MutableStateFlow(VirtualTabCreatorUi())
        private val ownerIdentityFlow: MutableStateFlow<OwnerIdentitySheetUi> = MutableStateFlow(OwnerIdentitySheetUi())
        private val streamSettingsFlow: MutableStateFlow<ChatStreamSettingsUi> = MutableStateFlow(ChatStreamSettingsUi())

        private var lastLoadedProfileId: ProfileId? = null
        private var activeContextPollJob: Job? = null
        private var observedStreamsRefreshJob: Job? = null
        private val observedStreamsGeneration: AtomicLong = AtomicLong(0L)
        private val loadedObserveHistorySessions: MutableSet<String> = HashSet()

        private val currentProfileFlow: Flow<BackendProfile?> =
            combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                currentId?.let { id -> profiles.firstOrNull { it.id == id } }
            }.distinctUntilChanged()

        private val persistEnabledFlow: Flow<Boolean> =
            preferencesStore.preferences
                .map { prefs -> prefs.policyFor(ChatConstants.STORAGE_DOMAIN_ID, ChatConstants.defaultStoragePolicy).enabled }
                .distinctUntilChanged()

        private val profileDataFlow: Flow<ProfileChatData> =
            currentProfileFlow.flatMapLatest { profile ->
                if (profile == null) {
                    flowOf(ProfileChatData())
                } else {
                    val messagesFlow: Flow<List<AppChatMessageEntry>> =
                        persistEnabledFlow.flatMapLatest { persist ->
                            if (persist) {
                                chatMessageStore.observeMessages(profile.id)
                            } else {
                                chatCollector.observeTransient(profile.id)
                            }
                        }
                    combine(
                        messagesFlow,
                        chatConfigStore.observeVirtualTabs(profile.id),
                        chatObserveCollector.liveSnapshot,
                    ) { messages, virtualTabs, observeSnap ->
                        val effectiveObserve: ChatObserveLiveSnapshot =
                            if (observeSnap.profileId == null || observeSnap.profileId == profile.id) {
                                observeSnap
                            } else {
                                ChatObserveLiveSnapshot()
                            }
                        ProfileChatData(
                            profile = profile,
                            messages = messages,
                            virtualTabs = virtualTabs,
                            observeSnapshot = effectiveObserve,
                        )
                    }
                }
            }

        private val backgroundGapFlow: Flow<Boolean> =
            combine(
                realtimeCoordinator.backgroundGapOccurred,
                chatCollector.backgroundGapOccurred,
            ) { channelGap, collectorGap -> channelGap || collectorGap }.distinctUntilChanged()

        private val observeBackgroundGapFlow: Flow<Boolean> =
            combine(
                realtimeCoordinator.backgroundGapOccurred,
                chatObserveCollector.backgroundGapOccurred,
            ) { channelGap, observeGap -> channelGap || observeGap }.distinctUntilChanged()

        private val channelSnapshotFlow: Flow<ChannelSnapshot> =
            combine(
                chatConfigStore.config.map { it.normalized() }.distinctUntilChanged(),
                realtimeCoordinator.connectionState,
                chatCollector.receivingActive,
                chatCollector.tabRuntimes,
                combine(backgroundGapFlow, observeBackgroundGapFlow, chatObserveCollector.receivingActive) { cGap, oGap, oRecv ->
                    Triple(cGap, oGap, oRecv)
                },
            ) { config, connState, receivingActive, tabRuntimes, (cGap, oGap, oRecv) ->
                ChannelSnapshot(
                    config = config,
                    connectionState = connState,
                    receivingActive = receivingActive,
                    tabRuntimes = tabRuntimes,
                    backgroundGap = cGap,
                    observeBackgroundGap = oGap,
                    observeReceivingActive = oRecv,
                )
            }

        private val navigationSnapshotFlow: Flow<NavigationSnapshot> =
            combine(
                subPageFlow,
                activeSelectionFlow,
                sidebarSearchFlow,
                observedStreamsFlow,
                loadingObservedFlow,
            ) { subPage, selection, search, observed, loadingObserved ->
                NavigationSnapshot(
                    subPage = subPage,
                    selection = selection,
                    searchQuery = search,
                    observedStreams = observed,
                    loadingObserved = loadingObserved,
                )
            }

        private val observeControlsFlow: Flow<ObserveControlsSnapshot> =
            combine(
                observeAuxPanelFlow,
                selectedSubagentKeyFlow,
                activeContextCarrierFlow,
                highlightedObserveMessageIdFlow,
            ) { panel, subKey, activeCtx, hlMsgId ->
                ObserveControlsSnapshot(
                    auxPanel = panel,
                    selectedSubagentKey = subKey,
                    activeContext = activeCtx,
                    highlightedObserveMessageId = hlMsgId,
                )
            }

        private val composerSnapshotFlow: Flow<ComposerSnapshot> =
            combine(
                composerTextFlow,
                pendingImagesFlow,
                pendingFilesFlow,
                sendingFlow,
                combine(pullingHistoryFlow, filesEnabledFlow, botInfoNameFlow, highlightedMessageIdFlow) { p, f, b, h ->
                    MiscComposerFlags(p, f, b, h)
                },
            ) { text, images, files, sending, flags ->
                ComposerSnapshot(
                    text = text,
                    images = images,
                    files = files,
                    sending = sending,
                    pullingHistory = flags.pullingHistory,
                    filesEnabled = flags.filesEnabled,
                    botInfoName = flags.botInfoName,
                    highlightedMessageId = flags.highlightedMessageId,
                )
            }

        private val overlaySnapshotFlow: Flow<OverlaySnapshot> =
            combine(
                feedbackFlow,
                filePreviewFlow,
                lightboxTargetFlow,
                userEmojiSheetFlow,
                combine(virtualCreatorFlow, ownerIdentityFlow, streamSettingsFlow) { v, o, s ->
                    Triple(v, o, s)
                },
            ) { feedback, filePreview, lightbox, emojiSheet, (virtualCreator, ownerSheet, settings) ->
                OverlaySnapshot(
                    feedback = feedback,
                    filePreview = filePreview,
                    lightbox = lightbox,
                    userEmojiSheet = emojiSheet,
                    virtualCreator = virtualCreator,
                    ownerSheet = ownerSheet,
                    streamSettings = settings,
                )
            }

        public val state: StateFlow<ChatUiState> =
            combine(
                profileDataFlow,
                channelSnapshotFlow,
                navigationSnapshotFlow,
                combine(composerSnapshotFlow, observeControlsFlow) { comp, obs -> comp to obs },
                overlaySnapshotFlow,
            ) { profileData, channel, nav, (composer, observeControls), overlay ->
                buildUiState(profileData, channel, nav, composer, observeControls, overlay)
            }.flowOn(dispatchers.default)
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = ChatUiState(),
                )

        init {
            viewModelScope.launch(dispatchers.io) {
                combine(currentProfileFlow, chatRepository.readyProfileId) { profile, readyId ->
                    profile?.takeIf { it.id == readyId }
                }.distinctUntilChanged().collectLatest { profile ->
                    if (profile == null) {
                        lastLoadedProfileId = null
                        observedStreamsGeneration.incrementAndGet()
                        observedStreamsRefreshJob?.cancel()
                        observedStreamsRefreshJob = null
                        observedStreamsFlow.value = emptyList()
                        loadingObservedFlow.value = false
                        filesEnabledFlow.value = false
                        loadedObserveHistorySessions.clear()
                        stopActiveContextPolling()
                    } else if (profile.id != lastLoadedProfileId) {
                        lastLoadedProfileId = profile.id
                        observedStreamsRefreshJob?.cancel()
                        observedStreamsRefreshJob = null
                        loadedObserveHistorySessions.clear()
                        stopActiveContextPolling()
                        bootstrapProfileMetadata()
                    }
                }
            }
            viewModelScope.launch(dispatchers.io) {
                chatCollector.backgroundGapOccurred.collect { gap ->
                    if (!gap) return@collect
                    chatCollector.dismissBackgroundGap()
                    pullActiveTabHistorySilently()
                }
            }
            viewModelScope.launch(dispatchers.io) {
                chatObserveCollector.backgroundGapOccurred.collect { gap ->
                    if (!gap) return@collect
                    chatObserveCollector.dismissBackgroundGap()
                    refreshObservedStreamsNow(silent = true)
                }
            }
        }

        /** 处理外部直达参数（支持 `tabId`、`sessionId` 与 `panel`）。 */
        public fun applyLaunchArgs(
            tabId: String?,
            sessionId: String? = null,
            panel: String? = null,
        ) {
            val cleanTab: String = tabId?.trim().orEmpty()
            val cleanSession: String = sessionId?.trim().orEmpty()
            if (cleanTab.isNotEmpty()) {
                activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(cleanTab)
                subPageFlow.value = ChatSubPage.Conversation
                syncVisibleTab()
            } else if (cleanSession.isNotEmpty()) {
                val matchedTab: ChatTabSummaryUi? =
                    state.value.interactiveTabs.firstOrNull { tab ->
                        tab.serverSessionId == cleanSession || tab.matchedObserveSessionId == cleanSession
                    }
                if (matchedTab != null) {
                    activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(matchedTab.tabId)
                } else {
                    activeSelectionFlow.value = ChatActiveSelection.ObservedStream(cleanSession)
                    ensureObserveHistoryLoaded(cleanSession)
                }
                subPageFlow.value = ChatSubPage.Conversation
                syncVisibleTab()
            }
            when (panel?.trim()?.lowercase()) {
                "subagents", "subagent" -> {
                    openObserveAuxPanel(ChatObserveAuxPanel.Subagents)
                }

                "stats" -> {
                    openObserveAuxPanel(ChatObserveAuxPanel.Stats)
                }

                "context" -> {
                    openObserveAuxPanel(ChatObserveAuxPanel.ActiveContext)
                }

                else -> {}
            }
        }

        /** 界面可见性变化时更新采集器，用于当前会话在前台打开时抑制系统通知。 */
        public fun onScreenVisibilityChanged(visible: Boolean) {
            if (!visible) {
                chatCollector.setVisibleTab(null, null)
                stopActiveContextPolling()
            } else {
                syncVisibleTab()
                if (observeAuxPanelFlow.value == ChatObserveAuxPanel.ActiveContext) {
                    resolveActiveObserveSessionId()?.let(::startActiveContextPolling)
                }
            }
        }

        private fun syncVisibleTab() {
            val profileId: ProfileId? = state.value.profileId
            val selection: ChatActiveSelection = activeSelectionFlow.value
            if (profileId != null && selection is ChatActiveSelection.InteractiveTab) {
                chatCollector.setVisibleTab(profileId, selection.tabId)
            } else {
                chatCollector.setVisibleTab(null, null)
            }
        }

        public fun storageDestination(): LocalStorage? {
            val profileId: ProfileId = state.value.profileId ?: return null
            return LocalStorage(profileId = profileId.value, domainId = ChatConstants.STORAGE_DOMAIN_ID)
        }

        public fun updateSidebarSearch(query: String) {
            sidebarSearchFlow.value = query
        }

        public fun selectInteractiveTab(tabId: String) {
            activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(tabId)
            subPageFlow.value = ChatSubPage.Conversation
            observeAuxPanelFlow.value = ChatObserveAuxPanel.None
            chatObserveCollector.setActiveObservedSession(null)
            stopActiveContextPolling()
            syncVisibleTab()
        }

        public fun selectObservedStream(sessionId: String) {
            activeSelectionFlow.value = ChatActiveSelection.ObservedStream(sessionId)
            subPageFlow.value = ChatSubPage.Conversation
            observeAuxPanelFlow.value = ChatObserveAuxPanel.None
            chatObserveCollector.setActiveObservedSession(sessionId)
            stopActiveContextPolling()
            syncVisibleTab()
            ensureObserveHistoryLoaded(sessionId)
        }

        public fun navigateBackInCompact(): Boolean =
            when (subPageFlow.value) {
                ChatSubPage.StreamSettings -> {
                    subPageFlow.value = ChatSubPage.Conversation
                    true
                }

                ChatSubPage.Conversation -> {
                    subPageFlow.value = ChatSubPage.SessionList
                    observeAuxPanelFlow.value = ChatObserveAuxPanel.None
                    chatObserveCollector.setActiveObservedSession(null)
                    stopActiveContextPolling()
                    chatCollector.setVisibleTab(null, null)
                    true
                }

                ChatSubPage.SessionList -> {
                    false
                }
            }

        public fun reconnectRealtime() {
            realtimeCoordinator.reconnectNow()
        }

        public fun dismissBackgroundGapForSession() {
            realtimeCoordinator.dismissBackgroundGap()
            chatCollector.dismissBackgroundGap()
        }

        public fun dismissBackgroundGapForever() {
            realtimeCoordinator.dismissBackgroundGap()
            chatCollector.dismissBackgroundGap()
            viewModelScope.launch(dispatchers.io) {
                chatConfigStore.updateConfig { it.copy(backgroundGapHintDismissed = true) }
            }
        }

        public fun restoreAfterGap() {
            dismissBackgroundGapForSession()
            viewModelScope.launch(dispatchers.io) {
                chatCollector.restoreAllSessions()
                pullActiveTabHistory()
            }
        }

        public fun dismissObserveGapForSession() {
            realtimeCoordinator.dismissBackgroundGap()
            chatObserveCollector.dismissBackgroundGap()
        }

        public fun dismissObserveGapForever() {
            realtimeCoordinator.dismissBackgroundGap()
            chatObserveCollector.dismissBackgroundGap()
            viewModelScope.launch(dispatchers.io) {
                chatConfigStore.updateConfig { it.copy(observeBackgroundGapHintDismissed = true) }
            }
        }

        public fun refreshObserveAfterGap(sessionId: String) {
            dismissObserveGapForSession()
            loadObserveHistory(sessionId = sessionId, loadOlder = false)
        }

        public fun loadObserveHistory(
            sessionId: String,
            loadOlder: Boolean,
        ) {
            if (sessionId.isBlank()) return
            val pageSize: Int = state.value.config.observeHistoryPageSize
            viewModelScope.launch(dispatchers.io) {
                val res = chatObserveCollector.loadSessionHistory(sessionId = sessionId, loadOlder = loadOlder, limit = pageSize)
                if (res is ApiResult.Failure) {
                    showError(res.error)
                }
            }
        }

        public fun clearObserveScreen() {
            chatObserveCollector.clearScreen()
            showInfo("已清屏（保留本地与服务端历史记录）")
        }

        public fun openObserveAuxPanel(panel: ChatObserveAuxPanel) {
            val next: ChatObserveAuxPanel = if (observeAuxPanelFlow.value == panel) ChatObserveAuxPanel.None else panel
            observeAuxPanelFlow.value = next
            if (next == ChatObserveAuxPanel.ActiveContext) {
                val sid: String? = resolveActiveObserveSessionId()
                if (sid != null) {
                    startActiveContextPolling(sid)
                } else {
                    activeContextCarrierFlow.value = ActiveContextCarrier(loading = false, snapshot = null, error = null)
                }
            } else {
                stopActiveContextPolling()
            }
        }

        public fun openSubagentForCall(callId: String) {
            val matched =
                state.value.observe.subagents
                    .lastOrNull { it.callId == callId && callId.isNotBlank() }
            if (matched != null) {
                selectedSubagentKeyFlow.value = matched.key
            }
            observeAuxPanelFlow.value = ChatObserveAuxPanel.Subagents
            stopActiveContextPolling()
        }

        public fun selectSubagentTask(key: String) {
            selectedSubagentKeyFlow.value = key
        }

        public fun highlightObserveMessage(targetMessageId: String): Int? {
            val idx: Int =
                state.value.observe.timeline.indexOfFirst {
                    it is ChatObserveTimelineItem.Message && it.messageId == targetMessageId && targetMessageId.isNotBlank()
                }
            if (idx < 0) {
                showInfo("被引用的原消息不在当前时间线页内")
                return null
            }
            highlightedObserveMessageIdFlow.value = targetMessageId
            viewModelScope.launch(dispatchers.default) {
                delay(1_800L)
                if (highlightedObserveMessageIdFlow.value == targetMessageId) {
                    highlightedObserveMessageIdFlow.value = null
                }
            }
            return idx
        }

        public fun observeMediaSource(
            kind: String,
            hash: String,
        ): MediaSource.SessionPath =
            MediaSource.SessionPath(
                path = MaisakaMonitorMediaEndpoint.resolvePath(mediaKind = kind, mediaHash = hash),
            )

        /** 解析规划或工具步骤的 `prompt_html_uri`，构造前往「推理过程」并可一键返回原会话的导航目的地。 */
        public fun buildReasoningDestination(promptHtmlUri: String?): AppDestination? {
            val target: PromptHtmlUriTarget? = PromptHtmlUriParser.parse(promptHtmlUri)
            if (target == null) {
                showFeedback("无法从该步骤定位对应的推理记录", isError = true)
                return null
            }
            val args: Map<String, String> =
                buildMap {
                    put(AppLaunchKeys.STAGE, target.stage)
                    put(AppLaunchKeys.SESSION_ID, target.session)
                    put(AppLaunchKeys.STEM, target.stem)
                    put(AppLaunchKeys.RETURN_TO_APP, ChatConstants.APP_ID)
                    when (val sel = activeSelectionFlow.value) {
                        is ChatActiveSelection.InteractiveTab -> put(AppLaunchKeys.RETURN_TAB_ID, sel.tabId)
                        is ChatActiveSelection.ObservedStream -> put(AppLaunchKeys.RETURN_SESSION_ID, sel.sessionId)
                    }
                }
            return AppDestination(appId = ChatConstants.REASONING_APP_ID, args = args)
        }

        public fun refreshObservedStreams() {
            if (chatRepository.readyProfileId.value == null) return
            observedStreamsRefreshJob?.cancel()
            observedStreamsRefreshJob =
                viewModelScope.launch(dispatchers.io) {
                    refreshObservedStreamsNow()
                }
        }

        private suspend fun refreshObservedStreamsNow(silent: Boolean = false) {
            val generation: Long = observedStreamsGeneration.incrementAndGet()
            if (!silent) {
                loadingObservedFlow.value = true
            }
            try {
                when (val result = chatRepository.loadObservedStreams()) {
                    is ApiResult.Success -> {
                        if (observedStreamsGeneration.get() == generation) {
                            observedStreamsFlow.value = result.value
                        }
                    }

                    is ApiResult.Failure -> {
                        if (!silent && observedStreamsGeneration.get() == generation) {
                            showError(result.error)
                        }
                    }
                }
            } finally {
                if (observedStreamsGeneration.get() == generation) {
                    loadingObservedFlow.value = false
                }
            }
        }

        /** 后台切回前台后静默增量补拉当前互动会话历史，不打断用户操作也不弹错误横幅。 */
        private suspend fun pullActiveTabHistorySilently() {
            val current: ChatUiState = state.value
            val profileId: ProfileId = current.profileId ?: return
            val selection = current.activeSelection as? ChatActiveSelection.InteractiveTab ?: return
            val runtime: ChatTabRuntimeState? = chatCollector.tabRuntimes.value[selection.tabId]
            val virtualGroupId: String? =
                current.interactiveTabs
                    .firstOrNull { it.tabId == selection.tabId }
                    ?.virtualTab
                    ?.groupId
                    ?: runtime?.groupId
            val res =
                chatRepository.loadHistory(
                    profileId = profileId,
                    tabId = selection.tabId,
                    groupId = virtualGroupId,
                    limit = current.config.autoLoadHistoryLimit,
                )
            if (res is ApiResult.Success) {
                val policy =
                    preferencesStore.preferences.first().policyFor(
                        ChatConstants.STORAGE_DOMAIN_ID,
                        ChatConstants.defaultStoragePolicy,
                    )
                chatMessageStore.mergeHistory(profileId, selection.tabId, res.value, policy)
            }
        }

        public fun pullActiveTabHistory() {
            val current: ChatUiState = state.value
            val profileId: ProfileId = current.profileId ?: return
            val selection = current.activeSelection as? ChatActiveSelection.InteractiveTab ?: return
            val runtime: ChatTabRuntimeState? = chatCollector.tabRuntimes.value[selection.tabId]
            val virtualGroupId: String? =
                current.interactiveTabs
                    .firstOrNull { it.tabId == selection.tabId }
                    ?.virtualTab
                    ?.groupId
                    ?: runtime?.groupId
            viewModelScope.launch(dispatchers.io) {
                pullingHistoryFlow.value = true
                when (
                    val res =
                        chatRepository.loadHistory(
                            profileId = profileId,
                            tabId = selection.tabId,
                            groupId = virtualGroupId,
                            limit = current.config.autoLoadHistoryLimit,
                        )
                ) {
                    is ApiResult.Success -> {
                        val policy =
                            preferencesStore.preferences.first().policyFor(
                                ChatConstants.STORAGE_DOMAIN_ID,
                                ChatConstants.defaultStoragePolicy,
                            )
                        val added: Int = chatMessageStore.mergeHistory(profileId, selection.tabId, res.value, policy)
                        showInfo(if (added > 0) "已补齐 $added 条历史消息" else "历史消息已是最新")
                    }

                    is ApiResult.Failure -> {
                        showError(res.error)
                    }
                }
                pullingHistoryFlow.value = false
            }
        }

        public fun clearActiveTabHistory() {
            val current: ChatUiState = state.value
            val profileId: ProfileId = current.profileId ?: return
            val selection = current.activeSelection as? ChatActiveSelection.InteractiveTab ?: return
            val virtualGroupId: String? =
                current.interactiveTabs
                    .firstOrNull { it.tabId == selection.tabId }
                    ?.virtualTab
                    ?.groupId
            viewModelScope.launch(dispatchers.io) {
                val res = chatRepository.clearHistory(groupId = virtualGroupId)
                chatMessageStore.clearTab(profileId, selection.tabId)
                when (res) {
                    is ApiResult.Success -> showInfo("已清空当前会话记录")
                    is ApiResult.Failure -> showError(res.error)
                }
            }
        }

        public fun updateComposerText(text: String) {
            composerTextFlow.value = text
        }

        public fun addPendingImages(items: List<PendingChatImage>) {
            if (items.isEmpty()) return
            pendingImagesFlow.update { current ->
                (current + items).take(ChatConstants.MAX_IMAGES_PER_MESSAGE)
            }
        }

        public fun removePendingImage(id: String) {
            pendingImagesFlow.update { current -> current.filterNot { it.id == id } }
        }

        public fun uploadAndAttachFiles(files: List<Triple<String, String, ByteArray>>) {
            if (files.isEmpty()) return
            val serverSessionId: String = state.value.activeTabServerSessionId
            if (serverSessionId.isBlank()) {
                feedbackFlow.value = ChatFeedbackUi("当前会话尚未建立完成，暂时无法上传文件", isError = true)
                return
            }
            val remaining: Int = (ChatConstants.MAX_FILES_PER_MESSAGE - pendingFilesFlow.value.size).coerceAtLeast(0)
            val accepted = files.take(remaining)
            accepted.forEach { (name, mime, bytes) ->
                val tempId: String = "pending-${UUID.randomUUID()}"
                pendingFilesFlow.update { list ->
                    list +
                        PendingChatFile(
                            id = tempId,
                            fileRef = null,
                            fileName = name,
                            mimeType = mime,
                            sizeBytes = bytes.size.toLong(),
                            uploading = true,
                        )
                }
                viewModelScope.launch(dispatchers.io) {
                    when (val res = chatRepository.uploadChatFile(serverSessionId, name, mime, bytes)) {
                        is ApiResult.Success -> {
                            pendingFilesFlow.update { list ->
                                list.map { if (it.id == tempId) res.value else it }
                            }
                        }

                        is ApiResult.Failure -> {
                            pendingFilesFlow.update { list ->
                                list.map {
                                    if (it.id == tempId) {
                                        it.copy(uploading = false, errorMessage = errorSummary(res.error))
                                    } else {
                                        it
                                    }
                                }
                            }
                            showError(res.error)
                        }
                    }
                }
            }
        }

        public fun removePendingFile(id: String) {
            pendingFilesFlow.update { current -> current.filterNot { it.id == id } }
        }

        public fun sendCurrentMessage() {
            val current: ChatUiState = state.value
            val selection = current.activeSelection as? ChatActiveSelection.InteractiveTab ?: return
            val text: String = composerTextFlow.value.trim()
            val images: List<PendingChatImage> = pendingImagesFlow.value
            val readyFiles: List<PendingChatFile> = pendingFilesFlow.value.filter { !it.uploading && !it.fileRef.isNullOrBlank() }
            if (text.isEmpty() && images.isEmpty() && readyFiles.isEmpty()) return
            if (pendingFilesFlow.value.any { it.uploading }) {
                feedbackFlow.value = ChatFeedbackUi("仍有文件正在上传，请稍候发送", isError = true)
                return
            }
            viewModelScope.launch(dispatchers.io) {
                sendingFlow.value = true
                val res =
                    chatCollector.sendMessage(
                        tabId = selection.tabId,
                        content = text,
                        images = images,
                        files = readyFiles,
                        userName = current.ownerUserName.takeIf(String::isNotBlank),
                    )
                when (res) {
                    is ApiResult.Success -> {
                        composerTextFlow.value = ""
                        pendingImagesFlow.value = emptyList()
                        pendingFilesFlow.value = emptyList()
                    }

                    is ApiResult.Failure -> {
                        showError(res.error)
                    }
                }
                sendingFlow.value = false
            }
        }

        public fun sendEmojiDirectly(
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ) {
            val selection = state.value.activeSelection as? ChatActiveSelection.InteractiveTab ?: return
            val emoji =
                PendingChatImage(
                    id = "emoji-${UUID.randomUUID()}",
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes,
                )
            viewModelScope.launch(dispatchers.io) {
                sendingFlow.value = true
                val res =
                    chatCollector.sendMessage(
                        tabId = selection.tabId,
                        content = "",
                        emojis = listOf(emoji),
                        userName = state.value.ownerUserName.takeIf(String::isNotBlank),
                    )
                if (res is ApiResult.Failure) {
                    showError(res.error)
                } else {
                    userEmojiSheetFlow.update { it.copy(visible = false) }
                }
                sendingFlow.value = false
            }
        }

        public fun highlightMessageTemporarily(targetMessageId: String): Int? {
            val idx: Int =
                state.value.activeRoomEntries.indexOfFirst { entry ->
                    entry is ChatRoomTimelineEntry.Message &&
                        entry.item.serverMessageId == targetMessageId &&
                        targetMessageId.isNotBlank()
                }
            if (idx < 0) {
                feedbackFlow.value = ChatFeedbackUi("被引用的原消息不在当前列表中", isError = false)
                return null
            }
            highlightedMessageIdFlow.value = targetMessageId
            viewModelScope.launch(dispatchers.default) {
                delay(1_800L)
                if (highlightedMessageIdFlow.value == targetMessageId) {
                    highlightedMessageIdFlow.value = null
                }
            }
            return idx
        }

        public fun resolveSegmentBytes(
            inlineBase64: String?,
            cacheKey: String?,
        ): ByteArray? {
            val profileId: ProfileId = state.value.profileId ?: return null
            return ChatSegmentCodec.resolveBytes(
                profileId = profileId,
                inlineBase64 = inlineBase64,
                cacheKey = cacheKey,
                mediaCacheStore = mediaCacheStore,
            )
        }

        public fun openLightbox(target: ChatLightboxTargetUi) {
            lightboxTargetFlow.value = target
        }

        public fun closeLightbox() {
            lightboxTargetFlow.value = null
        }

        public fun openFileTextPreview(
            fileName: String,
            fileRef: String,
        ) {
            filePreviewFlow.value = ChatFilePreviewDialogUi(fileName = fileName, fileRef = fileRef, loading = true)
            viewModelScope.launch(dispatchers.io) {
                when (val res = chatRepository.readFileTextPreview(fileRef)) {
                    is ApiResult.Success -> {
                        filePreviewFlow.value =
                            ChatFilePreviewDialogUi(fileName = fileName, fileRef = fileRef, loading = false, text = res.value)
                    }

                    is ApiResult.Failure -> {
                        filePreviewFlow.value =
                            ChatFilePreviewDialogUi(
                                fileName = fileName,
                                fileRef = fileRef,
                                loading = false,
                                errorMessage = errorSummary(res.error),
                            )
                    }
                }
            }
        }

        public fun dismissFileTextPreview() {
            filePreviewFlow.value = null
        }

        public suspend fun downloadFileBytes(fileRef: String): ApiResult<ByteArray> = chatRepository.downloadFileBytes(fileRef)

        public fun openOwnerIdentitySheet() {
            ownerIdentityFlow.value =
                OwnerIdentitySheetUi(
                    visible = true,
                    nicknameDraft = state.value.ownerUserName,
                )
        }

        public fun dismissOwnerIdentitySheet() {
            ownerIdentityFlow.update { it.copy(visible = false) }
        }

        public fun updateNicknameDraft(value: String) {
            ownerIdentityFlow.update { it.copy(nicknameDraft = value) }
        }

        public fun saveOwnerNickname() {
            val nickname: String = ownerIdentityFlow.value.nicknameDraft.trim()
            if (nickname.isEmpty()) return
            val tabId: String =
                (state.value.activeSelection as? ChatActiveSelection.InteractiveTab)?.tabId
                    ?: ChatConstants.DEFAULT_TAB_ID
            viewModelScope.launch(dispatchers.io) {
                ownerIdentityFlow.update { it.copy(savingNickname = true) }
                when (val res = chatCollector.updateNickname(tabId = tabId, newNickname = nickname)) {
                    is ApiResult.Success -> {
                        showInfo("昵称已更新为「$nickname」")
                        ownerIdentityFlow.update { it.copy(savingNickname = false, visible = false) }
                    }

                    is ApiResult.Failure -> {
                        ownerIdentityFlow.update { it.copy(savingNickname = false) }
                        showError(res.error)
                    }
                }
            }
        }

        public fun uploadOwnerAvatar(
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ) {
            val userId: String = state.value.ownerUserId.ifBlank { "webui_owner" }
            viewModelScope.launch(dispatchers.io) {
                ownerIdentityFlow.update { it.copy(uploadingAvatar = true) }
                when (val res = chatRepository.uploadOwnerAvatar(userId, fileName, mimeType, bytes)) {
                    is ApiResult.Success -> {
                        chatConfigStore.updateConfig { it.copy(userAvatarVersion = it.userAvatarVersion + 1L) }
                        showInfo("头像已更新")
                    }

                    is ApiResult.Failure -> {
                        showError(res.error)
                    }
                }
                ownerIdentityFlow.update { it.copy(uploadingAvatar = false) }
            }
        }

        public fun updateHideNotificationPreview(hide: Boolean) {
            viewModelScope.launch(dispatchers.io) {
                chatConfigStore.updateConfig { it.copy(hideNotificationPreview = hide) }
            }
        }

        public fun updateAvatarFetchEnabled(enabled: Boolean) {
            viewModelScope.launch(dispatchers.io) {
                chatConfigStore.updateConfig { it.copy(avatarFetchEnabled = enabled) }
            }
        }

        public fun openUserEmojiSheet() {
            userEmojiSheetFlow.update { it.copy(visible = true, loading = true, errorMessage = null) }
            refreshUserEmojis()
        }

        public fun dismissUserEmojiSheet() {
            userEmojiSheetFlow.update { it.copy(visible = false) }
        }

        public fun refreshUserEmojis() {
            val userId: String = effectiveEmojiUserId()
            viewModelScope.launch(dispatchers.io) {
                userEmojiSheetFlow.update { it.copy(loading = true, errorMessage = null) }
                when (val res = chatRepository.listUserEmojis(userId)) {
                    is ApiResult.Success -> {
                        userEmojiSheetFlow.update { it.copy(loading = false, items = res.value) }
                    }

                    is ApiResult.Failure -> {
                        userEmojiSheetFlow.update { it.copy(loading = false, errorMessage = errorSummary(res.error)) }
                    }
                }
            }
        }

        public fun uploadUserEmoji(
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ) {
            val userId: String = effectiveEmojiUserId()
            viewModelScope.launch(dispatchers.io) {
                userEmojiSheetFlow.update { it.copy(uploading = true, errorMessage = null) }
                when (val res = chatRepository.uploadUserEmoji(userId, fileName, mimeType, bytes)) {
                    is ApiResult.Success -> {
                        userEmojiSheetFlow.update { current ->
                            current.copy(uploading = false, items = listOf(res.value) + current.items)
                        }
                        showInfo("已添加到我的表情")
                    }

                    is ApiResult.Failure -> {
                        userEmojiSheetFlow.update { it.copy(uploading = false, errorMessage = errorSummary(res.error)) }
                    }
                }
            }
        }

        public fun deleteUserEmoji(emoji: UserEmojiItem) {
            val userId: String = effectiveEmojiUserId()
            viewModelScope.launch(dispatchers.io) {
                when (val res = chatRepository.deleteUserEmoji(emoji.id, userId)) {
                    is ApiResult.Success -> {
                        userEmojiSheetFlow.update { current ->
                            current.copy(items = current.items.filterNot { it.id == emoji.id })
                        }
                    }

                    is ApiResult.Failure -> {
                        showError(res.error)
                    }
                }
            }
        }

        public fun emojiMediaSource(emojiId: String): MediaSource.SessionPath =
            MediaSource.SessionPath(
                path = ImageEndpoints.UserEmojiContent.resolvePath(emojiId),
                query = ImageEndpoints.UserEmojiContent.queryParameters(effectiveEmojiUserId()),
            )

        public fun openVirtualTabCreator() {
            virtualCreatorFlow.value = VirtualTabCreatorUi(visible = true, loadingPlatforms = true)
            viewModelScope.launch(dispatchers.io) {
                when (val res = chatRepository.loadPlatforms()) {
                    is ApiResult.Success -> {
                        val firstPlatform: String =
                            res.value
                                .firstOrNull()
                                ?.platform
                                .orEmpty()
                        virtualCreatorFlow.update {
                            it.copy(
                                loadingPlatforms = false,
                                platforms = res.value,
                                selectedPlatform = firstPlatform,
                            )
                        }
                        if (firstPlatform.isNotEmpty()) {
                            loadVirtualPersons(platform = firstPlatform, search = "")
                        }
                    }

                    is ApiResult.Failure -> {
                        virtualCreatorFlow.update {
                            it.copy(loadingPlatforms = false, errorMessage = errorSummary(res.error))
                        }
                    }
                }
            }
        }

        public fun dismissVirtualTabCreator() {
            virtualCreatorFlow.update { it.copy(visible = false) }
        }

        public fun selectVirtualPlatform(platform: String) {
            virtualCreatorFlow.update { it.copy(selectedPlatform = platform, selectedPersonId = "") }
            loadVirtualPersons(platform = platform, search = virtualCreatorFlow.value.searchQuery)
        }

        public fun updateVirtualPersonSearch(query: String) {
            virtualCreatorFlow.update { it.copy(searchQuery = query) }
            val platform: String = virtualCreatorFlow.value.selectedPlatform
            if (platform.isNotBlank()) {
                loadVirtualPersons(platform = platform, search = query)
            }
        }

        public fun selectVirtualPerson(personId: String) {
            virtualCreatorFlow.update { it.copy(selectedPersonId = personId) }
        }

        public fun updateVirtualGroupName(name: String) {
            virtualCreatorFlow.update { it.copy(customGroupName = name) }
        }

        public fun createVirtualTab() {
            val profileId: ProfileId = state.value.profileId ?: return
            val creator: VirtualTabCreatorUi = virtualCreatorFlow.value
            val person = creator.persons.firstOrNull { it.personId == creator.selectedPersonId } ?: return
            val tabId: String = "virtual-${UUID.randomUUID().toString().take(8)}"
            val groupName: String = creator.customGroupName.trim().ifBlank { "${person.displayName} 的模拟群" }
            val virtualTab =
                AppChatVirtualTab(
                    id = tabId,
                    label = groupName,
                    platform = person.platform,
                    personId = person.personId,
                    userId = person.userId,
                    userName = person.displayName,
                    groupId = "vg_$tabId",
                    groupName = groupName,
                    createdAtEpochMillis = clock.now().toEpochMilli(),
                )
            viewModelScope.launch(dispatchers.io) {
                virtualCreatorFlow.update { it.copy(creating = true, errorMessage = null) }
                chatConfigStore.upsertVirtualTab(profileId, virtualTab)
                val openResult = chatCollector.openTab(tabId = tabId, virtualTab = virtualTab, restore = false)
                virtualCreatorFlow.update { it.copy(creating = false, visible = false) }
                activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(tabId)
                subPageFlow.value = ChatSubPage.Conversation
                syncVisibleTab()
                if (openResult is ApiResult.Failure) {
                    showError(openResult.error)
                }
            }
        }

        public fun deleteVirtualTab(tabId: String) {
            val profileId: ProfileId = state.value.profileId ?: return
            viewModelScope.launch(dispatchers.io) {
                chatCollector.closeTab(tabId)
                chatConfigStore.deleteVirtualTab(profileId, tabId)
                chatMessageStore.clearTab(profileId, tabId)
                if ((activeSelectionFlow.value as? ChatActiveSelection.InteractiveTab)?.tabId == tabId) {
                    activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(ChatConstants.DEFAULT_TAB_ID)
                }
                showInfo("已移除虚拟身份会话")
            }
        }

        public fun openStreamSettings(sessionId: String) {
            if (sessionId.isBlank()) return
            subPageFlow.value = ChatSubPage.StreamSettings
            observeAuxPanelFlow.value = ChatObserveAuxPanel.None
            stopActiveContextPolling()
            streamSettingsFlow.value = ChatStreamSettingsUi(sessionId = sessionId, loading = true)
            viewModelScope.launch(dispatchers.io) {
                val defaultsRes = chatRepository.loadAdapterPolicyDefaults()
                val detailRes = chatRepository.loadStreamDetail(sessionId)
                streamSettingsFlow.update { current ->
                    val groupDef: String =
                        if (defaultsRes is ApiResult.Success) {
                            defaultsRes.value.groupAction.name
                                .lowercase()
                        } else {
                            current.defaultGroupAction
                        }
                    val privateDef: String =
                        if (defaultsRes is ApiResult.Success) {
                            defaultsRes.value.privateAction.name
                                .lowercase()
                        } else {
                            current.defaultPrivateAction
                        }
                    when (detailRes) {
                        is ApiResult.Success -> {
                            current.copy(
                                loading = false,
                                detail = detailRes.value,
                                defaultGroupAction = groupDef,
                                defaultPrivateAction = privateDef,
                                errorMessage = null,
                            )
                        }

                        is ApiResult.Failure -> {
                            current.copy(
                                loading = false,
                                defaultGroupAction = groupDef,
                                defaultPrivateAction = privateDef,
                                errorMessage = errorSummary(detailRes.error),
                            )
                        }
                    }
                }
            }
        }

        public fun updateStreamAdapterPolicy(
            adapterId: String,
            action: ChatAdapterOverrideAction,
        ) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("适配器放行规则已保存") {
                chatRepository.updateSessionAdapterPolicy(sessionId, adapterId, action)
            }
        }

        public fun updateStreamLearning(
            kind: String,
            use: Boolean,
            learn: Boolean,
        ) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("学习配置已保存") {
                chatRepository.updateLearningRule(sessionId, kind, use, learn)
            }
        }

        public fun updatePrivateReplyPause(paused: Boolean?) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("私聊回复控制已保存") {
                chatRepository.updatePrivateReplyPause(sessionId, paused)
            }
        }

        public fun saveTalkFrequencyRule(
            previousTime: String?,
            time: String,
            value: Double,
        ) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("发言频率规则已保存") {
                chatRepository.saveTalkFrequency(sessionId, previousTime, time, value)
            }
        }

        public fun deleteTalkFrequencyRule(time: String?) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("发言频率规则已删除") {
                chatRepository.deleteTalkFrequency(sessionId, time)
            }
        }

        public fun saveStreamPrompt(
            globalIndex: Int?,
            prompt: String,
        ) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank() || prompt.isBlank()) return
            mutateStreamDetail("专属 Prompt 已保存") {
                chatRepository.saveStreamPrompt(sessionId, globalIndex, prompt.trim())
            }
        }

        public fun deleteStreamPrompt(globalIndex: Int) {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            mutateStreamDetail("专属 Prompt 已删除") {
                chatRepository.deleteStreamPrompt(sessionId, globalIndex)
            }
        }

        public fun deleteCurrentStream() {
            val sessionId: String = streamSettingsFlow.value.sessionId
            if (sessionId.isBlank()) return
            viewModelScope.launch(dispatchers.io) {
                streamSettingsFlow.update { it.copy(mutating = true) }
                when (val res = chatRepository.deleteStream(sessionId)) {
                    is ApiResult.Success -> {
                        observedStreamsGeneration.incrementAndGet()
                        observedStreamsRefreshJob?.cancel()
                        observedStreamsRefreshJob = null
                        loadingObservedFlow.value = false
                        observedStreamsFlow.update { list -> list.filterNot { it.sessionId == sessionId } }
                        streamSettingsFlow.update { it.copy(mutating = false, deleteSummary = res.value) }
                    }

                    is ApiResult.Failure -> {
                        streamSettingsFlow.update { it.copy(mutating = false) }
                        showError(res.error)
                    }
                }
            }
        }

        public fun dismissDeleteSummaryAndExit() {
            streamSettingsFlow.value = ChatStreamSettingsUi()
            activeSelectionFlow.value = ChatActiveSelection.InteractiveTab(ChatConstants.DEFAULT_TAB_ID)
            subPageFlow.value = ChatSubPage.SessionList
        }

        public fun dismissFeedback() {
            feedbackFlow.value = null
        }

        public fun showFeedback(
            message: String,
            isError: Boolean = false,
        ) {
            feedbackFlow.value = ChatFeedbackUi(message = message, isError = isError)
        }

        override fun onCleared() {
            observedStreamsRefreshJob?.cancel()
            observedStreamsRefreshJob = null
            stopActiveContextPolling()
        }

        private fun ensureObserveHistoryLoaded(sessionId: String) {
            if (sessionId.isBlank()) return
            if (loadedObserveHistorySessions.add(sessionId)) {
                loadObserveHistory(sessionId = sessionId, loadOlder = false)
            }
        }

        private fun resolveActiveObserveSessionId(): String? =
            when (val sel = activeSelectionFlow.value) {
                is ChatActiveSelection.ObservedStream -> sel.sessionId
                is ChatActiveSelection.InteractiveTab -> state.value.observe.observeSessionId
            }

        private fun startActiveContextPolling(sessionId: String) {
            activeContextPollJob?.cancel()
            activeContextPollJob =
                viewModelScope.launch(dispatchers.io) {
                    while (isActive) {
                        activeContextCarrierFlow.update { it.copy(loading = it.snapshot == null, error = null) }
                        when (val res = chatRepository.loadActiveContext(sessionId)) {
                            is ApiResult.Success -> {
                                activeContextCarrierFlow.value =
                                    ActiveContextCarrier(loading = false, snapshot = res.value, error = null)
                            }

                            is ApiResult.Failure -> {
                                activeContextCarrierFlow.update {
                                    it.copy(loading = false, error = errorSummary(res.error))
                                }
                            }
                        }
                        delay(ChatConstants.ACTIVE_CONTEXT_POLL_MILLIS)
                    }
                }
        }

        private fun stopActiveContextPolling() {
            activeContextPollJob?.cancel()
            activeContextPollJob = null
        }

        private fun mutateStreamDetail(
            successMessage: String,
            block: suspend () -> ApiResult<io.github.chinokou.maipanel.feature.apps.chat.domain.ChatStreamDetail>,
        ) {
            viewModelScope.launch(dispatchers.io) {
                streamSettingsFlow.update { it.copy(mutating = true) }
                when (val res = block()) {
                    is ApiResult.Success -> {
                        streamSettingsFlow.update { it.copy(mutating = false, detail = res.value, errorMessage = null) }
                        showInfo(successMessage)
                        refreshObservedStreams()
                    }

                    is ApiResult.Failure -> {
                        streamSettingsFlow.update { it.copy(mutating = false) }
                        showError(res.error)
                    }
                }
            }
        }

        private fun loadVirtualPersons(
            platform: String,
            search: String,
        ) {
            viewModelScope.launch(dispatchers.io) {
                virtualCreatorFlow.update { it.copy(loadingPersons = true, errorMessage = null) }
                when (val res = chatRepository.loadPersons(platform = platform, search = search)) {
                    is ApiResult.Success -> {
                        virtualCreatorFlow.update { current ->
                            current.copy(
                                loadingPersons = false,
                                persons = res.value,
                                selectedPersonId =
                                    if (res.value.any { it.personId == current.selectedPersonId }) {
                                        current.selectedPersonId
                                    } else {
                                        res.value
                                            .firstOrNull()
                                            ?.personId
                                            .orEmpty()
                                    },
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        virtualCreatorFlow.update {
                            it.copy(loadingPersons = false, errorMessage = errorSummary(res.error))
                        }
                    }
                }
            }
        }

        private suspend fun bootstrapProfileMetadata() {
            val info = chatRepository.loadInfo()
            if (info is ApiResult.Success && info.value.botName.isNotBlank()) {
                botInfoNameFlow.value = info.value.botName
            }
            filesEnabledFlow.value = chatRepository.isFilesFeatureEnabled()
            refreshObservedStreamsNow()
        }

        private fun buildUiState(
            profileData: ProfileChatData,
            channel: ChannelSnapshot,
            nav: NavigationSnapshot,
            composer: ComposerSnapshot,
            observeControls: ObserveControlsSnapshot,
            overlay: OverlaySnapshot,
        ): ChatUiState {
            val profile: BackendProfile? = profileData.profile
            val observeSnap: ChatObserveLiveSnapshot = profileData.observeSnapshot
            val defaultRuntime: ChatTabRuntimeState? = channel.tabRuntimes[ChatConstants.DEFAULT_TAB_ID]
            val resolvedBotName: String =
                defaultRuntime?.botName?.takeIf(String::isNotBlank) ?: composer.botInfoName.ifBlank { "麦麦" }
            val resolvedOwnerUserId: String = defaultRuntime?.userId?.takeIf(String::isNotBlank) ?: "webui_owner"
            val resolvedOwnerName: String =
                channel.config.userName.ifBlank { defaultRuntime?.userName.orEmpty().ifBlank { "我" } }
            val avatarsEnabled: Boolean = channel.config.avatarFetchEnabled

            val botAvatarSource: MediaSource? =
                if (avatarsEnabled && !defaultRuntime?.botQq.isNullOrBlank()) {
                    avatarSessionPath(platform = "qq", userId = defaultRuntime.botQq)
                } else {
                    null
                }
            val ownerAvatarSource: MediaSource? =
                if (avatarsEnabled) {
                    avatarSessionPath(
                        platform = "webui",
                        userId = resolvedOwnerUserId,
                        version = channel.config.userAvatarVersion,
                    )
                } else {
                    null
                }

            val messagesByTab: Map<String, List<AppChatMessageEntry>> =
                profileData.messages
                    .filterNot { entry ->
                        entry.role.equals(AppChatMessageRoles.SYSTEM, ignoreCase = true) &&
                            ChatCollector.isConnectionWelcomeNotice(entry.content)
                    }.groupBy { it.tabId }
            val queryLower: String = nav.searchQuery.trim().lowercase()

            val builtInLast: AppChatMessageEntry? =
                messagesByTab[ChatConstants.DEFAULT_TAB_ID]?.lastOrNull { entry ->
                    entry.role.equals(AppChatMessageRoles.USER, ignoreCase = true) ||
                        entry.role.equals(AppChatMessageRoles.BOT, ignoreCase = true)
                }
            val defaultMatchedObserveId: String? =
                ChatObserveSessionMatcher.findMatchingSessionId(
                    serverSessionId = defaultRuntime?.serverSessionId,
                    groupId = defaultRuntime?.groupId,
                    userId = defaultRuntime?.userId ?: resolvedOwnerUserId,
                    platform = defaultRuntime?.platform ?: "internal",
                    sessions = observeSnap.sessions,
                    stageStatuses = observeSnap.stageStatuses,
                )
            val defaultStage: ChatObserveStageStatus? = defaultMatchedObserveId?.let { observeSnap.stageStatuses[it] }
            val builtInSummary =
                ChatTabSummaryUi(
                    tabId = ChatConstants.DEFAULT_TAB_ID,
                    title = resolvedBotName,
                    subtitle = "内置聊天室",
                    isVirtual = false,
                    platform = defaultRuntime?.platform ?: "internal",
                    serverSessionId = defaultRuntime?.serverSessionId.orEmpty(),
                    matchedObserveSessionId = defaultMatchedObserveId,
                    avatarSource = botAvatarSource,
                    lastMessagePreview = builtInLast?.content.orEmpty().ifBlank { "点击开始与麦麦聊天" },
                    lastTimeLabel = builtInLast?.let { formatTime(it.eventTimeEpochMillis) }.orEmpty(),
                    liveStageLabel = formatStageLabel(defaultStage),
                    isTyping = defaultRuntime?.isTyping == true,
                )

            val virtualSummaries: List<ChatTabSummaryUi> =
                profileData.virtualTabs.map { tab ->
                    val rt: ChatTabRuntimeState? = channel.tabRuntimes[tab.id]
                    val last: AppChatMessageEntry? =
                        messagesByTab[tab.id]?.lastOrNull { entry ->
                            entry.role.equals(AppChatMessageRoles.USER, ignoreCase = true) ||
                                entry.role.equals(AppChatMessageRoles.BOT, ignoreCase = true)
                        }
                    val matchedId: String? =
                        ChatObserveSessionMatcher.findMatchingSessionId(
                            serverSessionId = rt?.serverSessionId,
                            groupId = tab.groupId ?: rt?.groupId,
                            userId = tab.userId,
                            platform = tab.platform,
                            sessions = observeSnap.sessions,
                            stageStatuses = observeSnap.stageStatuses,
                        )
                    val stage: ChatObserveStageStatus? = matchedId?.let { observeSnap.stageStatuses[it] }
                    ChatTabSummaryUi(
                        tabId = tab.id,
                        title = tab.groupName.ifBlank { tab.label },
                        subtitle = "${tab.platform} · ${tab.userName}",
                        isVirtual = true,
                        platform = tab.platform,
                        serverSessionId = rt?.serverSessionId.orEmpty(),
                        matchedObserveSessionId = matchedId,
                        avatarSource =
                            if (avatarsEnabled) {
                                avatarSessionPath(platform = tab.platform, userId = tab.userId)
                            } else {
                                null
                            },
                        lastMessagePreview = last?.content.orEmpty().ifBlank { "模拟群聊已就绪" },
                        lastTimeLabel = last?.let { formatTime(it.eventTimeEpochMillis) }.orEmpty(),
                        liveStageLabel = formatStageLabel(stage),
                        isTyping = rt?.isTyping == true,
                        virtualTab = tab,
                    )
                }

            val interactiveMatchedSessionIds: Set<String> =
                (listOf(builtInSummary) + virtualSummaries)
                    .mapNotNull { it.matchedObserveSessionId?.takeIf(String::isNotBlank) }
                    .toSet()

            val allInteractiveTabs: List<ChatTabSummaryUi> =
                (listOf(builtInSummary) + virtualSummaries).filter { tab ->
                    queryLower.isEmpty() ||
                        tab.title.lowercase().contains(queryLower) ||
                        tab.subtitle.lowercase().contains(queryLower)
                }

            // 合并 HTTP 外部聊天流与实时观察发现的外部会话
            val httpStreamIds: Set<String> = nav.observedStreams.map { it.sessionId }.toSet()
            val extraLiveStreams: List<ObservedChatStream> =
                observeSnap.sessions.values
                    .filter { s -> s.sessionId !in httpStreamIds && s.sessionId !in interactiveMatchedSessionIds }
                    .map { s ->
                        ObservedChatStream(
                            sessionId = s.sessionId,
                            displayName = s.sessionName,
                            isGroupChat = s.isGroupChat,
                            platform = s.platform,
                            targetId = s.groupId ?: s.userId ?: s.sessionId,
                            userId = s.userId,
                            groupId = s.groupId,
                            messageCount = s.eventCount,
                            expressionCount = 0,
                            jargonCount = 0,
                            lastActiveEpochMillis = s.lastActivityMillis.takeIf { it > 0L },
                            adapterAllowed = null,
                            adapterReason = "",
                        )
                    }

            val observedSummaries: List<ObservedStreamSummaryUi> =
                (nav.observedStreams + extraLiveStreams)
                    .map { stream ->
                        val stage: ChatObserveStageStatus? = observeSnap.stageStatuses[stream.sessionId]
                        val liveMsg: ChatObserveLatestPreview? = observeSnap.latestMessagesBySession[stream.sessionId]
                        val avatar: MediaSource? =
                            if (!avatarsEnabled) {
                                null
                            } else if (stream.isGroupChat) {
                                avatarSessionPath(platform = stream.platform, groupId = stream.groupId ?: stream.targetId)
                            } else {
                                avatarSessionPath(platform = stream.platform, userId = stream.userId ?: stream.targetId)
                            }
                        val lastTs: Long? = liveMsg?.timestampEpochMillis?.takeIf { it > 0L } ?: stream.lastActiveEpochMillis
                        val runtimeBadge = resolveRuntimeStageBadge(stage, clock.now().toEpochMilli())
                        ObservedStreamSummaryUi(
                            stream = stream,
                            avatarSource = avatar,
                            lastTimeLabel = lastTs?.let(::formatTime).orEmpty(),
                            liveStageLabel = formatStageLabel(stage),
                            liveStageActive = isObserveStageRunning(stage),
                            livePreview =
                                liveMsg?.let { msg ->
                                    val prefix: String = if (msg.speakerName.isNotBlank()) "${msg.speakerName}: " else ""
                                    "$prefix${msg.content}"
                                },
                            runtimeStageLabel = runtimeBadge?.first,
                            runtimeStageTone = runtimeBadge?.second ?: ObservedStageBadgeTone.Idle,
                        )
                    }.filter { item ->
                        queryLower.isEmpty() ||
                            item.stream.displayName
                                .lowercase()
                                .contains(queryLower) ||
                            item.stream.platform
                                .lowercase()
                                .contains(queryLower) ||
                            item.stream.targetId
                                .lowercase()
                                .contains(queryLower)
                    }

            val activeInteractiveTab: ChatTabSummaryUi? =
                when (val sel = nav.selection) {
                    is ChatActiveSelection.InteractiveTab -> {
                        (listOf(builtInSummary) + virtualSummaries).firstOrNull { it.tabId == sel.tabId } ?: builtInSummary
                    }

                    is ChatActiveSelection.ObservedStream -> {
                        null
                    }
                }

            val activeMessages: List<ChatMessageItemUi> =
                if (activeInteractiveTab != null) {
                    messagesByTab[activeInteractiveTab.tabId].orEmpty().mapIndexed { index, entry ->
                        val isBot: Boolean = entry.role.equals(AppChatMessageRoles.BOT, ignoreCase = true)
                        val isUser: Boolean = entry.role.equals(AppChatMessageRoles.USER, ignoreCase = true)
                        val isSystem: Boolean = entry.role.equals(AppChatMessageRoles.SYSTEM, ignoreCase = true)
                        val isError: Boolean = entry.role.equals(AppChatMessageRoles.ERROR, ignoreCase = true)
                        ChatMessageItemUi(
                            stableKey = "${entry.tabId}:${entry.effectiveDedupKey()}:$index",
                            serverMessageId = entry.serverMessageId,
                            role = entry.role,
                            isOutgoing = isUser,
                            isSystem = isSystem,
                            isError = isError,
                            senderName = entry.senderName.ifBlank { if (isBot) resolvedBotName else resolvedOwnerName },
                            content = entry.content,
                            segments = entry.parsedSegments(),
                            timeLabel = formatTime(entry.eventTimeEpochMillis),
                            timestampMillis = entry.eventTimeEpochMillis,
                            avatarSource =
                                if (isBot) {
                                    botAvatarSource
                                } else if (isUser) {
                                    ownerAvatarSource
                                } else {
                                    null
                                },
                        )
                    }
                } else {
                    emptyList()
                }

            val activeObserved: ObservedStreamSummaryUi? =
                when (val sel = nav.selection) {
                    is ChatActiveSelection.ObservedStream -> observedSummaries.firstOrNull { it.stream.sessionId == sel.sessionId }
                    is ChatActiveSelection.InteractiveTab -> null
                }

            val activeObserveSessionId: String? =
                when (val sel = nav.selection) {
                    is ChatActiveSelection.ObservedStream -> sel.sessionId
                    is ChatActiveSelection.InteractiveTab -> activeInteractiveTab?.matchedObserveSessionId
                }

            val rawObserveTimeline: List<ChatObserveTimelineItem> =
                activeObserveSessionId?.let { observeSnap.timelinesBySession[it] }.orEmpty()
            val filteredObserveTimeline: List<ChatObserveTimelineItem> =
                if (channel.config.hiddenObserveBadges.isEmpty()) {
                    rawObserveTimeline
                } else {
                    rawObserveTimeline.filterNot { it.badge in channel.config.hiddenObserveBadges }
                }
            val observeSubagents: List<ChatSubagentTaskInfo> =
                activeObserveSessionId?.let { observeSnap.subagentTasksBySession[it] }.orEmpty()
            val observeStage: ChatObserveStageStatus? =
                activeObserveSessionId?.let { observeSnap.stageStatuses[it] }
            val observeInfo: ChatObserveSessionInfo? =
                activeObserveSessionId?.let { observeSnap.sessions[it] }

            val activeRoomEntries: List<ChatRoomTimelineEntry> =
                if (activeInteractiveTab != null) {
                    mergeInteractiveRoomTimeline(
                        messages = activeMessages,
                        observeItems = filteredObserveTimeline,
                    )
                } else {
                    emptyList()
                }

            val observePanelState =
                ChatObservePanelState(
                    observeSessionId = activeObserveSessionId,
                    sessionInfo = observeInfo,
                    activeStage = observeStage,
                    timeline = filteredObserveTimeline,
                    stats = ChatObserveCollector.computeSessionStats(rawObserveTimeline),
                    subagents = observeSubagents,
                    runningSubagentCount = observeSubagents.count { it.status == "running" },
                    selectedSubagentKey = observeControls.selectedSubagentKey,
                    activeAuxPanel = observeControls.auxPanel,
                    activeContext = observeControls.activeContext.snapshot,
                    activeContextLoading = observeControls.activeContext.loading,
                    activeContextError = observeControls.activeContext.error,
                    highlightedObserveMessageId = observeControls.highlightedObserveMessageId,
                    showObserveGapBanner = false,
                    observeReceivingActive = channel.observeReceivingActive,
                )

            val connStatus: ChatConnectionUiStatus = mapConnectionStatus(channel.connectionState)
            val activeTitle: String =
                activeInteractiveTab?.title ?: activeObserved?.stream?.displayName ?: observeInfo?.sessionName ?: resolvedBotName
            val activeSubtitle: String =
                when {
                    activeInteractiveTab != null -> {
                        activeInteractiveTab.liveStageLabel
                            ?: if (activeInteractiveTab.isTyping) {
                                "正在回复…"
                            } else if (connStatus == ChatConnectionUiStatus.Connected && channel.receivingActive) {
                                "在线"
                            } else {
                                "等待连接"
                            }
                    }

                    activeObserved != null -> {
                        activeObserved.liveStageLabel
                            ?: "${activeObserved.stream.platform} · ${if (activeObserved.stream.isGroupChat) "群聊" else "私聊"}"
                    }

                    else -> {
                        formatStageLabel(observeStage).orEmpty()
                    }
                }

            return ChatUiState(
                hasActiveProfile = profile != null,
                profileId = profile?.id,
                profileDisplayName = profile?.displayName.orEmpty(),
                botName = resolvedBotName,
                ownerUserId = resolvedOwnerUserId,
                ownerUserName = resolvedOwnerName,
                ownerAvatarSource = ownerAvatarSource,
                botAvatarSource = botAvatarSource,
                config = channel.config,
                connectionStatus = connStatus,
                receivingActive = channel.receivingActive,
                showBackgroundGapBanner = false,
                filesFeatureEnabled = composer.filesEnabled,
                subPage = nav.subPage,
                activeSelection = nav.selection,
                sidebarSearchQuery = nav.searchQuery,
                interactiveTabs = allInteractiveTabs,
                observedStreams = observedSummaries,
                loadingObservedStreams = nav.loadingObserved,
                activeMessages = activeMessages,
                activeRoomEntries = activeRoomEntries,
                activeTabTitle = activeTitle,
                activeTabSubtitle = activeSubtitle,
                activeTabServerSessionId = activeInteractiveTab?.serverSessionId.orEmpty(),
                activeTabIsTyping = activeInteractiveTab?.isTyping == true,
                highlightedMessageId = composer.highlightedMessageId,
                composerText = composer.text,
                pendingImages = composer.images,
                pendingFiles = composer.files,
                sending = composer.sending,
                pullingHistory = composer.pullingHistory,
                observe = observePanelState,
                feedback = overlay.feedback,
                filePreviewDialog = overlay.filePreview,
                lightboxTarget = overlay.lightbox,
                userEmojiSheet = overlay.userEmojiSheet,
                virtualCreator = overlay.virtualCreator,
                ownerIdentitySheet = overlay.ownerSheet,
                streamSettings = overlay.streamSettings,
            )
        }

        private fun effectiveEmojiUserId(): String {
            val raw: String = state.value.ownerUserId
            return if (raw.startsWith("webui_")) raw else "webui_owner"
        }

        private fun avatarSessionPath(
            platform: String,
            userId: String? = null,
            groupId: String? = null,
            version: Long = 0L,
        ): MediaSource.SessionPath? {
            val query: List<Pair<String, String>> =
                ImageEndpoints.Avatar.queryParameters(
                    platform = platform,
                    userId = userId,
                    groupId = groupId,
                    version = version,
                ) ?: return null
            return MediaSource.SessionPath(path = ImageEndpoints.Avatar.pathTemplate, query = query)
        }

        private fun formatTime(epochMillis: Long): String {
            if (epochMillis <= 0L) return ""
            return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeFormatter)
        }

        private fun formatStageLabel(stage: ChatObserveStageStatus?): String? {
            if (!isObserveStageRunning(stage) || stage == null) return null
            val display: ObserveStageDisplayUi =
                resolveObserveStageDisplay(
                    stage = stage,
                    connectionStatus = ChatConnectionUiStatus.Connected,
                    receivingActive = true,
                    nowMillis = clock.now().toEpochMilli(),
                )
            return display.shortLabel.takeIf { it.isNotBlank() && !display.isIdle }
        }

        private fun mapConnectionStatus(state: RealtimeConnectionState): ChatConnectionUiStatus =
            when {
                state.suspended -> ChatConnectionUiStatus.Suspended
                state.status == RealtimeConnectionStatus.Connected -> ChatConnectionUiStatus.Connected
                state.status == RealtimeConnectionStatus.Connecting -> ChatConnectionUiStatus.Connecting
                state.status == RealtimeConnectionStatus.Reconnecting -> ChatConnectionUiStatus.Reconnecting
                else -> ChatConnectionUiStatus.Disconnected
            }

        private fun showInfo(message: String) {
            feedbackFlow.value = ChatFeedbackUi(message = message, isError = false)
        }

        private fun showError(error: ApiError) {
            feedbackFlow.value = ChatFeedbackUi(message = errorSummary(error), isError = true)
        }

        private fun errorSummary(error: ApiError): String =
            when (error) {
                is ApiError.Business -> error.message?.takeIf(String::isNotBlank) ?: "服务端拒绝了此次请求"
                is ApiError.Http -> error.message?.takeIf(String::isNotBlank) ?: "请求失败（HTTP ${error.status}）"
                is ApiError.Network -> "网络连接失败，请检查实例状态"
                is ApiError.RateLimited -> "请求过于频繁，请稍后再试"
                is ApiError.Unauthorized -> "登录会话已失效"
                is ApiError.Validation -> error.fieldErrors.firstOrNull()?.message ?: "提交的参数不合法"
                is ApiError.Contract -> "响应数据格式异常（${error.request.pathTemplate}）"
            }

        private data class ProfileChatData(
            val profile: BackendProfile? = null,
            val messages: List<AppChatMessageEntry> = emptyList(),
            val virtualTabs: List<AppChatVirtualTab> = emptyList(),
            val observeSnapshot: ChatObserveLiveSnapshot = ChatObserveLiveSnapshot(),
        )

        private data class ChannelSnapshot(
            val config: AppChatConfig,
            val connectionState: RealtimeConnectionState,
            val receivingActive: Boolean,
            val tabRuntimes: Map<String, ChatTabRuntimeState>,
            val backgroundGap: Boolean,
            val observeBackgroundGap: Boolean,
            val observeReceivingActive: Boolean,
        )

        private data class NavigationSnapshot(
            val subPage: ChatSubPage,
            val selection: ChatActiveSelection,
            val searchQuery: String,
            val observedStreams: List<ObservedChatStream>,
            val loadingObserved: Boolean,
        )

        private data class ActiveContextCarrier(
            val loading: Boolean = false,
            val snapshot: ChatActiveContextSnapshot? = null,
            val error: String? = null,
        )

        private data class ObserveControlsSnapshot(
            val auxPanel: ChatObserveAuxPanel,
            val selectedSubagentKey: String?,
            val activeContext: ActiveContextCarrier,
            val highlightedObserveMessageId: String?,
        )

        private data class MiscComposerFlags(
            val pullingHistory: Boolean,
            val filesEnabled: Boolean,
            val botInfoName: String,
            val highlightedMessageId: String?,
        )

        private data class ComposerSnapshot(
            val text: String,
            val images: List<PendingChatImage>,
            val files: List<PendingChatFile>,
            val sending: Boolean,
            val pullingHistory: Boolean,
            val filesEnabled: Boolean,
            val botInfoName: String,
            val highlightedMessageId: String?,
        )

        private data class OverlaySnapshot(
            val feedback: ChatFeedbackUi?,
            val filePreview: ChatFilePreviewDialogUi?,
            val lightbox: ChatLightboxTargetUi?,
            val userEmojiSheet: UserEmojiSheetUi,
            val virtualCreator: VirtualTabCreatorUi,
            val ownerSheet: OwnerIdentitySheetUi,
            val streamSettings: ChatStreamSettingsUi,
        )

        public companion object {
            /**
             * 将互动聊天室气泡与实时观察的非消息反应项按时间交错合并：
             * - 跳过观察流中的 `Message`，防止与聊天室消息气泡重复；
             * - 时间戳相同处按「用户消息 → 实时反应轨迹 → 麦麦回复」稳定排布。
             */
            public fun mergeInteractiveRoomTimeline(
                messages: List<ChatMessageItemUi>,
                observeItems: List<ChatObserveTimelineItem>,
            ): List<ChatRoomTimelineEntry> {
                val reactionItems: List<ChatObserveTimelineItem> =
                    observeItems.filterNot { it is ChatObserveTimelineItem.Message }
                if (reactionItems.isEmpty()) {
                    return messages.map { ChatRoomTimelineEntry.Message(it) }
                }
                val indexed: MutableList<SortableRoomEntry> = ArrayList(messages.size + reactionItems.size)
                messages.forEachIndexed { idx, msg ->
                    val tieRank: Int = if (msg.isOutgoing) 0 else 2
                    indexed +=
                        SortableRoomEntry(
                            timestampMillis = msg.timestampMillis,
                            tieRank = tieRank,
                            order = idx,
                            entry = ChatRoomTimelineEntry.Message(msg),
                        )
                }
                reactionItems.forEachIndexed { idx, item ->
                    val ts: Long =
                        when (item) {
                            is ChatObserveTimelineItem.PlannerCycle -> item.startedAtMillis ?: item.timestampMillis
                            else -> item.timestampMillis
                        }
                    indexed +=
                        SortableRoomEntry(
                            timestampMillis = ts,
                            tieRank = 1,
                            order = messages.size + idx,
                            entry = ChatRoomTimelineEntry.Reaction(item),
                        )
                }
                return indexed
                    .sortedWith(
                        compareBy<SortableRoomEntry> { it.timestampMillis }
                            .thenBy { it.tieRank }
                            .thenBy { it.order },
                    ).map { it.entry }
            }

            private data class SortableRoomEntry(
                val timestampMillis: Long,
                val tieRank: Int,
                val order: Int,
                val entry: ChatRoomTimelineEntry,
            )
        }
    }
