package io.github.chinokou.maipanel.core.data.database

import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigDao
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigEntity
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageDao
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntity
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventDao
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntity
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTabDao
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTabEntity
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfigDao
import io.github.chinokou.maipanel.core.data.apps.learning.AppLearningConfigEntity
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogDao
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogEntity
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigDao
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigEntity
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfigDao
import io.github.chinokou.maipanel.core.data.apps.memory.AppMemoryConfigEntity
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfigDao
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfigEntity
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileDao
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileEntity
import io.github.chinokou.maipanel.core.data.panel.home.NotificationDao
import io.github.chinokou.maipanel.core.data.panel.home.NotificationEntity
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogDao
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntity
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfigDao
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfigEntity
import io.github.chinokou.maipanel.core.data.panel.settings.BackgroundSubscriptionEntity
import io.github.chinokou.maipanel.core.data.panel.settings.NotificationChannelEntity
import io.github.chinokou.maipanel.core.data.panel.settings.PanelHomeLayoutEntity
import io.github.chinokou.maipanel.core.data.panel.settings.PanelSettingsDao
import io.github.chinokou.maipanel.core.data.panel.settings.PanelSettingsEntity
import io.github.chinokou.maipanel.core.data.panel.settings.StoragePolicyEntity
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorDao
import io.github.chinokou.maipanel.core.data.panel.settings.UpdateMirrorEntity
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.nio.file.Path

/** Room 3 集合列类型转换器：用于字符串列表与集合的 JSON 编解码。 */
internal class MaiPanelTypeConverters {
    @ColumnTypeConverter
    fun encodeStringList(values: List<String>): String = LocalJson.encodeToString(STRING_LIST_SERIALIZER, values)

    @ColumnTypeConverter
    fun decodeStringList(raw: String): List<String> =
        try {
            LocalJson.decodeFromString(STRING_LIST_SERIALIZER, raw)
        } catch (_: SerializationException) {
            emptyList()
        }

    @ColumnTypeConverter
    fun encodeStringSet(values: Set<String>): String = LocalJson.encodeToString(STRING_LIST_SERIALIZER, values.toList())

    @ColumnTypeConverter
    fun decodeStringSet(raw: String): Set<String> = decodeStringList(raw).toSet()

    private companion object {
        val STRING_LIST_SERIALIZER = ListSerializer(String.serializer())
    }
}

/**
 * MaiPanel 单库 Room 3 数据库声明（docs/ARCHITECTURE.md §8）。
 *
 * 旧架构的开发期持久化结构无需兼容，本数据库从 Schema Version 1 全新起步。
 */
@Database(
    entities = [
        ProfileEntity::class,
        PanelSettingsEntity::class,
        PanelHomeLayoutEntity::class,
        StoragePolicyEntity::class,
        NotificationChannelEntity::class,
        BackgroundSubscriptionEntity::class,
        UpdateMirrorEntity::class,
        NotificationEntity::class,
        PanelLogEntity::class,
        PanelLogsConfigEntity::class,
        AppLogEntity::class,
        AppLogsConfigEntity::class,
        AppChatMessageEntity::class,
        AppChatVirtualTabEntity::class,
        AppChatObserveEventEntity::class,
        AppChatConfigEntity::class,
        AppReasoningConfigEntity::class,
        AppLearningConfigEntity::class,
        AppMemoryConfigEntity::class,
    ],
    version = MaiPanelMigrations.CURRENT_VERSION,
    exportSchema = true,
)
@ConstructedBy(MaiPanelRoomDatabaseConstructor::class)
@ColumnTypeConverters(MaiPanelTypeConverters::class)
internal abstract class MaiPanelRoomDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun panelSettingsDao(): PanelSettingsDao

    abstract fun updateMirrorDao(): UpdateMirrorDao

    abstract fun notificationDao(): NotificationDao

    abstract fun panelLogDao(): PanelLogDao

    abstract fun panelLogsConfigDao(): PanelLogsConfigDao

    abstract fun appLogDao(): AppLogDao

    abstract fun appLogsConfigDao(): AppLogsConfigDao

    abstract fun appChatMessageDao(): AppChatMessageDao

    abstract fun appChatVirtualTabDao(): AppChatVirtualTabDao

    abstract fun appChatObserveEventDao(): AppChatObserveEventDao

    abstract fun appChatConfigDao(): AppChatConfigDao

    abstract fun appReasoningConfigDao(): AppReasoningConfigDao

    abstract fun appLearningConfigDao(): AppLearningConfigDao

    abstract fun appMemoryConfigDao(): AppMemoryConfigDao
}

// Room 3 KSP 分别为 Android 与 JVM 目标生成对应的 actual 实现。
@Suppress("KotlinNoActualForExpect")
internal expect object MaiPanelRoomDatabaseConstructor : RoomDatabaseConstructor<MaiPanelRoomDatabase> {
    override fun initialize(): MaiPanelRoomDatabase
}

/** 由各平台变体调用本平台 `Room.databaseBuilder` / `Room.inMemoryDatabaseBuilder`，避免跨变体内联不匹配。 */
internal expect fun createRoomDatabaseBuilder(path: Path?): RoomDatabase.Builder<MaiPanelRoomDatabase>
