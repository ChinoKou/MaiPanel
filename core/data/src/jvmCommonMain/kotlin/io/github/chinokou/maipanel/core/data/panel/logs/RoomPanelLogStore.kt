package io.github.chinokou.maipanel.core.data.panel.logs

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * 基于 Room 3 `panel_logs_entries` 表的面板本体运行日志与崩溃持久化仓库（docs/ARCHITECTURE.md §8、§12）。
 */
public class RoomPanelLogStore(
    private val database: MaiPanelDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val batchCoalesceMillis: Long = DEFAULT_BATCH_COALESCE_MILLIS,
    private val crashWriteTimeoutMillis: Long = DEFAULT_CRASH_WRITE_TIMEOUT_MILLIS,
) : PanelLogStore,
    AutoCloseable {
    private val dao: PanelLogDao
        get() = database.room.panelLogDao()

    private val writerStarted: AtomicBoolean = AtomicBoolean(false)
    private val hasEnqueued: AtomicBoolean = AtomicBoolean(false)
    private val closed: AtomicBoolean = AtomicBoolean(false)
    private val writesSinceTrim: AtomicInteger = AtomicInteger(0)
    private val entrySequence: AtomicLong = AtomicLong(0L)
    private val mutableRevision: MutableStateFlow<Long> = MutableStateFlow(0L)

    override val revision: StateFlow<Long> = mutableRevision.asStateFlow()

    private val pendingEntries: Channel<PanelLogEntry> =
        Channel(
            capacity = DEFAULT_QUEUE_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    private val flushRequests: Channel<CompletableDeferred<Unit>> = Channel(capacity = Channel.UNLIMITED)
    private val workSignal: Channel<Unit> = Channel(capacity = Channel.CONFLATED)
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    init {
        writerScope.launch {
            database.room.invalidationTracker
                .createFlow(DatabaseTables.PANEL_LOGS_ENTRIES, emitInitialState = false)
                .collect {
                    mutableRevision.update { current -> current + 1L }
                }
        }
    }

    override fun enqueue(
        level: String,
        message: String,
    ): Boolean {
        if (closed.get()) return false
        val now: Long = clock()
        val entry: PanelLogEntry = createLogEntry(now = now, level = level, message = message)
        hasEnqueued.set(true)
        val sent: Boolean = pendingEntries.trySend(entry).isSuccess
        ensureWriterStarted()
        workSignal.trySend(Unit)
        return sent
    }

    override suspend fun record(
        level: String,
        message: String,
    ) {
        val now: Long = clock()
        val entry: PanelLogEntry = createLogEntry(now = now, level = level, message = message)
        database.room.withWriteTransaction {
            dao.insertAll(listOf(PanelLogEntity.fromEntry(entry)))
            maybeTrimLocked(referenceTimeMillis = now, addedCount = 1)
        }
        bumpRevision()
    }

    override suspend fun flush() {
        if (!hasEnqueued.get() && !writerStarted.get()) {
            return
        }
        val signal = CompletableDeferred<Unit>()
        if (flushRequests.trySend(signal).isFailure) {
            return
        }
        ensureWriterStarted()
        workSignal.trySend(Unit)
        signal.await()
    }

    override fun flushBlocking() {
        if (!hasEnqueued.get() && !writerStarted.get()) {
            return
        }
        runBlocking {
            flush()
        }
    }

    override suspend fun loadRecentEntries(limit: Int): List<PanelLogEntry> {
        flush()
        val safeLimit: Int = limit.coerceAtLeast(1)
        return dao.loadLatestDesc(safeLimit).asReversed().map { row -> row.toRecord().entry }
    }

    override suspend fun loadPageBefore(
        beforeSeq: Long?,
        limit: Int,
    ): PanelLogPage {
        val safeLimit: Int = limit.coerceAtLeast(1)
        if (beforeSeq == null) {
            flush()
        }
        return database.room.withReadTransaction {
            val fetchedDesc: List<PanelLogRecord> =
                if (beforeSeq == null) {
                    dao.loadLatestDesc(safeLimit + 1).map(PanelLogEntity::toRecord)
                } else {
                    dao.loadBeforeDesc(beforeSeq = beforeSeq, limit = safeLimit + 1).map(PanelLogEntity::toRecord)
                }
            val hasMoreOlder: Boolean = fetchedDesc.size > safeLimit
            val pageRecords: List<PanelLogRecord> =
                (if (hasMoreOlder) fetchedDesc.take(safeLimit) else fetchedDesc).asReversed()
            val totalCount: Int = dao.countAll()
            PanelLogPage(
                records = pageRecords,
                totalCount = totalCount,
                hasMoreOlder = hasMoreOlder,
            )
        }
    }

    override suspend fun loadNewerThan(
        afterSeq: Long,
        limit: Int,
    ): List<PanelLogRecord> {
        val safeLimit: Int = limit.coerceAtLeast(1)
        return dao.loadNewerAsc(afterSeq = afterSeq, limit = safeLimit).map(PanelLogEntity::toRecord)
    }

    override suspend fun countTotal(): Int = dao.countAll()

    override fun capture(
        throwable: Throwable,
        appVersion: String,
        threadId: Long,
    ): PanelLogEntry {
        val now: Long = clock()
        val exceptionChain: String = buildSanitizedExceptionChain(throwable)
        val trace: String = buildSanitizedStackTrace(throwable, exceptionChain)
        val entry =
            PanelLogEntry(
                id = "crash-$now-$threadId",
                level = "CRITICAL",
                timestampEpochMillis = now,
                message = "$exceptionChain (thread-$threadId)",
                appVersion = appVersion,
                stackTrace = trace,
                isCrash = true,
            )
        if (database.tryInsertCrashBlocking(entry = entry, timeoutMillis = crashWriteTimeoutMillis)) {
            bumpRevision()
        }
        return entry
    }

    override suspend fun clear() {
        while (pendingEntries.tryReceive().isSuccess) {
            // 清理前先丢弃内存中尚未落盘的队列条目。
        }
        flush()
        writesSinceTrim.set(0)
        dao.deleteAll()
        bumpRevision()
    }

    override suspend fun queryStored(
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<PanelLogRecord> {
        val safeLimit: Int = limit.coerceAtLeast(1)
        val safeOffset: Int = offset.coerceAtLeast(0)
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao
            .queryFilteredDesc(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
                crashOnly = sql.crashOnly,
                limit = safeLimit,
                offset = safeOffset,
            ).map(PanelLogEntity::toRecord)
    }

    override suspend fun queryStoredAsc(filter: StorageRecordFilter): List<PanelLogRecord> {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        val excluded: Set<Long> = normalized.excludedSeqs
        return dao
            .queryFilteredAsc(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
                crashOnly = sql.crashOnly,
            ).asSequence()
            .filter { entity -> excluded.isEmpty() || entity.seq !in excluded }
            .map(PanelLogEntity::toRecord)
            .toList()
    }

    override suspend fun countStored(filter: StorageRecordFilter): Int {
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao.countFiltered(
            pattern = sql.pattern,
            startMillis = sql.startMillis,
            endMillis = sql.endMillis,
            hasLevels = sql.hasLevels,
            levels = sql.levels,
            crashOnly = sql.crashOnly,
        )
    }

    override suspend fun queryTimeSpan(filter: StorageRecordFilter): StorageTimeSpan? {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        if (normalized.excludedSeqs.isEmpty()) {
            val span: PanelLogTimeSpanRow =
                dao.queryTimeSpanFiltered(
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasLevels = sql.hasLevels,
                    levels = sql.levels,
                    crashOnly = sql.crashOnly,
                ) ?: return null
            val earliest: Long = span.earliestMillis ?: return null
            val latest: Long = span.latestMillis ?: return null
            return StorageTimeSpan(earliestEpochMillis = earliest, latestEpochMillis = latest)
        }
        val rows: List<PanelLogSeqTimeRow> =
            dao.queryFilteredSeqTimes(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
                crashOnly = sql.crashOnly,
            )
        var earliest: Long? = null
        var latest: Long? = null
        rows.forEach { row ->
            if (row.seq !in normalized.excludedSeqs) {
                val ts: Long = row.timestampMillis
                if (earliest == null || ts < earliest) earliest = ts
                if (latest == null || ts > latest) latest = ts
            }
        }
        val minTime: Long = earliest ?: return null
        val maxTime: Long = latest ?: return null
        return StorageTimeSpan(earliestEpochMillis = minTime, latestEpochMillis = maxTime)
    }

    override suspend fun deleteMatching(filter: StorageRecordFilter): Int {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        val removed: Int =
            database.room.withWriteTransaction {
                if (normalized.excludedSeqs.isEmpty()) {
                    dao.deleteFiltered(
                        pattern = sql.pattern,
                        startMillis = sql.startMillis,
                        endMillis = sql.endMillis,
                        hasLevels = sql.hasLevels,
                        levels = sql.levels,
                        crashOnly = sql.crashOnly,
                    )
                } else {
                    val seqsToDelete: List<Long> =
                        dao
                            .queryFilteredSeqTimes(
                                pattern = sql.pattern,
                                startMillis = sql.startMillis,
                                endMillis = sql.endMillis,
                                hasLevels = sql.hasLevels,
                                levels = sql.levels,
                                crashOnly = sql.crashOnly,
                            ).mapNotNull { row -> row.seq.takeIf { it !in normalized.excludedSeqs } }
                    seqsToDelete.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                        dao.deleteBySeqs(chunk)
                    }
                }
            }
        if (removed > 0) {
            bumpRevision()
        }
        return removed
    }

    override suspend fun deleteSeqs(seqs: Set<Long>): Int {
        if (seqs.isEmpty()) return 0
        val removed: Int =
            database.room.withWriteTransaction {
                seqs.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                    dao.deleteBySeqs(chunk)
                }
            }
        if (removed > 0) {
            bumpRevision()
        }
        return removed
    }

    override suspend fun applyRetention(policy: DomainStoragePolicy): Int {
        val minTime: Long? =
            policy.retentionDays
                .takeIf { days -> days > 0 }
                ?.let { days -> clock() - days * MILLIS_PER_DAY }
        val removed: Int =
            database.room.withWriteTransaction {
                trimTableLocked(minTimeEpochMillis = minTime, maxCount = policy.maxCount)
            }
        if (removed > 0) {
            bumpRevision()
        }
        return removed
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) {
            return
        }
        flushBlocking()
        pendingEntries.close()
        flushRequests.close()
        workSignal.close()
        writerScope.cancel()
    }

    private fun bumpRevision() {
        mutableRevision.update { current -> current + 1L }
    }

    private fun createLogEntry(
        now: Long,
        level: String,
        message: String,
    ): PanelLogEntry {
        val normalizedLevel: String = normalizeLogLevel(level)
        val seq: Long = entrySequence.incrementAndGet()
        return PanelLogEntry(
            id = "log-$now-$seq",
            level = normalizedLevel,
            timestampEpochMillis = now,
            message = message,
            isCrash = false,
        )
    }

    private fun normalizeLogLevel(level: String): String {
        val upper: String = level.trim().uppercase()
        return when {
            upper.isEmpty() -> "INFO"
            upper == "WARN" -> "WARNING"
            else -> upper
        }
    }

    private fun ensureWriterStarted() {
        if (!writerStarted.compareAndSet(false, true)) {
            return
        }
        writerScope.launch {
            runWriterLoop()
        }
    }

    private suspend fun runWriterLoop() {
        while (writerScope.isActive) {
            val pendingFlushes: MutableList<CompletableDeferred<Unit>> = mutableListOf()
            while (true) {
                val signal: CompletableDeferred<Unit> = flushRequests.tryReceive().getOrNull() ?: break
                pendingFlushes.add(signal)
            }
            val drainedCount: Int =
                drainAvailableBatches(coalesceFirstBatch = pendingFlushes.isEmpty() && batchCoalesceMillis > 0L)
            pendingFlushes.forEach { deferred -> deferred.complete(Unit) }

            if (closed.get() && drainedCount == 0 && pendingFlushes.isEmpty()) {
                val remaining: Int = drainAvailableBatches(coalesceFirstBatch = false)
                while (true) {
                    val signal: CompletableDeferred<Unit> = flushRequests.tryReceive().getOrNull() ?: break
                    signal.complete(Unit)
                }
                if (remaining == 0) {
                    break
                }
            } else if (drainedCount == 0 && pendingFlushes.isEmpty()) {
                workSignal.receiveCatching().getOrNull() ?: break
            }
        }
    }

    private suspend fun drainAvailableBatches(coalesceFirstBatch: Boolean): Int {
        var totalDrained = 0
        var isFirst = true
        while (true) {
            val first: PanelLogEntry = pendingEntries.tryReceive().getOrNull() ?: break
            val batch: MutableList<PanelLogEntry> = ArrayList(MAX_BATCH_SIZE)
            batch.add(first)
            if (isFirst && coalesceFirstBatch) {
                delay(batchCoalesceMillis)
            }
            isFirst = false
            while (batch.size < MAX_BATCH_SIZE) {
                val next: PanelLogEntry = pendingEntries.tryReceive().getOrNull() ?: break
                batch.add(next)
            }
            totalDrained += batch.size
            writeBatchSafely(batch)
        }
        return totalDrained
    }

    private suspend fun writeBatchSafely(batch: List<PanelLogEntry>) {
        if (batch.isEmpty()) return
        try {
            database.room.withWriteTransaction {
                dao.insertAll(batch.map(PanelLogEntity::fromEntry))
                maybeTrimLocked(
                    referenceTimeMillis = batch.last().timestampEpochMillis,
                    addedCount = batch.size,
                )
            }
            bumpRevision()
        } catch (_: Throwable) {
            // 后台日志写入遇库已关闭或磁盘满时忽略当前批次，避免干扰调用方主链路。
        }
    }

    private suspend fun maybeTrimLocked(
        referenceTimeMillis: Long,
        addedCount: Int,
    ) {
        val accumulated: Int = writesSinceTrim.addAndGet(addedCount)
        if (accumulated < TRIM_INTERVAL_RECORDS) {
            return
        }
        writesSinceTrim.set(0)
        trimTableLocked(
            minTimeEpochMillis = referenceTimeMillis - LOG_RETENTION_MILLIS,
            maxCount = PanelLogStore.DEFAULT_MAX_RECORDS,
        )
    }

    private suspend fun trimTableLocked(
        minTimeEpochMillis: Long?,
        maxCount: Int,
    ): Int {
        var removed = 0
        if (minTimeEpochMillis != null) {
            removed += dao.deleteOlderThan(minTimeEpochMillis)
        }
        removed += dao.trimToLimit(maxCount.coerceAtLeast(1))
        return removed
    }

    private fun toSqlFilter(filter: StorageRecordFilter): SqlFilterParams {
        val normalized: StorageRecordFilter = filter.normalized()
        val pattern: String? = normalized.query.takeIf { it.isNotEmpty() }?.let { "%${escapeLike(it)}%" }
        val levels: List<String> = normalized.badges.toList()
        val crashOnly: Int = if (normalized.stateFilter == StorageStateFilters.CRASH_ONLY) 1 else 0
        return SqlFilterParams(
            pattern = pattern,
            startMillis = normalized.startEpochMillis,
            endMillis = normalized.endEpochMillis,
            hasLevels = if (levels.isEmpty()) 0 else 1,
            levels = levels.ifEmpty { UNUSED_SQL_LIST },
            crashOnly = crashOnly,
        )
    }

    private fun escapeLike(raw: String): String =
        raw
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private data class SqlFilterParams(
        val pattern: String?,
        val startMillis: Long?,
        val endMillis: Long?,
        val hasLevels: Int,
        val levels: List<String>,
        val crashOnly: Int,
    )

    private fun buildSanitizedExceptionChain(throwable: Throwable): String =
        generateSequence(throwable) { current -> current.cause }
            .take(5)
            .joinToString(" <- ") { current ->
                current::class.qualifiedName ?: current::class.simpleName ?: "Throwable"
            }

    private fun buildSanitizedStackTrace(
        throwable: Throwable,
        headerChain: String,
    ): String =
        buildString {
            appendLine(headerChain)
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 4) {
                if (depth > 0) {
                    append("Caused by: ")
                    appendLine(current::class.qualifiedName ?: current::class.simpleName ?: "Throwable")
                }
                current.stackTrace.take(24).forEach { element ->
                    append("    at ")
                    append(element.className).append('.').append(element.methodName)
                    append('(')
                    append(element.fileName ?: "UnknownSource")
                    if (element.lineNumber >= 0) {
                        append(':').append(element.lineNumber)
                    }
                    appendLine(')')
                }
                current = current.cause
                depth += 1
            }
        }.trimEnd()

    private companion object {
        const val MILLIS_PER_DAY: Long = 86_400_000L
        const val LOG_RETENTION_MILLIS: Long = 14L * MILLIS_PER_DAY
        const val DEFAULT_QUEUE_CAPACITY: Int = 512
        const val MAX_BATCH_SIZE: Int = 64
        const val TRIM_INTERVAL_RECORDS: Int = 64
        const val DEFAULT_BATCH_COALESCE_MILLIS: Long = 20L
        const val DEFAULT_CRASH_WRITE_TIMEOUT_MILLIS: Long = MaiPanelDatabase.DEFAULT_CRASH_LOCK_TIMEOUT_MILLIS
        const val DELETE_CHUNK_SIZE: Int = 500
        val UNUSED_SQL_LIST: List<String> = listOf("__unused__")
    }
}

/** 基于 Room 3 `panel_logs_config` 表的面板日志查看器配置仓库。 */
public class RoomPanelLogsConfigStore(
    private val database: MaiPanelDatabase,
) : PanelLogsConfigStore {
    private val dao: PanelLogsConfigDao
        get() = database.room.panelLogsConfigDao()

    override val config: Flow<PanelLogsConfig> =
        dao
            .observe()
            .map { row -> row?.toDomain() ?: PanelLogsConfig() }
            .distinctUntilChanged()

    override suspend fun update(transform: (PanelLogsConfig) -> PanelLogsConfig) {
        database.room.withWriteTransaction {
            val current: PanelLogsConfig = dao.get()?.toDomain() ?: PanelLogsConfig()
            val next: PanelLogsConfig = transform(current).normalized()
            if (next != current || dao.get() == null) {
                dao.upsert(PanelLogsConfigEntity.fromDomain(next))
            }
        }
    }
}
