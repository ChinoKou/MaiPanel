package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

/**
 * 内存实现的 [ProfileStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 行为与 DataStore 实现一致：`profiles` 按写入顺序，`upsert` 按 id 替换或追加，`delete` 同时清除
 * 指向该实例的当前项，`setCurrent` 拒绝不存在的 id。[close] 不做任何事。
 */
public class InMemoryProfileStore : ProfileStore {
    private val mutableProfiles: MutableStateFlow<List<BackendProfile>> = MutableStateFlow(emptyList())

    private val mutableCurrentProfileId: MutableStateFlow<ProfileId?> = MutableStateFlow<ProfileId?>(null)

    /** 非空时 [upsert] 抛出该异常且不写入，用于验证调用方对本地写入失败的边界处理。 */
    public var upsertFailure: IOException? = null

    /** 非空时 [delete] 抛出该异常且不删除，用于验证调用方对本地写入失败的边界处理。 */
    public var deleteFailure: IOException? = null

    override val profiles: Flow<List<BackendProfile>> = mutableProfiles.asStateFlow()

    override val currentProfileId: Flow<ProfileId?> = mutableCurrentProfileId.asStateFlow()

    override suspend fun currentProfile(): BackendProfile? {
        val current: ProfileId = mutableCurrentProfileId.value ?: return null
        return mutableProfiles.value.firstOrNull { profile -> profile.id == current }
    }

    override suspend fun upsert(profile: BackendProfile) {
        upsertFailure?.let { failure -> throw failure }
        mutableProfiles.update { existing ->
            if (existing.any { candidate -> candidate.id == profile.id }) {
                existing.map { candidate -> if (candidate.id == profile.id) profile else candidate }
            } else {
                existing + profile
            }
        }
    }

    override suspend fun delete(id: ProfileId) {
        deleteFailure?.let { failure -> throw failure }
        mutableProfiles.update { existing -> existing.filterNot { profile -> profile.id == id } }
        mutableCurrentProfileId.update { current -> if (current == id) null else current }
    }

    override suspend fun setCurrent(id: ProfileId?) {
        require(id == null || mutableProfiles.value.any { profile -> profile.id == id }) {
            "当前实例必须存在于档案列表：${id?.value}"
        }
        mutableCurrentProfileId.value = id
    }

    override fun close() {}
}
