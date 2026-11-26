package io.github.chinokou.maipanel.core.data.apps.logs

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.common.time.TimeFilterGranularity
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileEntity
import kotlinx.coroutines.flow.Flow

/** `app_logs_entries` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.APP_LOGS_ENTRIES,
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
            value = ["profile_id", "event_time_ms", "seq"],
            name = "idx_app_logs_entries_profile_time",
        ),
        Index(
            value = ["profile_id", "event_time_ms", "dedup_key"],
            name = "idx_app_logs_entries_profile_dedup",
        ),
        Index(
            value = ["profile_id", "level", "seq"],
            orders = [Index.Order.ASC, Index.Order.ASC, Index.Order.DESC],
            name = "idx_app_logs_entries_profile_level",
        ),
    ],
)
internal data class AppLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "seq")
    val seq: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: String,
    @ColumnInfo(name = "server_log_id", defaultValue = "''")
    val serverLogId: String = "",
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
    @ColumnInfo(name = "recorded_at_ms")
    val recordedAtMillis: Long,
    @ColumnInfo(name = "raw_timestamp", defaultValue = "''")
    val rawTimestamp: String = "",
    @ColumnInfo(name = "level")
    val level: String,
    @ColumnInfo(name = "module", defaultValue = "''")
    val module: String = "",
    @ColumnInfo(name = "message")
    val message: String,
    @ColumnInfo(name = "module_color")
    val moduleColor: String? = null,
    @ColumnInfo(name = "module_bg_color")
    val moduleBackgroundColor: String? = null,
    @ColumnInfo(name = "module_bold")
    val moduleBold: Boolean? = null,
    @ColumnInfo(name = "module_display_name")
    val moduleDisplayName: String? = null,
    @ColumnInfo(name = "from_snapshot", defaultValue = "0")
    val fromSnapshot: Boolean = false,
    @ColumnInfo(name = "dedup_key")
    val dedupKey: String,
) {
    fun toStoredLog(): StoredAppLog =
        StoredAppLog(
            seq = seq,
            entry =
                AppLogEntry(
                    id = serverLogId,
                    timestamp = rawTimestamp,
                    level = level,
                    module = module,
                    message = message,
                    moduleColor = moduleColor,
                    moduleBackgroundColor = moduleBackgroundColor,
                    moduleBold = moduleBold,
                    moduleDisplayName = moduleDisplayName,
                    fromSnapshot = fromSnapshot,
                    recordedAtEpochMillis = recordedAtMillis,
                ),
        )

    companion object {
        fun fromEntry(
            profileId: String,
            entry: AppLogEntry,
        ): AppLogEntity =
            AppLogEntity(
                profileId = profileId,
                serverLogId = entry.id,
                eventTimeMillis = entry.eventMillis(),
                recordedAtMillis = entry.retentionMillis(),
                rawTimestamp = entry.timestamp,
                level = entry.level,
                module = entry.module,
                message = entry.message,
                moduleColor = entry.moduleColor,
                moduleBackgroundColor = entry.moduleBackgroundColor,
                moduleBold = entry.moduleBold,
                moduleDisplayName = entry.moduleDisplayName,
                fromSnapshot = entry.fromSnapshot,
                dedupKey = entry.snapshotIdentity(),
            )
    }
}

internal data class DedupCountRow(
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
    @ColumnInfo(name = "dedup_key")
    val dedupKey: String,
    @ColumnInfo(name = "cnt")
    val count: Int,
)

internal data class AppLogTimeSpanRow(
    @ColumnInfo(name = "earliest_ms")
    val earliestMillis: Long?,
    @ColumnInfo(name = "latest_ms")
    val latestMillis: Long?,
)

internal data class AppLogSeqTimeRow(
    @ColumnInfo(name = "seq")
    val seq: Long,
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
)

/** `app_logs_config` 单行强类型配置表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.APP_LOGS_CONFIG)
internal data class AppLogsConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "min_level", defaultValue = "'INFO'")
    val minLevel: String = AppLogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
    @ColumnInfo(name = "hidden_modules_json", defaultValue = "'[]'")
    val hiddenModules: Set<String> = emptySet(),
    @ColumnInfo(name = "time_range_kind", defaultValue = "'ALL'")
    val timeRangeKind: String = KIND_ALL,
    @ColumnInfo(name = "time_range_granularity")
    val timeRangeGranularity: String? = null,
    @ColumnInfo(name = "time_range_amount")
    val timeRangeAmount: Int? = null,
    @ColumnInfo(name = "font_size_sp", defaultValue = "13")
    val fontSizeSp: Int = AppLogsPreferenceDefaults.DEFAULT_FONT_SIZE_SP,
    @ColumnInfo(name = "line_spacing_dp", defaultValue = "4")
    val lineSpacingDp: Int = AppLogsPreferenceDefaults.DEFAULT_LINE_SPACING_DP,
    @ColumnInfo(name = "wrap_mode", defaultValue = "'Wrap'")
    val wrapMode: String = AppLogWrapMode.Wrap.name,
    @ColumnInfo(name = "background_gap_hint_dismissed", defaultValue = "0")
    val backgroundGapHintDismissed: Boolean = false,
    @ColumnInfo(name = "replay_count", defaultValue = "200")
    val replayCount: Int = AppLogsPreferenceDefaults.DEFAULT_REPLAY_COUNT,
) {
    fun toDomain(): AppLogsConfig {
        val parsedGranularity: TimeFilterGranularity? =
            timeRangeGranularity?.let { raw ->
                TimeFilterGranularity.entries.firstOrNull { item -> item.name == raw }
            }
        val parsedRange: TimeRangeFilter =
            when (timeRangeKind) {
                KIND_RELATIVE if parsedGranularity != null -> {
                    TimeRangeFilter.Relative(
                        granularity = parsedGranularity,
                        amount = (timeRangeAmount ?: 1).coerceAtLeast(1),
                    )
                }

                KIND_CALENDAR_PERIOD if parsedGranularity != null -> {
                    TimeRangeFilter.CalendarPeriod(granularity = parsedGranularity)
                }

                else -> {
                    TimeRangeFilter.All
                }
            }
        val parsedWrap: AppLogWrapMode =
            AppLogWrapMode.entries.firstOrNull { mode -> mode.name == wrapMode } ?: AppLogWrapMode.Wrap
        return AppLogsConfig(
            minLevel = minLevel,
            hiddenModules = hiddenModules,
            timeRange = parsedRange,
            fontSizeSp = fontSizeSp,
            lineSpacingDp = lineSpacingDp,
            wrapMode = parsedWrap,
            backgroundGapHintDismissed = backgroundGapHintDismissed,
            replayCount = replayCount,
        ).normalized()
    }

    companion object {
        const val SINGLETON_ID: Int = 1
        private const val KIND_ALL: String = "ALL"
        private const val KIND_RELATIVE: String = "RELATIVE"
        private const val KIND_CALENDAR_PERIOD: String = "CALENDAR_PERIOD"

        fun fromDomain(config: AppLogsConfig): AppLogsConfigEntity {
            val normalized: AppLogsConfig = config.normalized()
            val (kind: String, granularity: String?, amount: Int?) =
                when (val range: TimeRangeFilter = normalized.timeRange) {
                    TimeRangeFilter.All -> Triple(KIND_ALL, null, null)
                    is TimeRangeFilter.Relative -> Triple(KIND_RELATIVE, range.granularity.name, range.amount)
                    is TimeRangeFilter.CalendarPeriod -> Triple(KIND_CALENDAR_PERIOD, range.granularity.name, null)
                    is TimeRangeFilter.Custom -> Triple(KIND_ALL, null, null)
                }
            return AppLogsConfigEntity(
                singletonId = SINGLETON_ID,
                minLevel = normalized.minLevel,
                hiddenModules = normalized.hiddenModules,
                timeRangeKind = kind,
                timeRangeGranularity = granularity,
                timeRangeAmount = amount,
                fontSizeSp = normalized.fontSizeSp,
                lineSpacingDp = normalized.lineSpacingDp,
                wrapMode = normalized.wrapMode.name,
                backgroundGapHintDismissed = normalized.backgroundGapHintDismissed,
                replayCount = normalized.replayCount,
            )
        }
    }
}

@Dao
internal interface AppLogDao {
    @Insert
    suspend fun insertAll(entities: List<AppLogEntity>)

    @Query(
        """
        SELECT event_time_ms, dedup_key, COUNT(*) AS cnt
        FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId AND event_time_ms BETWEEN :minTime AND :maxTime
        GROUP BY event_time_ms, dedup_key
        """,
    )
    suspend fun countDedupInRange(
        profileId: String,
        minTime: Long,
        maxTime: Long,
    ): List<DedupCountRow>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId AND recorded_at_ms >= :cutoffMillis
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadBoundedDesc(
        profileId: String,
        cutoffMillis: Long,
        limit: Int,
    ): List<AppLogEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadRecentDesc(
        profileId: String,
        limit: Int,
    ): List<AppLogEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun queryFilteredDesc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        limit: Int,
        offset: Int,
    ): List<AppLogEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        ORDER BY event_time_ms ASC, seq ASC
        """,
    )
    suspend fun queryFilteredAsc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
    ): List<AppLogEntity>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.APP_LOGS_ENTRIES} WHERE profile_id = :profileId")
    suspend fun countAll(profileId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        """,
    )
    suspend fun countFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
    ): Int

    @Query(
        """
        SELECT MIN(event_time_ms) AS earliest_ms, MAX(event_time_ms) AS latest_ms
        FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        """,
    )
    suspend fun queryTimeSpanFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
    ): AppLogTimeSpanRow?

    @Query(
        """
        SELECT seq, event_time_ms FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        """,
    )
    suspend fun queryFilteredSeqTimes(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
    ): List<AppLogSeqTimeRow>

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              message LIKE :pattern ESCAPE '\'
              OR module LIKE :pattern ESCAPE '\'
              OR level LIKE :pattern ESCAPE '\'
              OR COALESCE(module_display_name, '') LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
        """,
    )
    suspend fun deleteFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_LOGS_ENTRIES} WHERE profile_id = :profileId AND seq IN (:seqs)")
    suspend fun deleteBySeqs(
        profileId: String,
        seqs: List<Long>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_LOGS_ENTRIES} WHERE profile_id = :profileId")
    suspend fun deleteAllForProfile(profileId: String)

    @Query("DELETE FROM ${DatabaseTables.APP_LOGS_ENTRIES} WHERE profile_id = :profileId AND recorded_at_ms < :cutoffMillis")
    suspend fun deleteOlderThan(
        profileId: String,
        cutoffMillis: Long,
    )

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_LOGS_ENTRIES}
        WHERE profile_id = :profileId
          AND seq NOT IN (
              SELECT seq FROM ${DatabaseTables.APP_LOGS_ENTRIES}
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

@Dao
internal interface AppLogsConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.APP_LOGS_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<AppLogsConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.APP_LOGS_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): AppLogsConfigEntity?

    @Upsert
    suspend fun upsert(entity: AppLogsConfigEntity)
}
