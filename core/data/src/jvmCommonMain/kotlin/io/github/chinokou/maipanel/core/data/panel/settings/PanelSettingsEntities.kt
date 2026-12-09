package io.github.chinokou.maipanel.core.data.panel.settings

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileEntity
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import kotlinx.coroutines.flow.Flow

/** `panel_settings_general` 单行全局设置表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(
    tableName = DatabaseTables.PANEL_SETTINGS_GENERAL,
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["current_profile_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(
            value = ["current_profile_id"],
            name = "idx_panel_settings_general_current_profile",
        ),
    ],
)
internal data class PanelSettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "current_profile_id")
    val currentProfileId: String? = null,
    @ColumnInfo(name = "theme_mode", defaultValue = "'System'")
    val themeMode: String = ThemeMode.System.name,
    @ColumnInfo(name = "theme_style", defaultValue = "'Millennium'")
    val themeStyle: String = ThemeStyle.Millennium.name,
    @ColumnInfo(name = "dynamic_color", defaultValue = "1")
    val dynamicColor: Boolean = true,
    @ColumnInfo(name = "realtime_background_keep_alive", defaultValue = "0")
    val realtimeBackgroundKeepAlive: Boolean = false,
    @ColumnInfo(name = "in_app_notification_banner_enabled", defaultValue = "1")
    val inAppNotificationBannerEnabled: Boolean = true,
    @ColumnInfo(name = "auto_check_updates_enabled", defaultValue = "1")
    val autoCheckUpdatesEnabled: Boolean = true,
    @ColumnInfo(name = "update_channel", defaultValue = "'Stable'")
    val updateChannel: String = "Stable",
    @ColumnInfo(name = "ignored_update_version")
    val ignoredUpdateVersion: String? = null,
    @ColumnInfo(name = "last_update_check_epoch_ms", defaultValue = "0")
    val lastUpdateCheckEpochMillis: Long = 0L,
    @ColumnInfo(name = "client_device_id")
    val clientDeviceId: String? = null,
) {
    companion object {
        const val SINGLETON_ID: Int = 1
    }
}

/** `panel_home_layout` 单行首页与底栏布局表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_HOME_LAYOUT)
internal data class PanelHomeLayoutEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "nav_modules_customized", defaultValue = "0")
    val navModulesCustomized: Boolean = false,
    @ColumnInfo(name = "home_module_ids_json", defaultValue = "'[]'")
    val homeModuleIds: List<String> = emptyList(),
    @ColumnInfo(name = "hidden_module_ids_json", defaultValue = "'[]'")
    val hiddenModuleIds: Set<String> = emptySet(),
    @ColumnInfo(name = "home_card_ids_json", defaultValue = "'[]'")
    val homeCardIds: List<String> = emptyList(),
    @ColumnInfo(name = "hidden_card_ids_json", defaultValue = "'[]'")
    val hiddenCardIds: Set<String> = emptySet(),
    @ColumnInfo(name = "nav_module_ids_json", defaultValue = "'[]'")
    val navModuleIds: List<String> = emptyList(),
) {
    companion object {
        const val SINGLETON_ID: Int = 1
    }
}

/** `panel_settings_storage_policies` 存储域保留策略表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_SETTINGS_STORAGE_POLICIES)
internal data class StoragePolicyEntity(
    @PrimaryKey
    @ColumnInfo(name = "domain_id")
    val domainId: String,
    @ColumnInfo(name = "enabled", defaultValue = "1")
    val enabled: Boolean,
    @ColumnInfo(name = "retention_days", defaultValue = "7")
    val retentionDays: Int,
    @ColumnInfo(name = "max_count", defaultValue = "5000")
    val maxCount: Int,
) {
    fun toDomain(): DomainStoragePolicy =
        DomainStoragePolicy(
            enabled = enabled,
            retentionDays = retentionDays,
            maxCount = maxCount,
        )
}

/** `panel_settings_notification_channels` 通知渠道开关表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_SETTINGS_NOTIFICATION_CHANNELS)
internal data class NotificationChannelEntity(
    @PrimaryKey
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "enabled", defaultValue = "1")
    val enabled: Boolean,
)

/** `panel_settings_background_subscriptions` 后台持续事件订阅开关表实体（docs/ARCHITECTURE.md §8）。 */
@Entity(tableName = DatabaseTables.PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS)
internal data class BackgroundSubscriptionEntity(
    @PrimaryKey
    @ColumnInfo(name = "subscription_id")
    val subscriptionId: String,
    @ColumnInfo(name = "enabled", defaultValue = "0")
    val enabled: Boolean,
)

@Dao
internal interface PanelSettingsDao {
    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_GENERAL} WHERE singleton_id = 1")
    fun observeGeneral(): Flow<PanelSettingsEntity?>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_GENERAL} WHERE singleton_id = 1")
    suspend fun getGeneral(): PanelSettingsEntity?

    @Query("SELECT current_profile_id FROM ${DatabaseTables.PANEL_SETTINGS_GENERAL} WHERE singleton_id = 1")
    fun observeCurrentProfileId(): Flow<String?>

    @Query("SELECT current_profile_id FROM ${DatabaseTables.PANEL_SETTINGS_GENERAL} WHERE singleton_id = 1")
    suspend fun getCurrentProfileId(): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGeneralIfMissing(entity: PanelSettingsEntity)

    @Query(
        """
        UPDATE ${DatabaseTables.PANEL_SETTINGS_GENERAL}
        SET theme_mode = :themeMode,
            theme_style = :themeStyle,
            dynamic_color = :dynamicColor,
            realtime_background_keep_alive = :realtimeBackgroundKeepAlive,
            in_app_notification_banner_enabled = :inAppNotificationBannerEnabled,
            auto_check_updates_enabled = :autoCheckUpdatesEnabled,
            update_channel = :updateChannel,
            ignored_update_version = :ignoredUpdateVersion,
            last_update_check_epoch_ms = :lastUpdateCheckEpochMillis
        WHERE singleton_id = 1
        """,
    )
    suspend fun updateGeneralFields(
        themeMode: String,
        themeStyle: String,
        dynamicColor: Boolean,
        realtimeBackgroundKeepAlive: Boolean,
        inAppNotificationBannerEnabled: Boolean,
        autoCheckUpdatesEnabled: Boolean,
        updateChannel: String,
        ignoredUpdateVersion: String?,
        lastUpdateCheckEpochMillis: Long,
    )

    @Query("UPDATE ${DatabaseTables.PANEL_SETTINGS_GENERAL} SET current_profile_id = :profileId WHERE singleton_id = 1")
    suspend fun updateCurrentProfileId(profileId: String?)

    @Query("SELECT client_device_id FROM ${DatabaseTables.PANEL_SETTINGS_GENERAL} WHERE singleton_id = 1")
    suspend fun getClientDeviceId(): String?

    @Query("UPDATE ${DatabaseTables.PANEL_SETTINGS_GENERAL} SET client_device_id = :clientDeviceId WHERE singleton_id = 1")
    suspend fun updateClientDeviceId(clientDeviceId: String)

    @Query("SELECT * FROM ${DatabaseTables.PANEL_HOME_LAYOUT} WHERE singleton_id = 1")
    fun observeHomeLayout(): Flow<PanelHomeLayoutEntity?>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_HOME_LAYOUT} WHERE singleton_id = 1")
    suspend fun getHomeLayout(): PanelHomeLayoutEntity?

    @Upsert
    suspend fun upsertHomeLayout(entity: PanelHomeLayoutEntity)

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_STORAGE_POLICIES} ORDER BY domain_id ASC")
    fun observeStoragePolicies(): Flow<List<StoragePolicyEntity>>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_STORAGE_POLICIES} ORDER BY domain_id ASC")
    suspend fun getStoragePolicies(): List<StoragePolicyEntity>

    @Upsert
    suspend fun upsertStoragePolicies(entities: List<StoragePolicyEntity>)

    @Query("DELETE FROM ${DatabaseTables.PANEL_SETTINGS_STORAGE_POLICIES} WHERE domain_id IN (:domainIds)")
    suspend fun deleteStoragePoliciesByIds(domainIds: List<String>)

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_NOTIFICATION_CHANNELS} ORDER BY channel_id ASC")
    fun observeNotificationChannels(): Flow<List<NotificationChannelEntity>>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_NOTIFICATION_CHANNELS} ORDER BY channel_id ASC")
    suspend fun getNotificationChannels(): List<NotificationChannelEntity>

    @Upsert
    suspend fun upsertNotificationChannels(entities: List<NotificationChannelEntity>)

    @Query("DELETE FROM ${DatabaseTables.PANEL_SETTINGS_NOTIFICATION_CHANNELS} WHERE channel_id IN (:channelIds)")
    suspend fun deleteNotificationChannelsByIds(channelIds: List<String>)

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS} ORDER BY subscription_id ASC")
    fun observeBackgroundSubscriptions(): Flow<List<BackgroundSubscriptionEntity>>

    @Query("SELECT * FROM ${DatabaseTables.PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS} ORDER BY subscription_id ASC")
    suspend fun getBackgroundSubscriptions(): List<BackgroundSubscriptionEntity>

    @Upsert
    suspend fun upsertBackgroundSubscriptions(entities: List<BackgroundSubscriptionEntity>)

    @Query("DELETE FROM ${DatabaseTables.PANEL_SETTINGS_BACKGROUND_SUBSCRIPTIONS} WHERE subscription_id IN (:subscriptionIds)")
    suspend fun deleteBackgroundSubscriptionsByIds(subscriptionIds: List<String>)
}
