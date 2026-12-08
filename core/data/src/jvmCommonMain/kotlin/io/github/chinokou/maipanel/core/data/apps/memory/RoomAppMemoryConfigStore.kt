package io.github.chinokou.maipanel.core.data.apps.memory

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 基于 Room 3 `app_memory_config` 表的长期记忆应用配置仓库。 */
public class RoomAppMemoryConfigStore(
    private val database: MaiPanelDatabase,
) : AppMemoryConfigStore {
    private val dao: AppMemoryConfigDao
        get() = database.room.appMemoryConfigDao()

    override val config: Flow<AppMemoryConfig> =
        dao
            .observe()
            .map { row -> row?.toDomain() ?: AppMemoryConfig() }
            .distinctUntilChanged()

    override suspend fun update(transform: (AppMemoryConfig) -> AppMemoryConfig) {
        database.room.withWriteTransaction {
            val existing: AppMemoryConfigEntity? = dao.get()
            val current: AppMemoryConfig = existing?.toDomain() ?: AppMemoryConfig()
            val next: AppMemoryConfig = transform(current)
            if (next != current || existing == null) {
                dao.upsert(AppMemoryConfigEntity.fromDomain(next))
            }
        }
    }
}
