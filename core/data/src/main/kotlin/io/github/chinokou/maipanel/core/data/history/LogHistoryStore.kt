package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.coroutines.flow.Flow

/**
 * 按实例隔离的本地日志历史持久仓库（docs/ARCHITECTURE.md §8）。
 *
 * 负责实时条目去重入库、`snapshot` 窗口去重合并与按保留策略清理。
 */
public interface LogHistoryStore {
    /** 观察 [profileId] 当前本地保存的日志条目列表（按时间先后升序）。 */
    public fun observeEntries(profileId: ProfileId): Flow<List<StoredLogEntry>>

    /** 读取 [profileId] 当前已持久化的日志条目快照。 */
    public suspend fun currentEntries(profileId: ProfileId): List<StoredLogEntry>

    /**
     * 追加一条实时日志；若近期已记录相同实时标识则忽略。
     *
     * @return 是否作为新条目入库。
     */
    public suspend fun appendLive(
        profileId: ProfileId,
        entry: StoredLogEntry,
        policy: LogRetentionPolicy,
    ): Boolean

    /**
     * 合并一批服务端回放快照。
     *
     * 由于服务端每次生成 `snapshot` 都会重新生成临时序号标识，去重依据时间戳、等级、模块与内容
     * 出现次数；同一秒存在多条相同文本时仍按出现次数补齐缺失条目。
     *
     * @return 新合并入库的条目数量。
     */
    public suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<StoredLogEntry>,
        policy: LogRetentionPolicy,
    ): Int

    /** 立即按 [policy] 清理过期与超上限记录。 */
    public suspend fun applyPolicy(
        profileId: ProfileId,
        policy: LogRetentionPolicy,
    )

    /** 清空 [profileId] 全部已持久化的日志数据。 */
    public suspend fun clearProfileLogs(profileId: ProfileId)
}
