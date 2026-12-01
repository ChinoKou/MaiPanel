package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelHandle
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.session.ProfileSaveOutcome
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * 实例档案的领域入口（docs/ARCHITECTURE.md §6.1、§8）。
 */
internal class ProfileRepository(
    private val profileStore: ProfileStore,
    private val sessionController: SessionController,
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
    suspend fun storedCredential(id: ProfileId): Secret? = profile(id)?.accessToken

    /** 该实例是否已有本地保存的访问令牌。 */
    suspend fun hasStoredCredential(id: ProfileId): Boolean = storedCredential(id) != null

    /** 保存实例档案与访问令牌。 */
    suspend fun save(
        profileId: ProfileId?,
        displayName: String,
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
        connectionToken: Secret?,
        autoLogin: Boolean = false,
        rememberToken: Boolean = true,
        connectImmediately: Boolean = true,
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
            connectImmediately = connectImmediately,
        )

    /** 保存远程接入桥实例档案与访问令牌；[reuseTunnelHandle] 非空时直接复用配对阶段活跃隧道。 */
    suspend fun saveBridge(
        profileId: ProfileId?,
        displayName: String,
        bridgeConfig: BridgeConfig,
        connectionToken: Secret? = null,
        autoLogin: Boolean = false,
        rememberToken: Boolean = true,
        connectImmediately: Boolean = true,
        reuseTunnelHandle: BridgeTunnelHandle? = null,
    ): ProfileSaveOutcome =
        sessionController.saveBridgeProfile(
            profileId = profileId,
            displayName = displayName,
            bridgeConfig = bridgeConfig,
            connectionToken = connectionToken,
            autoLogin = autoLogin,
            rememberToken = rememberToken,
            connectImmediately = connectImmediately,
            reuseTunnelHandle = reuseTunnelHandle,
        )

    /** 设置全局唯一自动登录实例；[id] 为 null 时取消所有实例自动登录。 */
    suspend fun setAutoLoginProfile(id: ProfileId?) {
        profileStore.setAutoLoginProfile(id)
    }

    /** 按拖拽后的顺序持久化实例列表次序。 */
    suspend fun reorderProfiles(orderedIds: List<ProfileId>) {
        profileStore.reorderProfiles(orderedIds)
    }

    /** 删除实例档案；删除当前实例时由 [SessionController] 关闭会话并发布 `NoProfile`。 */
    suspend fun delete(id: ProfileId) {
        sessionController.deleteProfile(id)
    }

    /** 批量删除多个实例档案。 */
    suspend fun deleteAll(ids: Collection<ProfileId>) {
        ids.forEach { id -> sessionController.deleteProfile(id) }
    }

    /** 切换当前实例。 */
    suspend fun select(id: ProfileId) {
        sessionController.selectProfile(id)
    }
}
