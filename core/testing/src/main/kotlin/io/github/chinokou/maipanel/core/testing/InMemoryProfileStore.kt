package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 内存实现的 [ProfileStore]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * 行为与 DataStore 实现一致：`profiles` 按写入顺序，`upsert` 按 id 替换或追加，`delete` 同时清除
 * 指向该实例的当前项，`setCurrent` 拒绝不存在的 id。[close] 不做任何事。
 */
public class InMemoryProfileStore : ProfileStore {
    private val mutableProfiles: MutableStateFlow<List<BackendProfile>> = MutableStateFlow(emptyList())

    private val mutableCurrentProfileId: MutableStateFlow<ProfileId?> = MutableStateFlow<ProfileId?>(null)

    override val profiles: Flow<List<BackendProfile>> = mutableProfiles.asStateFlow()

    override val currentProfileId: Flow<ProfileId?> = mutableCurrentProfileId.asStateFlow()

    override suspend fun currentProfile(): BackendProfile? {
        val current: ProfileId = mutableCurrentProfileId.value ?: return null
        return mutableProfiles.value.firstOrNull { profile -> profile.id == current }
    }

    override suspend fun upsert(profile: BackendProfile) {
        mutableProfiles.update { existing ->
            if (existing.any { candidate -> candidate.id == profile.id }) {
                existing.map { candidate -> if (candidate.id == profile.id) profile else candidate }
            } else {
                existing + profile
            }
        }
    }

    override suspend fun delete(id: ProfileId) {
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
