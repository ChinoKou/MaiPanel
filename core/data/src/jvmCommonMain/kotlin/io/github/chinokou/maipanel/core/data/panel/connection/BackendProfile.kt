package io.github.chinokou.maipanel.core.data.panel.connection

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy

/**
 * 持久化的实例档案（docs/ARCHITECTURE.md §6.1 第 1 条、§8）。
 *
 * [cleartextAcknowledged] 记录用户对明文 HTTP 端点的确认（docs/ARCHITECTURE.md §6.7 第 2 条）；
 * [autoLogin] 记录启动时是否自动连接该实例；[accessToken] 仅在用户勾选“记住令牌”时保存，
 * 未勾选时为 null，令牌只驻留于当前会话内存。
 */
public data class BackendProfile(
    public val id: ProfileId,
    public val displayName: String,
    public val endpoint: ServerEndpoint,
    public val trustPolicy: TrustPolicy,
    public val cleartextAcknowledged: Boolean,
    public val accessToken: Secret? = null,
    public val autoLogin: Boolean = false,
) {
    /** 返回不含凭证的端点展示地址（默认端口自动省略）。 */
    public fun displayAddress(): String {
        val schemeName: String =
            when (endpoint.scheme) {
                Scheme.Http -> "http"
                Scheme.Https -> "https"
            }
        val defaultPort: Int = if (endpoint.scheme == Scheme.Https) 443 else 80
        val portSuffix: String = if (endpoint.port == defaultPort) "" else ":${endpoint.port}"
        return "$schemeName://${endpoint.host}$portSuffix${endpoint.basePath}"
    }
}
