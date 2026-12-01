package io.github.chinokou.maipanel.core.data.panel.connection

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy

/** 实例连接方式：直连与远程接入桥彻底互斥。 */
public enum class ConnectionProfileType {
    /** 地址直连。 */
    Direct,

    /** MaiPanel Bridge 远程安全隧道。 */
    Bridge,
}

/**
 * 持久化的实例档案（docs/ARCHITECTURE.md §6.1 第 1 条、§8）。
 *
 * [cleartextAcknowledged] 记录用户对明文 HTTP 端点的确认（docs/ARCHITECTURE.md §6.7 第 2 条）；
 * [autoLogin] 记录启动时是否自动连接该实例；[accessToken] 仅在用户勾选“记住令牌”时保存，
 * 未勾选时为 null，令牌只驻留于当前会话内存；[connectionType] 与 [bridgeConfig] 互斥绑定。
 */
public data class BackendProfile(
    public val id: ProfileId,
    public val displayName: String,
    public val endpoint: ServerEndpoint,
    public val trustPolicy: TrustPolicy,
    public val cleartextAcknowledged: Boolean,
    public val accessToken: Secret? = null,
    public val autoLogin: Boolean = false,
    public val connectionType: ConnectionProfileType = ConnectionProfileType.Direct,
    public val bridgeConfig: BridgeConfig? = null,
) {
    init {
        when (connectionType) {
            ConnectionProfileType.Direct -> {
                require(bridgeConfig == null) { "直连档案不能携带远程接入桥配置" }
            }

            ConnectionProfileType.Bridge -> {
                require(bridgeConfig != null) { "远程接入桥档案必须携带完整配置" }
            }
        }
    }

    /** 是否为远程接入桥档案。 */
    public val isBridge: Boolean
        get() = connectionType == ConnectionProfileType.Bridge

    /** 返回不含凭证的端点展示地址（默认端口自动省略）。 */
    public fun displayAddress(): String {
        val bridge: BridgeConfig? = bridgeConfig
        if (connectionType == ConnectionProfileType.Bridge && bridge != null) {
            return "bridge://${bridge.remoteOverlayHost}:${bridge.remotePort}"
        }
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
