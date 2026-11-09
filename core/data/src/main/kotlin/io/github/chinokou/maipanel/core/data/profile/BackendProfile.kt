package io.github.chinokou.maipanel.core.data.profile

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef

/**
 * 持久化的实例档案（docs/ARCHITECTURE.md §6.1 第 1 条）。
 *
 * 只保存非敏感信息；凭证以 [credential] 引用 TokenVault 中的条目。
 * [cleartextAcknowledged] 记录用户对明文 HTTP 端点的确认（docs/ARCHITECTURE.md §6.7 第 2 条）。
 * [autoLogin] 记录启动时是否自动连接这个实例。
 */
public data class BackendProfile(
    public val id: ProfileId,
    public val displayName: String,
    public val endpoint: ServerEndpoint,
    public val trustPolicy: TrustPolicy,
    public val cleartextAcknowledged: Boolean,
    public val credential: CredentialRef,
    public val autoLogin: Boolean = false,
)
