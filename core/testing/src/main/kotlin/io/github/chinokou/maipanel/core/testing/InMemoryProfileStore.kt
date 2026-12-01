package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

/** 内存实现的 [ProfileStore]（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class InMemoryProfileStore : ProfileStore {
    private val mutableProfiles: MutableStateFlow<List<BackendProfile>> = MutableStateFlow(emptyList())

    private val mutableCurrentProfileId: MutableStateFlow<ProfileId?> = MutableStateFlow<ProfileId?>(null)

    /** 非空时 [upsert] 抛出该异常且不写入。 */
    public var upsertFailure: IOException? = null

    /** 非空时 [delete] 抛出该异常且不删除。 */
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
            val normalized: List<BackendProfile> =
                if (profile.autoLogin) {
                    existing.map { candidate ->
                        if (candidate.id != profile.id && candidate.autoLogin) {
                            candidate.copy(autoLogin = false)
                        } else {
                            candidate
                        }
                    }
                } else {
                    existing
                }
            if (normalized.any { candidate -> candidate.id == profile.id }) {
                normalized.map { candidate -> if (candidate.id == profile.id) profile else candidate }
            } else {
                normalized + profile
            }
        }
    }

    override suspend fun updateAccessToken(
        id: ProfileId,
        accessToken: Secret?,
    ) {
        upsertFailure?.let { failure -> throw failure }
        require(mutableProfiles.value.any { profile -> profile.id == id }) {
            "要更新令牌的实例不存在：${id.value}"
        }
        mutableProfiles.update { existing ->
            existing.map { candidate ->
                if (candidate.id == id) candidate.copy(accessToken = accessToken) else candidate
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

    override suspend fun setAutoLoginProfile(id: ProfileId?) {
        upsertFailure?.let { failure -> throw failure }
        require(id == null || mutableProfiles.value.any { profile -> profile.id == id }) {
            "自动登录实例必须存在于档案列表：${id?.value}"
        }
        mutableProfiles.update { existing ->
            existing.map { candidate ->
                val shouldAutoLogin: Boolean = id != null && candidate.id == id
                if (candidate.autoLogin == shouldAutoLogin) {
                    candidate
                } else {
                    candidate.copy(autoLogin = shouldAutoLogin)
                }
            }
        }
    }

    override suspend fun reorderProfiles(orderedIds: List<ProfileId>) {
        upsertFailure?.let { failure -> throw failure }
        mutableProfiles.update { existing ->
            val byId: Map<ProfileId, BackendProfile> = existing.associateBy(BackendProfile::id)
            val reordered: List<BackendProfile> =
                orderedIds.distinct().mapNotNull { id -> byId[id] }
            val placedIds: Set<ProfileId> = reordered.map(BackendProfile::id).toSet()
            reordered + existing.filterNot { profile -> profile.id in placedIds }
        }
    }
}
