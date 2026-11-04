package io.github.chinokou.maipanel.feature.connection.domain

import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.util.UUID

/**
 * 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§8）。
 *
 * 只读取与写入档案，不持有会话：切换与删除经 [SessionController] 完成。本机数据写入的 `IOException`
 * 原样向上传递，由 ViewModel 显示为"本机数据写入失败"并保留页面上的输入。删除实例时在会话与档案
 * 删除之后清理该实例的编辑器草稿，清理失败只记日志（与凭证条目的删除一致）。
 */
internal class ProfileRepository(
    private val profileStore: ProfileStore,
    private val sessionController: SessionController,
    private val draftStore: DraftStore,
    private val logger: Logger,
) {
    /** 全部实例档案，按写入顺序；排序由界面层按显示名完成。 */
    val profiles: Flow<List<BackendProfile>> = profileStore.profiles

    /** 当前实例 id；没有当前实例时为 null。 */
    val currentProfileId: Flow<ProfileId?> = profileStore.currentProfileId

    /** 当前实例档案。 */
    suspend fun currentProfile(): BackendProfile? = profileStore.currentProfile()

    /** 按 id 取得档案。 */
    suspend fun profile(id: ProfileId): BackendProfile? = profileStore.profiles.first().firstOrNull { profile -> profile.id == id }

    /**
     * 保存实例档案。
     *
     * [profileId] 为 null 时新建：生成新的 `ProfileId` 与 `CredentialRef`；否则更新已有档案并保留凭证引用。
     * 新建或编辑当前实例时经 [SessionController.selectProfile] 写入当前项并重新握手。
     */
    suspend fun save(
        profileId: ProfileId?,
        displayName: String,
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
    ): BackendProfile {
        val existing: BackendProfile? = profileId?.let { id -> profile(id) }
        require(profileId == null || existing != null) { "编辑的实例不存在：${profileId?.value}" }
        val id: ProfileId = existing?.id ?: ProfileId(UUID.randomUUID().toString())
        val credential: CredentialRef = existing?.credential ?: CredentialRef("credential-" + id.value)
        val profile: BackendProfile =
            BackendProfile(
                id = id,
                displayName = displayName,
                endpoint = endpoint,
                trustPolicy = trustPolicy,
                cleartextAcknowledged = cleartextAcknowledged,
                credential = credential,
            )
        profileStore.upsert(profile)
        val currentId: ProfileId? = profileStore.currentProfileId.first()
        if (existing == null || currentId == id) {
            sessionController.selectProfile(id)
        }
        return profile
    }

    /** 删除实例档案；删除当前实例时由 [SessionController] 关闭会话并发布 `NoProfile`，随后清理草稿。 */
    suspend fun delete(id: ProfileId) {
        sessionController.deleteProfile(id)
        try {
            draftStore.deleteAll(id)
        } catch (error: IOException) {
            // 草稿清理失败不影响已完成的实例删除，残留草稿不会进入其他实例。
            logger.error("删除实例的草稿失败", error)
        }
    }

    /** 切换当前实例。 */
    suspend fun select(id: ProfileId) {
        sessionController.selectProfile(id)
    }
}
