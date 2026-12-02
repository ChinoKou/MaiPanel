package io.github.chinokou.maipanel.core.data.apps.chat

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow

/** 按实例隔离的麦麦聊天消息底层仓库接口（docs/ARCHITECTURE.md §8）。 */
public interface AppChatMessageStore {
    /** 观察某个实例下全部标签页的持久化聊天消息（按时间升序）。 */
    public fun observeMessages(profileId: ProfileId): Flow<List<AppChatMessageEntry>>

    /** 追加一条实时消息并按策略裁剪。若重复则返回 false。 */
    public suspend fun appendLive(
        profileId: ProfileId,
        entry: AppChatMessageEntry,
        policy: DomainStoragePolicy = DomainStoragePolicy(),
    ): Boolean

    /** 合并来自服务端历史回放或 `GET /api/chat/history` 的消息批次，自动去重。 */
    public suspend fun mergeHistory(
        profileId: ProfileId,
        tabId: String,
        entries: List<AppChatMessageEntry>,
        policy: DomainStoragePolicy = DomainStoragePolicy(),
    ): Int

    /** 清空某个实例下单个逻辑会话标签页的本地消息。 */
    public suspend fun clearTab(
        profileId: ProfileId,
        tabId: String,
    )

    public suspend fun applyPolicy(
        profileId: ProfileId,
        policy: DomainStoragePolicy,
    )

    public suspend fun queryRecords(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
        limit: Int = 50,
        offset: Int = 0,
    ): List<StoredAppChatMessage>

    public suspend fun queryRecordsAsc(
        profileId: ProfileId,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): List<StoredAppChatMessage>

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

    public suspend fun currentMessages(profileId: ProfileId): List<AppChatMessageEntry>

    public suspend fun flush() {}
}

/** 聊天实例数据清理时同步清理对应媒体缓存的监听契约。 */
public fun interface ChatMediaEvictionListener {
    public fun onProfileEvicted(profileId: ProfileId)
}

/** 麦麦聊天配置（`app_chat_config`）与按实例隔离的虚拟身份标签页（`app_chat_virtual_tabs`）仓库接口。 */
public interface AppChatConfigStore {
    public val config: Flow<AppChatConfig>

    public suspend fun updateConfig(transform: (AppChatConfig) -> AppChatConfig)

    public fun observeVirtualTabs(profileId: ProfileId): Flow<List<AppChatVirtualTab>>

    public suspend fun currentVirtualTabs(profileId: ProfileId): List<AppChatVirtualTab>

    public suspend fun upsertVirtualTab(
        profileId: ProfileId,
        tab: AppChatVirtualTab,
    )

    public suspend fun deleteVirtualTab(
        profileId: ProfileId,
        tabId: String,
    )
}
