package io.github.chinokou.maipanel.core.data.panel.logs

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import kotlinx.coroutines.flow.Flow

/** `panel_logs_entries` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.PANEL_LOGS_ENTRIES,
    indices = [
        Index(
            value = ["timestamp_ms", "seq"],
            orders = [Index.Order.DESC, Index.Order.DESC],
            name = "idx_panel_logs_entries_time",
        ),
        Index(
            value = ["level", "seq"],
            orders = [Index.Order.ASC, Index.Order.DESC],
            name = "idx_panel_logs_entries_level",
        ),
        Index(
            value = ["is_crash", "seq"],
            orders = [Index.Order.ASC, Index.Order.DESC],
            name = "idx_panel_logs_entries_crash",
        ),
    ],
)
internal data class PanelLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "seq")
    val seq: Long = 0L,
    @ColumnInfo(name = "entry_id")
    val entryId: String,
    @ColumnInfo(name = "level")
    val level: String,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMillis: Long,
    @ColumnInfo(name = "message")
    val message: String,
    @ColumnInfo(name = "app_version", defaultValue = "''")
    val appVersion: String = "",
    @ColumnInfo(name = "stack_trace", defaultValue = "''")
    val stackTrace: String = "",
    @ColumnInfo(name = "is_crash", defaultValue = "0")
    val isCrash: Boolean = false,
) {
    fun toRecord(): PanelLogRecord =
        PanelLogRecord(
            seq = seq,
            entry =
                PanelLogEntry(
                    id = entryId,
                    level = level,
                    timestampEpochMillis = timestampMillis,
                    message = message,
                    appVersion = appVersion,
                    stackTrace = stackTrace,
                    isCrash = isCrash,
                ),
        )

    companion object {
        fun fromEntry(entry: PanelLogEntry): PanelLogEntity =
            PanelLogEntity(
                entryId = entry.id,
                level = entry.level,
                timestampMillis = entry.timestampEpochMillis,
                message = entry.message,
                appVersion = entry.appVersion,
                stackTrace = entry.stackTrace,
                isCrash = entry.isCrash,
            )
    }
}

/** `panel_logs_config` 单行强类型配置表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_LOGS_CONFIG)
internal data class PanelLogsConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "min_level", defaultValue = "'Debug'")
    val minLevel: String = PanelLogsConfig.DEFAULT_MIN_LEVEL,
    @ColumnInfo(name = "wrap_mode", defaultValue = "'Wrap'")
    val wrapMode: String = PanelLogsConfig.DEFAULT_WRAP_MODE,
    @ColumnInfo(name = "font_size_sp", defaultValue = "12")
    val fontSizeSp: Int = PanelLogsConfig.DEFAULT_FONT_SIZE_SP,
    @ColumnInfo(name = "line_spacing_dp", defaultValue = "6")
    val lineSpacingDp: Int = PanelLogsConfig.DEFAULT_LINE_SPACING_DP,
) {
    fun toDomain(): PanelLogsConfig =
        PanelLogsConfig(
            minLevel = minLevel,
            wrapMode = wrapMode,
            fontSizeSp = fontSizeSp,
            lineSpacingDp = lineSpacingDp,
        ).normalized()

    companion object {
        const val SINGLETON_ID: Int = 1

        fun fromDomain(config: PanelLogsConfig): PanelLogsConfigEntity {
            val normalized: PanelLogsConfig = config.normalized()
            return PanelLogsConfigEntity(
                singletonId = SINGLETON_ID,
                minLevel = normalized.minLevel,
                wrapMode = normalized.wrapMode,
                fontSizeSp = normalized.fontSizeSp,
                lineSpacingDp = normalized.lineSpacingDp,
            )
        }
    }
}

internal data class PanelLogTimeSpanRow(
    @ColumnInfo(name = "earliest_ms")
    val earliestMillis: Long?,
    @ColumnInfo(name = "latest_ms")
    val latestMillis: Long?,
)

internal data class PanelLogSeqTimeRow(
    @ColumnInfo(name = "seq")
    val seq: Long,
    @ColumnInfo(name = "timestamp_ms")
    val timestampMillis: Long,
)

@Dao
internal interface PanelLogDao {
    @Insert
    suspend fun insertAll(entities: List<PanelLogEntity>)

    @Query("SELECT * FROM ${DatabaseTables.PANEL_LOGS_ENTRIES} ORDER BY seq DESC LIMIT :limit")
    suspend fun loadLatestDesc(limit: Int): List<PanelLogEntity>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_LOGS_ENTRIES} WHERE seq < :beforeSeq ORDER BY seq DESC LIMIT :limit")
    suspend fun loadBeforeDesc(
        beforeSeq: Long,
        limit: Int,
    ): List<PanelLogEntity>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_LOGS_ENTRIES} WHERE seq > :afterSeq ORDER BY seq ASC LIMIT :limit")
    suspend fun loadNewerAsc(
        afterSeq: Long,
        limit: Int,
    ): List<PanelLogEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        ORDER BY seq DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun queryFilteredDesc(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
        limit: Int,
        offset: Int,
    ): List<PanelLogEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        ORDER BY timestamp_ms ASC, seq ASC
        """,
    )
    suspend fun queryFilteredAsc(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
    ): List<PanelLogEntity>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}")
    suspend fun countAll(): Int

    @Query(
        """
        SELECT COUNT(*) FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        """,
    )
    suspend fun countFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
    ): Int

    @Query(
        """
        SELECT MIN(timestamp_ms) AS earliest_ms, MAX(timestamp_ms) AS latest_ms
        FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        """,
    )
    suspend fun queryTimeSpanFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
    ): PanelLogTimeSpanRow?

    @Query(
        """
        SELECT seq, timestamp_ms FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        """,
    )
    suspend fun queryFilteredSeqTimes(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
    ): List<PanelLogSeqTimeRow>

    @Query(
        """
        DELETE FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE (:pattern IS NULL OR (
            message LIKE :pattern ESCAPE '\'
            OR level LIKE :pattern ESCAPE '\'
            OR app_version LIKE :pattern ESCAPE '\'
            OR stack_trace LIKE :pattern ESCAPE '\'
        ))
          AND (:startMillis IS NULL OR timestamp_ms >= :startMillis)
          AND (:endMillis IS NULL OR timestamp_ms <= :endMillis)
          AND (:hasLevels = 0 OR UPPER(level) IN (:levels))
          AND (:crashOnly = 0 OR is_crash = 1)
        """,
    )
    suspend fun deleteFiltered(
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasLevels: Int,
        levels: List<String>,
        crashOnly: Int,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.PANEL_LOGS_ENTRIES} WHERE seq IN (:seqs)")
    suspend fun deleteBySeqs(seqs: List<Long>): Int

    @Query("DELETE FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}")
    suspend fun deleteAll()

    @Query("DELETE FROM ${DatabaseTables.PANEL_LOGS_ENTRIES} WHERE timestamp_ms < :minTimestampMillis")
    suspend fun deleteOlderThan(minTimestampMillis: Long): Int

    @Query(
        """
        DELETE FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
        WHERE seq NOT IN (
            SELECT seq FROM ${DatabaseTables.PANEL_LOGS_ENTRIES}
            ORDER BY seq DESC
            LIMIT :maxCount
        )
        """,
    )
    suspend fun trimToLimit(maxCount: Int): Int
}

@Dao
internal interface PanelLogsConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.PANEL_LOGS_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<PanelLogsConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_LOGS_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): PanelLogsConfigEntity?

    @Upsert
    suspend fun upsert(entity: PanelLogsConfigEntity)
}
