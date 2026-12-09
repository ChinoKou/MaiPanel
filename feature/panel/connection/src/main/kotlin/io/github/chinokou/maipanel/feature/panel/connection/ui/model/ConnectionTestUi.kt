package io.github.chinokou.maipanel.feature.panel.connection.ui.model

import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.network.endpoint.PresentedCertificate
import io.github.chinokou.maipanel.core.network.endpoint.certificateFingerprintText
import io.github.chinokou.maipanel.feature.panel.connection.domain.ConnectionConclusion
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 版本兼容结论的界面取值（docs/ARCHITECTURE.md §3 第 2 条）。 */
internal enum class CoreSupportUi {
    /** 在支持范围内。 */
    Supported,

    /** 高于已验证上限。 */
    Unverified,

    /** 低于支持下限。 */
    BelowMinimum,

    /** 命中已知不兼容的中间排除版本。 */
    Excluded,
}

/** 一次连接测试的界面结论；UiState 不引用网络类型（docs/ARCHITECTURE.md §11.1 第 4 条）。 */
internal sealed interface ConnectionTestUi {
    /** 目标可达；[versionText] 是服务端主程序版本。 */
    data class Reachable(
        val versionText: String,
        val compatibility: CoreSupportUi,
    ) : ConnectionTestUi

    /** 目标不是 MaiBot WebUI。 */
    data object NotMaiBot : ConnectionTestUi

    /** 服务端证书需要确认。 */
    data class UntrustedCertificate(
        val certificate: CertificateUi,
    ) : ConnectionTestUi

    /** 需要本地网络授权。 */
    data object LocalNetworkPermissionRequired : ConnectionTestUi
}

/** 证书的界面模型：指纹、主题、颁发者、到期时间、名称列表与主机名匹配结果。 */
internal data class CertificateUi(
    val fingerprint: String,
    val subject: String,
    val issuer: String,
    val notAfterText: String,
    val subjectAltNames: List<String>,
    val hostMatches: Boolean,
)

/** 网络失败类别的界面取值；说明页据此区分证书问题与其他失败。 */
internal enum class NetworkFailureUi {
    Timeout,
    Dns,
    Unreachable,
    UntrustedCertificate,
    TlsHandshake,
}

/** 把领域结论映射为界面模型。 */
internal fun ConnectionConclusion.toUi(): ConnectionTestUi =
    when (this) {
        is ConnectionConclusion.Reachable -> {
            ConnectionTestUi.Reachable(
                versionText = version.toString(),
                compatibility = support.toUi(),
            )
        }

        ConnectionConclusion.NotMaiBot -> {
            ConnectionTestUi.NotMaiBot
        }

        is ConnectionConclusion.UntrustedCertificate -> {
            ConnectionTestUi.UntrustedCertificate(certificate.toUi())
        }

        ConnectionConclusion.LocalNetworkPermissionRequired -> {
            ConnectionTestUi.LocalNetworkPermissionRequired
        }
    }

/** 兼容结论的界面取值。 */
internal fun CoreSupport.toUi(): CoreSupportUi =
    when (this) {
        CoreSupport.Supported -> CoreSupportUi.Supported
        CoreSupport.Unverified -> CoreSupportUi.Unverified
        CoreSupport.BelowMinimum -> CoreSupportUi.BelowMinimum
        CoreSupport.Excluded -> CoreSupportUi.Excluded
    }

/** 网络失败类别的界面取值。 */
internal fun NetworkFailure.toUi(): NetworkFailureUi =
    when (this) {
        NetworkFailure.Timeout -> NetworkFailureUi.Timeout
        NetworkFailure.Dns -> NetworkFailureUi.Dns
        NetworkFailure.Unreachable -> NetworkFailureUi.Unreachable
        NetworkFailure.UntrustedCertificate -> NetworkFailureUi.UntrustedCertificate
        NetworkFailure.TlsHandshake -> NetworkFailureUi.TlsHandshake
    }

/** 证书的界面模型；到期时间按界面语言本地化。 */
internal fun PresentedCertificate.toUi(): CertificateUi =
    CertificateUi(
        fingerprint = certificateFingerprintText(sha256),
        subject = subject,
        issuer = issuer,
        notAfterText =
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault())
                .withZone(ZoneId.systemDefault())
                .format(notAfter),
        subjectAltNames = subjectAltNames,
        hostMatches = hostMatches,
    )
