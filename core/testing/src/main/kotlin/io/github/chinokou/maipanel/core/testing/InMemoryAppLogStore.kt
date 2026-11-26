package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogEntry
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfig
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigStore
import io.github.chinokou.maipanel.core.data.apps.logs.StoredAppLog
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** 内存实现的 [AppLogStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppLogStore(
    private val clock: Clock = SystemClock,
) : AppLogStore {
    private val seqCounter: AtomicLong = AtomicLong(0L)
    private val states: ConcurrentHashMap<ProfileId, ProfileBucket> = ConcurrentHashMap()

    override fun observeEntries(profileId: ProfileId): Flow<List<AppLogEntry>> = bucketFor(profileId).entriesFlow.asStateFlow()

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: AppLogEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        val bucket: ProfileBucket = bucketFor(profileId)
        val normalized: AppLogEntry = entry.copy(level = entry.level.trim().uppercase())
        return bucket.mutex.withLock {
            if (normalized.id.isNotBlank() &&
                bucket.rows.takeLast(LIVE_ID_DEDUP_WINDOW).any { stored ->
                    !stored.entry.fromSnapshot && stored.entry.id == normalized.id
                }
            ) {
                return@withLock false
            }
            bucket.rows.add(StoredAppLog(seq = seqCounter.incrementAndGet(), entry = normalized))
            trimLocked(bucket, policy)
            publishLocked(bucket)
            true
        }
    }

    override suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<AppLogEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val counts: MutableMap<Pair<Long, String>, Int> =
                bucket.rows
                    .groupingBy { stored -> stored.entry.eventMillis() to stored.entry.snapshotIdentity() }
                    .eachCount()
                    .toMutableMap()
            var inserted = 0
            entries.forEach { raw ->
                val normalized: AppLogEntry = raw.copy(level = raw.level.trim().uppercase())
                val key: Pair<Long, String> = normalized.eventMillis() to normalized.snapshotIdentity()
                val existing: Int = counts[key] ?: 0
                if (existing > 0) {
                    counts[key] = existing - 1
                } else {
                    bucket.rows.add(StoredAppLog(seq = seqCounter.incrementAndGet(), entry = normalized))
                    inserted += 1
                }
            }
            trimLocked(bucket, policy)
            publishLocked(bucket)
            inserted
        }
    }

    override suspend fun applyPolicy(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    ) {
        val bucket: ProfileBucket = bucketFor(profileId)
        bucket.mutex.withLock {
            trimLocked(bucket, policy)
            publishLocked(bucket)
        }
    }

    override suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StoredAppLog> {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            filteredDesc(bucket, filter, respectExcluded = false)
                .drop(offset.coerceAtLeast(0))
                .take(limit.coerceAtLeast(1))
        }
    }

    override suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): List<StoredAppLog> {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            filteredDesc(bucket, filter, respectExcluded = true).asReversed()
        }
    }

    override suspend fun countRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            filteredDesc(bucket, filter, respectExcluded = false).size
        }
    }

    override suspend fun queryTimeSpan(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val matching: List<StoredAppLog> = filteredDesc(bucket, filter, respectExcluded = true)
            if (matching.isEmpty()) return@withLock null
            StorageTimeSpan(
                earliestEpochMillis = matching.minOf { stored -> stored.entry.eventMillis() },
                latestEpochMillis = matching.maxOf { stored -> stored.entry.eventMillis() },
            )
        }
    }

    override suspend fun deleteMatching(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val toRemove: Set<Long> =
                filteredDesc(bucket, filter, respectExcluded = true)
                    .map { stored -> stored.seq }
                    .toSet()
            if (toRemove.isEmpty()) return@withLock 0
            val before: Int = bucket.rows.size
            bucket.rows.removeAll { stored -> stored.seq in toRemove }
            val removed: Int = before - bucket.rows.size
            if (removed > 0) {
                publishLocked(bucket)
            }
            removed
        }
    }

    override suspend fun deleteBySeqs(
        profileId: ProfileId,
        seqs: Set<Long>,
    ): Int {
        if (seqs.isEmpty()) return 0
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val before: Int = bucket.rows.size
            bucket.rows.removeAll { stored -> stored.seq in seqs }
            val removed: Int = before - bucket.rows.size
            if (removed > 0) {
                publishLocked(bucket)
            }
            removed
        }
    }

    override suspend fun clear(profileId: ProfileId) {
        val bucket: ProfileBucket = bucketFor(profileId)
        bucket.mutex.withLock {
            bucket.rows.clear()
            bucket.entriesFlow.value = emptyList()
        }
    }

    override suspend fun currentEntries(profileId: ProfileId): List<AppLogEntry> =
        bucketFor(profileId).let { bucket ->
            bucket.mutex.withLock { bucket.entriesFlow.value }
        }

    private fun filteredDesc(
        bucket: ProfileBucket,
        filter: StorageRecordFilter,
        respectExcluded: Boolean,
    ): List<StoredAppLog> {
        val normalized: StorageRecordFilter = filter.normalized()
        val sortedDesc: List<StoredAppLog> =
            bucket.rows.sortedWith(
                compareByDescending<StoredAppLog> { it.entry.eventMillis() }.thenByDescending { it.seq },
            )
        val startMillis: Long? = normalized.startEpochMillis
        val endMillis: Long? = normalized.endEpochMillis
        return sortedDesc.filter { stored ->
            if (respectExcluded && stored.seq in normalized.excludedSeqs) {
                return@filter false
            }
            val item: AppLogEntry = stored.entry
            val eventTime: Long = item.eventMillis()
            if (startMillis != null && eventTime < startMillis) {
                return@filter false
            }
            if (endMillis != null && eventTime > endMillis) {
                return@filter false
            }
            if (normalized.badges.isNotEmpty() && item.level.trim().uppercase() !in normalized.badges) {
                return@filter false
            }
            if (normalized.query.isNotEmpty()) {
                val matched: Boolean =
                    item.message.contains(normalized.query, ignoreCase = true) ||
                        item.module.contains(normalized.query, ignoreCase = true) ||
                        item.level.contains(normalized.query, ignoreCase = true) ||
                        item.moduleDisplayName.orEmpty().contains(normalized.query, ignoreCase = true)
                if (!matched) {
                    return@filter false
                }
            }
            true
        }
    }

    private fun trimLocked(
        bucket: ProfileBucket,
        policy: DomainStoragePolicy,
    ) {
        val cutoffMillis: Long =
            clock.now().toEpochMilli() - Duration.ofDays(policy.retentionDays.toLong()).toMillis()
        bucket.rows.removeAll { stored -> stored.entry.retentionMillis() < cutoffMillis }
        val ordered: List<StoredAppLog> =
            bucket.rows.sortedWith(
                compareBy<StoredAppLog> { it.entry.eventMillis() }.thenBy { it.seq },
            )
        val kept: List<StoredAppLog> = ordered.takeLast(policy.maxCount.coerceAtLeast(1))
        bucket.rows.clear()
        bucket.rows.addAll(kept)
    }

    private fun publishLocked(bucket: ProfileBucket) {
        bucket.entriesFlow.value =
            bucket.rows
                .sortedWith(compareBy<StoredAppLog> { it.entry.eventMillis() }.thenBy { it.seq })
                .map { stored -> stored.entry }
    }

    private fun bucketFor(profileId: ProfileId): ProfileBucket = states.computeIfAbsent(profileId) { ProfileBucket() }

    private class ProfileBucket {
        val mutex: Mutex = Mutex()
        val rows: MutableList<StoredAppLog> = ArrayList()
        val entriesFlow: MutableStateFlow<List<AppLogEntry>> = MutableStateFlow(emptyList())
    }

    private companion object {
        const val LIVE_ID_DEDUP_WINDOW: Int = 256
    }
}

/** 内存实现的 [AppLogsConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppLogsConfigStore(
    initial: AppLogsConfig = AppLogsConfig(),
) : AppLogsConfigStore {
    private val state: MutableStateFlow<AppLogsConfig> = MutableStateFlow(initial.normalized())

    override val config: Flow<AppLogsConfig> = state.asStateFlow()

    override suspend fun update(transform: (AppLogsConfig) -> AppLogsConfig) {
        state.update { current -> transform(current).normalized() }
    }
}
