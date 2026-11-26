package io.github.chinokou.maipanel.core.data.apps.logs

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow

/** 按实例隔离的实时日志应用底层仓库接口（docs/ARCHITECTURE.md §8）。 */
public interface AppLogStore {
    public fun observeEntries(profileId: ProfileId): Flow<List<AppLogEntry>>

    public suspend fun appendLive(
        profileId: ProfileId,
        entry: AppLogEntry,
        policy: DomainStoragePolicy = DomainStoragePolicy(),
    ): Boolean

    public suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<AppLogEntry>,
        policy: DomainStoragePolicy = DomainStoragePolicy(),
    ): Int

    public suspend fun applyPolicy(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    )

    public suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
        limit: Int = 50,
        offset: Int = 0,
    ): List<StoredAppLog>

    public suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): List<StoredAppLog>

    public suspend fun countRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): Int

    public suspend fun queryTimeSpan(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): StorageTimeSpan?

    public suspend fun deleteMatching(
        profileId: ProfileId,
        filter: StorageRecordFilter,
    ): Int

    public suspend fun deleteBySeqs(
        profileId: ProfileId,
        seqs: Set<Long>,
    ): Int

    public suspend fun clear(profileId: ProfileId)

    public suspend fun currentEntries(profileId: ProfileId): List<AppLogEntry>

    public suspend fun flush() {}
}

/** 实时日志应用配置（`app_logs_config`）仓库接口。 */
public interface AppLogsConfigStore {
    public val config: Flow<AppLogsConfig>

    public suspend fun update(transform: (AppLogsConfig) -> AppLogsConfig)
}
