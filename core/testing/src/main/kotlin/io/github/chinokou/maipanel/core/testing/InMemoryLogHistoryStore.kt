package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.history.LogHistoryStore
import io.github.chinokou.maipanel.core.data.history.LogRetentionPolicy
import io.github.chinokou.maipanel.core.data.history.StoredLogEntry
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * 内存实现的 [LogHistoryStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 与文件存储同样执行实时标识去重、`snapshot` 窗口去重以及上限截断，供不涉及文件 IO 的状态层测试使用。
 */
public class InMemoryLogHistoryStore : LogHistoryStore {
    private val mutex: Mutex = Mutex()
    private val entriesByProfile: ConcurrentHashMap<String, MutableStateFlow<List<StoredLogEntry>>> = ConcurrentHashMap()

    override fun observeEntries(profileId: ProfileId): Flow<List<StoredLogEntry>> = flowFor(profileId)

    override suspend fun currentEntries(profileId: ProfileId): List<StoredLogEntry> = flowFor(profileId).value

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: StoredLogEntry,
        policy: LogRetentionPolicy,
    ): Boolean =
        mutex.withLock {
            val flow = flowFor(profileId)
            val current = flow.value
            if (entry.id.isNotBlank() && current.any { candidate -> !candidate.fromSnapshot && candidate.id == entry.id }) {
                return@withLock false
            }
            val updated = (current + entry).takeLast(policy.maxCount.coerceAtLeast(0))
            flow.value = updated
            true
        }

    override suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<StoredLogEntry>,
        policy: LogRetentionPolicy,
    ): Int =
        mutex.withLock {
            val flow = flowFor(profileId)
            if (entries.isEmpty()) {
                flow.value = flow.value.takeLast(policy.maxCount.coerceAtLeast(0))
                return@withLock 0
            }
            val current = flow.value
            val firstTimestamp = entries.first().timestamp
            val overlap =
                if (firstTimestamp.isBlank()) {
                    current.takeLast(entries.size * 2)
                } else {
                    current.filter { item -> item.timestamp >= firstTimestamp }
                }
            val existingCounts = mutableMapOf<String, Int>()
            overlap.forEach { item ->
                val fp = fingerprint(item)
                existingCounts[fp] = (existingCounts[fp] ?: 0) + 1
            }
            val seen = mutableMapOf<String, Int>()
            val added = mutableListOf<StoredLogEntry>()
            entries.forEach { item ->
                val fp = fingerprint(item)
                val count = (seen[fp] ?: 0) + 1
                seen[fp] = count
                if (count > (existingCounts[fp] ?: 0)) {
                    added += item.copy(fromSnapshot = true)
                }
            }
            if (added.isEmpty()) {
                return@withLock 0
            }
            flow.value = (current + added).takeLast(policy.maxCount.coerceAtLeast(0))
            added.size
        }

    override suspend fun applyPolicy(
        profileId: ProfileId,
        policy: LogRetentionPolicy,
    ) {
        mutex.withLock {
            val flow = flowFor(profileId)
            flow.value = flow.value.takeLast(policy.maxCount.coerceAtLeast(0))
        }
    }

    override suspend fun clearProfileLogs(profileId: ProfileId) {
        mutex.withLock {
            flowFor(profileId).value = emptyList()
        }
    }

    private fun flowFor(profileId: ProfileId): MutableStateFlow<List<StoredLogEntry>> =
        entriesByProfile.computeIfAbsent(profileId.value) { MutableStateFlow(emptyList()) }

    private fun fingerprint(entry: StoredLogEntry): String =
        "${entry.timestamp}\u0000${entry.level.uppercase()}\u0000${entry.module}\u0000${entry.message}"
}
