package io.github.chinokou.maipanel.core.data.apps.memory

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.chinokou.maipanel.core.data.database.DatabaseTables
import kotlinx.coroutines.flow.Flow

/** `app_memory_config` 单行设备全局配置表。 */
@Entity(tableName = DatabaseTables.APP_MEMORY_CONFIG)
internal data class AppMemoryConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "singleton_id")
    val singletonId: Int = SINGLETON_ID,
    @ColumnInfo(name = "last_section", defaultValue = "'search'")
    val lastSection: String = AppMemoryConfig.DEFAULT_SECTION,
    @ColumnInfo(name = "record_include_inactive", defaultValue = "0")
    val recordIncludeInactive: Boolean = false,
    @ColumnInfo(name = "record_search_limit", defaultValue = "80")
    val recordSearchLimit: Int = AppMemoryConfig.DEFAULT_RECORD_SEARCH_LIMIT,
    @ColumnInfo(name = "timeline_quick_range", defaultValue = "'7d'")
    val timelineQuickRange: String = AppMemoryConfig.DEFAULT_TIMELINE_RANGE,
    @ColumnInfo(name = "timeline_page_size", defaultValue = "30")
    val timelinePageSize: Int = AppMemoryConfig.DEFAULT_TIMELINE_PAGE_SIZE,
    @ColumnInfo(name = "graph_node_limit", defaultValue = "120")
    val graphNodeLimit: Int = AppMemoryConfig.DEFAULT_GRAPH_NODE_LIMIT,
    @ColumnInfo(name = "graph_view_mode", defaultValue = "'entity'")
    val graphViewMode: String = AppMemoryConfig.DEFAULT_GRAPH_VIEW_MODE,
    @ColumnInfo(name = "image_search_threshold", defaultValue = "0.72")
    val imageSearchThreshold: Double = AppMemoryConfig.DEFAULT_IMAGE_SEARCH_THRESHOLD,
    @ColumnInfo(name = "show_tuning_raw_toml", defaultValue = "0")
    val showTuningRawToml: Boolean = false,
) {
    fun toDomain(): AppMemoryConfig =
        AppMemoryConfig(
            lastSection = lastSection,
            recordIncludeInactive = recordIncludeInactive,
            recordSearchLimit = recordSearchLimit,
            timelineQuickRange = timelineQuickRange,
            timelinePageSize = timelinePageSize,
            graphNodeLimit = graphNodeLimit,
            graphViewMode = graphViewMode,
            imageSearchThreshold = imageSearchThreshold,
            showTuningRawToml = showTuningRawToml,
        )

    companion object {
        const val SINGLETON_ID: Int = 1

        fun fromDomain(config: AppMemoryConfig): AppMemoryConfigEntity =
            AppMemoryConfigEntity(
                singletonId = SINGLETON_ID,
                lastSection = config.lastSection,
                recordIncludeInactive = config.recordIncludeInactive,
                recordSearchLimit = config.recordSearchLimit,
                timelineQuickRange = config.timelineQuickRange,
                timelinePageSize = config.timelinePageSize,
                graphNodeLimit = config.graphNodeLimit,
                graphViewMode = config.graphViewMode,
                imageSearchThreshold = config.imageSearchThreshold,
                showTuningRawToml = config.showTuningRawToml,
            )
    }
}

@Dao
internal interface AppMemoryConfigDao {
    @Query("SELECT * FROM ${DatabaseTables.APP_MEMORY_CONFIG} WHERE singleton_id = 1")
    fun observe(): Flow<AppMemoryConfigEntity?>

    @Query("SELECT * FROM ${DatabaseTables.APP_MEMORY_CONFIG} WHERE singleton_id = 1")
    suspend fun get(): AppMemoryConfigEntity?

    @Upsert
    suspend fun upsert(entity: AppMemoryConfigEntity)
}
