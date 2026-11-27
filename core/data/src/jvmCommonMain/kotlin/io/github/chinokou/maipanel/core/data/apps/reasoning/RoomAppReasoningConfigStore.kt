package io.github.chinokou.maipanel.core.data.apps.reasoning

import androidx.room3.withWriteTransaction
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 基于 Room 3 `app_reasoning_config` 表的推理过程配置仓库。 */
public class RoomAppReasoningConfigStore(
    private val database: MaiPanelDatabase,
) : AppReasoningConfigStore {
    private val dao: AppReasoningConfigDao
        get() = database.room.appReasoningConfigDao()

    override val config: Flow<AppReasoningConfig> =
        dao
            .observe()
            .map { row -> row?.toDomain() ?: AppReasoningConfig() }
            .distinctUntilChanged()

    override suspend fun update(transform: (AppReasoningConfig) -> AppReasoningConfig) {
        database.room.withWriteTransaction {
            val existing: AppReasoningConfigEntity? = dao.get()
            val current: AppReasoningConfig = existing?.toDomain() ?: AppReasoningConfig()
            val next: AppReasoningConfig = transform(current)
            if (next != current || existing == null) {
                dao.upsert(AppReasoningConfigEntity.fromDomain(next))
            }
        }
    }
}
