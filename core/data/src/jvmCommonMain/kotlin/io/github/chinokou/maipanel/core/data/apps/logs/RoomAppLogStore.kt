package io.github.chinokou.maipanel.core.data.apps.logs

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileDao
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * 基于 Room 3 `app_logs_entries` 表的麦麦实时日志仓库（docs/ARCHITECTURE.md §8）。
 *
 * 高频实时推送先更新实例内存视图以保持零延迟渲染，同时经有界队列按短时间窗（默认 50ms 或满 64 条）
 * 在单个 Room 写事务内合批落盘；删除实例时外键 `ON DELETE CASCADE` 自动清理对应日志行，并监听
 * `panel_connection_profiles` 变更同步释放已删除实例的内存缓存流。
 */
public class RoomAppLogStore(
    private val database: MaiPanelDatabase,
    private val clock: Clock,
    dispatchers: AppDispatchers,
    private val batchCoalesceMillis: Long = DEFAULT_BATCH_COALESCE_MILLIS,
) : AppLogStore,
    AutoCloseable {
    private val dao: AppLogDao
        get() = database.room.appLogDao()

    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    private val states: ConcurrentHashMap<ProfileId, ProfileState> = ConcurrentHashMap()
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val writerStarted: AtomicBoolean = AtomicBoolean(false)
    private val hasEnqueued: AtomicBoolean = AtomicBoolean(false)
    private val closed: AtomicBoolean = AtomicBoolean(false)
    private val pendingLiveLogs: Channel<QueuedLiveLog> =
        Channel(
            capacity = DEFAULT_QUEUE_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    private val flushRequests: Channel<CompletableDeferred<Unit>> = Channel(capacity = Channel.UNLIMITED)
    private val workSignal: Channel<Unit> = Channel(capacity = Channel.CONFLATED)

    init {
        writerScope.launch {
            profileDao.observeAllIds().drop(1).collect { aliveIds ->
                evictDeletedProfiles(aliveIds.toSet())
            }
        }
    }

    override fun observeEntries(profileId: ProfileId): Flow<List<AppLogEntry>> {
        val state: ProfileState = stateFor(profileId)
        if (!state.loaded) {
            writerScope.launch {
                state.mutex.withLock {
                    ensureLoadedLocked(profileId, state, DomainStoragePolicy())
                }
            }
        }
        return state.entriesFlow.asStateFlow()
    }

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: AppLogEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        if (closed.get()) return false
        val state: ProfileState = stateFor(profileId)
        val normalized: AppLogEntry = normalizeEntry(entry)
        val accepted: Boolean =
            state.mutex.withLock {
                val current: List<AppLogEntry> = ensureLoadedLocked(profileId, state, policy)
                if (normalized.id.isNotBlank() &&
                    current.takeLast(LIVE_ID_DEDUP_WINDOW).any { existing ->
                        !existing.fromSnapshot && existing.id == normalized.id
                    }
                ) {
                    return@withLock false
                }
                val cutoffMillis: Long = retentionCutoffMillis(policy)
                val combined: List<AppLogEntry> =
                    (current + normalized)
                        .sortedBy { item -> item.eventMillis() }
                        .filter { item -> item.retentionMillis() >= cutoffMillis }
                        .takeLast(policy.maxCount.coerceAtLeast(1))
                state.entriesFlow.value = combined
                true
            }
        if (!accepted) {
            return false
        }
        hasEnqueued.set(true)
        pendingLiveLogs.trySend(
            QueuedLiveLog(
                profileId = profileId,
                entry = normalized,
                policy = policy,
            ),
        )
        ensureWriterStarted()
        workSignal.trySend(Unit)
        return true
    }

    override suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<AppLogEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            ensureLoadedLocked(profileId, state, policy)
            val normalized: List<AppLogEntry> = entries.map(::normalizeEntry)
            val cutoffMillis: Long = retentionCutoffMillis(policy)
            val inserted: Int =
                database.room.withWriteTransaction {
                    if (!profileDao.exists(profileId.value)) {
                        return@withWriteTransaction 0
                    }
                    val count: Int = mergeSnapshotLocked(profileId.value, normalized)
                    trimProfileLocked(
                        profileId = profileId.value,
                        minTimeEpochMillis = cutoffMillis,
                        maxCount = policy.maxCount,
                    )
                    count
                }
            state.entriesFlow.value = reloadBounded(profileId, policy)
            inserted
        }
    }

    override suspend fun applyPolicy(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    ) {
        flush()
        val state: ProfileState = stateFor(profileId)
        state.mutex.withLock {
            ensureLoadedLocked(profileId, state, policy)
            val cutoffMillis: Long = retentionCutoffMillis(policy)
            database.room.withWriteTransaction {
                trimProfileLocked(
                    profileId = profileId.value,
                    minTimeEpochMillis = cutoffMillis,
                    maxCount = policy.maxCount,
                )
            }
            state.entriesFlow.value = reloadBounded(profileId, policy)
        }
    }

    override suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StoredAppLog> {
        flush()
        val safeLimit: Int = limit.coerceAtLeast(1)
        val safeOffset: Int = offset.coerceAtLeast(0)
        val sql: SqlFilterParams = toSqlFilter(filter)
        val rows: List<AppLogEntity> =
            dao.queryFilteredDesc(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
                limit = safeLimit,
                offset = safeOffset,
            )
        return rows.map(AppLogEntity::toStoredLog)
    }

    override suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): List<StoredAppLog> {
        flush()
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        val excluded: Set<Long> = normalized.excludedSeqs
        return dao
            .queryFilteredAsc(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
            ).asSequence()
            .filter { row -> excluded.isEmpty() || row.seq !in excluded }
            .map(AppLogEntity::toStoredLog)
            .toList()
    }

    override suspend fun countRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        flush()
        if (!filter.hasCriteria) {
            return dao.countAll(profileId.value)
        }
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao.countFiltered(
            profileId = profileId.value,
            pattern = sql.pattern,
            startMillis = sql.startMillis,
            endMillis = sql.endMillis,
            hasLevels = sql.hasLevels,
            levels = sql.levels,
        )
    }

    override suspend fun queryTimeSpan(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? {
        flush()
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        if (normalized.excludedSeqs.isEmpty()) {
            val span: AppLogTimeSpanRow =
                dao.queryTimeSpanFiltered(
                    profileId = profileId.value,
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasLevels = sql.hasLevels,
                    levels = sql.levels,
                ) ?: return null
            val earliest: Long = span.earliestMillis ?: return null
            val latest: Long = span.latestMillis ?: return null
            return StorageTimeSpan(earliestEpochMillis = earliest, latestEpochMillis = latest)
        }
        val rows: List<AppLogSeqTimeRow> =
            dao.queryFilteredSeqTimes(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasLevels = sql.hasLevels,
                levels = sql.levels,
            )
        var earliest: Long? = null
        var latest: Long? = null
        rows.forEach { row ->
            if (row.seq !in normalized.excludedSeqs) {
                val ts: Long = row.eventTimeMillis
                if (earliest == null || ts < earliest) earliest = ts
                if (latest == null || ts > latest) latest = ts
            }
        }
        val minTime: Long = earliest ?: return null
        val maxTime: Long = latest ?: return null
        return StorageTimeSpan(earliestEpochMillis = minTime, latestEpochMillis = maxTime)
    }

    override suspend fun deleteMatching(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        flush()
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            val removed: Int =
                database.room.withWriteTransaction {
                    if (normalized.excludedSeqs.isEmpty()) {
                        dao.deleteFiltered(
                            profileId = profileId.value,
                            pattern = sql.pattern,
                            startMillis = sql.startMillis,
                            endMillis = sql.endMillis,
                            hasLevels = sql.hasLevels,
                            levels = sql.levels,
                        )
                    } else {
                        val seqsToDelete: List<Long> =
                            dao
                                .queryFilteredSeqTimes(
                                    profileId = profileId.value,
                                    pattern = sql.pattern,
                                    startMillis = sql.startMillis,
                                    endMillis = sql.endMillis,
                                    hasLevels = sql.hasLevels,
                                    levels = sql.levels,
                                ).mapNotNull { row -> row.seq.takeIf { it !in normalized.excludedSeqs } }
                        seqsToDelete.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                            dao.deleteBySeqs(profileId = profileId.value, seqs = chunk)
                        }
                    }
                }
            if (removed > 0) {
                state.loaded = true
                state.entriesFlow.value = reloadRecentEntries(profileId, MAX_RELOAD_COUNT)
            }
            removed
        }
    }

    override suspend fun deleteBySeqs(
        profileId: ProfileId,
        seqs: Set<Long>,
    ): Int {
        if (seqs.isEmpty()) return 0
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            val removed: Int =
                database.room.withWriteTransaction {
                    seqs.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                        dao.deleteBySeqs(profileId = profileId.value, seqs = chunk)
                    }
                }
            if (removed > 0) {
                state.loaded = true
                state.entriesFlow.value = reloadRecentEntries(profileId, MAX_RELOAD_COUNT)
            }
            removed
        }
    }

    override suspend fun clear(profileId: ProfileId) {
        flush()
        val state: ProfileState = stateFor(profileId)
        state.mutex.withLock {
            dao.deleteAllForProfile(profileId.value)
            state.loaded = true
            state.writesSinceTrim.set(0)
            state.entriesFlow.value = emptyList()
        }
    }

    override suspend fun currentEntries(profileId: ProfileId): List<AppLogEntry> {
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            ensureLoadedLocked(profileId, state, DomainStoragePolicy())
        }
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

    override fun close() {
        if (!closed.compareAndSet(false, true)) {
            return
        }
        if (hasEnqueued.get() || writerStarted.get()) {
            runBlocking { flush() }
        }
        pendingLiveLogs.close()
        flushRequests.close()
        workSignal.close()
        writerScope.cancel()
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
            val first: QueuedLiveLog = pendingLiveLogs.tryReceive().getOrNull() ?: break
            val batch: MutableList<QueuedLiveLog> = ArrayList(MAX_BATCH_SIZE)
            batch.add(first)
            if (isFirst && coalesceFirstBatch) {
                delay(batchCoalesceMillis)
            }
            isFirst = false
            while (batch.size < MAX_BATCH_SIZE) {
                val next: QueuedLiveLog = pendingLiveLogs.tryReceive().getOrNull() ?: break
                batch.add(next)
            }
            totalDrained += batch.size
            writeLiveBatchSafely(batch)
        }
        return totalDrained
    }

    private suspend fun writeLiveBatchSafely(batch: List<QueuedLiveLog>) {
        if (batch.isEmpty()) return
        try {
            database.room.withWriteTransaction {
                val latestPolicyByProfile: MutableMap<ProfileId, DomainStoragePolicy> = LinkedHashMap()
                val addedByProfile: MutableMap<ProfileId, Int> = LinkedHashMap()
                val profileExistsCache: MutableMap<String, Boolean> = HashMap()
                val entitiesToInsert: MutableList<AppLogEntity> = ArrayList(batch.size)

                batch.forEach { queued ->
                    val idStr: String = queued.profileId.value
                    val alive: Boolean = profileExistsCache.getOrPut(idStr) { profileDao.exists(idStr) }
                    if (alive) {
                        entitiesToInsert.add(AppLogEntity.fromEntry(profileId = idStr, entry = queued.entry))
                        latestPolicyByProfile[queued.profileId] = queued.policy
                        addedByProfile[queued.profileId] = (addedByProfile[queued.profileId] ?: 0) + 1
                    }
                }
                if (entitiesToInsert.isNotEmpty()) {
                    dao.insertAll(entitiesToInsert)
                }
                addedByProfile.forEach { (profileId, addedCount) ->
                    val state: ProfileState = stateFor(profileId)
                    val policy: DomainStoragePolicy = latestPolicyByProfile[profileId] ?: DomainStoragePolicy()
                    if (state.writesSinceTrim.addAndGet(addedCount) >= TRIM_HYSTERESIS) {
                        state.writesSinceTrim.set(0)
                        trimProfileLocked(
                            profileId = profileId.value,
                            minTimeEpochMillis = retentionCutoffMillis(policy),
                            maxCount = policy.maxCount,
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            // 数据库已关闭或写入异常时放弃该批次，不中断后台协程。
        }
    }

    private suspend fun evictDeletedProfiles(alive: Set<String>) {
        val tracked: Set<ProfileId> = states.keys.toSet()
        if (tracked.isEmpty()) return
        tracked
            .filter { id -> id.value !in alive }
            .forEach { removedId ->
                val state: ProfileState? = states.remove(removedId)
                if (state != null) {
                    state.mutex.withLock {
                        state.loaded = false
                        state.writesSinceTrim.set(0)
                        state.entriesFlow.value = emptyList()
                    }
                }
            }
    }

    private suspend fun mergeSnapshotLocked(
        profileId: String,
        entries: List<AppLogEntry>,
    ): Int {
        if (entries.isEmpty()) return 0
        val times: List<Long> = entries.map { item -> item.eventMillis() }
        val existingCounts: MutableMap<Pair<Long, String>, Int> =
            dao
                .countDedupInRange(
                    profileId = profileId,
                    minTime = times.min(),
                    maxTime = times.max(),
                ).associate { row -> (row.eventTimeMillis to row.dedupKey) to row.count }
                .toMutableMap()

        val toInsert: MutableList<AppLogEntity> = ArrayList()
        entries.forEach { item ->
            val eventTime: Long = item.eventMillis()
            val dedupKey: String = item.snapshotIdentity()
            val key: Pair<Long, String> = eventTime to dedupKey
            val remaining: Int = existingCounts[key] ?: 0
            if (remaining > 0) {
                existingCounts[key] = remaining - 1
            } else {
                toInsert.add(AppLogEntity.fromEntry(profileId = profileId, entry = item))
            }
        }
        if (toInsert.isNotEmpty()) {
            dao.insertAll(toInsert)
        }
        return toInsert.size
    }

    private suspend fun trimProfileLocked(
        profileId: String,
        minTimeEpochMillis: Long?,
        maxCount: Int,
    ) {
        if (minTimeEpochMillis != null) {
            dao.deleteOlderThan(profileId = profileId, cutoffMillis = minTimeEpochMillis)
        }
        dao.trimToLimit(profileId = profileId, maxCount = maxCount.coerceAtLeast(1))
    }

    private suspend fun ensureLoadedLocked(
        profileId: ProfileId,
        state: ProfileState,
        policy: DomainStoragePolicy,
    ): List<AppLogEntry> {
        if (!state.loaded) {
            val loaded: List<AppLogEntry> = reloadBounded(profileId, policy)
            state.loaded = true
            state.entriesFlow.value = loaded
            return loaded
        }
        return state.entriesFlow.value
    }

    private suspend fun reloadBounded(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    ): List<AppLogEntry> {
        val cutoffMillis: Long = retentionCutoffMillis(policy)
        val safeMax: Int = policy.maxCount.coerceAtLeast(1)
        return dao
            .loadBoundedDesc(profileId = profileId.value, cutoffMillis = cutoffMillis, limit = safeMax)
            .asReversed()
            .map { entity -> entity.toStoredLog().entry }
    }

    private suspend fun reloadRecentEntries(
        profileId: ProfileId,
        limit: Int,
    ): List<AppLogEntry> =
        dao
            .loadRecentDesc(profileId = profileId.value, limit = limit.coerceAtLeast(1))
            .asReversed()
            .map { entity -> entity.toStoredLog().entry }

    private fun stateFor(profileId: ProfileId): ProfileState =
        states.computeIfAbsent(profileId) {
            ProfileState(
                mutex = Mutex(),
                entriesFlow = MutableStateFlow(emptyList()),
                writesSinceTrim = AtomicInteger(0),
                loaded = false,
            )
        }

    private fun retentionCutoffMillis(policy: DomainStoragePolicy): Long =
        clock.now().toEpochMilli() - Duration.ofDays(policy.retentionDays.toLong()).toMillis()

    private fun normalizeEntry(entry: AppLogEntry): AppLogEntry = entry.copy(level = entry.level.trim().uppercase())

    private fun toSqlFilter(filter: StorageRecordFilter): SqlFilterParams {
        val normalized: StorageRecordFilter = filter.normalized()
        val pattern: String? = normalized.query.takeIf { it.isNotEmpty() }?.let { "%${escapeLike(it)}%" }
        val levels: List<String> = normalized.badges.toList()
        return SqlFilterParams(
            pattern = pattern,
            startMillis = normalized.startEpochMillis,
            endMillis = normalized.endEpochMillis,
            hasLevels = if (levels.isEmpty()) 0 else 1,
            levels = levels.ifEmpty { UNUSED_SQL_LIST },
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
    )

    private data class ProfileState(
        val mutex: Mutex,
        val entriesFlow: MutableStateFlow<List<AppLogEntry>>,
        val writesSinceTrim: AtomicInteger,
        var loaded: Boolean,
    )

    private data class QueuedLiveLog(
        val profileId: ProfileId,
        val entry: AppLogEntry,
        val policy: DomainStoragePolicy,
    )

    private companion object {
        const val LIVE_ID_DEDUP_WINDOW: Int = 256
        const val TRIM_HYSTERESIS: Int = 64
        const val MAX_RELOAD_COUNT: Int = 20_000
        const val DEFAULT_QUEUE_CAPACITY: Int = 1_024
        const val MAX_BATCH_SIZE: Int = 64
        const val DEFAULT_BATCH_COALESCE_MILLIS: Long = 50L
        const val DELETE_CHUNK_SIZE: Int = 500
        val UNUSED_SQL_LIST: List<String> = listOf("__unused__")
    }
}

/** 基于 Room 3 `app_logs_config` 表的实时日志应用配置仓库。 */
public class RoomAppLogsConfigStore(
    private val database: MaiPanelDatabase,
) : AppLogsConfigStore {
    private val dao: AppLogsConfigDao
        get() = database.room.appLogsConfigDao()

    override val config: Flow<AppLogsConfig> =
        dao
            .observe()
            .map { row -> row?.toDomain() ?: AppLogsConfig() }
            .distinctUntilChanged()

    override suspend fun update(transform: (AppLogsConfig) -> AppLogsConfig) {
        database.room.withWriteTransaction {
            val current: AppLogsConfig = dao.get()?.toDomain() ?: AppLogsConfig()
            val next: AppLogsConfig = transform(current).normalized()
            if (next != current || dao.get() == null) {
                dao.upsert(AppLogsConfigEntity.fromDomain(next))
            }
        }
    }
}
