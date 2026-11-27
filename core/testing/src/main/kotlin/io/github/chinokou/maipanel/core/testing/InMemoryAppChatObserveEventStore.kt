package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventStore
import io.github.chinokou.maipanel.core.data.apps.chat.StoredAppChatObserveEvent
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** 内存实现的 [AppChatObserveEventStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppChatObserveEventStore(
    private val clock: Clock = SystemClock,
) : AppChatObserveEventStore {
    private val seqCounter: AtomicLong = AtomicLong(0L)
    private val buckets: ConcurrentHashMap<ProfileId, ProfileBucket> = ConcurrentHashMap()

    override fun observeEvents(profileId: ProfileId): Flow<List<AppChatObserveEventEntry>> = bucketFor(profileId).eventsFlow.asStateFlow()

    override suspend fun appendOrUpdateLive(
        profileId: ProfileId,
        entry: AppChatObserveEventEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        val bucket: ProfileBucket = bucketFor(profileId)
        val normalized: AppChatObserveEventEntry =
            entry.copy(badge = entry.badge.trim().uppercase(), dedupKey = entry.effectiveDedupKey())
        return bucket.mutex.withLock {
            val changed: Boolean = upsertRowLocked(bucket, normalized)
            if (!changed) return@withLock false
            trimLocked(bucket, policy)
            publishLocked(bucket)
            true
        }
    }

    override suspend fun mergeBatch(
        profileId: ProfileId,
        entries: List<AppChatObserveEventEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            var count = 0
            entries.forEach { raw ->
                val normalized: AppChatObserveEventEntry =
                    raw.copy(badge = raw.badge.trim().uppercase(), dedupKey = raw.effectiveDedupKey())
                if (upsertRowLocked(bucket, normalized)) {
                    count += 1
                }
            }
            trimLocked(bucket, policy)
            publishLocked(bucket)
            count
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
    ): List<StoredAppChatObserveEvent> =
        bucketFor(profileId).let { bucket ->
            bucket.mutex.withLock {
                filteredDesc(bucket, filter, respectExcluded = false)
                    .drop(offset.coerceAtLeast(0))
                    .take(limit.coerceAtLeast(1))
            }
        }

    override suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): List<StoredAppChatObserveEvent> =
        bucketFor(profileId).let { bucket ->
            bucket.mutex.withLock {
                filteredDesc(bucket, filter, respectExcluded = true).asReversed()
            }
        }

    override suspend fun countRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int =
        bucketFor(profileId).let { bucket ->
            bucket.mutex.withLock {
                filteredDesc(bucket, filter, respectExcluded = false).size
            }
        }

    override suspend fun queryTimeSpan(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? =
        bucketFor(profileId).let { bucket ->
            bucket.mutex.withLock {
                val matching: List<StoredAppChatObserveEvent> = filteredDesc(bucket, filter, respectExcluded = true)
                if (matching.isEmpty()) return@withLock null
                StorageTimeSpan(
                    earliestEpochMillis = matching.minOf { it.entry.eventTimeEpochMillis },
                    latestEpochMillis = matching.maxOf { it.entry.eventTimeEpochMillis },
                )
            }
        }

    override suspend fun deleteMatching(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val targets: Set<Long> = filteredDesc(bucket, filter, respectExcluded = true).map { it.seq }.toSet()
            if (targets.isEmpty()) return@withLock 0
            val before: Int = bucket.rows.size
            bucket.rows.removeAll { it.seq in targets }
            val removed: Int = before - bucket.rows.size
            if (removed > 0) publishLocked(bucket)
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
            bucket.rows.removeAll { it.seq in seqs }
            val removed: Int = before - bucket.rows.size
            if (removed > 0) publishLocked(bucket)
            removed
        }
    }

    override suspend fun clear(profileId: ProfileId) {
        val bucket: ProfileBucket = bucketFor(profileId)
        bucket.mutex.withLock {
            bucket.rows.clear()
            bucket.eventsFlow.value = emptyList()
        }
    }

    override suspend fun currentEvents(profileId: ProfileId): List<AppChatObserveEventEntry> =
        bucketFor(profileId).let { bucket -> bucket.mutex.withLock { bucket.eventsFlow.value } }

    private fun upsertRowLocked(
        bucket: ProfileBucket,
        incoming: AppChatObserveEventEntry,
    ): Boolean {
        val key: String = incoming.effectiveDedupKey()
        val index: Int = bucket.rows.indexOfFirst { it.entry.effectiveDedupKey() == key }
        if (index < 0) {
            bucket.rows.add(StoredAppChatObserveEvent(seq = seqCounter.incrementAndGet(), entry = incoming))
            return true
        }
        val existing: StoredAppChatObserveEvent = bucket.rows[index]
        if (!incoming.isUpsertablePlannerRecord()) return false
        if (existing.entry.eventType == "planner.finalized" && incoming.eventType != "planner.finalized") return false
        if (incoming.serverEventId < existing.entry.serverEventId) return false
        bucket.rows[index] = existing.copy(entry = incoming)
        return true
    }

    private fun filteredDesc(
        bucket: ProfileBucket,
        filter: StorageRecordFilter,
        respectExcluded: Boolean,
    ): List<StoredAppChatObserveEvent> {
        val normalized: StorageRecordFilter = filter.normalized()
        return bucket.rows
            .sortedWith(
                compareByDescending<StoredAppChatObserveEvent> { it.entry.eventTimeEpochMillis }.thenByDescending { it.seq },
            ).filter { stored ->
                if (respectExcluded && stored.seq in normalized.excludedSeqs) return@filter false
                val item: AppChatObserveEventEntry = stored.entry
                val startMillis: Long? = normalized.startEpochMillis
                val endMillis: Long? = normalized.endEpochMillis
                if (startMillis != null && item.eventTimeEpochMillis < startMillis) return@filter false
                if (endMillis != null && item.eventTimeEpochMillis > endMillis) return@filter false
                if (normalized.badges.isNotEmpty() && item.badge.uppercase() !in normalized.badges) return@filter false
                if (normalized.query.isNotEmpty()) {
                    val matched: Boolean =
                        item.summary.contains(normalized.query, ignoreCase = true) ||
                            item.sessionName.contains(normalized.query, ignoreCase = true) ||
                            item.sessionId.contains(normalized.query, ignoreCase = true) ||
                            item.eventType.contains(normalized.query, ignoreCase = true) ||
                            item.badge.contains(normalized.query, ignoreCase = true)
                    if (!matched) return@filter false
                }
                true
            }
    }

    private fun trimLocked(
        bucket: ProfileBucket,
        policy: DomainStoragePolicy,
    ) {
        val cutoffMillis: Long = clock.now().toEpochMilli() - Duration.ofDays(policy.retentionDays.toLong()).toMillis()
        bucket.rows.removeAll { it.entry.recordedAtEpochMillis < cutoffMillis }
        val kept: List<StoredAppChatObserveEvent> =
            bucket.rows
                .sortedWith(compareBy<StoredAppChatObserveEvent> { it.entry.eventTimeEpochMillis }.thenBy { it.seq })
                .takeLast(policy.maxCount.coerceAtLeast(1))
        bucket.rows.clear()
        bucket.rows.addAll(kept)
    }

    private fun publishLocked(bucket: ProfileBucket) {
        bucket.eventsFlow.value =
            bucket.rows
                .sortedWith(compareBy<StoredAppChatObserveEvent> { it.entry.eventTimeEpochMillis }.thenBy { it.seq })
                .map { it.entry }
    }

    private fun bucketFor(profileId: ProfileId): ProfileBucket = buckets.computeIfAbsent(profileId) { ProfileBucket() }

    private class ProfileBucket {
        val mutex: Mutex = Mutex()
        val rows: MutableList<StoredAppChatObserveEvent> = ArrayList()
        val eventsFlow: MutableStateFlow<List<AppChatObserveEventEntry>> = MutableStateFlow(emptyList())
    }
}
