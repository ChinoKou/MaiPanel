package io.github.chinokou.maipanel.feature.apps.logs.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionState
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig
import io.github.chinokou.maipanel.feature.apps.logs.data.LogWrapMode
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConfig
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConstants
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults
import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsFilterCriteria
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsFilterEngine
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsModuleAliases
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsRepository
import io.github.chinokou.maipanel.feature.apps.logs.domain.ScreenClearAnchor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

/**
 * 实时日志页面的视图模型（docs/ARCHITECTURE.md §11.1）。
 *
 * 进入页面期间向采集器登记订阅活跃需求，并将持久化历史、过滤策略、屏幕级清屏游标与被动跟随状态
 * 合成不可变 [LogsUiState]。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
public class LogsViewModel
    @Inject
    constructor(
        private val repository: LogsRepository,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val zoneId: ZoneId = ZoneId.systemDefault()
        private val searchQueryFlow: MutableStateFlow<String> = MutableStateFlow("")
        private val sessionCustomTimeRangeFlow: MutableStateFlow<TimeRangeFilter.Custom?> = MutableStateFlow(null)
        private val screenAnchorFlow: MutableStateFlow<Pair<ProfileId, ScreenClearAnchor>?> = MutableStateFlow(null)
        private val autoScrollFlow: MutableStateFlow<Boolean> = MutableStateFlow(true)
        private val selectedDetailFlow: MutableStateFlow<SelectedEntryRef?> = MutableStateFlow(null)
        private val pullingReplayFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val feedbackFlow: MutableStateFlow<LogsFeedbackUi?> = MutableStateFlow(null)
        private val scrollToBottomSignalFlow: MutableStateFlow<Long> = MutableStateFlow(0L)

        private val trackerLock: Any = Any()
        private var lastObservationKey: ObservationKey? = null
        private var lastFilteredCount: Int = 0
        private var accumulatedPendingNewCount: Int = 0
        private var lastArrivalProfileId: ProfileId? = null
        private var lastArrivalSignature: String? = null
        private var lastArrivalCount: Int = 0
        private var latestArrivalTokenValue: Long = 0L
        private val latestSnapshotRef: AtomicReference<ExportAndClearSnapshot?> = AtomicReference(null)

        private val profileEntriesFlow: Flow<Pair<BackendProfile?, List<StoredLogEntry>>> =
            repository.currentProfile.flatMapLatest { profile ->
                if (profile == null) {
                    flowOf(null to emptyList())
                } else {
                    repository.observeEntries(profile.id).combine(flowOf(profile)) { entries, activeProfile ->
                        activeProfile to entries
                    }
                }
            }

        private val settingsSnapshotFlow: Flow<LogsSettingsSnapshot> =
            combine(
                repository.config,
                repository.backgroundReadiness,
                repository.backgroundKeepAlive,
                repository.backgroundSubscriptionEnabled,
            ) { config, readiness, backgroundKeepAlive, subscriptionEnabled ->
                val status: LogsBackgroundReceptionStatus =
                    when {
                        !readiness.isReady -> LogsBackgroundReceptionStatus.PermissionsNeeded
                        !backgroundKeepAlive -> LogsBackgroundReceptionStatus.ChannelDisabled
                        !subscriptionEnabled -> LogsBackgroundReceptionStatus.SubscriptionDisabled
                        else -> LogsBackgroundReceptionStatus.Active
                    }
                LogsSettingsSnapshot(
                    config = config,
                    backgroundReceptionStatus = status,
                )
            }

        private val streamSnapshotFlow: Flow<BackendStreamSnapshot> =
            combine(
                profileEntriesFlow,
                settingsSnapshotFlow,
                repository.connectionState,
                repository.backgroundGapOccurred,
                repository.receivingActive,
            ) { (profile, entries), settings, connectionState, gapOccurred, receivingActive ->
                BackendStreamSnapshot(
                    profile = profile,
                    entries = entries,
                    settings = settings,
                    connectionState = connectionState,
                    backgroundGapOccurred = gapOccurred,
                    receivingActive = receivingActive,
                )
            }

        private val controlsFirstHalfFlow: Flow<FilterControlInputs> =
            combine(
                searchQueryFlow,
                sessionCustomTimeRangeFlow,
                screenAnchorFlow,
                autoScrollFlow,
            ) { searchQuery, sessionCustomTimeRange, screenAnchor, autoScroll ->
                FilterControlInputs(
                    searchQuery = searchQuery,
                    sessionCustomTimeRange = sessionCustomTimeRange,
                    screenAnchor = screenAnchor,
                    autoScroll = autoScroll,
                )
            }

        private val controlsSecondHalfFlow: Flow<ActionControlInputs> =
            combine(
                selectedDetailFlow,
                pullingReplayFlow,
                feedbackFlow,
                scrollToBottomSignalFlow,
            ) { selectedDetail, pullingReplay, feedback, scrollSignal ->
                ActionControlInputs(
                    selectedDetail = selectedDetail,
                    pullingReplay = pullingReplay,
                    feedback = feedback,
                    scrollToBottomSignal = scrollSignal,
                )
            }

        internal val state: StateFlow<LogsUiState> =
            combine(
                streamSnapshotFlow,
                controlsFirstHalfFlow,
                controlsSecondHalfFlow,
            ) { stream, filterControls, actionControls ->
                buildUiState(stream = stream, filterControls = filterControls, actionControls = actionControls)
            }.flowOn(dispatchers.default)
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.Eagerly,
                    initialValue = LogsUiState(),
                )

        internal fun updateSearchQuery(query: String) {
            searchQueryFlow.value = query
        }

        /** 跳转到统一应用存储管理中当前实例下的 `logs` 域详情。 */
        internal fun storageDestination(): LocalStorage? {
            val current = state.value
            val profileId = current.profileId ?: return null
            return LocalStorage(
                profileId = profileId,
                domainId = LogsConstants.STORAGE_DOMAIN_ID,
                query = current.searchQuery,
            )
        }

        internal fun setMinLevel(level: String) {
            viewModelScope.launch { repository.updateMinLevel(level) }
        }

        internal fun setTimeRange(timeRange: TimeRangeFilter) {
            if (timeRange is TimeRangeFilter.Custom) {
                sessionCustomTimeRangeFlow.value = timeRange
            } else {
                sessionCustomTimeRangeFlow.value = null
                viewModelScope.launch { repository.updateTimeRange(timeRange) }
            }
        }

        /** 切换模块展示勾选状态：默认全部勾选，取消勾选即加入隐藏列表（仅作用于展示，不影响拉取与保存）。 */
        internal fun toggleModuleVisible(rawId: String) {
            val trimmed: String = rawId.trim()
            if (trimmed.isEmpty()) {
                return
            }
            val snapshot: ExportAndClearSnapshot = latestSnapshotRef.get() ?: return
            val currentHidden: Set<String> = snapshot.hiddenModules
            val nextHidden: Set<String> =
                if (trimmed in currentHidden) {
                    currentHidden - trimmed
                } else {
                    currentHidden + trimmed
                }
            viewModelScope.launch { repository.updateHiddenModules(nextHidden) }
        }

        /** 详情面板“仅看此模块”：取消勾选当前其余已知模块，仅保留 [rawId] 处于勾选状态。 */
        internal fun selectOnlyModule(rawId: String) {
            val trimmed: String = rawId.trim()
            if (trimmed.isEmpty()) {
                return
            }
            val snapshot: ExportAndClearSnapshot? = latestSnapshotRef.get()
            if (snapshot != null) {
                val otherModules: Set<String> =
                    (snapshot.allKnownModules + snapshot.hiddenModules)
                        .map { item -> item.trim() }
                        .filter { item -> item.isNotEmpty() && item != trimmed }
                        .toSet()
                viewModelScope.launch { repository.updateHiddenModules(otherModules) }
            }
            selectedDetailFlow.value = null
        }

        internal fun hideModuleAndCloseDetail(rawId: String) {
            val trimmed: String = rawId.trim()
            if (trimmed.isEmpty()) {
                return
            }
            val snapshot: ExportAndClearSnapshot? = latestSnapshotRef.get()
            if (snapshot != null) {
                val nextHidden: Set<String> = snapshot.hiddenModules + trimmed
                viewModelScope.launch { repository.updateHiddenModules(nextHidden) }
            }
            selectedDetailFlow.value = null
        }

        internal fun resetAllFilters() {
            searchQueryFlow.value = ""
            sessionCustomTimeRangeFlow.value = null
            viewModelScope.launch {
                repository.updateMinLevel(LogsPreferenceDefaults.DEFAULT_MIN_LEVEL)
                repository.updateHiddenModules(emptySet())
                repository.updateTimeRange(TimeRangeFilter.All)
            }
        }

        internal fun updateFontSizeSp(fontSizeSp: Int) {
            viewModelScope.launch { repository.updateFontSizeSp(fontSizeSp) }
        }

        internal fun updateLineSpacingDp(lineSpacingDp: Int) {
            viewModelScope.launch { repository.updateLineSpacingDp(lineSpacingDp) }
        }

        internal fun updateWrapMode(wrapMode: LogTextWrapMode) {
            viewModelScope.launch { repository.updateWrapMode(wrapMode.toDataMode()) }
        }

        /** 被动更新贴底自动跟随状态：上滑离开底部时关闭跟随，滑回底部时自动开启跟随。 */
        internal fun setAutoScroll(enabled: Boolean) {
            if (enabled) {
                synchronized(trackerLock) {
                    accumulatedPendingNewCount = 0
                }
            }
            autoScrollFlow.value = enabled
        }

        internal fun jumpToBottom() {
            synchronized(trackerLock) {
                accumulatedPendingNewCount = 0
            }
            autoScrollFlow.value = true
            scrollToBottomSignalFlow.value += 1L
        }

        internal fun setReplayCount(count: Int) {
            viewModelScope.launch { repository.updateReplayCount(count) }
        }

        internal fun clearScreenOnly() {
            val snapshot: ExportAndClearSnapshot = latestSnapshotRef.get() ?: return
            val profileId: ProfileId = snapshot.profileId ?: return
            val lastEntry: StoredLogEntry = snapshot.allEntries.lastOrNull() ?: return
            synchronized(trackerLock) {
                accumulatedPendingNewCount = 0
            }
            screenAnchorFlow.value = profileId to ScreenClearAnchor.from(lastEntry)
            selectedDetailFlow.value = null
        }

        internal fun restoreScreenCleared() {
            synchronized(trackerLock) {
                accumulatedPendingNewCount = 0
            }
            screenAnchorFlow.value = null
        }

        internal fun pullLatestReplay() {
            if (pullingReplayFlow.value) {
                return
            }
            viewModelScope.launch {
                pullingReplayFlow.value = true
                try {
                    val added: Int? = repository.pullLatestReplay(LogsPreferenceDefaults.MAX_REPLAY_COUNT)
                    feedbackFlow.value =
                        if (added != null) {
                            LogsFeedbackUi.PullSucceeded(addedCount = added)
                        } else {
                            LogsFeedbackUi.PullFailed
                        }
                } finally {
                    pullingReplayFlow.value = false
                }
            }
        }

        internal fun reconnectRealtime() {
            repository.reconnectRealtime()
        }

        internal fun dismissBackgroundGapForSession() {
            repository.dismissBackgroundGapForSession()
        }

        internal fun dismissBackgroundGapForever() {
            viewModelScope.launch { repository.dismissBackgroundGapForever() }
        }

        internal fun selectRenderItem(item: LogRenderItem) {
            val snapshot: ExportAndClearSnapshot = latestSnapshotRef.get() ?: return
            val matchedIndex: Int = snapshot.renderItems.indexOfFirst { candidate -> candidate.key == item.key }
            val matchedEntry: StoredLogEntry? = snapshot.filteredEntries.getOrNull(matchedIndex)
            if (matchedEntry != null) {
                selectedDetailFlow.value = SelectedEntryRef(key = item.key, entry = matchedEntry)
            }
        }

        internal fun clearSelectedDetail() {
            selectedDetailFlow.value = null
        }

        internal fun dismissFeedback() {
            feedbackFlow.value = null
        }

        private fun buildUiState(
            stream: BackendStreamSnapshot,
            filterControls: FilterControlInputs,
            actionControls: ActionControlInputs,
        ): LogsUiState {
            val profile: BackendProfile? = stream.profile
            val cfg: LogsConfig = stream.settings.config
            val activeAnchor: ScreenClearAnchor? =
                filterControls.screenAnchor
                    ?.takeIf { (anchorProfileId, _) -> anchorProfileId == profile?.id }
                    ?.second

            val cutoffResult =
                LogsFilterEngine.applyScreenCutoff(
                    entries = stream.entries,
                    anchor = activeAnchor,
                )
            val effectiveTimeRange: TimeRangeFilter = filterControls.sessionCustomTimeRange ?: cfg.timeRange
            val criteria =
                LogsFilterCriteria(
                    minLevel = cfg.minLevel,
                    hiddenModules = cfg.hiddenModules,
                    searchQuery = filterControls.searchQuery,
                    timeRange = effectiveTimeRange,
                )
            val filteredEntries: List<StoredLogEntry> =
                LogsFilterEngine.filterEntries(
                    entries = cutoffResult.visibleEntries,
                    criteria = criteria,
                    nowEpochMillis = clock.now().toEpochMilli(),
                    zoneId = zoneId,
                )
            val renderItems: List<LogRenderItem> = LogsFilterEngine.toRenderItems(filteredEntries)
            val moduleOptions: List<LogsModuleUiOption> =
                LogsFilterEngine
                    .collectModuleSummaries(
                        entries = cutoffResult.visibleEntries,
                        hiddenModules = cfg.hiddenModules,
                    ).map { summary ->
                        LogsModuleUiOption(
                            rawId = summary.rawId,
                            displayName = summary.displayName,
                            entryCount = summary.entryCount,
                            visible = summary.visible,
                        )
                    }

            val pendingNewCount: Int =
                computePendingNewCount(
                    profileId = profile?.id,
                    criteria = criteria,
                    anchor = activeAnchor,
                    filteredCount = filteredEntries.size,
                    autoScroll = filterControls.autoScroll,
                )
            val arrivalToken: Long = trackArrivalToken(profileId = profile?.id, entries = stream.entries)

            latestSnapshotRef.set(
                ExportAndClearSnapshot(
                    profileId = profile?.id,
                    allEntries = stream.entries,
                    filteredEntries = filteredEntries,
                    renderItems = renderItems,
                    hiddenModules = cfg.hiddenModules,
                    allKnownModules = moduleOptions.map { option -> option.rawId }.toSet(),
                ),
            )

            return LogsUiState(
                hasActiveProfile = profile != null,
                instanceName = profile?.displayName,
                connectionStatus = stream.connectionState.status.toUiStatus(),
                reconnectAttempt = stream.connectionState.reconnectAttempt,
                receivingActive = stream.receivingActive,
                latestArrivalToken = arrivalToken,
                totalStoredCount = stream.entries.size,
                visibleScreenCount = filteredEntries.size,
                hiddenScreenCount = cutoffResult.hiddenCount,
                renderItems = renderItems,
                searchQuery = filterControls.searchQuery,
                minLevel = cfg.minLevel,
                hiddenModules = cfg.hiddenModules,
                timeRange = effectiveTimeRange,
                moduleOptions = moduleOptions,
                typography =
                    LogViewerTypographyConfig(
                        fontSizeSp = cfg.fontSizeSp,
                        lineSpacingDp = cfg.lineSpacingDp,
                        wrapMode = cfg.wrapMode.toUiMode(),
                    ),
                autoScroll = filterControls.autoScroll,
                pendingNewCount = pendingNewCount,
                scrollToBottomSignal = actionControls.scrollToBottomSignal,
                showBackgroundGapBanner =
                    profile != null &&
                        stream.backgroundGapOccurred &&
                        !cfg.backgroundGapHintDismissed &&
                        stream.settings.backgroundReceptionStatus != LogsBackgroundReceptionStatus.Active,
                backgroundReceptionStatus = stream.settings.backgroundReceptionStatus,
                replayCount = cfg.replayCount,
                profileId = profile?.id?.value,
                pullingReplay = actionControls.pullingReplay,
                selectedDetail = actionControls.selectedDetail?.toUiDetail(),
                feedback = actionControls.feedback,
            )
        }

        private fun trackArrivalToken(
            profileId: ProfileId?,
            entries: List<StoredLogEntry>,
        ): Long =
            synchronized(trackerLock) {
                if (profileId == null) {
                    lastArrivalProfileId = null
                    lastArrivalSignature = null
                    lastArrivalCount = 0
                    return@synchronized latestArrivalTokenValue
                }
                val tail: StoredLogEntry? = entries.lastOrNull()
                val signature: String? =
                    tail?.let { item -> "${entries.size}:${item.id}:${item.timestamp}:${item.recordedAtEpochMillis}" }
                if (lastArrivalProfileId != profileId) {
                    lastArrivalProfileId = profileId
                    lastArrivalSignature = signature
                    lastArrivalCount = entries.size
                } else if (signature != null && signature != lastArrivalSignature) {
                    if (entries.size >= lastArrivalCount) {
                        latestArrivalTokenValue += 1L
                    }
                    lastArrivalSignature = signature
                    lastArrivalCount = entries.size
                } else if (signature == null) {
                    lastArrivalSignature = null
                    lastArrivalCount = 0
                }
                latestArrivalTokenValue
            }

        private fun computePendingNewCount(
            profileId: ProfileId?,
            criteria: LogsFilterCriteria,
            anchor: ScreenClearAnchor?,
            filteredCount: Int,
            autoScroll: Boolean,
        ): Int =
            synchronized(trackerLock) {
                val key = ObservationKey(profileId = profileId, criteria = criteria, anchor = anchor)
                if (key != lastObservationKey) {
                    lastObservationKey = key
                    lastFilteredCount = filteredCount
                    accumulatedPendingNewCount = 0
                } else if (autoScroll || filteredCount == 0) {
                    lastFilteredCount = filteredCount
                    accumulatedPendingNewCount = 0
                } else {
                    val delta: Int = (filteredCount - lastFilteredCount).coerceAtLeast(0)
                    accumulatedPendingNewCount += delta
                    lastFilteredCount = filteredCount
                }
                accumulatedPendingNewCount
            }

        private fun SelectedEntryRef.toUiDetail(): LogsDetailUiModel {
            val displayName: String =
                LogsModuleAliases.resolveDisplayName(
                    module = entry.module,
                    backendDisplayName = entry.moduleDisplayName,
                )
            return LogsDetailUiModel(
                key = key,
                fullTimestamp = entry.timestamp,
                level = LogsFilterEngine.toLogLevelDisplay(entry.level),
                moduleRaw = entry.module.trim(),
                moduleLabel = displayName,
                message = entry.message,
            )
        }

        private fun RealtimeConnectionStatus.toUiStatus(): LogsConnectionUiStatus =
            when (this) {
                RealtimeConnectionStatus.Idle -> LogsConnectionUiStatus.Idle
                RealtimeConnectionStatus.Connecting -> LogsConnectionUiStatus.Connecting
                RealtimeConnectionStatus.Connected -> LogsConnectionUiStatus.Connected
                RealtimeConnectionStatus.Reconnecting -> LogsConnectionUiStatus.Reconnecting
                RealtimeConnectionStatus.Paused -> LogsConnectionUiStatus.Paused
                RealtimeConnectionStatus.Unauthorized -> LogsConnectionUiStatus.Unauthorized
            }

        private fun LogWrapMode.toUiMode(): LogTextWrapMode =
            when (this) {
                LogWrapMode.Wrap -> LogTextWrapMode.Wrap
                LogWrapMode.CompactPreview -> LogTextWrapMode.CompactPreview
                LogWrapMode.SingleLineScroll -> LogTextWrapMode.SingleLineScroll
            }

        private fun LogTextWrapMode.toDataMode(): LogWrapMode =
            when (this) {
                LogTextWrapMode.Wrap -> LogWrapMode.Wrap
                LogTextWrapMode.CompactPreview -> LogWrapMode.CompactPreview
                LogTextWrapMode.SingleLineScroll -> LogWrapMode.SingleLineScroll
            }

        private data class LogsSettingsSnapshot(
            val config: LogsConfig,
            val backgroundReceptionStatus: LogsBackgroundReceptionStatus,
        )

        private data class BackendStreamSnapshot(
            val profile: BackendProfile?,
            val entries: List<StoredLogEntry>,
            val settings: LogsSettingsSnapshot,
            val connectionState: RealtimeConnectionState,
            val backgroundGapOccurred: Boolean,
            val receivingActive: Boolean,
        )

        private data class FilterControlInputs(
            val searchQuery: String,
            val sessionCustomTimeRange: TimeRangeFilter.Custom?,
            val screenAnchor: Pair<ProfileId, ScreenClearAnchor>?,
            val autoScroll: Boolean,
        )

        private data class ActionControlInputs(
            val selectedDetail: SelectedEntryRef?,
            val pullingReplay: Boolean,
            val feedback: LogsFeedbackUi?,
            val scrollToBottomSignal: Long,
        )

        private data class SelectedEntryRef(
            val key: String,
            val entry: StoredLogEntry,
        )

        private data class ObservationKey(
            val profileId: ProfileId?,
            val criteria: LogsFilterCriteria,
            val anchor: ScreenClearAnchor?,
        )

        private data class ExportAndClearSnapshot(
            val profileId: ProfileId?,
            val allEntries: List<StoredLogEntry>,
            val filteredEntries: List<StoredLogEntry>,
            val renderItems: List<LogRenderItem>,
            val hiddenModules: Set<String>,
            val allKnownModules: Set<String>,
        )
    }
