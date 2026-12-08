package io.github.chinokou.maipanel.core.data.apps.learning

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 基于 Room 3 `app_learning_config` 表的学习应用配置仓库。 */
public class RoomAppLearningConfigStore(
    private val database: MaiPanelDatabase,
) : AppLearningConfigStore {
    private val dao: AppLearningConfigDao
        get() = database.room.appLearningConfigDao()

    override val config: Flow<AppLearningConfig> =
        dao
            .observe()
            .map { row -> row?.toDomain() ?: AppLearningConfig() }
            .distinctUntilChanged()

    override suspend fun update(transform: (AppLearningConfig) -> AppLearningConfig) {
        database.room.withWriteTransaction {
            val existing: AppLearningConfigEntity? = dao.get()
            val current: AppLearningConfig = existing?.toDomain() ?: AppLearningConfig()
            val next: AppLearningConfig = transform(current)
            if (next != current || existing == null) {
                dao.upsert(AppLearningConfigEntity.fromDomain(next))
            }
        }
    }
}
