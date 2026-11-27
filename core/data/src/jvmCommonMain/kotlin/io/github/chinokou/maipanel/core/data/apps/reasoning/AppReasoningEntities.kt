package io.github.chinokou.maipanel.core.data.apps.reasoning

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import kotlinx.coroutines.flow.Flow

/** `app_reasoning_config` 单行设备全局配置表。 */
@Entity(tableName = DatabaseTables.APP_REASONING_CONFIG)
internal data class AppReasoningConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "erase_nickname_on_export", defaultValue = "1")
    val eraseNicknameOnExport: Boolean = true,
) {
    fun toDomain(): AppReasoningConfig =
        AppReasoningConfig(
            eraseNicknameOnExport = eraseNicknameOnExport,
        )

    companion object {
        const val SINGLETON_ID: Int = 1

        fun fromDomain(config: AppReasoningConfig): AppReasoningConfigEntity =
            AppReasoningConfigEntity(
                singletonId = SINGLETON_ID,
                eraseNicknameOnExport = config.eraseNicknameOnExport,
            )
    }
}

@Dao
internal interface AppReasoningConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.APP_REASONING_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<AppReasoningConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.APP_REASONING_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): AppReasoningConfigEntity?

    @Upsert
    suspend fun upsert(entity: AppReasoningConfigEntity)
}
