package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainHandler
import io.github.chinokou.maipanel.core.data.storage.StorageDomainSummary
import io.github.chinokou.maipanel.core.data.storage.StorageExportRecord
import io.github.chinokou.maipanel.core.data.storage.StorageFilterCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageRecordView
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 通用内存 [StorageDomainHandler] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 用于会话清理、存储目录编排及设置页面的纯 JVM 测试，不依赖具体业务功能模块。
 */
public class InMemoryStorageDomainHandler(
    override val domainId: String = "test-domain",
    override val scope: StorageScopeKind = StorageScopeKind.PerProfile,
    override val capabilities: StorageRetentionCapabilities = StorageRetentionCapabilities(),
    override val filterCapabilities: StorageFilterCapabilities =
        StorageFilterCapabilities(badgeOptions = listOf("DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL")),
) : StorageDomainHandler {
    private val mutex: Mutex = Mutex()
    private val recordsByKey: MutableMap<String, MutableList<StorageRecordView>> = HashMap()
    private val appliedPoliciesList: MutableList<Pair<ProfileId?, DomainStoragePolicy>> = ArrayList()
    private var nextSeq: Long = 1L

    public val appliedPolicies: List<Pair<ProfileId?, DomainStoragePolicy>>
        get() = appliedPoliciesList.toList()

    public suspend fun seed(
        profileId: ProfileId?,
        summary: String,
        timestampEpochMillis: Long = 1_000L,
        primaryLabel: String = domainId,
        secondaryLabel: String = "",
        badge: String = "INFO",
        detailPayload: String = summary,
    ): Long =
        mutex.withLock {
            val seq: Long = nextSeq++
            val list = recordsByKey.getOrPut(keyOf(profileId)) { ArrayList() }
            list.add(
                StorageRecordView(
                    seq = seq,
                    timestampEpochMillis = timestampEpochMillis,
                    primaryLabel = primaryLabel,
                    secondaryLabel = secondaryLabel,
                    badge = badge,
                    summary = summary,
                    detailPayload = detailPayload,
                ),
            )
            seq
        }

    override suspend fun summary(profileId: ProfileId?): StorageDomainSummary =
        mutex.withLock {
            val rows = recordsByKey[keyOf(profileId)].orEmpty()
            StorageDomainSummary(
                domainId = domainId,
                scope = scope,
                profileId = profileId,
                recordCount = rows.size,
                capabilities = capabilities,
                filterCapabilities = filterCapabilities,
            )
        }

    override suspend fun queryRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StorageRecordView> =
        mutex.withLock {
            filteredRows(profileId, filter, respectExcluded = false)
                .drop(offset.coerceAtLeast(0))
                .take(limit.coerceAtLeast(1))
        }

    override suspend fun countRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int =
        mutex.withLock {
            filteredRows(profileId, filter, respectExcluded = false).size
        }

    override suspend fun queryTimeSpan(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? =
        mutex.withLock {
            val rows = filteredRows(profileId, filter, respectExcluded = true)
            if (rows.isEmpty()) return@withLock null
            StorageTimeSpan(
                earliestEpochMillis = rows.minOf { row -> row.timestampEpochMillis },
                latestEpochMillis = rows.maxOf { row -> row.timestampEpochMillis },
            )
        }

    override suspend fun deleteMatching(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int =
        mutex.withLock {
            val list = recordsByKey[keyOf(profileId)] ?: return@withLock 0
            val toRemove: Set<Long> =
                filteredRows(profileId, filter, respectExcluded = true)
                    .map { row -> row.seq }
                    .toSet()
            if (toRemove.isEmpty()) return@withLock 0
            val before = list.size
            list.removeAll { row -> row.seq in toRemove }
            before - list.size
        }

    override suspend fun deleteRecords(
        profileId: ProfileId?,
        seqs: Set<Long>,
    ): Int =
        mutex.withLock {
            val list = recordsByKey[keyOf(profileId)] ?: return@withLock 0
            val before = list.size
            list.removeAll { row -> row.seq in seqs }
            before - list.size
        }

    override suspend fun clear(profileId: ProfileId?) {
        mutex.withLock {
            recordsByKey.remove(keyOf(profileId))
        }
    }

    override suspend fun applyPolicy(
        profileId: ProfileId?,
        policy: DomainStoragePolicy,
    ) {
        mutex.withLock {
            appliedPoliciesList.add(profileId to policy)
            val list = recordsByKey[keyOf(profileId)] ?: return@withLock
            if (list.size > policy.maxCount) {
                val kept = list.sortedByDescending { it.timestampEpochMillis }.take(policy.maxCount)
                list.clear()
                list.addAll(kept)
            }
        }
    }

    override suspend fun exportRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): List<StorageExportRecord> =
        mutex.withLock {
            filteredRows(profileId, filter, respectExcluded = true)
                .asReversed()
                .map { row ->
                    StorageExportRecord(
                        seq = row.seq,
                        timestampEpochMillis = row.timestampEpochMillis,
                        primaryLabel = row.primaryLabel,
                        secondaryLabel = row.secondaryLabel,
                        badge = row.badge,
                        summary = row.summary,
                        detailPayload = row.detailPayload,
                    )
                }
        }

    private fun filteredRows(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
        respectExcluded: Boolean,
    ): List<StorageRecordView> {
        val normalized: StorageRecordFilter = filter.normalized()
        val sorted: List<StorageRecordView> =
            recordsByKey[keyOf(profileId)]
                .orEmpty()
                .sortedWith(compareByDescending<StorageRecordView> { it.timestampEpochMillis }.thenByDescending { it.seq })
        val startMillis: Long? = normalized.startEpochMillis
        val endMillis: Long? = normalized.endEpochMillis
        return sorted.filter { row ->
            if (respectExcluded && row.seq in normalized.excludedSeqs) {
                return@filter false
            }
            if (startMillis != null && row.timestampEpochMillis < startMillis) {
                return@filter false
            }
            if (endMillis != null && row.timestampEpochMillis > endMillis) {
                return@filter false
            }
            if (normalized.badges.isNotEmpty() && row.badge.trim().uppercase() !in normalized.badges) {
                return@filter false
            }
            if (normalized.query.isNotEmpty()) {
                val matched: Boolean =
                    row.primaryLabel.contains(normalized.query, ignoreCase = true) ||
                        row.secondaryLabel.contains(normalized.query, ignoreCase = true) ||
                        row.badge.contains(normalized.query, ignoreCase = true) ||
                        row.summary.contains(normalized.query, ignoreCase = true) ||
                        row.detailPayload.contains(normalized.query, ignoreCase = true)
                if (!matched) {
                    return@filter false
                }
            }
            true
        }
    }

    private fun keyOf(profileId: ProfileId?): String =
        when (scope) {
            StorageScopeKind.Device -> "__device__"
            StorageScopeKind.PerProfile -> profileId?.value ?: "__none__"
        }
}
