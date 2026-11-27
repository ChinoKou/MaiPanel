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
import kotlinx.coroutines.flow.Flow

/** `app_chat_messages` 表实体定义（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.APP_CHAT_MESSAGES,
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
            value = ["profile_id", "tab_id", "event_time_ms", "seq"],
            name = "idx_app_chat_messages_profile_tab_time",
        ),
        Index(
            value = ["profile_id", "tab_id", "dedup_key"],
            name = "idx_app_chat_messages_profile_tab_dedup",
        ),
        Index(
            value = ["profile_id", "role", "seq"],
            orders = [Index.Order.ASC, Index.Order.ASC, Index.Order.DESC],
            name = "idx_app_chat_messages_profile_role",
        ),
    ],
)
internal data class AppChatMessageEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "seq")
    val seq: Long = 0L,
    @ColumnInfo(name = "profile_id")
    val profileId: String,
    @ColumnInfo(name = "tab_id")
    val tabId: String,
    @ColumnInfo(name = "server_message_id", defaultValue = "''")
    val serverMessageId: String = "",
    @ColumnInfo(name = "role")
    val role: String,
    @ColumnInfo(name = "sender_name", defaultValue = "''")
    val senderName: String = "",
    @ColumnInfo(name = "sender_id", defaultValue = "''")
    val senderId: String = "",
    @ColumnInfo(name = "content", defaultValue = "''")
    val content: String = "",
    @ColumnInfo(name = "message_type", defaultValue = "'text'")
    val messageType: String = "text",
    @ColumnInfo(name = "segments_json")
    val segmentsJson: String? = null,
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
    @ColumnInfo(name = "recorded_at_ms")
    val recordedAtMillis: Long,
    @ColumnInfo(name = "from_history", defaultValue = "0")
    val fromHistory: Boolean = false,
    @ColumnInfo(name = "dedup_key")
    val dedupKey: String,
) {
    fun toStored(): StoredAppChatMessage =
        StoredAppChatMessage(
            seq = seq,
            entry =
                AppChatMessageEntry(
                    tabId = tabId,
                    serverMessageId = serverMessageId,
                    role = role,
                    senderName = senderName,
                    senderId = senderId,
                    content = content,
                    messageType = messageType,
                    segmentsJson = segmentsJson,
                    eventTimeEpochMillis = eventTimeMillis,
                    recordedAtEpochMillis = recordedAtMillis,
                    fromHistory = fromHistory,
                    dedupKey = dedupKey,
                ),
        )

    companion object {
        fun fromEntry(
            profileId: String,
            entry: AppChatMessageEntry,
        ): AppChatMessageEntity =
            AppChatMessageEntity(
                profileId = profileId,
                tabId = entry.tabId,
                serverMessageId = entry.serverMessageId,
                role = entry.role.trim().uppercase(),
                senderName = entry.senderName,
                senderId = entry.senderId,
                content = entry.content,
                messageType = entry.messageType,
                segmentsJson = entry.segmentsJson,
                eventTimeMillis = entry.eventTimeEpochMillis,
                recordedAtMillis = entry.recordedAtEpochMillis,
                fromHistory = entry.fromHistory,
                dedupKey = entry.effectiveDedupKey(),
            )
    }
}

internal data class ChatTimeSpanRow(
    @ColumnInfo(name = "earliest_ms")
    val earliestMillis: Long?,
    @ColumnInfo(name = "latest_ms")
    val latestMillis: Long?,
)

internal data class ChatSeqTimeRow(
    @ColumnInfo(name = "seq")
    val seq: Long,
    @ColumnInfo(name = "event_time_ms")
    val eventTimeMillis: Long,
)

/** `app_chat_virtual_tabs` 按实例隔离的虚拟身份标签页表。 */
@Entity(
    tableName = DatabaseTables.APP_CHAT_VIRTUAL_TABS,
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
            value = ["profile_id", "sort_order"],
            name = "idx_app_chat_virtual_tabs_profile_order",
        ),
    ],
)
internal data class AppChatVirtualTabEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "profile_id")
    val profileId: String,
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "platform")
    val platform: String,
    @ColumnInfo(name = "person_id")
    val personId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "user_name")
    val userName: String,
    @ColumnInfo(name = "group_id")
    val groupId: String? = null,
    @ColumnInfo(name = "group_name", defaultValue = "''")
    val groupName: String = "",
    @ColumnInfo(name = "created_at_ms", defaultValue = "0")
    val createdAtMillis: Long = 0L,
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,
) {
    fun toDomain(): AppChatVirtualTab =
        AppChatVirtualTab(
            id = id,
            label = label,
            platform = platform,
            personId = personId,
            userId = userId,
            userName = userName,
            groupId = groupId,
            groupName = groupName,
            createdAtEpochMillis = createdAtMillis,
            sortOrder = sortOrder,
        )

    companion object {
        fun fromDomain(
            profileId: String,
            tab: AppChatVirtualTab,
        ): AppChatVirtualTabEntity =
            AppChatVirtualTabEntity(
                id = tab.id,
                profileId = profileId,
                label = tab.label,
                platform = tab.platform,
                personId = tab.personId,
                userId = tab.userId,
                userName = tab.userName,
                groupId = tab.groupId,
                groupName = tab.groupName,
                createdAtMillis = tab.createdAtEpochMillis,
                sortOrder = tab.sortOrder,
            )
    }
}

/** `app_chat_config` 单行设备全局配置表。 */
@Entity(tableName = DatabaseTables.APP_CHAT_CONFIG)
internal data class AppChatConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "user_name", defaultValue = "''")
    val userName: String = "",
    @ColumnInfo(name = "user_avatar_version", defaultValue = "0")
    val userAvatarVersion: Long = 0L,
    @ColumnInfo(name = "auto_load_history_limit", defaultValue = "50")
    val autoLoadHistoryLimit: Int = AppChatPreferenceDefaults.DEFAULT_AUTO_LOAD_HISTORY_LIMIT,
    @ColumnInfo(name = "avatar_fetch_enabled", defaultValue = "1")
    val avatarFetchEnabled: Boolean = true,
    @ColumnInfo(name = "hide_notification_preview", defaultValue = "0")
    val hideNotificationPreview: Boolean = false,
    @ColumnInfo(name = "background_gap_hint_dismissed", defaultValue = "0")
    val backgroundGapHintDismissed: Boolean = false,
    @ColumnInfo(name = "auto_expand_planner", defaultValue = "0")
    val autoExpandPlanner: Boolean = false,
    @ColumnInfo(name = "observe_history_page_size", defaultValue = "100")
    val observeHistoryPageSize: Int = AppChatPreferenceDefaults.DEFAULT_OBSERVE_HISTORY_PAGE_SIZE,
    @ColumnInfo(name = "hidden_observe_badges_json", defaultValue = "'[]'")
    val hiddenObserveBadges: Set<String> = emptySet(),
    @ColumnInfo(name = "observe_background_gap_hint_dismissed", defaultValue = "0")
    val observeBackgroundGapHintDismissed: Boolean = false,
) {
    fun toDomain(): AppChatConfig =
        AppChatConfig(
            userName = userName,
            userAvatarVersion = userAvatarVersion,
            autoLoadHistoryLimit = autoLoadHistoryLimit,
            avatarFetchEnabled = avatarFetchEnabled,
            hideNotificationPreview = hideNotificationPreview,
            backgroundGapHintDismissed = backgroundGapHintDismissed,
            autoExpandPlanner = autoExpandPlanner,
            observeHistoryPageSize = observeHistoryPageSize,
            hiddenObserveBadges = hiddenObserveBadges,
            observeBackgroundGapHintDismissed = observeBackgroundGapHintDismissed,
        ).normalized()

    companion object {
        const val SINGLETON_ID: Int = 1

        fun fromDomain(config: AppChatConfig): AppChatConfigEntity {
            val normalized: AppChatConfig = config.normalized()
            return AppChatConfigEntity(
                singletonId = SINGLETON_ID,
                userName = normalized.userName,
                userAvatarVersion = normalized.userAvatarVersion,
                autoLoadHistoryLimit = normalized.autoLoadHistoryLimit,
                avatarFetchEnabled = normalized.avatarFetchEnabled,
                hideNotificationPreview = normalized.hideNotificationPreview,
                backgroundGapHintDismissed = normalized.backgroundGapHintDismissed,
                autoExpandPlanner = normalized.autoExpandPlanner,
                observeHistoryPageSize = normalized.observeHistoryPageSize,
                hiddenObserveBadges = normalized.hiddenObserveBadges,
                observeBackgroundGapHintDismissed = normalized.observeBackgroundGapHintDismissed,
            )
        }
    }
}

@Dao
internal interface AppChatMessageDao {
    @Insert
    suspend fun insertAll(entities: List<AppChatMessageEntity>)

    @Query(
        """
        SELECT dedup_key FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId AND tab_id = :tabId AND dedup_key IN (:dedupKeys)
        """,
    )
    suspend fun findExistingDedupKeys(
        profileId: String,
        tabId: String,
        dedupKeys: List<String>,
    ): List<String>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId AND recorded_at_ms >= :cutoffMillis
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadBoundedDesc(
        profileId: String,
        cutoffMillis: Long,
        limit: Int,
    ): List<AppChatMessageEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit
        """,
    )
    suspend fun loadRecentDesc(
        profileId: String,
        limit: Int,
    ): List<AppChatMessageEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        ORDER BY event_time_ms DESC, seq DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun queryFilteredDesc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
        limit: Int,
        offset: Int,
    ): List<AppChatMessageEntity>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        ORDER BY event_time_ms ASC, seq ASC
        """,
    )
    suspend fun queryFilteredAsc(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
    ): List<AppChatMessageEntity>

    @Query("SELECT COUNT(*) FROM ${DatabaseTables.APP_CHAT_MESSAGES} WHERE profile_id = :profileId")
    suspend fun countAll(profileId: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        """,
    )
    suspend fun countFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
    ): Int

    @Query(
        """
        SELECT MIN(event_time_ms) AS earliest_ms, MAX(event_time_ms) AS latest_ms
        FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        """,
    )
    suspend fun queryTimeSpanFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
    ): ChatTimeSpanRow?

    @Query(
        """
        SELECT seq, event_time_ms FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        """,
    )
    suspend fun queryFilteredSeqTimes(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
    ): List<ChatSeqTimeRow>

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND (:pattern IS NULL OR (
              content LIKE :pattern ESCAPE '\'
              OR sender_name LIKE :pattern ESCAPE '\'
              OR tab_id LIKE :pattern ESCAPE '\'
              OR role LIKE :pattern ESCAPE '\'
          ))
          AND (:startMillis IS NULL OR event_time_ms >= :startMillis)
          AND (:endMillis IS NULL OR event_time_ms <= :endMillis)
          AND (:hasRoles = 0 OR UPPER(role) IN (:roles))
        """,
    )
    suspend fun deleteFiltered(
        profileId: String,
        pattern: String?,
        startMillis: Long?,
        endMillis: Long?,
        hasRoles: Int,
        roles: List<String>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES} WHERE profile_id = :profileId AND seq IN (:seqs)")
    suspend fun deleteBySeqs(
        profileId: String,
        seqs: List<Long>,
    ): Int

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES} WHERE profile_id = :profileId AND tab_id = :tabId")
    suspend fun deleteTab(
        profileId: String,
        tabId: String,
    )

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES} WHERE profile_id = :profileId")
    suspend fun deleteAllForProfile(profileId: String)

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES} WHERE profile_id = :profileId AND recorded_at_ms < :cutoffMillis")
    suspend fun deleteOlderThan(
        profileId: String,
        cutoffMillis: Long,
    )

    @Query(
        """
        DELETE FROM ${DatabaseTables.APP_CHAT_MESSAGES}
        WHERE profile_id = :profileId
          AND seq NOT IN (
              SELECT seq FROM ${DatabaseTables.APP_CHAT_MESSAGES}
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
internal interface AppChatVirtualTabDao {
    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_VIRTUAL_TABS}
        WHERE profile_id = :profileId
        ORDER BY sort_order ASC, created_at_ms ASC, id ASC
        """,
    )
    fun observeForProfile(profileId: String): Flow<List<AppChatVirtualTabEntity>>

    @Query(
        """
        SELECT * FROM ${DatabaseTables.APP_CHAT_VIRTUAL_TABS}
        WHERE profile_id = :profileId
        ORDER BY sort_order ASC, created_at_ms ASC, id ASC
        """,
    )
    suspend fun listForProfile(profileId: String): List<AppChatVirtualTabEntity>

    @Upsert
    suspend fun upsert(entity: AppChatVirtualTabEntity)

    @Query("DELETE FROM ${DatabaseTables.APP_CHAT_VIRTUAL_TABS} WHERE profile_id = :profileId AND id = :tabId")
    suspend fun delete(
        profileId: String,
        tabId: String,
    )
}

@Dao
internal interface AppChatConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.APP_CHAT_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<AppChatConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.APP_CHAT_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): AppChatConfigEntity?

    @Upsert
    suspend fun upsert(entity: AppChatConfigEntity)
}
