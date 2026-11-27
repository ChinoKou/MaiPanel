package io.github.chinokou.maipanel.core.data.apps.chat

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow

/** 按实例隔离的聊天流实时观察事件底层仓库接口（docs/ARCHITECTURE.md §8）。 */
public interface AppChatObserveEventStore {
    /** 观察某个实例下全部已持久化观察事件（按事件时间与序号升序）。 */
    public fun observeEvents(profileId: ProfileId): Flow<List<AppChatObserveEventEntry>>

    /** 追加或原地覆盖更新一条实时观察事件（同一 Planner 轮次按 `dedupKey` 覆盖）。 */
    public suspend fun appendOrUpdateLive(
        profileId: ProfileId,
        entry: AppChatObserveEventEntry,
        policy: DomainStoragePolicy = DomainStoragePolicy(),
    ): Boolean

    /** 合并来自历史分页加载的一批观察事件，按 `dedupKey` 去重或原地升级 Planner 轮次。 */
    public suspend fun mergeBatch(
        profileId: ProfileId,
        entries: List<AppChatObserveEventEntry>,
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
    ): List<StoredAppChatObserveEvent>

    public suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): List<StoredAppChatObserveEvent>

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

    public suspend fun currentEvents(profileId: ProfileId): List<AppChatObserveEventEntry>

    public suspend fun flush() {}
}
