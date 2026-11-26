package io.github.chinokou.maipanel.feature.panel.settings.ui.logs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.common.time.TimeRangeBounds
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.common.time.resolveBounds
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogPage
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogRecord
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfig
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfigStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsLayoutLimits
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * 面板运行日志页面状态管理。
 *
 * 进入页面时按 [pageSize] 从 [PanelLogStore] 读取最近一页记录，同时订阅存储变更流以自动
 * 增量追加新写入的日志，并经 [PanelLogsConfigStore] 恢复与持久化等级筛选和排版偏好。
 */
@HiltViewModel
internal class PanelLogsViewModel
    internal constructor(
        private val logStore: PanelLogStore,
        private val configStore: PanelLogsConfigStore,
        private val clock: Clock = SystemClock,
        private val pageSize: Int = PanelLogStore.DEFAULT_PAGE_SIZE,
    ) : ViewModel() {
        @Inject
        constructor(
            logStore: PanelLogStore,
            configStore: PanelLogsConfigStore,
            clock: Clock,
        ) : this(
            logStore = logStore,
            configStore = configStore,
            clock = clock,
            pageSize = PanelLogStore.DEFAULT_PAGE_SIZE,
        )

        private data class IndexedEntry(
            val key: String,
            val entry: PanelLogEntry,
            val level: PanelLogsLevel,
            val renderItem: LogRenderItem,
            val detail: PanelLogsDetailUiModel,
        )

        private val mutableState: MutableStateFlow<PanelLogsUiState> =
            MutableStateFlow(PanelLogsUiState())
        val state: StateFlow<PanelLogsUiState> = mutableState.asStateFlow()

        private val operationMutex: Mutex = Mutex()
        private var loadedRecords: List<PanelLogRecord> = emptyList()
        private var allIndexedEntries: List<IndexedEntry> = emptyList()
        private var currentFilteredEntries: List<IndexedEntry> = emptyList()

        init {
            viewModelScope.launch {
                configStore.config.collect { config ->
                    val nextLevel: PanelLogsLevel = config.resolvedMinLevel()
                    val nextTypography: LogViewerTypographyConfig = config.resolvedTypography()
                    operationMutex.withLock {
                        val current: PanelLogsUiState = mutableState.value
                        if (current.minLevel != nextLevel || current.typography != nextTypography) {
                            recomputeFilteredState(
                                current.copy(
                                    minLevel = nextLevel,
                                    typography = nextTypography,
                                ),
                            )
                        }
                    }
                }
            }
            viewModelScope.launch {
                loadInitial()
            }
            viewModelScope.launch {
                logStore.revision.drop(1).collect {
                    syncFromLogStoreChange()
                }
            }
        }

        /** 向前拉取更早一页历史面板日志；仅在存在更早记录且当前未在加载时执行。 */
        fun loadOlderEntries() {
            val snapshot: PanelLogsUiState = mutableState.value
            if (snapshot.loading || snapshot.loadingOlder || !snapshot.hasMoreOlder) {
                return
            }
            mutableState.update { current -> current.copy(loadingOlder = true) }
            viewModelScope.launch {
                try {
                    operationMutex.withLock {
                        val current: PanelLogsUiState = mutableState.value
                        if (!current.hasMoreOlder) {
                            return@withLock
                        }
                        val oldestSeq: Long? = loadedRecords.firstOrNull()?.seq
                        if (oldestSeq == null) {
                            reloadWindowLocked(limit = pageSize, scrollToBottomIfFollowing = false)
                            return@withLock
                        }
                        val olderPage: PanelLogPage =
                            logStore.loadPageBefore(
                                beforeSeq = oldestSeq,
                                limit = pageSize,
                            )
                        val prependedRecords: List<PanelLogRecord> =
                            olderPage.records.filter { record -> record.seq < oldestSeq }
                        if (prependedRecords.isEmpty()) {
                            mutableState.update { latest ->
                                latest.copy(
                                    hasMoreOlder = olderPage.hasMoreOlder,
                                    totalStoredCount = olderPage.totalCount,
                                )
                            }
                            return@withLock
                        }
                        val previousVisibleCount: Int = currentFilteredEntries.size
                        loadedRecords = prependedRecords + loadedRecords
                        allIndexedEntries = buildIndexedEntries(loadedRecords)
                        val nextState: PanelLogsUiState = mutableState.value
                        val nextFiltered: List<IndexedEntry> = filterEntries(allIndexedEntries, nextState)
                        currentFilteredEntries = nextFiltered
                        val addedVisibleCount: Int = (nextFiltered.size - previousVisibleCount).coerceAtLeast(0)
                        val nextNotice: OlderEntriesPrependedNotice? =
                            if (addedVisibleCount > 0) {
                                OlderEntriesPrependedNotice(
                                    sequence = (nextState.olderPrependedNotice?.sequence ?: 0L) + 1L,
                                    addedVisibleCount = addedVisibleCount,
                                )
                            } else {
                                nextState.olderPrependedNotice
                            }
                        mutableState.value =
                            nextState.copy(
                                hasMoreOlder = olderPage.hasMoreOlder,
                                totalStoredCount = olderPage.totalCount,
                                loadedCount = loadedRecords.size,
                                renderItems = nextFiltered.map { indexed -> indexed.renderItem },
                                olderPrependedNotice = nextNotice,
                            )
                    }
                } finally {
                    mutableState.update { current -> current.copy(loadingOlder = false) }
                }
            }
        }

        fun setMinLevel(level: PanelLogsLevel) {
            if (mutableState.value.minLevel == level) return
            recomputeFilteredState(mutableState.value.copy(minLevel = level))
            persistConfig { current -> current.copy(minLevel = level.name) }
        }

        fun setSearchQuery(query: String) {
            if (mutableState.value.searchQuery == query) return
            recomputeFilteredState(mutableState.value.copy(searchQuery = query))
        }

        fun setTimeRange(timeRange: TimeRangeFilter) {
            if (mutableState.value.timeRange == timeRange) return
            recomputeFilteredState(mutableState.value.copy(timeRange = timeRange))
        }

        fun resetAllFilters() {
            recomputeFilteredState(
                mutableState.value.copy(
                    minLevel = PanelLogsLevel.Debug,
                    searchQuery = "",
                    timeRange = TimeRangeFilter.All,
                ),
            )
            persistConfig { current -> current.copy(minLevel = PanelLogsLevel.Debug.name) }
        }

        fun updateWrapMode(wrapMode: LogTextWrapMode) {
            mutableState.update { current ->
                current.copy(typography = current.typography.copy(wrapMode = wrapMode))
            }
            persistConfig { current -> current.copy(wrapMode = wrapMode.name) }
        }

        fun updateFontSizeSp(fontSizeSp: Int) {
            val clamped: Int = PanelLogsLayoutLimits.clampFontSizeSp(fontSizeSp)
            mutableState.update { current ->
                current.copy(typography = current.typography.copy(fontSizeSp = clamped))
            }
            persistConfig { current -> current.copy(fontSizeSp = clamped) }
        }

        fun updateLineSpacingDp(lineSpacingDp: Int) {
            val clamped: Int = PanelLogsLayoutLimits.clampLineSpacingDp(lineSpacingDp)
            mutableState.update { current ->
                current.copy(typography = current.typography.copy(lineSpacingDp = clamped))
            }
            persistConfig { current -> current.copy(lineSpacingDp = clamped) }
        }

        fun resetTypography() {
            val defaults = LogViewerTypographyConfig()
            mutableState.update { current ->
                current.copy(typography = defaults)
            }
            persistConfig { current ->
                current.copy(
                    wrapMode = defaults.wrapMode.name,
                    fontSizeSp = defaults.fontSizeSp,
                    lineSpacingDp = defaults.lineSpacingDp,
                )
            }
        }

        fun setAutoScroll(enabled: Boolean) {
            val current: PanelLogsUiState = mutableState.value
            if (current.autoScroll == enabled && (!enabled || current.pendingNewCount == 0)) {
                return
            }
            mutableState.update { state ->
                state.copy(
                    autoScroll = enabled,
                    pendingNewCount = if (enabled) 0 else state.pendingNewCount,
                )
            }
        }

        fun jumpToBottom() {
            mutableState.update { current ->
                current.copy(
                    autoScroll = true,
                    pendingNewCount = 0,
                    scrollToBottomSignal = current.scrollToBottomSignal + 1,
                )
            }
        }

        fun selectItemByKey(key: String) {
            val matched: IndexedEntry? =
                currentFilteredEntries.firstOrNull { indexed -> indexed.key == key }
                    ?: allIndexedEntries.firstOrNull { indexed -> indexed.key == key }
            mutableState.update { current ->
                current.copy(selectedDetail = matched?.detail)
            }
        }

        fun clearSelectedDetail() {
            mutableState.update { current -> current.copy(selectedDetail = null) }
        }

        private fun persistConfig(transform: (PanelLogsConfig) -> PanelLogsConfig) {
            viewModelScope.launch {
                configStore.update(transform)
            }
        }

        private suspend fun loadInitial() {
            operationMutex.withLock {
                reloadWindowLocked(limit = pageSize, scrollToBottomIfFollowing = true)
            }
        }

        private suspend fun syncFromLogStoreChange() {
            operationMutex.withLock {
                val current: PanelLogsUiState = mutableState.value
                if (current.loading) {
                    return@withLock
                }
                val totalCount: Int = logStore.countTotal()
                if (totalCount == 0) {
                    applyEmptyLocked()
                    return@withLock
                }
                if (loadedRecords.isEmpty() || totalCount < loadedRecords.size) {
                    val targetLimit: Int = maxOf(pageSize, loadedRecords.size)
                    reloadWindowLocked(
                        limit = targetLimit,
                        scrollToBottomIfFollowing = current.autoScroll,
                    )
                    return@withLock
                }
                val newestSeq: Long = loadedRecords.last().seq
                val appended: List<PanelLogRecord> =
                    logStore
                        .loadNewerThan(afterSeq = newestSeq)
                        .filter { record -> record.seq > newestSeq }
                if (appended.isEmpty()) {
                    if (current.totalStoredCount != totalCount) {
                        mutableState.update { state ->
                            state.copy(totalStoredCount = totalCount)
                        }
                    }
                    return@withLock
                }
                val previousVisibleCount: Int = currentFilteredEntries.size
                loadedRecords = loadedRecords + appended
                allIndexedEntries = buildIndexedEntries(loadedRecords)
                val latestState: PanelLogsUiState = mutableState.value
                val nextFiltered: List<IndexedEntry> = filterEntries(allIndexedEntries, latestState)
                currentFilteredEntries = nextFiltered
                val addedVisibleCount: Int = (nextFiltered.size - previousVisibleCount).coerceAtLeast(0)
                mutableState.value =
                    latestState.copy(
                        totalStoredCount = totalCount,
                        loadedCount = loadedRecords.size,
                        renderItems = nextFiltered.map { indexed -> indexed.renderItem },
                        pendingNewCount =
                            if (latestState.autoScroll) {
                                0
                            } else {
                                latestState.pendingNewCount + addedVisibleCount
                            },
                        scrollToBottomSignal =
                            if (latestState.autoScroll && addedVisibleCount > 0) {
                                latestState.scrollToBottomSignal + 1
                            } else {
                                latestState.scrollToBottomSignal
                            },
                    )
            }
        }

        private suspend fun reloadWindowLocked(
            limit: Int,
            scrollToBottomIfFollowing: Boolean,
        ) {
            val page: PanelLogPage = logStore.loadPageBefore(beforeSeq = null, limit = limit)
            loadedRecords = page.records
            allIndexedEntries = buildIndexedEntries(loadedRecords)
            val base: PanelLogsUiState =
                mutableState.value.copy(
                    loading = false,
                    hasMoreOlder = page.hasMoreOlder,
                    totalStoredCount = page.totalCount,
                    loadedCount = loadedRecords.size,
                    pendingNewCount = 0,
                    scrollToBottomSignal =
                        if (scrollToBottomIfFollowing && mutableState.value.autoScroll) {
                            mutableState.value.scrollToBottomSignal + 1
                        } else {
                            mutableState.value.scrollToBottomSignal
                        },
                )
            recomputeFilteredState(base)
        }

        private fun applyEmptyLocked() {
            loadedRecords = emptyList()
            allIndexedEntries = emptyList()
            currentFilteredEntries = emptyList()
            mutableState.update { current ->
                current.copy(
                    loading = false,
                    loadingOlder = false,
                    hasMoreOlder = false,
                    totalStoredCount = 0,
                    loadedCount = 0,
                    renderItems = emptyList(),
                    pendingNewCount = 0,
                    selectedDetail = null,
                )
            }
        }

        private fun recomputeFilteredState(baseState: PanelLogsUiState) {
            val filtered: List<IndexedEntry> = filterEntries(allIndexedEntries, baseState)
            currentFilteredEntries = filtered
            mutableState.value =
                baseState.copy(
                    renderItems = filtered.map { indexed -> indexed.renderItem },
                )
        }

        private fun filterEntries(
            source: List<IndexedEntry>,
            criteria: PanelLogsUiState,
        ): List<IndexedEntry> {
            val normalizedQuery: String = criteria.searchQuery.trim().lowercase(Locale.ROOT)
            val bounds: TimeRangeBounds =
                criteria.timeRange.resolveBounds(
                    nowEpochMillis = clock.now().toEpochMilli(),
                    zoneId = ZoneId.systemDefault(),
                )
            return source.filter { indexed ->
                indexed.level.rank >= criteria.minLevel.rank &&
                    (bounds.isUnbounded || bounds.contains(indexed.entry.timestampEpochMillis)) &&
                    matchesQuery(indexed.entry, normalizedQuery)
            }
        }

        private fun matchesQuery(
            entry: PanelLogEntry,
            normalizedQuery: String,
        ): Boolean {
            if (normalizedQuery.isEmpty()) return true
            return entry.message.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                entry.level.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                entry.appVersion.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                entry.stackTrace.lowercase(Locale.ROOT).contains(normalizedQuery)
        }

        private fun buildIndexedEntries(records: List<PanelLogRecord>): List<IndexedEntry> {
            val zoneId: ZoneId = ZoneId.systemDefault()
            return records.map { stored ->
                val entry: PanelLogEntry = stored.entry
                val uniqueKey = "${stored.seq}:${entry.id}"
                val parsedLevel: PanelLogsLevel = PanelLogsLevel.parse(entry.level)
                val instant: Instant = Instant.ofEpochMilli(entry.timestampEpochMillis)
                val zoned = instant.atZone(zoneId)
                val shortTime: String = zoned.format(SHORT_TIME_FORMATTER)
                val fullTime: String = zoned.format(FULL_TIME_FORMATTER)
                val sourceTag: String = if (entry.isCrash) "CRASH" else "APP"
                val renderItem =
                    LogRenderItem(
                        key = uniqueKey,
                        timeText = shortTime,
                        fullTimestamp = fullTime,
                        level = parsedLevel.display,
                        moduleRaw = sourceTag,
                        moduleLabel = sourceTag,
                        message = entry.message,
                    )
                val detail =
                    PanelLogsDetailUiModel(
                        key = uniqueKey,
                        id = entry.id,
                        level = parsedLevel.display,
                        fullTimestamp = fullTime,
                        message = entry.message,
                        appVersion = entry.appVersion,
                        stackTrace = entry.stackTrace,
                    )
                IndexedEntry(
                    key = uniqueKey,
                    entry = entry,
                    level = parsedLevel,
                    renderItem = renderItem,
                    detail = detail,
                )
            }
        }

        private companion object {
            val SHORT_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
            val FULL_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        }
    }
