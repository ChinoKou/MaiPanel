package io.github.chinokou.maipanel.core.data.apps.chat

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileEntity

/** `app_chat_observe_events` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.APP_CHAT_OBSERVE_EVENTS,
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
            value = ["profile_id", "session_id", "server_event_id", "seq"],
            name = "idx_app_chat_observe_events_profile_session_ev",
        ),
        Index(
            value = ["profile_id", "event_time_ms", "seq"],
            name = "idx_app_chat_observe_events_profile_time",
        ),
        Index(
            value = ["profile_id", "badge", "seq"],
            orders = [Index.Order.ASC, Index.Order.ASC, Index.Order.DESC],
            name = "idx_app_chat_observe_events_profile_badge",
        ),
        Index(
            value = ["profile_id", "dedup_key"],
            name = "idx_app_chat_observe_events_profile_dedup",
        ),
    ],
)
internal data class AppChatObserveEventEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "seq")
    val seq: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "session_name", defaultValue = "''")
    val sessionName: String = "",
    @ColumnInfo(name = "server_event_id", defaultValue = "0")
    val serverEventId: Long = 0L,
    @ColumnInfo(name = "event_type")
    val eventType: String,
    @ColumnInfo(name = "run_id", defaultValue = "''")
    val runId: String = "",
    @ColumnInfo(name = "cycle_id")
    val cycleId: Int? = null,
    @ColumnInfo(name = "badge")
    val badge: String,
    @ColumnInfo(name = "summary", defaultValue = "''")
    val summary: String = "",
    @ColumnInfo(name = "payload_json", defaultValue = "'{}'")
    val payloadJson: String = "{}",
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
    @ColumnInfo(name = "recorded_at_ms")
    val recordedAtMillis: Long,
    @ColumnInfo(name = "dedup_key")
    val dedupKey: String,
) {
    fun toStored(): StoredAppChatObserveEvent =
        StoredAppChatObserveEvent(
            seq = seq,
            entry =
                AppChatObserveEventEntry(
                    sessionId = sessionId,
                    sessionName = sessionName,
                    serverEventId = serverEventId,
                    eventType = eventType,
                    runId = runId,
                    cycleId = cycleId,
                    badge = badge,
                    summary = summary,
                    payloadJson = payloadJson,
                    eventTimeEpochMillis = eventTimeMillis,
                    recordedAtEpochMillis = recordedAtMillis,
                    dedupKey = dedupKey,
                ),
        )

    companion object {
        fun fromEntry(
            profileId: String,
            entry: AppChatObserveEventEntry,
            seq: Long = 0L,
        ): AppChatObserveEventEntity =
            AppChatObserveEventEntity(
                seq = seq,
                profileId = profileId,
                sessionId = entry.sessionId,
                sessionName = entry.sessionName,
                serverEventId = entry.serverEventId,
                eventType = entry.eventType,
                runId = entry.runId,
                cycleId = entry.cycleId,
                badge = entry.badge.trim().uppercase(),
                summary = entry.summary,
                payloadJson = entry.payloadJson,
                eventTimeMillis = entry.eventTimeEpochMillis,
                recordedAtMillis = entry.recordedAtEpochMillis,
                dedupKey = entry.effectiveDedupKey(),
            )
    }
}

internal data class ChatObserveDedupSeqRow(
    @ColumnInfo(name = "seq")
    val seq: Long,
    @ColumnInfo(name = "dedup_key")
    val dedupKey: String,
    @ColumnInfo(name = "server_event_id")
    val serverEventId: Long,
    @ColumnInfo(name = "event_type")
    val eventType: String,
)

internal data class ChatObserveTimeSpanRow(
    @ColumnInfo(name = "earliest_ms")
    val earliestMillis: Long?,
    @ColumnInfo(name = "latest_ms")
    val latestMillis: Long?,
)

internal data class ChatObserveSeqTimeRow(
    @ColumnInfo(name = "seq")
    val seq: Long,
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
)

@Dao
internal interface AppChatObserveEventDao {
    @Insert
    suspend fun insertAll(entities: List<AppChatObserveEventEntity>)

    @Upsert
    suspend fun upsertAll(entities: List<AppChatObserveEventEntity>)

    @Query(
        """
        SELECT seq, dedup_key, server_event_id, event_type
        FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId AND dedup_key IN (:dedupKeys)
        """,
    )
    suspend fun findByDedupKeys(
        profileId: String,
        dedupKeys: List<String>,
    ): List<ChatObserveDedupSeqRow>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId AND recorded_at_ms >= :cutoffMillis
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadBoundedDesc(
        profileId: String,
        cutoffMillis: Long,
        limit: Int,
    ): List<AppChatObserveEventEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadRecentDesc(
        profileId: String,
        limit: Int,
    ): List<AppChatObserveEventEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun queryFilteredDesc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
        limit: Int,
        offset: Int,
    ): List<AppChatObserveEventEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        ORDER BY event_time_ms ASC, seq ASC
        """,
    )
    suspend fun queryFilteredAsc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
    ): List<AppChatObserveEventEntity>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS} WHERE profile_id = :profileId")
    suspend fun countAll(profileId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        """,
    )
    suspend fun countFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
    ): Int

    @Query(
        """
        SELECT MIN(event_time_ms) AS earliest_ms, MAX(event_time_ms) AS latest_ms
        FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        """,
    )
    suspend fun queryTimeSpanFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
    ): ChatObserveTimeSpanRow?

    @Query(
        """
        SELECT seq, event_time_ms FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        """,
    )
    suspend fun queryFilteredSeqTimes(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
    ): List<ChatObserveSeqTimeRow>

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              summary LIKE :pattern ESCAPE '\'
              OR session_name LIKE :pattern ESCAPE '\'
              OR session_id LIKE :pattern ESCAPE '\'
              OR event_type LIKE :pattern ESCAPE '\'
              OR badge LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasBadges = 0 OR UPPER(badge) IN (:badges))
        """,
    )
    suspend fun deleteFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasBadges: Int,
        badges: List<String>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS} WHERE profile_id = :profileId AND seq IN (:seqs)")
    suspend fun deleteBySeqs(
        profileId: String,
        seqs: List<Long>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS} WHERE profile_id = :profileId")
    suspend fun deleteAllForProfile(profileId: String)

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS} WHERE profile_id = :profileId AND recorded_at_ms < :cutoffMillis")
    suspend fun deleteOlderThan(
        profileId: String,
        cutoffMillis: Long,
    )

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
        WHERE profile_id = :profileId
          AND seq NOT IN (
              SELECT seq FROM ${DatabaseTables.APP_CHAT_OBSERVE_EVENTS}
              WHERE profile_id = :profileId
              ORDER BY event_time_ms DESC, seq DESC
              LIMIT :maxCount
          )
        """,
    )
    suspend fun trimToLimit(
        profileId: String,
        maxCount: Int,
    )
}
