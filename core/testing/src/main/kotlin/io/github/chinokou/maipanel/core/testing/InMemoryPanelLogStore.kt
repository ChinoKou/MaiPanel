package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogPage
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogRecord
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfig
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfigStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 内存实现的 [PanelLogStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryPanelLogStore(
    initialEntries: List<PanelLogEntry> = emptyList(),
    private val clock: () -> Long = System::currentTimeMillis,
) : PanelLogStore {
    private val mutex: Mutex = Mutex()
    private var nextSeq: Long = 1L
    private val stored: MutableList<PanelLogRecord> =
        initialEntries
            .sortedBy { entry -> entry.timestampEpochMillis }
            .map { entry ->
                PanelLogRecord(
                    seq = nextSeq++,
                    entry = entry,
                )
            }.toMutableList()
    private val mutableRevision: MutableStateFlow<Long> = MutableStateFlow(0L)

    override val revision: StateFlow<Long> = mutableRevision.asStateFlow()

    /** 在测试执行过程中直接追加一条结构化面板日志并触发订阅更新。 */
    public suspend fun appendEntry(entry: PanelLogEntry) {
        mutex.withLock {
            stored.add(
                PanelLogRecord(
                    seq = nextSeq++,
                    entry = entry,
                ),
            )
        }
        mutableRevision.update { current -> current + 1L }
    }

    override fun enqueue(
        level: String,
        message: String,
    ): Boolean {
        val now: Long = clock()
        val seq: Long = nextSeq++
        stored.add(
            PanelLogRecord(
                seq = seq,
                entry =
                    PanelLogEntry(
                        id = "log-$now-$seq",
                        level = normalizeLevel(level),
                        timestampEpochMillis = now,
                        message = message,
                    ),
            ),
        )
        mutableRevision.update { current -> current + 1L }
        return true
    }

    override suspend fun record(
        level: String,
        message: String,
    ) {
        val now: Long = clock()
        mutex.withLock {
            val seq: Long = nextSeq++
            stored.add(
                PanelLogRecord(
                    seq = seq,
                    entry =
                        PanelLogEntry(
                            id = "log-$now-$seq",
                            level = normalizeLevel(level),
                            timestampEpochMillis = now,
                            message = message,
                        ),
                ),
            )
        }
        mutableRevision.update { current -> current + 1L }
    }

    override suspend fun flush(): Unit = Unit

    override fun flushBlocking(): Unit = Unit

    override suspend fun loadRecentEntries(limit: Int): List<PanelLogEntry> =
        mutex.withLock {
            stored.takeLast(limit.coerceAtLeast(1)).map { record -> record.entry }
        }

    override suspend fun loadPageBefore(
        beforeSeq: Long?,
        limit: Int,
    ): PanelLogPage =
        mutex.withLock {
            val safeLimit: Int = limit.coerceAtLeast(1)
            val eligible: List<PanelLogRecord> =
                if (beforeSeq == null) {
                    stored
                } else {
                    stored.filter { record -> record.seq < beforeSeq }
                }
            val hasMoreOlder: Boolean = eligible.size > safeLimit
            PanelLogPage(
                records = eligible.takeLast(safeLimit),
                totalCount = stored.size,
                hasMoreOlder = hasMoreOlder,
            )
        }

    override suspend fun loadNewerThan(
        afterSeq: Long,
        limit: Int,
    ): List<PanelLogRecord> =
        mutex.withLock {
            stored.filter { record -> record.seq > afterSeq }.take(limit.coerceAtLeast(1))
        }

    override suspend fun countTotal(): Int = mutex.withLock { stored.size }

    override fun capture(
        throwable: Throwable,
        appVersion: String,
        threadId: Long,
    ): PanelLogEntry {
        val now: Long = clock()
        val entry =
            PanelLogEntry(
                id = "crash-$now-$threadId",
                level = "CRITICAL",
                timestampEpochMillis = now,
                message = "${throwable::class.qualifiedName ?: "Throwable"} (thread-$threadId)",
                appVersion = appVersion,
                stackTrace = throwable.stackTraceToString(),
                isCrash = true,
            )
        stored.add(PanelLogRecord(seq = nextSeq++, entry = entry))
        mutableRevision.update { current -> current + 1L }
        return entry
    }

    override suspend fun clear() {
        mutex.withLock {
            stored.clear()
        }
        mutableRevision.update { current -> current + 1L }
    }

    override suspend fun queryStored(
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<PanelLogRecord> =
        mutex.withLock {
            filteredDesc(filter, respectExcluded = false)
                .drop(offset.coerceAtLeast(0))
                .take(limit.coerceAtLeast(1))
        }

    override suspend fun queryStoredAsc(filter: StorageRecordFilter): List<PanelLogRecord> =
        mutex.withLock {
            filteredDesc(filter, respectExcluded = true).asReversed()
        }

    override suspend fun countStored(filter: StorageRecordFilter): Int =
        mutex.withLock {
            filteredDesc(filter, respectExcluded = false).size
        }

    override suspend fun queryTimeSpan(filter: StorageRecordFilter): StorageTimeSpan? =
        mutex.withLock {
            val matching: List<PanelLogRecord> = filteredDesc(filter, respectExcluded = true)
            if (matching.isEmpty()) return@withLock null
            StorageTimeSpan(
                earliestEpochMillis = matching.minOf { record -> record.entry.timestampEpochMillis },
                latestEpochMillis = matching.maxOf { record -> record.entry.timestampEpochMillis },
            )
        }

    override suspend fun deleteMatching(filter: StorageRecordFilter): Int {
        val removed: Int =
            mutex.withLock {
                val toRemove: Set<Long> =
                    filteredDesc(filter, respectExcluded = true)
                        .map { record -> record.seq }
                        .toSet()
                if (toRemove.isEmpty()) return@withLock 0
                val before: Int = stored.size
                stored.removeAll { record -> record.seq in toRemove }
                before - stored.size
            }
        if (removed > 0) {
            mutableRevision.update { current -> current + 1L }
        }
        return removed
    }

    override suspend fun deleteSeqs(seqs: Set<Long>): Int {
        if (seqs.isEmpty()) return 0
        val removed: Int =
            mutex.withLock {
                val before: Int = stored.size
                stored.removeAll { record -> record.seq in seqs }
                before - stored.size
            }
        if (removed > 0) {
            mutableRevision.update { current -> current + 1L }
        }
        return removed
    }

    override suspend fun applyRetention(policy: DomainStoragePolicy): Int {
        val minTime: Long? =
            policy.retentionDays
                .takeIf { days -> days > 0 }
                ?.let { days -> clock() - days * 86_400_000L }
        val removed: Int =
            mutex.withLock {
                val before: Int = stored.size
                if (minTime != null) {
                    stored.removeAll { record -> record.entry.timestampEpochMillis < minTime }
                }
                val safeMax: Int = policy.maxCount.coerceAtLeast(1)
                if (stored.size > safeMax) {
                    val kept: List<PanelLogRecord> = stored.takeLast(safeMax)
                    stored.clear()
                    stored.addAll(kept)
                }
                before - stored.size
            }
        if (removed > 0) {
            mutableRevision.update { current -> current + 1L }
        }
        return removed
    }

    private fun filteredDesc(
        filter: StorageRecordFilter,
        respectExcluded: Boolean,
    ): List<PanelLogRecord> {
        val normalized: StorageRecordFilter = filter.normalized()
        val startMillis: Long? = normalized.startEpochMillis
        val endMillis: Long? = normalized.endEpochMillis
        return stored.asReversed().filter { record ->
            if (respectExcluded && record.seq in normalized.excludedSeqs) {
                return@filter false
            }
            val item: PanelLogEntry = record.entry
            if (startMillis != null && item.timestampEpochMillis < startMillis) {
                return@filter false
            }
            if (endMillis != null && item.timestampEpochMillis > endMillis) {
                return@filter false
            }
            if (normalized.badges.isNotEmpty() && item.level.trim().uppercase() !in normalized.badges) {
                return@filter false
            }
            if (normalized.stateFilter == StorageStateFilters.CRASH_ONLY && !item.isCrash) {
                return@filter false
            }
            if (normalized.query.isNotEmpty()) {
                val matched: Boolean =
                    item.message.contains(normalized.query, ignoreCase = true) ||
                        item.level.contains(normalized.query, ignoreCase = true) ||
                        item.appVersion.contains(normalized.query, ignoreCase = true) ||
                        item.stackTrace.contains(normalized.query, ignoreCase = true)
                if (!matched) {
                    return@filter false
                }
            }
            true
        }
    }

    private fun normalizeLevel(raw: String): String {
        val upper: String = raw.trim().uppercase()
        return when {
            upper.isEmpty() -> "INFO"
            upper == "WARN" -> "WARNING"
            else -> upper
        }
    }
}

/** 内存实现的 [PanelLogsConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryPanelLogsConfigStore(
    initial: PanelLogsConfig = PanelLogsConfig(),
) : PanelLogsConfigStore {
    private val state: MutableStateFlow<PanelLogsConfig> = MutableStateFlow(initial.normalized())

    override val config: Flow<PanelLogsConfig> = state.asStateFlow()

    override suspend fun update(transform: (PanelLogsConfig) -> PanelLogsConfig) {
        state.update { current -> transform(current).normalized() }
    }
}
