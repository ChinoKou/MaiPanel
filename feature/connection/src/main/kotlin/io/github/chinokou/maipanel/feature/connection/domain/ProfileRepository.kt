package io.github.chinokou.maipanel.feature.connection.domain

import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import java.io.IOException

/**
 * 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§8）。
 *
 * 读取档案；保存经 [SessionController.saveProfile]，本机档案、连接凭证与当前项在会话互斥量中一起写入；
 * 切换与删除经 [SessionController] 完成。删除实例时在会话与档案删除之后清理该实例的编辑器草稿，清理
 * 失败只记日志（与凭证条目的删除一致）。
 */
internal class ProfileRepository(
    private val profileStore: ProfileStore,
    private val sessionController: SessionController,
    private val tokenVault: TokenVault,
    private val draftStore: DraftStore,
    private val logger: Logger,
) {
    /** 全部实例档案，按写入顺序；排序由界面层按显示名完成。 */
    val profiles: Flow<List<BackendProfile>> = profileStore.profiles

    /** 当前实例 id；没有当前实例时为 null。 */
    val currentProfileId: Flow<ProfileId?> = profileStore.currentProfileId

    /** 会话状态；编辑页据此决定维护动作是否可用。 */
    val sessionState: StateFlow<SessionState> = sessionController.state

    /** 当前实例档案。 */
    suspend fun currentProfile(): BackendProfile? = profileStore.currentProfile()

    /** 按 id 取得档案。 */
    suspend fun profile(id: ProfileId): BackendProfile? = profileStore.profiles.first().firstOrNull { profile -> profile.id == id }

    /** 该实例保存的访问令牌；没有保存时返回 null。登录页据此回填令牌框。 */
    suspend fun storedCredential(id: ProfileId): Secret? {
        val profile: BackendProfile = profile(id) ?: return null
        return tokenVault.read(profile.credential)
    }

    /** 该实例是否已有本地保存的访问令牌。 */
    suspend fun hasStoredCredential(id: ProfileId): Boolean = storedCredential(id) != null

    /**
     * 重试把内存中已生效的凭证写入本机存储。
     *
     * 只写本机，不发送服务器令牌变更请求（docs/ARCHITECTURE.md §6.3 第 5 条）。
     */
    suspend fun retryCredentialSave(id: ProfileId): ApiResult<Unit> = sessionController.saveCachedCredential(id)

    /**
     * 保存实例档案。
     *
     * [profileId] 为 null 时新建：[connectionToken] 非空时一并写入本地连接凭证，新建的实例成为当前实例
     * 并连接。写入失败分步表达，见 [ProfileSaveOutcome]。
     */
    suspend fun save(
        profileId: ProfileId?,
        displayName: String,
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
        connectionToken: Secret?,
        autoLogin: Boolean = false,
        rememberToken: Boolean = true,
    ): ProfileSaveOutcome =
        sessionController.saveProfile(
            profileId = profileId,
            displayName = displayName,
            endpoint = endpoint,
            trustPolicy = trustPolicy,
            cleartextAcknowledged = cleartextAcknowledged,
            connectionToken = connectionToken,
            autoLogin = autoLogin,
            rememberToken = rememberToken,
        )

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
