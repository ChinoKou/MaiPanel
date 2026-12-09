package io.github.chinokou.maipanel.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventStore
import io.github.chinokou.maipanel.core.data.apps.chat.ChatMediaEvictionListener
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatObserveEventStore
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfigStore
import io.github.chinokou.maipanel.core.data.apps.learning.RoomAppLearningConfigStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigStore
import io.github.chinokou.maipanel.core.data.apps.logs.RoomAppLogStore
import io.github.chinokou.maipanel.core.data.apps.logs.RoomAppLogsConfigStore
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfigStore
import io.github.chinokou.maipanel.core.data.apps.memory.RoomAppMemoryConfigStore
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfigStore
import io.github.chinokou.maipanel.core.data.apps.reasoning.RoomAppReasoningConfigStore
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.connection.RoomProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStorageDomainHandler
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.RoomNotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStorageDomainHandler
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfigStore
import io.github.chinokou.maipanel.core.data.panel.logs.RoomPanelLogsConfigStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.RoomPreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.RoomUpdateMirrorStore
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorStore
import io.github.chinokou.maipanel.core.data.storage.StorageDomainHandler
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import io.github.chinokou.maipanel.core.ui.platform.BackgroundSubscriptionUiSpec
import io.github.chinokou.maipanel.core.ui.storage.StorageDomainUiSpec
import io.github.chinokou.maipanel.maiPanelDatabase
import javax.inject.Singleton

/**
 * 本机持久化仓储与可插拔存储域的 Hilt 装配（docs/ARCHITECTURE.md §8）。
 *
 * 全部持久化表统一存放在单库 [MaiPanelDatabase]（`maipanel.db`）中，各数据域按需向
 * [StorageDomainHandler]、[StorageDomainUiSpec] 与 [NotificationChannelUiSpec] 注册。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object StorageModule {
    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): MaiPanelDatabase = maiPanelDatabase(context)

    @Provides
    @Singleton
    fun profileStore(
        database: MaiPanelDatabase,
        clock: Clock,
    ): ProfileStore = RoomProfileStore(database = database, clock = clock)

    @Provides
    @Singleton
    fun preferencesStore(database: MaiPanelDatabase): PreferencesStore = RoomPreferencesStore(database = database)

    @Provides
    @Singleton
    fun updateMirrorStore(database: MaiPanelDatabase): UpdateMirrorStore = RoomUpdateMirrorStore(database = database)

    @Provides
    @Singleton
    fun panelLogsConfigStore(database: MaiPanelDatabase): PanelLogsConfigStore = RoomPanelLogsConfigStore(database = database)

    @Provides
    @Singleton
    fun roomNotificationInboxStore(database: MaiPanelDatabase): RoomNotificationInboxStore = RoomNotificationInboxStore(database = database)

    @Provides
    @Singleton
    fun notificationInboxStore(store: RoomNotificationInboxStore): NotificationInboxStore = store

    @Provides
    @Singleton
    fun appLogStore(
        database: MaiPanelDatabase,
        clock: Clock,
        dispatchers: AppDispatchers,
    ): AppLogStore = RoomAppLogStore(database = database, clock = clock, dispatchers = dispatchers)

    @Provides
    @Singleton
    fun appLogsConfigStore(database: MaiPanelDatabase): AppLogsConfigStore = RoomAppLogsConfigStore(database = database)

    @Provides
    @Singleton
    fun appChatMessageStore(
        database: MaiPanelDatabase,
        clock: Clock,
        dispatchers: AppDispatchers,
        mediaEvictionListeners: Set<@JvmSuppressWildcards ChatMediaEvictionListener>,
    ): AppChatMessageStore =
        RoomAppChatMessageStore(
            database = database,
            clock = clock,
            dispatchers = dispatchers,
            onProfileEvicted = { profileId ->
                mediaEvictionListeners.forEach { listener -> listener.onProfileEvicted(profileId) }
            },
        )

    @Provides
    @Singleton
    fun appChatConfigStore(database: MaiPanelDatabase): AppChatConfigStore = RoomAppChatConfigStore(database = database)

    @Provides
    @Singleton
    fun appChatObserveEventStore(
        database: MaiPanelDatabase,
        clock: Clock,
        dispatchers: AppDispatchers,
    ): AppChatObserveEventStore = RoomAppChatObserveEventStore(database = database, clock = clock, dispatchers = dispatchers)

    @Provides
    @Singleton
    fun appReasoningConfigStore(database: MaiPanelDatabase): AppReasoningConfigStore = RoomAppReasoningConfigStore(database = database)

    @Provides
    @Singleton
    fun appLearningConfigStore(database: MaiPanelDatabase): AppLearningConfigStore = RoomAppLearningConfigStore(database = database)

    @Provides
    @Singleton
    fun appMemoryConfigStore(database: MaiPanelDatabase): AppMemoryConfigStore = RoomAppMemoryConfigStore(database = database)

    @Provides
    @Singleton
    fun storageDomainRegistry(
        database: MaiPanelDatabase,
        handlers: Set<@JvmSuppressWildcards StorageDomainHandler>,
    ): StorageDomainRegistry = StorageDomainRegistry(database = database, handlers = handlers)

    @Provides
    @IntoSet
    fun panelLogStorageDomainHandler(store: PanelLogStore): StorageDomainHandler = PanelLogStorageDomainHandler(store = store)

    @Provides
    @IntoSet
    fun notificationInboxStorageDomainHandler(store: RoomNotificationInboxStore): StorageDomainHandler =
        NotificationInboxStorageDomainHandler(store = store)

    @Provides
    @IntoSet
    fun panelLogUiSpec(): StorageDomainUiSpec =
        StorageDomainUiSpec(
            domainId = PanelLogStore.DOMAIN_ID,
            titleRes = R.string.storage_domain_panel_logs_title,
            summaryRes = R.string.storage_domain_panel_logs_summary,
            icon = MaiIcons.BotSettings.debug,
            order = 10,
        )

    @Provides
    @IntoSet
    fun notificationInboxUiSpec(): StorageDomainUiSpec =
        StorageDomainUiSpec(
            domainId = NotificationInboxStore.DOMAIN_ID,
            titleRes = R.string.storage_domain_inbox_title,
            summaryRes = R.string.storage_domain_inbox_summary,
            icon = MaiIcons.Action.notifications,
            order = 20,
        )

    @Provides
    @IntoSet
    fun systemCrashChannelUiSpec(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = CoreAlertChannels.SYSTEM_CRASH,
            titleRes = R.string.notification_channel_crash_name,
            descriptionRes = R.string.notification_channel_crash_desc,
            icon = MaiIcons.BotSettings.debug,
            importance = AlertImportance.High,
            defaultEnabled = true,
            order = 10,
        )
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CoreCatalogMultibindingsModule {
    @Multibinds
    abstract fun storageDomainHandlers(): Set<StorageDomainHandler>

    @Multibinds
    abstract fun storageDomainUiSpecs(): Set<StorageDomainUiSpec>

    @Multibinds
    abstract fun notificationChannelUiSpecs(): Set<NotificationChannelUiSpec>

    @Multibinds
    abstract fun backgroundSubscriptionUiSpecs(): Set<BackgroundSubscriptionUiSpec>

    @Multibinds
    abstract fun globalSearchSources(): Set<GlobalSearchSource>

    @Multibinds
    abstract fun chatMediaEvictionListeners(): Set<ChatMediaEvictionListener>
}
