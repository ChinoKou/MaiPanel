package io.github.chinokou.maipanel.core.data.panel.home

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileDao
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 基于 Room 3 `panel_home_notifications` 表的本地通知收件箱实现（docs/ARCHITECTURE.md §8、§12）。
 *
 * 绑定实例的通知依赖外键 `ON DELETE CASCADE` 随实例自动清理。
 */
public class RoomNotificationInboxStore(
    private val database: MaiPanelDatabase,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : NotificationInboxStore {
    private val dao: NotificationDao
        get() = database.room.notificationDao()

    private val profileDao: ProfileDao
        get() = database.room.profileDao()

    override fun observeAll(): Flow<List<StoredNotificationEntry>> =
        dao
            .observeRecent(maxEntries.coerceAtLeast(1))
            .map { rows -> rows.map(NotificationEntity::toDomain) }
            .distinctUntilChanged()

    override fun observeUnreadCount(): Flow<Int> = dao.observeUnreadCount().distinctUntilChanged()

    override suspend fun record(entry: StoredNotificationEntry) {
        database.room.withWriteTransaction {
            val resolvedProfileId: String? = entry.profileId.trim().takeIf { id -> id.isNotEmpty() }
            if (resolvedProfileId != null && !profileDao.exists(resolvedProfileId)) {
                return@withWriteTransaction
            }
            var resolvedRead: Boolean = entry.read
            val previous: NotificationReadCheck? = dao.findReadCheck(entry.id)
            if (previous != null && previous.isRead && !entry.read && previous.title == entry.title && previous.body == entry.body) {
                resolvedRead = true
            }
            dao.upsert(
                NotificationEntity(
                    id = entry.id,
                    channelId = entry.channelId,
                    sourceModuleId = entry.sourceModuleId,
                    profileId = resolvedProfileId,
                    title = entry.title,
                    body = entry.body,
                    details = entry.details,
                    severity = entry.severity,
                    timestampMillis = entry.timestampEpochMillis,
                    isRead = resolvedRead,
                    targetAppId = entry.targetAppId,
                    targetProfileId = entry.targetProfileId,
                    targetRouteKey = entry.targetRouteKey,
                    targetArgsJson = NotificationTargetArgsCodec.encode(entry.targetArgs),
                ),
            )
            dao.trimToLimit(maxEntries.coerceAtLeast(1))
        }
    }

    override suspend fun markRead(id: String) {
        dao.markRead(id)
    }

    override suspend fun markAllRead() {
        dao.markAllRead()
    }

    override suspend fun delete(id: String) {
        dao.deleteById(id)
    }

    override suspend fun clearRead() {
        dao.clearRead()
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }

    internal suspend fun queryStored(
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StoredNotificationRow> {
        val safeLimit: Int = limit.coerceAtLeast(1)
        val safeOffset: Int = offset.coerceAtLeast(0)
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao
            .queryStoredFilteredDesc(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasSeverities = sql.hasSeverities,
                severities = sql.severities,
                readFilter = sql.readFilter,
                limit = safeLimit,
                offset = safeOffset,
            ).map(NotificationRowProjection::toStoredRow)
    }

    internal suspend fun queryStoredAsc(filter: StorageRecordFilter): List<StoredNotificationRow> {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        val excluded: Set<Long> = normalized.excludedSeqs
        return dao
            .queryStoredFilteredAsc(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasSeverities = sql.hasSeverities,
                severities = sql.severities,
                readFilter = sql.readFilter,
            ).asSequence()
            .filter { row -> excluded.isEmpty() || row.rowId !in excluded }
            .map(NotificationRowProjection::toStoredRow)
            .toList()
    }

    internal suspend fun countStored(filter: StorageRecordFilter): Int {
        if (!filter.hasCriteria) {
            return dao.countAll()
        }
        val sql: SqlFilterParams = toSqlFilter(filter)
        return dao.countFiltered(
            pattern = sql.pattern,
            startMillis = sql.startMillis,
            endMillis = sql.endMillis,
            hasSeverities = sql.hasSeverities,
            severities = sql.severities,
            readFilter = sql.readFilter,
        )
    }

    internal suspend fun queryTimeSpan(filter: StorageRecordFilter): StorageTimeSpan? {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        if (normalized.excludedSeqs.isEmpty()) {
            val span: NotificationTimeSpanRow =
                dao.queryTimeSpanFiltered(
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasSeverities = sql.hasSeverities,
                    severities = sql.severities,
                    readFilter = sql.readFilter,
                ) ?: return null
            val earliest: Long = span.earliestMillis ?: return null
            val latest: Long = span.latestMillis ?: return null
            return StorageTimeSpan(earliestEpochMillis = earliest, latestEpochMillis = latest)
        }
        val rows: List<NotificationRowTimeProjection> =
            dao.queryFilteredRowTimes(
                pattern = sql.pattern,
                startMillis = sql.startMillis,
                endMillis = sql.endMillis,
                hasSeverities = sql.hasSeverities,
                severities = sql.severities,
                readFilter = sql.readFilter,
            )
        var earliest: Long? = null
        var latest: Long? = null
        rows.forEach { row ->
            if (row.rowId !in normalized.excludedSeqs) {
                val ts: Long = row.timestampMillis
                if (earliest == null || ts < earliest) earliest = ts
                if (latest == null || ts > latest) latest = ts
            }
        }
        val minTime: Long = earliest ?: return null
        val maxTime: Long = latest ?: return null
        return StorageTimeSpan(earliestEpochMillis = minTime, latestEpochMillis = maxTime)
    }

    internal suspend fun deleteMatching(filter: StorageRecordFilter): Int {
        val normalized: StorageRecordFilter = filter.normalized()
        val sql: SqlFilterParams = toSqlFilter(normalized)
        return database.room.withWriteTransaction {
            if (normalized.excludedSeqs.isEmpty()) {
                dao.deleteFiltered(
                    pattern = sql.pattern,
                    startMillis = sql.startMillis,
                    endMillis = sql.endMillis,
                    hasSeverities = sql.hasSeverities,
                    severities = sql.severities,
                    readFilter = sql.readFilter,
                )
            } else {
                val rowIdsToDelete: List<Long> =
                    dao
                        .queryFilteredRowTimes(
                            pattern = sql.pattern,
                            startMillis = sql.startMillis,
                            endMillis = sql.endMillis,
                            hasSeverities = sql.hasSeverities,
                            severities = sql.severities,
                            readFilter = sql.readFilter,
                        ).mapNotNull { row -> row.rowId.takeIf { it !in normalized.excludedSeqs } }
                rowIdsToDelete.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                    dao.deleteByRowIds(chunk)
                }
            }
        }
    }

    internal suspend fun deleteRowIds(rowIds: Set<Long>): Int {
        if (rowIds.isEmpty()) return 0
        return database.room.withWriteTransaction {
            rowIds.chunked(DELETE_CHUNK_SIZE).sumOf { chunk ->
                dao.deleteByRowIds(chunk)
            }
        }
    }

    internal suspend fun applyMaxCount(maxCount: Int) {
        dao.trimToLimit(maxCount.coerceAtLeast(1))
    }

    private fun toSqlFilter(filter: StorageRecordFilter): SqlFilterParams {
        val normalized: StorageRecordFilter = filter.normalized()
        val pattern: String? = normalized.query.takeIf { it.isNotEmpty() }?.let { "%${escapeLike(it)}%" }
        val severities: List<String> = normalized.badges.toList()
        val readFilter: Int? =
            when (normalized.stateFilter) {
                StorageStateFilters.READ -> 1
                StorageStateFilters.UNREAD -> 0
                else -> null
            }
        return SqlFilterParams(
            pattern = pattern,
            startMillis = normalized.startEpochMillis,
            endMillis = normalized.endEpochMillis,
            hasSeverities = if (severities.isEmpty()) 0 else 1,
            severities = severities.ifEmpty { UNUSED_SQL_LIST },
            readFilter = readFilter,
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
        val hasSeverities: Int,
        val severities: List<String>,
        val readFilter: Int?,
    )

    public companion object {
        public const val DOMAIN_ID: String = NotificationInboxStore.DOMAIN_ID
        private const val DEFAULT_MAX_ENTRIES: Int = 500
        private const val DELETE_CHUNK_SIZE: Int = 500
        private val UNUSED_SQL_LIST: List<String> = listOf("__unused__")
    }
}
