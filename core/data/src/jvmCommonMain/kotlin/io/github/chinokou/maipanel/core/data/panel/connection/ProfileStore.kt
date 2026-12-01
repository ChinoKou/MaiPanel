package io.github.chinokou.maipanel.core.data.panel.connection

import io.github.chinokou.maipanel.core.common.security.Secret
import kotlinx.coroutines.flow.Flow

/**
 * 实例档案与当前选中实例的保存处（docs/ARCHITECTURE.md §6.1、§8）。
 *
 * [profiles] 按写入顺序排列，界面排序由界面层决定。[setCurrent] 传入不存在的 id 时抛出
 * [IllegalArgumentException]（编程错误）；[delete] 通过外键级联同步清除指向该实例的当前项以及
 * 该实例的历史日志与关联通知。
 */
public interface ProfileStore {
    /** 全部实例档案，按写入顺序。 */
    public val profiles: Flow<List<BackendProfile>>

    /** 当前实例 id；没有当前实例时为 null。 */
    public val currentProfileId: Flow<ProfileId?>

    /** 当前实例档案；没有当前实例时为 null。 */
    public suspend fun currentProfile(): BackendProfile?

    /** 按 [BackendProfile.id] 替换或追加档案。 */
    public suspend fun upsert(profile: BackendProfile)

    /** 仅更新指定实例的持久化访问令牌；[accessToken] 为 null 表示清除已保存令牌。 */
    public suspend fun updateAccessToken(
        id: ProfileId,
        accessToken: Secret?,
    )

    /** 删除档案，并同步清除指向它的当前项及级联历史数据。 */
    public suspend fun delete(id: ProfileId)

    /** 设置当前实例；[id] 为 null 表示没有当前实例。 */
    public suspend fun setCurrent(id: ProfileId?)

    /**
     * 设置全局唯一的自动登录实例；[id] 为 null 表示取消所有实例的自动登录。
     *
     * 传入不存在的实例标识时抛出 [IllegalArgumentException]。
     */
    public suspend fun setAutoLoginProfile(id: ProfileId?)

    /**
     * 按 [orderedIds] 更新实例展示顺序；未包含在列表中的已有实例按原顺序紧随其后。
     */
    public suspend fun reorderProfiles(orderedIds: List<ProfileId>)
}
