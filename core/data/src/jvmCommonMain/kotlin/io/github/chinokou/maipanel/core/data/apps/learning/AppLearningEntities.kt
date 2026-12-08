package io.github.chinokou.maipanel.core.data.apps.learning

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import kotlinx.coroutines.flow.Flow

/** `app_learning_config` 单行设备全局配置表。 */
@Entity(tableName = DatabaseTables.APP_LEARNING_CONFIG)
internal data class AppLearningConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "last_section", defaultValue = "'expression'")
    val lastSection: String = AppLearningConfig.DEFAULT_SECTION,
    @ColumnInfo(name = "expression_sort_by", defaultValue = "'time'")
    val expressionSortBy: String = AppLearningConfig.DEFAULT_SORT_BY,
    @ColumnInfo(name = "expression_page_size", defaultValue = "20")
    val expressionPageSize: Int = AppLearningConfig.DEFAULT_LIST_PAGE_SIZE,
    @ColumnInfo(name = "expression_include_legacy", defaultValue = "1")
    val expressionIncludeLegacy: Boolean = true,
    @ColumnInfo(name = "jargon_sort_by", defaultValue = "'time'")
    val jargonSortBy: String = AppLearningConfig.DEFAULT_SORT_BY,
    @ColumnInfo(name = "jargon_page_size", defaultValue = "20")
    val jargonPageSize: Int = AppLearningConfig.DEFAULT_LIST_PAGE_SIZE,
    @ColumnInfo(name = "emoji_status_filter", defaultValue = "'adopted'")
    val emojiStatusFilter: String = AppLearningConfig.DEFAULT_EMOJI_STATUS,
    @ColumnInfo(name = "emoji_sort_by", defaultValue = "'register_time'")
    val emojiSortBy: String = AppLearningConfig.DEFAULT_EMOJI_SORT_BY,
    @ColumnInfo(name = "emoji_sort_order", defaultValue = "'desc'")
    val emojiSortOrder: String = AppLearningConfig.DEFAULT_EMOJI_SORT_ORDER,
    @ColumnInfo(name = "emoji_page_size", defaultValue = "24")
    val emojiPageSize: Int = AppLearningConfig.DEFAULT_EMOJI_PAGE_SIZE,
) {
    fun toDomain(): AppLearningConfig =
        AppLearningConfig(
            lastSection = lastSection,
            expressionSortBy = expressionSortBy,
            expressionPageSize = expressionPageSize,
            expressionIncludeLegacy = expressionIncludeLegacy,
            jargonSortBy = jargonSortBy,
            jargonPageSize = jargonPageSize,
            emojiStatusFilter = emojiStatusFilter,
            emojiSortBy = emojiSortBy,
            emojiSortOrder = emojiSortOrder,
            emojiPageSize = emojiPageSize,
        )

    companion object {
        const val SINGLETON_ID: Int = 1

        fun fromDomain(config: AppLearningConfig): AppLearningConfigEntity =
            AppLearningConfigEntity(
                singletonId = SINGLETON_ID,
                lastSection = config.lastSection,
                expressionSortBy = config.expressionSortBy,
                expressionPageSize = config.expressionPageSize,
                expressionIncludeLegacy = config.expressionIncludeLegacy,
                jargonSortBy = config.jargonSortBy,
                jargonPageSize = config.jargonPageSize,
                emojiStatusFilter = config.emojiStatusFilter,
                emojiSortBy = config.emojiSortBy,
                emojiSortOrder = config.emojiSortOrder,
                emojiPageSize = config.emojiPageSize,
            )
    }
}

@Dao
internal interface AppLearningConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.APP_LEARNING_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<AppLearningConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.APP_LEARNING_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): AppLearningConfigEntity?

    @Upsert
    suspend fun upsert(entity: AppLearningConfigEntity)
}
