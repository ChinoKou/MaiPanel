package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.auth.isMaiBotWebUi
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.compat.classify
import io.github.chinokou.maipanel.core.network.bridge.BridgeConfig
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.session.LocalNetworkGate
import java.io.IOException

/** 连接测试的结论（docs/ARCHITECTURE.md §6.1 第 2 条）。 */
internal sealed interface ConnectionConclusion {
    /** 目标可达且是 MaiBot WebUI；[support] 是版本兼容结论。 */
    data class Reachable(
        val version: CoreVersion,
        val support: CoreSupport,
    ) : ConnectionConclusion

    /** health 的服务身份不符。 */
    data object NotMaiBot : ConnectionConclusion

    /** 服务端证书不受系统信任，需要用户确认指纹。 */
    data class UntrustedCertificate(
        val certificate: PresentedCertificate,
    ) : ConnectionConclusion

    /** 目标属于本地网络且未授权。 */
    data object LocalNetworkPermissionRequired : ConnectionConclusion
}

/**
 * 实例编辑页的连接测试（docs/ARCHITECTURE.md §6.1 第 2 条）。
 *
 * 先用 [LocalNetworkGate] 判定本地网络授权，未授权时直接得到引导，不必等到超时；否则用
 * [BackendSessionFactory.createAnonymous] 构建临时会话并执行 health 与版本协商，请求结束关闭会话。
 * 请求本身的失败以 [ApiResult] 返回；需要确认证书时用 [CertificateProbe] 读取指纹。
 */
internal class ConnectionTester(
    private val sessionFactory: BackendSessionFactory,
    private val certificateProbe: CertificateProbe,
    private val localNetworkGate: LocalNetworkGate,
) {
    /** 测试 [endpoint]；[trustPolicy] 为用户已确认的证书策略。 */
    suspend fun test(
        endpoint: ServerEndpoint,
        trustPolicy: TrustPolicy,
        cleartextAcknowledged: Boolean,
    ): ApiResult<ConnectionConclusion> {
        if (localNetworkGate.check(endpoint) == LocalNetworkAccess.PermissionRequired) {
            return ApiResult.Success(ConnectionConclusion.LocalNetworkPermissionRequired)
        }
        val session: BackendSession =
            sessionFactory.createAnonymous(
                endpoint = endpoint,
                trustPolicy = trustPolicy,
                cleartextAcknowledged = cleartextAcknowledged,
            )
        try {
            return inspect(session = session, endpoint = endpoint)
        } finally {
            session.close()
        }
    }

    /** 测试远程接入桥连接与服务可达性。 */
    suspend fun testBridge(config: BridgeConfig): ApiResult<ConnectionConclusion> {
        val session: BackendSession =
            try {
                sessionFactory.createAnonymousBridge(config)
            } catch (_: IOException) {
                return ApiResult.Failure(ApiError.Network(HEALTH_SUMMARY, NetworkFailure.Unreachable))
            }
        return try {
            inspect(session = session, endpoint = session.endpoint)
        } finally {
            session.close()
        }
    }

    private suspend fun inspect(
        session: BackendSession,
        endpoint: ServerEndpoint,
    ): ApiResult<ConnectionConclusion> {
        val api: AuthApi = session.api(AuthApi::class)
        val health: HealthDto =
            when (val result = api.health()) {
                is ApiResult.Failure -> return certificateOrFailure(endpoint, result.error)
                is ApiResult.Success -> result.value
            }
        if (!health.isMaiBotWebUi()) {
            return ApiResult.Success(ConnectionConclusion.NotMaiBot)
        }
        return when (val compatibility = api.versionCompatibility(WEBUI_VERSION_QUERY)) {
            is ApiResult.Failure -> {
                certificateOrFailure(endpoint, compatibility.error)
            }

            is ApiResult.Success -> {
                val version: CoreVersion? = compatibility.value.coreVersion()
                if (version == null) {
                    ApiResult.Failure(ApiError.Contract(VERSION_SUMMARY, "主程序版本无法解析"))
                } else {
                    ApiResult.Success(
                        ConnectionConclusion.Reachable(version = version, support = CoreCompatibility.classify(version)),
                    )
                }
            }
        }
    }

    /** 证书不受信任时读取对端证书；其他失败原样返回。 */
    private suspend fun certificateOrFailure(
        endpoint: ServerEndpoint,
        error: ApiError,
    ): ApiResult<ConnectionConclusion> {
        val networkError: ApiError.Network = error as? ApiError.Network ?: return ApiResult.Failure(error)
        if (networkError.failure != NetworkFailure.UntrustedCertificate || endpoint.scheme != Scheme.Https) {
            return ApiResult.Failure(error)
        }
        return when (val certificate: ApiResult<PresentedCertificate> = certificateProbe.fetch(endpoint)) {
            is ApiResult.Success -> ApiResult.Success(ConnectionConclusion.UntrustedCertificate(certificate.value))
            is ApiResult.Failure -> certificate
        }
    }

    private companion object {
        private val HEALTH_SUMMARY: RequestSummary = RequestSummary("GET", "/api/webui/health")
        private val VERSION_SUMMARY: RequestSummary = RequestSummary("GET", "/api/webui/version-compatibility")
    }
}
