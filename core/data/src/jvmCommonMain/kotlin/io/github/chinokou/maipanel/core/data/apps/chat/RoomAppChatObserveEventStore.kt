package io.github.chinokou.maipanel.core.data.apps.chat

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
import kotlinx.coroutines.flow.drop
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
 * 基于 Room 3 `app_chat_observe_events` 表的聊天流实时观察事件仓库（docs/ARCHITECTURE.md §8）。
 *
 * 同一 `(session_id, run_id, cycle_id)` 的 `planner.progress` / `planner.finalized` 按 `dedup_key`
 * 原地覆盖更新且防止旧进度回滚已完成轮次，避免一轮规划产生数十条冗余记录。
 */
public class RoomAppChatObserveEventStore(
    private val database: MaiPanelDatabase,
    private val clock: Clock,
    dispatchers: AppDispatchers,
    private val batchCoalesceMillis: Long = DEFAULT_BATCH_COALESCE_MILLIS,
) : AppChatObserveEventStore,
    AutoCloseable {
    private val dao: AppChatObserveEventDao
        get() = database.room.appChatObserveEventDao()

    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    private val states: ConcurrentHashMap<ProfileId, ProfileState> = ConcurrentHashMap()
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val writerStarted: AtomicBoolean = AtomicBoolean(false)
    private val hasEnqueued: AtomicBoolean = AtomicBoolean(false)
    private val closed: AtomicBoolean = AtomicBoolean(false)
    private val pendingWrites: Channel<QueuedObserveEvent> =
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

    override fun observeEvents(profileId: ProfileId): Flow<List<AppChatObserveEventEntry>> {
        val state: ProfileState = stateFor(profileId)
        if (!state.loaded) {
            writerScope.launch {
                state.mutex.withLock {
                    ensureLoadedLocked(profileId, state, DEFAULT_POLICY)
                }
            }
        }
        return state.eventsFlow.asStateFlow()
    }

    override suspend fun appendOrUpdateLive(
        profileId: ProfileId,
        entry: AppChatObserveEventEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        if (closed.get()) return false
        val normalized: AppChatObserveEventEntry = normalizeEntry(entry)
        val dedupKey: String = normalized.effectiveDedupKey()
        val state: ProfileState = stateFor(profileId)
        val accepted: Boolean =
            state.mutex.withLock {
                val current: List<AppChatObserveEventEntry> = ensureLoadedLocked(profileId, state, policy)
                val existingIndex: Int = current.indexOfFirst { item -> item.effectiveDedupKey() == dedupKey }
                if (existingIndex >= 0) {
                    val existing: AppChatObserveEventEntry = current[existingIndex]
                    if (!shouldReplaceExisting(existing = existing, incoming = normalized)) {
                        return@withLock false
                    }
                    val mutable: MutableList<AppChatObserveEventEntry> = current.toMutableList()
                    mutable[existingIndex] = normalized
                    val cutoffMillis: Long = retentionCutoffMillis(policy)
                    state.eventsFlow.value =
                        mutable
                            .filter { item -> item.recordedAtEpochMillis >= cutoffMillis }
                            .takeLast(policy.maxCount.coerceAtLeast(1))
                    true
                } else {
                    val cutoffMillis: Long = retentionCutoffMillis(policy)
                    state.eventsFlow.value =
                        (current + normalized)
                            .sortedBy { item -> item.eventTimeEpochMillis }
                            .filter { item -> item.recordedAtEpochMillis >= cutoffMillis }
                            .takeLast(policy.maxCount.coerceAtLeast(1))
                    true
                }
            }
        if (!accepted) return false
        hasEnqueued.set(true)
        pendingWrites.trySend(QueuedObserveEvent(profileId = profileId, entry = normalized, policy = policy))
        ensureWriterStarted()
        workSignal.trySend(Unit)
        return true
    }

    override suspend fun mergeBatch(
        profileId: ProfileId,
        entries: List<AppChatObserveEventEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            ensureLoadedLocked(profileId, state, policy)
            if (entries.isEmpty()) return@withLock 0
            val normalized: List<AppChatObserveEventEntry> = entries.map(::normalizeEntry)
            val cutoffMillis: Long = retentionCutoffMillis(policy)
            val written: Int =
                database.room.withWriteTransaction {
                    if (!profileDao.exists(profileId.value)) return@withWriteTransaction 0
                    val count: Int = upsertEntriesLocked(profileId.value, normalized)
                    trimProfileLocked(profileId.value, cutoffMillis, policy.maxCount)
                    count
                }
            state.eventsFlow.value = reloadBounded(profileId, policy)
            written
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
                trimProfileLocked(profileId.value, cutoffMillis, policy.maxCount)
            }
            state.eventsFlow.value = reloadBounded(profileId, policy)
        }
    }

    override suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StoredAppChatObserveEvent> {
        flush()
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao
            .queryFilteredDesc(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasBadges = sql.hasBadges,
                badges = sql.badges,
                limit = limit.coerceAtLeast(1),
                offset = offset.coerceAtLeast(0),
            ).map(AppChatObserveEventEntity::toStored)
    }

    override suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): List<StoredAppChatObserveEvent> {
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
                hasBadges = sql.hasBadges,
                badges = sql.badges,
            ).asSequence()
            .filter { row -> excluded.isEmpty() || row.seq !in excluded }
            .map(AppChatObserveEventEntity::toStored)
            .toList()
    }

    override suspend fun countRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        flush()
        if (!filter.hasCriteria) return dao.countAll(profileId.value)
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao.countFiltered(
            profileId = profileId.value,
            pattern = sql.pattern,
            startMillis = sql.startMillis,
            endMillis = sql.endMillis,
            hasBadges = sql.hasBadges,
            badges = sql.badges,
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
            val row: ChatObserveTimeSpanRow =
                dao.queryTimeSpanFiltered(
                    profileId = profileId.value,
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasBadges = sql.hasBadges,
                    badges = sql.badges,
                ) ?: return null
            val earliest: Long = row.earliestMillis ?: return null
            val latest: Long = row.latestMillis ?: return null
            return StorageTimeSpan(earliestEpochMillis = earliest, latestEpochMillis = latest)
        }
        val rows: List<ChatObserveSeqTimeRow> =
            dao.queryFilteredSeqTimes(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasBadges = sql.hasBadges,
                badges = sql.badges,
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
        return StorageTimeSpan(
            earliestEpochMillis = earliest ?: return null,
            latestEpochMillis = latest ?: return null,
        )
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
                            hasBadges = sql.hasBadges,
                            badges = sql.badges,
                        )
                    } else {
                        val seqs: List<Long> =
                            dao
                                .queryFilteredSeqTimes(
                                    profileId = profileId.value,
                                    pattern = sql.pattern,
                                    startMillis = sql.startMillis,
                                    endMillis = sql.endMillis,
                                    hasBadges = sql.hasBadges,
                                    badges = sql.badges,
                                ).mapNotNull { row -> row.seq.takeIf { it !in normalized.excludedSeqs } }
                        seqs.chunked(SQL_IN_CHUNK_SIZE).sumOf { chunk ->
                            dao.deleteBySeqs(profileId.value, chunk)
                        }
                    }
                }
            if (removed > 0) {
                state.loaded = true
                state.eventsFlow.value = reloadRecent(profileId, MAX_RELOAD_COUNT)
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
                    seqs.chunked(SQL_IN_CHUNK_SIZE).sumOf { chunk ->
                        dao.deleteBySeqs(profileId.value, chunk)
                    }
                }
            if (removed > 0) {
                state.loaded = true
                state.eventsFlow.value = reloadRecent(profileId, MAX_RELOAD_COUNT)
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
            state.eventsFlow.value = emptyList()
        }
    }

    override suspend fun currentEvents(profileId: ProfileId): List<AppChatObserveEventEntry> {
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            ensureLoadedLocked(profileId, state, DEFAULT_POLICY)
        }
    }

    override suspend fun flush() {
        if (!hasEnqueued.get() && !writerStarted.get()) return
        val signal = CompletableDeferred<Unit>()
        if (flushRequests.trySend(signal).isFailure) return
        ensureWriterStarted()
        workSignal.trySend(Unit)
        signal.await()
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        if (hasEnqueued.get() || writerStarted.get()) {
            runBlocking { flush() }
        }
        pendingWrites.close()
        flushRequests.close()
        workSignal.close()
        writerScope.cancel()
    }

    private fun ensureWriterStarted() {
        if (!writerStarted.compareAndSet(false, true)) return
        writerScope.launch { runWriterLoop() }
    }

    private suspend fun runWriterLoop() {
        while (writerScope.isActive) {
            val pendingFlushes: MutableList<CompletableDeferred<Unit>> = mutableListOf()
            while (true) {
                val signal: CompletableDeferred<Unit> = flushRequests.tryReceive().getOrNull() ?: break
                pendingFlushes.add(signal)
            }
            val drained: Int =
                drainAvailableBatches(coalesceFirst = pendingFlushes.isEmpty() && batchCoalesceMillis > 0L)
            pendingFlushes.forEach { deferred -> deferred.complete(Unit) }

            if (closed.get() && drained == 0 && pendingFlushes.isEmpty()) {
                val remaining: Int = drainAvailableBatches(coalesceFirst = false)
                while (true) {
                    val signal: CompletableDeferred<Unit> = flushRequests.tryReceive().getOrNull() ?: break
                    signal.complete(Unit)
                }
                if (remaining == 0) break
            } else if (drained == 0 && pendingFlushes.isEmpty()) {
                workSignal.receiveCatching().getOrNull() ?: break
            }
        }
    }

    private suspend fun drainAvailableBatches(coalesceFirst: Boolean): Int {
        var total = 0
        var firstBatch = true
        while (true) {
            val first: QueuedObserveEvent = pendingWrites.tryReceive().getOrNull() ?: break
            val batch: MutableList<QueuedObserveEvent> = ArrayList(MAX_BATCH_SIZE)
            batch.add(first)
            if (firstBatch && coalesceFirst) {
                delay(batchCoalesceMillis)
            }
            firstBatch = false
            while (batch.size < MAX_BATCH_SIZE) {
                val next: QueuedObserveEvent = pendingWrites.tryReceive().getOrNull() ?: break
                batch.add(next)
            }
            total += batch.size
            writeBatchSafely(batch)
        }
        return total
    }

    private suspend fun writeBatchSafely(batch: List<QueuedObserveEvent>) {
        if (batch.isEmpty()) return
        try {
            database.room.withWriteTransaction {
                val latestPolicyByProfile: MutableMap<ProfileId, DomainStoragePolicy> = LinkedHashMap()
                val addedByProfile: MutableMap<ProfileId, Int> = LinkedHashMap()
                batch.groupBy { it.profileId }.forEach { (profileId, items) ->
                    if (!profileDao.exists(profileId.value)) return@forEach
                    val entries: List<AppChatObserveEventEntry> = items.map { it.entry }
                    val written: Int = upsertEntriesLocked(profileId.value, entries)
                    latestPolicyByProfile[profileId] = items.last().policy
                    addedByProfile[profileId] = written
                }
                addedByProfile.forEach { (profileId, added) ->
                    if (added <= 0) return@forEach
                    val state: ProfileState = stateFor(profileId)
                    val policy: DomainStoragePolicy = latestPolicyByProfile[profileId] ?: DEFAULT_POLICY
                    if (state.writesSinceTrim.addAndGet(added) >= TRIM_HYSTERESIS) {
                        state.writesSinceTrim.set(0)
                        trimProfileLocked(profileId.value, retentionCutoffMillis(policy), policy.maxCount)
                    }
                }
            }
        } catch (_: Throwable) {
            // 数据库已关闭或写入异常时放弃本批，不中断后台写线程。
        }
    }

    private suspend fun upsertEntriesLocked(
        profileId: String,
        entries: List<AppChatObserveEventEntry>,
    ): Int {
        if (entries.isEmpty()) return 0
        // 同批按 dedupKey 先合拢，仅保留最新版本的记录
        val collapsed: LinkedHashMap<String, AppChatObserveEventEntry> = LinkedHashMap()
        entries.forEach { entry ->
            val key: String = entry.effectiveDedupKey()
            val prev: AppChatObserveEventEntry? = collapsed[key]
            if (prev == null || shouldReplaceExisting(existing = prev, incoming = entry)) {
                collapsed[key] = entry
            }
        }
        val keys: List<String> = collapsed.keys.toList()
        val existingByKey: MutableMap<String, ChatObserveDedupSeqRow> = HashMap()
        keys.chunked(SQL_IN_CHUNK_SIZE).forEach { chunk ->
            dao.findByDedupKeys(profileId, chunk).forEach { row ->
                existingByKey[row.dedupKey] = row
            }
        }
        val toInsert: MutableList<AppChatObserveEventEntity> = ArrayList()
        val toUpdate: MutableList<AppChatObserveEventEntity> = ArrayList()
        collapsed.forEach { (key, entry) ->
            val existing: ChatObserveDedupSeqRow? = existingByKey[key]
            if (existing == null) {
                toInsert += AppChatObserveEventEntity.fromEntry(profileId = profileId, entry = entry)
            } else if (entry.isUpsertablePlannerRecord() &&
                shouldReplaceDbRow(existing = existing, incoming = entry)
            ) {
                toUpdate += AppChatObserveEventEntity.fromEntry(profileId = profileId, entry = entry, seq = existing.seq)
            }
        }
        if (toInsert.isNotEmpty()) {
            dao.insertAll(toInsert)
        }
        if (toUpdate.isNotEmpty()) {
            dao.upsertAll(toUpdate)
        }
        return toInsert.size + toUpdate.size
    }

    private fun shouldReplaceExisting(
        existing: AppChatObserveEventEntry,
        incoming: AppChatObserveEventEntry,
    ): Boolean {
        if (!incoming.isUpsertablePlannerRecord()) return false
        if (existing.eventType == EVENT_PLANNER_FINALIZED && incoming.eventType != EVENT_PLANNER_FINALIZED) {
            return false
        }
        return incoming.serverEventId >= existing.serverEventId
    }

    private fun shouldReplaceDbRow(
        existing: ChatObserveDedupSeqRow,
        incoming: AppChatObserveEventEntry,
    ): Boolean {
        if (existing.eventType == EVENT_PLANNER_FINALIZED && incoming.eventType != EVENT_PLANNER_FINALIZED) {
            return false
        }
        return incoming.serverEventId >= existing.serverEventId
    }

    private suspend fun evictDeletedProfiles(alive: Set<String>) {
        val tracked: Set<ProfileId> = states.keys.toSet()
        tracked
            .filter { id -> id.value !in alive }
            .forEach { removed ->
                val state: ProfileState? = states.remove(removed)
                if (state != null) {
                    state.mutex.withLock {
                        state.loaded = false
                        state.writesSinceTrim.set(0)
                        state.eventsFlow.value = emptyList()
                    }
                }
            }
    }

    private suspend fun trimProfileLocked(
        profileId: String,
        minTimeMillis: Long,
        maxCount: Int,
    ) {
        dao.deleteOlderThan(profileId, minTimeMillis)
        dao.trimToLimit(profileId, maxCount.coerceAtLeast(1))
    }

    private suspend fun ensureLoadedLocked(
        profileId: ProfileId,
        state: ProfileState,
        policy: DomainStoragePolicy,
    ): List<AppChatObserveEventEntry> {
        if (!state.loaded) {
            val loaded: List<AppChatObserveEventEntry> = reloadBounded(profileId, policy)
            state.loaded = true
            state.eventsFlow.value = loaded
            return loaded
        }
        return state.eventsFlow.value
    }

    private suspend fun reloadBounded(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    ): List<AppChatObserveEventEntry> =
        dao
            .loadBoundedDesc(
                profileId = profileId.value,
                cutoffMillis = retentionCutoffMillis(policy),
                limit = policy.maxCount.coerceAtLeast(1),
            ).asReversed()
            .map { row -> row.toStored().entry }

    private suspend fun reloadRecent(
        profileId: ProfileId,
        limit: Int,
    ): List<AppChatObserveEventEntry> =
        dao
            .loadRecentDesc(profileId = profileId.value, limit = limit.coerceAtLeast(1))
            .asReversed()
            .map { row -> row.toStored().entry }

    private fun stateFor(profileId: ProfileId): ProfileState =
        states.computeIfAbsent(profileId) {
            ProfileState(
                mutex = Mutex(),
                eventsFlow = MutableStateFlow(emptyList()),
                writesSinceTrim = AtomicInteger(0),
                loaded = false,
            )
        }

    private fun retentionCutoffMillis(policy: DomainStoragePolicy): Long =
        clock.now().toEpochMilli() - Duration.ofDays(policy.retentionDays.toLong()).toMillis()

    private fun normalizeEntry(entry: AppChatObserveEventEntry): AppChatObserveEventEntry =
        entry.copy(
            badge = entry.badge.trim().uppercase(),
            dedupKey = entry.effectiveDedupKey(),
        )

    private fun toSqlFilter(filter: StorageRecordFilter): SqlFilterParams {
        val normalized: StorageRecordFilter = filter.normalized()
        val pattern: String? = normalized.query.takeIf { it.isNotEmpty() }?.let { "%${escapeLike(it)}%" }
        val badges: List<String> = normalized.badges.toList()
        return SqlFilterParams(
            pattern = pattern,
            startMillis = normalized.startEpochMillis,
            endMillis = normalized.endEpochMillis,
            hasBadges = if (badges.isEmpty()) 0 else 1,
            badges = badges.ifEmpty { UNUSED_SQL_LIST },
        )
    }

    private fun escapeLike(raw: String): String = raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private data class SqlFilterParams(
        val pattern: String?,
        val startMillis: Long?,
        val endMillis: Long?,
        val hasBadges: Int,
        val badges: List<String>,
    )

    private data class ProfileState(
        val mutex: Mutex,
        val eventsFlow: MutableStateFlow<List<AppChatObserveEventEntry>>,
        val writesSinceTrim: AtomicInteger,
        var loaded: Boolean,
    )

    private data class QueuedObserveEvent(
        val profileId: ProfileId,
        val entry: AppChatObserveEventEntry,
        val policy: DomainStoragePolicy,
    )

    private companion object {
        val DEFAULT_POLICY: DomainStoragePolicy = DomainStoragePolicy(retentionDays = 7, maxCount = 5_000)
        const val EVENT_PLANNER_FINALIZED: String = "planner.finalized"
        const val TRIM_HYSTERESIS: Int = 64
        const val MAX_RELOAD_COUNT: Int = 10_000
        const val DEFAULT_QUEUE_CAPACITY: Int = 1_024
        const val MAX_BATCH_SIZE: Int = 64
        const val DEFAULT_BATCH_COALESCE_MILLIS: Long = 50L
        const val SQL_IN_CHUNK_SIZE: Int = 400
        val UNUSED_SQL_LIST: List<String> = listOf("__unused__")
    }
}
