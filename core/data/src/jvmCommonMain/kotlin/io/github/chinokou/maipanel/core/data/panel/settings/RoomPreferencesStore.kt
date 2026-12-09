package io.github.chinokou.maipanel.core.data.panel.settings

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.UUID

/**
 * 基于 Room 3 的 [PreferencesStore] 实现（docs/ARCHITECTURE.md §8）。
 *
 * 联合观察 `panel_settings_general`、`panel_home_layout`、`panel_settings_storage_policies`、
 * `panel_settings_notification_channels` 与 `panel_settings_background_subscriptions` 五张表；
 * 写入时在单个 Room 写事务内增量同步变化项。
 */
public class RoomPreferencesStore(
    private val database: MaiPanelDatabase,
) : PreferencesStore {
    private val dao: PanelSettingsDao
        get() = database.room.panelSettingsDao()

    override val preferences: Flow<AppPreferences> =
        combine(
            dao.observeGeneral(),
            dao.observeHomeLayout(),
            dao.observeStoragePolicies(),
            dao.observeNotificationChannels(),
            dao.observeBackgroundSubscriptions(),
        ) { general, layout, policies, channels, subscriptions ->
            assemblePreferences(
                general = general ?: PanelSettingsEntity(),
                layout = layout ?: PanelHomeLayoutEntity(),
                policies = policies,
                channels = channels,
                subscriptions = subscriptions,
            )
        }.distinctUntilChanged()

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        database.room.withWriteTransaction {
            val generalRow: PanelSettingsEntity =
                dao.getGeneral() ?: PanelSettingsEntity().also { defaultRow ->
                    dao.insertGeneralIfMissing(defaultRow)
                }
            val layoutRow: PanelHomeLayoutEntity = dao.getHomeLayout() ?: PanelHomeLayoutEntity()
            val policyRows: List<StoragePolicyEntity> = dao.getStoragePolicies()
            val channelRows: List<NotificationChannelEntity> = dao.getNotificationChannels()
            val subscriptionRows: List<BackgroundSubscriptionEntity> = dao.getBackgroundSubscriptions()
            val current: AppPreferences =
                assemblePreferences(generalRow, layoutRow, policyRows, channelRows, subscriptionRows)
            val next: AppPreferences = transform(current)
            if (next == current) {
                return@withWriteTransaction
            }

            if (generalSettingsChanged(current, next)) {
                dao.updateGeneralFields(
                    themeMode = next.themeMode.name,
                    themeStyle = next.themeStyle.name,
                    dynamicColor = next.dynamicColor,
                    realtimeBackgroundKeepAlive = next.realtimeBackgroundKeepAlive,
                    inAppNotificationBannerEnabled = next.inAppNotificationBannerEnabled,
                    autoCheckUpdatesEnabled = next.autoCheckUpdatesEnabled,
                    updateChannel = next.updateChannel.name,
                    ignoredUpdateVersion = next.ignoredUpdateVersion,
                    lastUpdateCheckEpochMillis = next.lastUpdateCheckEpochMillis,
                )
            }
            if (homeLayoutChanged(current, next)) {
                dao.upsertHomeLayout(
                    PanelHomeLayoutEntity(
                        singletonId = PanelHomeLayoutEntity.SINGLETON_ID,
                        navModulesCustomized = next.navModulesCustomized,
                        homeModuleIds = next.homeModuleIds,
                        hiddenModuleIds = next.hiddenModuleIds,
                        homeCardIds = next.homeCardIds,
                        hiddenCardIds = next.hiddenCardIds,
                        navModuleIds = next.navModuleIds,
                    ),
                )
            }
            if (current.domainPolicies != next.domainPolicies) {
                syncStoragePolicies(current.domainPolicies, next.domainPolicies)
            }
            if (current.notificationChannelsEnabled != next.notificationChannelsEnabled) {
                syncNotificationChannels(current.notificationChannelsEnabled, next.notificationChannelsEnabled)
            }
            if (current.backgroundSubscriptionsEnabled != next.backgroundSubscriptionsEnabled) {
                syncBackgroundSubscriptions(
                    current.backgroundSubscriptionsEnabled,
                    next.backgroundSubscriptionsEnabled,
                )
            }
        }
    }

    override suspend fun ensureClientDeviceId(): String =
        database.room.withWriteTransaction {
            val existing: String? = dao.getClientDeviceId()?.trim()?.takeIf(String::isNotEmpty)
            if (existing != null) {
                if (existing.startsWith(LEGACY_DEVICE_ID_PREFIX)) {
                    val migrated: String = "$CLIENT_DEVICE_ID_PREFIX${existing.removePrefix(LEGACY_DEVICE_ID_PREFIX)}"
                    dao.updateClientDeviceId(migrated)
                    return@withWriteTransaction migrated
                }
                return@withWriteTransaction existing
            }
            val generated = "$CLIENT_DEVICE_ID_PREFIX${UUID.randomUUID().toString().replace("-", "").take(12)}"
            dao.insertGeneralIfMissing(PanelSettingsEntity(clientDeviceId = generated))
            val stored: String? = dao.getClientDeviceId()?.trim()?.takeIf(String::isNotEmpty)
            if (stored != null) {
                stored
            } else {
                dao.updateClientDeviceId(generated)
                generated
            }
        }

    private suspend fun syncStoragePolicies(
        previous: Map<String, DomainStoragePolicy>,
        next: Map<String, DomainStoragePolicy>,
    ) {
        val removedKeys: List<String> = (previous.keys - next.keys).toList()
        if (removedKeys.isNotEmpty()) {
            dao.deleteStoragePoliciesByIds(removedKeys)
        }
        val changedEntities: List<StoragePolicyEntity> =
            next
                .filter { (key, value) -> previous[key] != value }
                .map { (domainId, policy) ->
                    require(policy.retentionDays >= 0) { "保留天数不能为负：${policy.retentionDays}" }
                    require(policy.maxCount > 0) { "最大条数必须为正：${policy.maxCount}" }
                    StoragePolicyEntity(
                        domainId = domainId,
                        enabled = policy.enabled,
                        retentionDays = policy.retentionDays,
                        maxCount = policy.maxCount,
                    )
                }
        if (changedEntities.isNotEmpty()) {
            dao.upsertStoragePolicies(changedEntities)
        }
    }

    private suspend fun syncNotificationChannels(
        previous: Map<String, Boolean>,
        next: Map<String, Boolean>,
    ) {
        val removedKeys: List<String> = (previous.keys - next.keys).toList()
        if (removedKeys.isNotEmpty()) {
            dao.deleteNotificationChannelsByIds(removedKeys)
        }
        val changedEntities: List<NotificationChannelEntity> =
            next
                .filter { (key, value) -> previous[key] != value }
                .map { (channelId, enabled) ->
                    NotificationChannelEntity(
                        channelId = channelId,
                        enabled = enabled,
                    )
                }
        if (changedEntities.isNotEmpty()) {
            dao.upsertNotificationChannels(changedEntities)
        }
    }

    private suspend fun syncBackgroundSubscriptions(
        previous: Map<String, Boolean>,
        next: Map<String, Boolean>,
    ) {
        val removedKeys: List<String> = (previous.keys - next.keys).toList()
        if (removedKeys.isNotEmpty()) {
            dao.deleteBackgroundSubscriptionsByIds(removedKeys)
        }
        val changedEntities: List<BackgroundSubscriptionEntity> =
            next
                .filter { (key, value) -> previous[key] != value }
                .map { (subscriptionId, enabled) ->
                    BackgroundSubscriptionEntity(
                        subscriptionId = subscriptionId,
                        enabled = enabled,
                    )
                }
        if (changedEntities.isNotEmpty()) {
            dao.upsertBackgroundSubscriptions(changedEntities)
        }
    }

    private fun assemblePreferences(
        general: PanelSettingsEntity,
        layout: PanelHomeLayoutEntity,
        policies: List<StoragePolicyEntity>,
        channels: List<NotificationChannelEntity>,
        subscriptions: List<BackgroundSubscriptionEntity>,
    ): AppPreferences =
        AppPreferences(
            themeMode = ThemeMode.entries.firstOrNull { mode -> mode.name == general.themeMode } ?: ThemeMode.System,
            themeStyle = ThemeStyle.entries.firstOrNull { style -> style.name == general.themeStyle } ?: ThemeStyle.Millennium,
            dynamicColor = general.dynamicColor,
            homeModuleIds = layout.homeModuleIds,
            hiddenModuleIds = layout.hiddenModuleIds,
            homeCardIds = layout.homeCardIds,
            hiddenCardIds = layout.hiddenCardIds,
            navModuleIds = layout.navModuleIds,
            navModulesCustomized = layout.navModulesCustomized,
            realtimeBackgroundKeepAlive = general.realtimeBackgroundKeepAlive,
            inAppNotificationBannerEnabled = general.inAppNotificationBannerEnabled,
            autoCheckUpdatesEnabled = general.autoCheckUpdatesEnabled,
            updateChannel = AppUpdateChannel.entries.firstOrNull { ch -> ch.name == general.updateChannel } ?: AppUpdateChannel.Stable,
            ignoredUpdateVersion = general.ignoredUpdateVersion,
            lastUpdateCheckEpochMillis = general.lastUpdateCheckEpochMillis,
            domainPolicies = policies.associate { row -> row.domainId to row.toDomain() },
            notificationChannelsEnabled = channels.associate { row -> row.channelId to row.enabled },
            backgroundSubscriptionsEnabled = subscriptions.associate { row -> row.subscriptionId to row.enabled },
        )

    private fun generalSettingsChanged(
        current: AppPreferences,
        next: AppPreferences,
    ): Boolean =
        current.themeMode != next.themeMode ||
            current.themeStyle != next.themeStyle ||
            current.dynamicColor != next.dynamicColor ||
            current.realtimeBackgroundKeepAlive != next.realtimeBackgroundKeepAlive ||
            current.inAppNotificationBannerEnabled != next.inAppNotificationBannerEnabled ||
            current.autoCheckUpdatesEnabled != next.autoCheckUpdatesEnabled ||
            current.updateChannel != next.updateChannel ||
            current.ignoredUpdateVersion != next.ignoredUpdateVersion ||
            current.lastUpdateCheckEpochMillis != next.lastUpdateCheckEpochMillis

    private fun homeLayoutChanged(
        current: AppPreferences,
        next: AppPreferences,
    ): Boolean =
        current.navModulesCustomized != next.navModulesCustomized ||
            current.homeModuleIds != next.homeModuleIds ||
            current.hiddenModuleIds != next.hiddenModuleIds ||
            current.homeCardIds != next.homeCardIds ||
            current.hiddenCardIds != next.hiddenCardIds ||
            current.navModuleIds != next.navModuleIds
}

private const val CLIENT_DEVICE_ID_PREFIX: String = "maipanel-"
private const val LEGACY_DEVICE_ID_PREFIX: String = "mp-"
