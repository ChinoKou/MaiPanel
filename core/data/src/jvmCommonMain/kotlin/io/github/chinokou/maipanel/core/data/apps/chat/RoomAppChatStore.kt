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
 * 基于 Room 3 `app_chat_messages` 表的麦麦聊天消息仓库（docs/ARCHITECTURE.md §8）。
 *
 * 实时收发先更新内存快照并通过短时间窗合批落盘；删除实例时依赖外键级联清理数据并触发
 * [onProfileEvicted] 回收对应的实例私有媒体文件目录。
 */
public class RoomAppChatMessageStore(
    private val database: MaiPanelDatabase,
    private val clock: Clock,
    dispatchers: AppDispatchers,
    private val batchCoalesceMillis: Long = DEFAULT_BATCH_COALESCE_MILLIS,
    private val onProfileEvicted: (ProfileId) -> Unit = {},
) : AppChatMessageStore,
    AutoCloseable {
    private val dao: AppChatMessageDao
        get() = database.room.appChatMessageDao()

    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    private val states: ConcurrentHashMap<ProfileId, ProfileState> = ConcurrentHashMap()
    private val writerScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val writerStarted: AtomicBoolean = AtomicBoolean(false)
    private val hasEnqueued: AtomicBoolean = AtomicBoolean(false)
    private val closed: AtomicBoolean = AtomicBoolean(false)
    private val pendingWrites: Channel<QueuedChatMessage> =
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

    override fun observeMessages(profileId: ProfileId): Flow<List<AppChatMessageEntry>> {
        val state: ProfileState = stateFor(profileId)
        if (!state.loaded) {
            writerScope.launch {
                state.mutex.withLock {
                    ensureLoadedLocked(profileId, state, DEFAULT_POLICY)
                }
            }
        }
        return state.messagesFlow.asStateFlow()
    }

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: AppChatMessageEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        if (closed.get()) return false
        val normalized: AppChatMessageEntry = normalizeEntry(entry)
        val dedup: String = normalized.effectiveDedupKey()
        val state: ProfileState = stateFor(profileId)
        val accepted: Boolean =
            state.mutex.withLock {
                val current: List<AppChatMessageEntry> = ensureLoadedLocked(profileId, state, policy)
                if (current.any { existing -> existing.tabId == normalized.tabId && existing.effectiveDedupKey() == dedup }) {
                    return@withLock false
                }
                val cutoffMillis: Long = retentionCutoffMillis(policy)
                val updated: List<AppChatMessageEntry> =
                    (current + normalized)
                        .sortedBy { item -> item.eventTimeEpochMillis }
                        .filter { item -> item.recordedAtEpochMillis >= cutoffMillis }
                        .takeLast(policy.maxCount.coerceAtLeast(1))
                state.messagesFlow.value = updated
                true
            }
        if (!accepted) return false
        hasEnqueued.set(true)
        pendingWrites.trySend(QueuedChatMessage(profileId = profileId, entry = normalized, policy = policy))
        ensureWriterStarted()
        workSignal.trySend(Unit)
        return true
    }

    override suspend fun mergeHistory(
        profileId: ProfileId,
        tabId: String,
        entries: List<AppChatMessageEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        flush()
        val state: ProfileState = stateFor(profileId)
        return state.mutex.withLock {
            ensureLoadedLocked(profileId, state, policy)
            val normalized: List<AppChatMessageEntry> =
                entries.map { item -> normalizeEntry(item.copy(tabId = tabId, fromHistory = true)) }
            if (normalized.isEmpty()) return@withLock 0
            val cutoffMillis: Long = retentionCutoffMillis(policy)
            val inserted: Int =
                database.room.withWriteTransaction {
                    if (!profileDao.exists(profileId.value)) return@withWriteTransaction 0
                    val keys: List<String> = normalized.map { item -> item.effectiveDedupKey() }.distinct()
                    val existingKeys: MutableSet<String> = HashSet()
                    keys.chunked(SQL_IN_CHUNK_SIZE).forEach { chunk ->
                        existingKeys += dao.findExistingDedupKeys(profileId.value, tabId, chunk)
                    }
                    val toInsert: MutableList<AppChatMessageEntity> = ArrayList()
                    normalized.forEach { item ->
                        val key: String = item.effectiveDedupKey()
                        if (existingKeys.add(key)) {
                            toInsert += AppChatMessageEntity.fromEntry(profileId.value, item)
                        }
                    }
                    if (toInsert.isNotEmpty()) {
                        dao.insertAll(toInsert)
                    }
                    trimProfileLocked(profileId.value, cutoffMillis, policy.maxCount)
                    toInsert.size
                }
            state.messagesFlow.value = reloadBounded(profileId, policy)
            inserted
        }
    }

    override suspend fun clearTab(
        profileId: ProfileId,
        tabId: String,
    ) {
        flush()
        val state: ProfileState = stateFor(profileId)
        state.mutex.withLock {
            dao.deleteTab(profileId.value, tabId)
            state.loaded = true
            state.messagesFlow.value = reloadRecent(profileId, MAX_RELOAD_COUNT)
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
            state.messagesFlow.value = reloadBounded(profileId, policy)
        }
    }

    override suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StoredAppChatMessage> {
        flush()
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao
            .queryFilteredDesc(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasRoles = sql.hasRoles,
                roles = sql.roles,
                limit = limit.coerceAtLeast(1),
                offset = offset.coerceAtLeast(0),
            ).map(AppChatMessageEntity::toStored)
    }

    override suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): List<StoredAppChatMessage> {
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
                hasRoles = sql.hasRoles,
                roles = sql.roles,
            ).asSequence()
            .filter { row -> excluded.isEmpty() || row.seq !in excluded }
            .map(AppChatMessageEntity::toStored)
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
            hasRoles = sql.hasRoles,
            roles = sql.roles,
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
            val row: ChatTimeSpanRow =
                dao.queryTimeSpanFiltered(
                    profileId = profileId.value,
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasRoles = sql.hasRoles,
                    roles = sql.roles,
                ) ?: return null
            val earliest: Long = row.earliestMillis ?: return null
            val latest: Long = row.latestMillis ?: return null
            return StorageTimeSpan(earliestEpochMillis = earliest, latestEpochMillis = latest)
        }
        val rows: List<ChatSeqTimeRow> =
            dao.queryFilteredSeqTimes(
                profileId = profileId.value,
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasRoles = sql.hasRoles,
                roles = sql.roles,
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
                            hasRoles = sql.hasRoles,
                            roles = sql.roles,
                        )
                    } else {
                        val seqs: List<Long> =
                            dao
                                .queryFilteredSeqTimes(
                                    profileId = profileId.value,
                                    pattern = sql.pattern,
                                    startMillis = sql.startMillis,
                                    endMillis = sql.endMillis,
                                    hasRoles = sql.hasRoles,
                                    roles = sql.roles,
                                ).mapNotNull { row -> row.seq.takeIf { it !in normalized.excludedSeqs } }
                        seqs.chunked(SQL_IN_CHUNK_SIZE).sumOf { chunk ->
                            dao.deleteBySeqs(profileId.value, chunk)
                        }
                    }
                }
            if (removed > 0) {
                state.loaded = true
                state.messagesFlow.value = reloadRecent(profileId, MAX_RELOAD_COUNT)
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
                state.messagesFlow.value = reloadRecent(profileId, MAX_RELOAD_COUNT)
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
            state.messagesFlow.value = emptyList()
        }
    }

    override suspend fun currentMessages(profileId: ProfileId): List<AppChatMessageEntry> {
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
            val first: QueuedChatMessage = pendingWrites.tryReceive().getOrNull() ?: break
            val batch: MutableList<QueuedChatMessage> = ArrayList(MAX_BATCH_SIZE)
            batch.add(first)
            if (firstBatch && coalesceFirst) {
                delay(batchCoalesceMillis)
            }
            firstBatch = false
            while (batch.size < MAX_BATCH_SIZE) {
                val next: QueuedChatMessage = pendingWrites.tryReceive().getOrNull() ?: break
                batch.add(next)
            }
            total += batch.size
            writeBatchSafely(batch)
        }
        return total
    }

    private suspend fun writeBatchSafely(batch: List<QueuedChatMessage>) {
        if (batch.isEmpty()) return
        try {
            database.room.withWriteTransaction {
                val latestPolicyByProfile: MutableMap<ProfileId, DomainStoragePolicy> = LinkedHashMap()
                val addedByProfile: MutableMap<ProfileId, Int> = LinkedHashMap()
                val profileExistsCache: MutableMap<String, Boolean> = HashMap()
                val toInsert: MutableList<AppChatMessageEntity> = ArrayList(batch.size)

                batch.groupBy { it.profileId to it.entry.tabId }.forEach { (key, group) ->
                    val (profileId, tabId) = key
                    val alive: Boolean = profileExistsCache.getOrPut(profileId.value) { profileDao.exists(profileId.value) }
                    if (!alive) return@forEach
                    val dedupKeys: List<String> = group.map { it.entry.effectiveDedupKey() }.distinct()
                    val existingKeys: MutableSet<String> = HashSet()
                    dedupKeys.chunked(SQL_IN_CHUNK_SIZE).forEach { chunk ->
                        existingKeys += dao.findExistingDedupKeys(profileId.value, tabId, chunk)
                    }
                    group.forEach { queued ->
                        val dedupKey: String = queued.entry.effectiveDedupKey()
                        if (existingKeys.add(dedupKey)) {
                            toInsert += AppChatMessageEntity.fromEntry(profileId.value, queued.entry)
                            latestPolicyByProfile[profileId] = queued.policy
                            addedByProfile[profileId] = (addedByProfile[profileId] ?: 0) + 1
                        }
                    }
                }
                if (toInsert.isNotEmpty()) {
                    dao.insertAll(toInsert)
                }
                addedByProfile.forEach { (profileId, added) ->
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
                        state.messagesFlow.value = emptyList()
                    }
                }
                runCatching { onProfileEvicted(removed) }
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
    ): List<AppChatMessageEntry> {
        if (!state.loaded) {
            val loaded: List<AppChatMessageEntry> = reloadBounded(profileId, policy)
            state.loaded = true
            state.messagesFlow.value = loaded
            return loaded
        }
        return state.messagesFlow.value
    }

    private suspend fun reloadBounded(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    ): List<AppChatMessageEntry> =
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
    ): List<AppChatMessageEntry> =
        dao
            .loadRecentDesc(profileId = profileId.value, limit = limit.coerceAtLeast(1))
            .asReversed()
            .map { row -> row.toStored().entry }

    private fun stateFor(profileId: ProfileId): ProfileState =
        states.computeIfAbsent(profileId) {
            ProfileState(
                mutex = Mutex(),
                messagesFlow = MutableStateFlow(emptyList()),
                writesSinceTrim = AtomicInteger(0),
                loaded = false,
            )
        }

    private fun retentionCutoffMillis(policy: DomainStoragePolicy): Long =
        clock.now().toEpochMilli() - Duration.ofDays(policy.retentionDays.toLong()).toMillis()

    private fun normalizeEntry(entry: AppChatMessageEntry): AppChatMessageEntry =
        entry.copy(
            role = entry.role.trim().uppercase(),
            dedupKey = entry.effectiveDedupKey(),
        )

    private fun toSqlFilter(filter: StorageRecordFilter): SqlFilterParams {
        val normalized: StorageRecordFilter = filter.normalized()
        val pattern: String? = normalized.query.takeIf { it.isNotEmpty() }?.let { "%${escapeLike(it)}%" }
        val roles: List<String> = normalized.badges.toList()
        return SqlFilterParams(
            pattern = pattern,
            startMillis = normalized.startEpochMillis,
            endMillis = normalized.endEpochMillis,
            hasRoles = if (roles.isEmpty()) 0 else 1,
            roles = roles.ifEmpty { UNUSED_SQL_LIST },
        )
    }

    private fun escapeLike(raw: String): String = raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private data class SqlFilterParams(
        val pattern: String?,
        val startMillis: Long?,
        val endMillis: Long?,
        val hasRoles: Int,
        val roles: List<String>,
    )

    private data class ProfileState(
        val mutex: Mutex,
        val messagesFlow: MutableStateFlow<List<AppChatMessageEntry>>,
        val writesSinceTrim: AtomicInteger,
        var loaded: Boolean,
    )

    private data class QueuedChatMessage(
        val profileId: ProfileId,
        val entry: AppChatMessageEntry,
        val policy: DomainStoragePolicy,
    )

    private companion object {
        val DEFAULT_POLICY: DomainStoragePolicy = DomainStoragePolicy(retentionDays = 30, maxCount = 5_000)
        const val TRIM_HYSTERESIS: Int = 32
        const val MAX_RELOAD_COUNT: Int = 10_000
        const val DEFAULT_QUEUE_CAPACITY: Int = 512
        const val MAX_BATCH_SIZE: Int = 32
        const val DEFAULT_BATCH_COALESCE_MILLIS: Long = 50L
        const val SQL_IN_CHUNK_SIZE: Int = 400
        val UNUSED_SQL_LIST: List<String> = listOf("__unused__")
    }
}

/** 基于 Room 3 `app_chat_config` 与 `app_chat_virtual_tabs` 表的麦麦聊天配置仓库。 */
public class RoomAppChatConfigStore(
    private val database: MaiPanelDatabase,
) : AppChatConfigStore {
    private val configDao: AppChatConfigDao
        get() = database.room.appChatConfigDao()

    private val virtualTabDao: AppChatVirtualTabDao
        get() = database.room.appChatVirtualTabDao()

    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    override val config: Flow<AppChatConfig> =
        configDao
            .observe()
            .map { row -> row?.toDomain() ?: AppChatConfig() }
            .distinctUntilChanged()

    override suspend fun updateConfig(transform: (AppChatConfig) -> AppChatConfig) {
        database.room.withWriteTransaction {
            val existing: AppChatConfigEntity? = configDao.get()
            val current: AppChatConfig = existing?.toDomain() ?: AppChatConfig()
            val next: AppChatConfig = transform(current).normalized()
            if (next != current || existing == null) {
                configDao.upsert(AppChatConfigEntity.fromDomain(next))
            }
        }
    }

    override fun observeVirtualTabs(profileId: ProfileId): Flow<List<AppChatVirtualTab>> =
        virtualTabDao
            .observeForProfile(profileId.value)
            .map { rows -> rows.map(AppChatVirtualTabEntity::toDomain) }
            .distinctUntilChanged()

    override suspend fun currentVirtualTabs(profileId: ProfileId): List<AppChatVirtualTab> =
        virtualTabDao.listForProfile(profileId.value).map(AppChatVirtualTabEntity::toDomain)

    override suspend fun upsertVirtualTab(
        profileId: ProfileId,
        tab: AppChatVirtualTab,
    ) {
        database.room.withWriteTransaction {
            if (!profileDao.exists(profileId.value)) return@withWriteTransaction
            virtualTabDao.upsert(AppChatVirtualTabEntity.fromDomain(profileId.value, tab))
        }
    }

    override suspend fun deleteVirtualTab(
        profileId: ProfileId,
        tabId: String,
    ) {
        virtualTabDao.delete(profileId.value, tabId)
    }
}
