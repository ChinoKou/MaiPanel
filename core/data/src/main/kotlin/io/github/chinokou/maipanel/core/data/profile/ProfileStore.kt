package io.github.chinokou.maipanel.core.data.profile

import kotlinx.coroutines.flow.Flow

/**
 * 实例档案与当前实例的保存处（docs/ARCHITECTURE.md §6.1、§8）。
 *
 * [profiles] 的顺序是写入顺序，界面排序由界面层决定。[setCurrent] 传入不存在的 id 时抛出
 * [IllegalArgumentException]（编程错误）；[delete] 同时清除指向该实例的当前项。
 * 实现方是 DataStore 文件，同一文件只能有一个活动实例，因此本接口继承 [AutoCloseable]。
 */
public interface ProfileStore : AutoCloseable {
    /** 全部实例档案，按写入顺序。 */
    public val profiles: Flow<List<BackendProfile>>

    /** 当前实例 id；没有当前实例时为 null。 */
    public val currentProfileId: Flow<ProfileId?>

    /** 当前实例档案；没有当前实例或当前项指向已删除的实例时为 null。 */
    public suspend fun currentProfile(): BackendProfile?

    /** 按 [BackendProfile.id] 替换或追加档案。 */
    public suspend fun upsert(profile: BackendProfile)

    /** 删除档案，并清除指向它的当前项。 */
    public suspend fun delete(id: ProfileId)

    /** 设置当前实例；[id] 为 null 表示没有当前实例。 */
    public suspend fun setCurrent(id: ProfileId?)
}
