package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfig
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.apps.chat.StoredAppChatMessage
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

/** 内存实现的 [AppChatMessageStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppChatMessageStore(
    private val clock: Clock = SystemClock,
) : AppChatMessageStore {
    private val seqCounter: AtomicLong = AtomicLong(0L)
    private val buckets: ConcurrentHashMap<ProfileId, ProfileBucket> = ConcurrentHashMap()

    override fun observeMessages(profileId: ProfileId): Flow<List<AppChatMessageEntry>> = bucketFor(profileId).messagesFlow.asStateFlow()

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: AppChatMessageEntry,
        policy: DomainStoragePolicy,
    ): Boolean {
        val bucket: ProfileBucket = bucketFor(profileId)
        val normalized: AppChatMessageEntry = entry.copy(role = entry.role.trim().uppercase(), dedupKey = entry.effectiveDedupKey())
        return bucket.mutex.withLock {
            if (bucket.rows.any { row ->
                    row.entry.tabId == normalized.tabId && row.entry.effectiveDedupKey() == normalized.dedupKey
                }
            ) {
                return@withLock false
            }
            bucket.rows.add(StoredAppChatMessage(seq = seqCounter.incrementAndGet(), entry = normalized))
            trimLocked(bucket, policy)
            publishLocked(bucket)
            true
        }
    }

    override suspend fun mergeHistory(
        profileId: ProfileId,
        tabId: String,
        entries: List<AppChatMessageEntry>,
        policy: DomainStoragePolicy,
    ): Int {
        val bucket: ProfileBucket = bucketFor(profileId)
        return bucket.mutex.withLock {
            val existing: MutableSet<String> =
                bucket.rows
                    .filter { row -> row.entry.tabId == tabId }
                    .map { row -> row.entry.effectiveDedupKey() }
                    .toMutableSet()
            var inserted = 0
            entries.forEach { raw ->
                val normalized: AppChatMessageEntry =
                    raw.copy(tabId = tabId, fromHistory = true, role = raw.role.trim().uppercase()).let { item ->
                        item.copy(dedupKey = item.effectiveDedupKey())
                    }
                if (existing.add(normalized.dedupKey)) {
                    bucket.rows.add(StoredAppChatMessage(seq = seqCounter.incrementAndGet(), entry = normalized))
                    inserted += 1
                }
            }
            trimLocked(bucket, policy)
            publishLocked(bucket)
            inserted
        }
    }

    override suspend fun clearTab(
        profileId: ProfileId,
        tabId: String,
    ) {
        val bucket: ProfileBucket = bucketFor(profileId)
        bucket.mutex.withLock {
            bucket.rows.removeAll { row -> row.entry.tabId == tabId }
            publishLocked(bucket)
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
    ): List<StoredAppChatMessage> =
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
    ): List<StoredAppChatMessage> =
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
                val matching: List<StoredAppChatMessage> = filteredDesc(bucket, filter, respectExcluded = true)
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
            bucket.messagesFlow.value = emptyList()
        }
    }

    override suspend fun currentMessages(profileId: ProfileId): List<AppChatMessageEntry> =
        bucketFor(profileId).let { bucket -> bucket.mutex.withLock { bucket.messagesFlow.value } }

    private fun filteredDesc(
        bucket: ProfileBucket,
        filter: StorageRecordFilter,
        respectExcluded: Boolean,
    ): List<StoredAppChatMessage> {
        val normalized: StorageRecordFilter = filter.normalized()
        return bucket.rows
            .sortedWith(compareByDescending<StoredAppChatMessage> { it.entry.eventTimeEpochMillis }.thenByDescending { it.seq })
            .filter { stored ->
                if (respectExcluded && stored.seq in normalized.excludedSeqs) return@filter false
                val item: AppChatMessageEntry = stored.entry
                val startMillis: Long? = normalized.startEpochMillis
                val endMillis: Long? = normalized.endEpochMillis
                if (startMillis != null && item.eventTimeEpochMillis < startMillis) return@filter false
                if (endMillis != null && item.eventTimeEpochMillis > endMillis) return@filter false
                if (normalized.badges.isNotEmpty() && item.role.uppercase() !in normalized.badges) return@filter false
                if (normalized.query.isNotEmpty()) {
                    val matched: Boolean =
                        item.content.contains(normalized.query, ignoreCase = true) ||
                            item.senderName.contains(normalized.query, ignoreCase = true) ||
                            item.tabId.contains(normalized.query, ignoreCase = true) ||
                            item.role.contains(normalized.query, ignoreCase = true)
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
        val kept: List<StoredAppChatMessage> =
            bucket.rows
                .sortedWith(compareBy<StoredAppChatMessage> { it.entry.eventTimeEpochMillis }.thenBy { it.seq })
                .takeLast(policy.maxCount.coerceAtLeast(1))
        bucket.rows.clear()
        bucket.rows.addAll(kept)
    }

    private fun publishLocked(bucket: ProfileBucket) {
        bucket.messagesFlow.value =
            bucket.rows
                .sortedWith(compareBy<StoredAppChatMessage> { it.entry.eventTimeEpochMillis }.thenBy { it.seq })
                .map { it.entry }
    }

    private fun bucketFor(profileId: ProfileId): ProfileBucket = buckets.computeIfAbsent(profileId) { ProfileBucket() }

    private class ProfileBucket {
        val mutex: Mutex = Mutex()
        val rows: MutableList<StoredAppChatMessage> = ArrayList()
        val messagesFlow: MutableStateFlow<List<AppChatMessageEntry>> = MutableStateFlow(emptyList())
    }
}

/** 内存实现的 [AppChatConfigStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryAppChatConfigStore(
    initial: AppChatConfig = AppChatConfig(),
) : AppChatConfigStore {
    private val configFlow: MutableStateFlow<AppChatConfig> = MutableStateFlow(initial.normalized())
    private val tabsByProfile: ConcurrentHashMap<ProfileId, MutableStateFlow<List<AppChatVirtualTab>>> = ConcurrentHashMap()

    override val config: Flow<AppChatConfig> = configFlow.asStateFlow()

    override suspend fun updateConfig(transform: (AppChatConfig) -> AppChatConfig) {
        configFlow.update { current -> transform(current).normalized() }
    }

    override fun observeVirtualTabs(profileId: ProfileId): Flow<List<AppChatVirtualTab>> = tabFlowFor(profileId).asStateFlow()

    override suspend fun currentVirtualTabs(profileId: ProfileId): List<AppChatVirtualTab> = tabFlowFor(profileId).value

    override suspend fun upsertVirtualTab(
        profileId: ProfileId,
        tab: AppChatVirtualTab,
    ) {
        tabFlowFor(profileId).update { current ->
            (current.filterNot { it.id == tab.id } + tab)
                .sortedWith(compareBy<AppChatVirtualTab> { it.sortOrder }.thenBy { it.createdAtEpochMillis }.thenBy { it.id })
        }
    }

    override suspend fun deleteVirtualTab(
        profileId: ProfileId,
        tabId: String,
    ) {
        tabFlowFor(profileId).update { current -> current.filterNot { it.id == tabId } }
    }

    private fun tabFlowFor(profileId: ProfileId): MutableStateFlow<List<AppChatVirtualTab>> =
        tabsByProfile.computeIfAbsent(profileId) { MutableStateFlow(emptyList()) }
}
