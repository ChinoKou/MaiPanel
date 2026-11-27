package io.github.chinokou.maipanel.core.data.panel.home

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** `panel_home_notifications` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.PANEL_HOME_NOTIFICATIONS,
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(
            value = ["timestamp_ms"],
            orders = [Index.Order.DESC],
            name = "idx_panel_home_notifications_time",
        ),
        Index(
            value = ["is_read", "timestamp_ms"],
            orders = [Index.Order.ASC, Index.Order.DESC],
            name = "idx_panel_home_notifications_unread",
        ),
        Index(
            value = ["profile_id"],
            name = "idx_panel_home_notifications_profile",
        ),
    ],
)
internal data class NotificationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "source_module_id", defaultValue = "''")
    val sourceModuleId: String = "",
    @ColumnInfo(name = "profile_id")
    val profileId: String? = null,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "details", defaultValue = "''")
    val details: String = "",
    @ColumnInfo(name = "severity", defaultValue = "'DEFAULT'")
    val severity: String = "DEFAULT",
    @ColumnInfo(name = "timestamp_ms")
    val timestampMillis: Long,
    @ColumnInfo(name = "is_read", defaultValue = "0")
    val isRead: Boolean = false,
    @ColumnInfo(name = "target_app_id")
    val targetAppId: String? = null,
    @ColumnInfo(name = "target_profile_id")
    val targetProfileId: String? = null,
    @ColumnInfo(name = "target_route_key")
    val targetRouteKey: String? = null,
    @ColumnInfo(name = "target_args_json", defaultValue = "'{}'")
    val targetArgsJson: String = "{}",
) {
    fun toDomain(): StoredNotificationEntry =
        StoredNotificationEntry(
            id = id,
            channelId = channelId,
            sourceModuleId = sourceModuleId,
            profileId = profileId.orEmpty(),
            title = title,
            body = body,
            details = details,
            severity = severity,
            timestampEpochMillis = timestampMillis,
            read = isRead,
            targetAppId = targetAppId,
            targetProfileId = targetProfileId,
            targetRouteKey = targetRouteKey,
            targetArgs = NotificationTargetArgsCodec.decode(targetArgsJson),
        )
}

internal object NotificationTargetArgsCodec {
    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())

    fun encode(args: Map<String, String>): String = if (args.isEmpty()) "{}" else LocalJson.encodeToString(mapSerializer, args)

    fun decode(raw: String): Map<String, String> =
        if (raw.isBlank() || raw == "{}") {
            emptyMap()
        } else {
            try {
                LocalJson.decodeFromString(mapSerializer, raw)
            } catch (_: SerializationException) {
                emptyMap()
            }
        }
}

internal data class NotificationReadCheck(
    @ColumnInfo(name = "is_read")
    val isRead: Boolean,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "body")
    val body: String,
)

internal data class NotificationRowProjection(
    @ColumnInfo(name = "row_id")
    val rowId: Long,
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "source_module_id")
    val sourceModuleId: String,
    @ColumnInfo(name = "profile_id")
    val profileId: String?,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "details")
    val details: String,
    @ColumnInfo(name = "severity")
    val severity: String,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMillis: Long,
    @ColumnInfo(name = "is_read")
    val isRead: Boolean,
    @ColumnInfo(name = "target_app_id")
    val targetAppId: String?,
    @ColumnInfo(name = "target_profile_id")
    val targetProfileId: String?,
    @ColumnInfo(name = "target_route_key")
    val targetRouteKey: String?,
    @ColumnInfo(name = "target_args_json")
    val targetArgsJson: String,
) {
    fun toStoredRow(): StoredNotificationRow =
        StoredNotificationRow(
            rowId = rowId,
            entry =
                StoredNotificationEntry(
                    id = id,
                    channelId = channelId,
                    sourceModuleId = sourceModuleId,
                    profileId = profileId.orEmpty(),
                    title = title,
                    body = body,
                    details = details,
                    severity = severity,
                    timestampEpochMillis = timestampMillis,
                    read = isRead,
                    targetAppId = targetAppId,
                    targetProfileId = targetProfileId,
                    targetRouteKey = targetRouteKey,
                    targetArgs = NotificationTargetArgsCodec.decode(targetArgsJson),
                ),
        )
}

internal data class NotificationTimeSpanRow(
    @ColumnInfo(name = "earliest_ms")
    val earliestMillis: Long?,
    @ColumnInfo(name = "latest_ms")
    val latestMillis: Long?,
)

internal data class NotificationRowTimeProjection(
    @ColumnInfo(name = "row_id")
    val rowId: Long,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMillis: Long,
)

@Dao
internal interface NotificationDao {
    @Query(
        """
        SELECT * FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        ORDER BY timestamp_ms DESC, rowid DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} WHERE is_read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT is_read, title, body FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} WHERE id = :id LIMIT 1")
    suspend fun findReadCheck(id: String): NotificationReadCheck?

    @Upsert
    suspend fun upsert(entity: NotificationEntity)

    @Query("UPDATE ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} SET is_read = 1 WHERE id = :id AND is_read = 0")
    suspend fun markRead(id: String)

    @Query("UPDATE ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} SET is_read = 1 WHERE is_read = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} WHERE is_read = 1")
    suspend fun clearRead()

    @Query("DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}")
    suspend fun clearAll()

    @Query(
        """
        DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE rowid NOT IN (
            SELECT rowid FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
            ORDER BY timestamp_ms DESC, rowid DESC
            LIMIT :limit
        )
        """,
    )
    suspend fun trimToLimit(limit: Int)

    @Query(
        """
        SELECT rowid AS row_id, id, channel_id, source_module_id, profile_id, title, body, details,
               severity, timestamp_ms, is_read, target_app_id, target_profile_id, target_route_key,
               target_args_json
        FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        ORDER BY timestamp_ms DESC, rowid DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun queryStoredFilteredDesc(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
        limit: Int,
        offset: Int,
    ): List<NotificationRowProjection>

    @Query(
        """
        SELECT rowid AS row_id, id, channel_id, source_module_id, profile_id, title, body, details,
               severity, timestamp_ms, is_read, target_app_id, target_profile_id, target_route_key,
               target_args_json
        FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        ORDER BY timestamp_ms ASC, rowid ASC
        """,
    )
    suspend fun queryStoredFilteredAsc(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
    ): List<NotificationRowProjection>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}")
    suspend fun countAll(): Int

    @Query(
        """
        SELECT COUNT(*) FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        """,
    )
    suspend fun countFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
    ): Int

    @Query(
        """
        SELECT MIN(timestamp_ms) AS earliest_ms, MAX(timestamp_ms) AS latest_ms
        FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        """,
    )
    suspend fun queryTimeSpanFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
    ): NotificationTimeSpanRow?

    @Query(
        """
        SELECT rowid AS row_id, timestamp_ms
        FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        """,
    )
    suspend fun queryFilteredRowTimes(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
    ): List<NotificationRowTimeProjection>

    @Query(
        """
        DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS}
        WHERE (:pattern IS NULL OR (
            title LIKE :pattern ESCAPE '\'
            OR body LIKE :pattern ESCAPE '\'
            OR details LIKE :pattern ESCAPE '\'
            OR channel_id LIKE :pattern ESCAPE '\'
            OR severity LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasSeverities = 0 OR UPPER(severity) IN (:severities))
          AND (:readFilter IS NULL OR is_read = :readFilter)
        """,
    )
    suspend fun deleteFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasSeverities: Int,
        severities: List<String>,
        readFilter: Int?,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.PANEL_HOME_NOTIFICATIONS} WHERE rowid IN (:rowIds)")
    suspend fun deleteByRowIds(rowIds: List<Long>): Int
}
