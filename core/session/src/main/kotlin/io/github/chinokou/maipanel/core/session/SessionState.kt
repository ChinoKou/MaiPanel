package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import java.time.Duration

/**
 * 会话状态（docs/ARCHITECTURE.md §6.2）。
 *
 * 由 `SessionController` 以 `StateFlow` 发布，应用外壳按状态显示对应页面（docs/ARCHITECTURE.md §10.1）。
 */
public sealed interface SessionState {
    /** 没有实例档案。 */
    public data object NoProfile : SessionState

    /** 正在握手。 */
    public data object Connecting : SessionState

    /** 目标属于本地网络且未授权（docs/ARCHITECTURE.md §6.7 第 1 条）。 */
    public data object LocalNetworkPermissionRequired : SessionState

    /**
     * 网络失败或服务不可用。
     *
     * [failure] 是网络失败的类别，界面据此区分超时、域名、无法连接、证书不受信任与 TLS 失败；
     * HTTP 失败与契约不符没有网络类别，取 null（docs/ARCHITECTURE.md §6.2 第 2 条）。
     */
    public data class Unreachable(
        public val failure: NetworkFailure?,
    ) : SessionState

    /** health 的服务身份不符。 */
    public data object NotMaiBot : SessionState

    /** 主程序版本低于下限或命中排除列表；携带服务端版本与支持范围（docs/ARCHITECTURE.md §3 第 2 条）。 */
    public data class Incompatible(
        public val serverVersion: CoreVersion,
        public val minSupported: CoreVersion,
        public val maxSupported: CoreVersion,
        public val excluded: Boolean = false,
        public val excludedVersions: List<CoreVersion> = emptyList(),
    ) : SessionState

    /**
     * 没有凭证、凭证失效或被限流。
     *
     * [retryAfter] 是 429 响应给出的等待时长；[message] 是服务端给出的说明文字。
     */
    public data class NeedsLogin(
        public val retryAfter: Duration? = null,
        public val message: String? = null,
    ) : SessionState

    /**
     * 首次配置未完成，需要向导。
     *
     * [customTokenRequired] 为 true 时仍需设置自定义访问令牌；[firstSetup] 为 true 时首次配置尚未标记完成。
     * 需要自定义令牌时完成首次配置不改变状态（docs/ARCHITECTURE.md §6.2 第 3 条）。
     */
    public data class SetupRequired(
        public val customTokenRequired: Boolean,
        public val firstSetup: Boolean,
    ) : SessionState

    /**
     * 会话可用。
     *
     * [compatibility] 为 `Supported` 或 `Unverified`；`Unverified` 时界面显示"版本未经验证"提示
     * （docs/ARCHITECTURE.md §3 第 2 条）。不兼容版本由 `Incompatible` 表达，构造
     * `Ready` 时传入 `BelowMinimum` 或 `Excluded` 属于编程错误。
     */
    public data class Ready(
        public val compatibility: CoreSupport,
        public val serverVersion: CoreVersion? = null,
    ) : SessionState {
        init {
            check(compatibility != CoreSupport.BelowMinimum && compatibility != CoreSupport.Excluded) {
                "Ready 的兼容结论只能是 Supported 或 Unverified：$compatibility"
            }
        }
    }
}
