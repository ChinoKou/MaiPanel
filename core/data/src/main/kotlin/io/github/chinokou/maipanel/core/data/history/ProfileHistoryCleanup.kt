package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.data.profile.ProfileId

/**
 * 实例删除时触发的本地历史记录清理接口（docs/ARCHITECTURE.md §8）。
 *
 * 先清空活跃内存缓存再移除磁盘目录，避免残留数据被复用。
 */
public fun interface ProfileHistoryCleanup {
    /** 删除 [profileId] 的全部历史记录目录与内存缓存。 */
    public suspend fun deleteProfileHistory(profileId: ProfileId)
}

/** 联合清理 [LogHistoryStore] 与 [HistoryStorageRoot] 的默认实现。 */
public class FileProfileHistoryCleanup(
    private val storageRoot: HistoryStorageRoot,
    private val logHistoryStore: LogHistoryStore,
) : ProfileHistoryCleanup {
    override suspend fun deleteProfileHistory(profileId: ProfileId) {
        logHistoryStore.clearProfileLogs(profileId)
        storageRoot.deleteProfileHistory(profileId)
    }
}
