package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 内存实现的 [NotificationInboxStore] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryNotificationInboxStore(
    initialEntries: List<StoredNotificationEntry> = emptyList(),
) : NotificationInboxStore {
    private val mutex: Mutex = Mutex()
    private val entriesFlow: MutableStateFlow<List<StoredNotificationEntry>> =
        MutableStateFlow(initialEntries.sortedByDescending { entry -> entry.timestampEpochMillis })

    override fun observeAll(): Flow<List<StoredNotificationEntry>> = entriesFlow.asStateFlow()

    override fun observeUnreadCount(): Flow<Int> = entriesFlow.map { list -> list.count { entry -> !entry.read } }

    override suspend fun record(entry: StoredNotificationEntry) {
        mutex.withLock {
            val current: List<StoredNotificationEntry> = entriesFlow.value
            val previous: StoredNotificationEntry? = current.firstOrNull { candidate -> candidate.id == entry.id }
            val adjusted: StoredNotificationEntry =
                if (previous?.read == true && !entry.read && previous.title == entry.title && previous.body == entry.body) {
                    entry.copy(read = true)
                } else {
                    entry
                }
            entriesFlow.value =
                (current.filterNot { candidate -> candidate.id == entry.id } + adjusted)
                    .sortedByDescending { candidate -> candidate.timestampEpochMillis }
        }
    }

    override suspend fun markRead(id: String) {
        mutex.withLock {
            entriesFlow.value =
                entriesFlow.value.map { entry -> if (entry.id == id) entry.copy(read = true) else entry }
        }
    }

    override suspend fun markAllRead() {
        mutex.withLock {
            entriesFlow.value = entriesFlow.value.map { entry -> entry.copy(read = true) }
        }
    }

    override suspend fun delete(id: String) {
        mutex.withLock {
            entriesFlow.value = entriesFlow.value.filterNot { entry -> entry.id == id }
        }
    }

    override suspend fun clearRead() {
        mutex.withLock {
            entriesFlow.value = entriesFlow.value.filterNot { entry -> entry.read }
        }
    }

    override suspend fun clearAll() {
        mutex.withLock {
            entriesFlow.value = emptyList()
        }
    }
}
