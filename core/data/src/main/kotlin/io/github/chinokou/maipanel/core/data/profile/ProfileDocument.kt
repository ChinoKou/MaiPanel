package io.github.chinokou.maipanel.core.data.profile

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.security.CredentialRef
import kotlinx.serialization.Serializable
import java.util.Base64

/**
 * 实例档案文件的内容（docs/ARCHITECTURE.md §8）。
 *
 * 文件内容是带版本字段的 kotlinx.serialization JSON。版本与当前版本不一致时按数据损坏处理并重置
 * 为空文档，档案文件格式只有版本 1，没有迁移表。
 */
@Serializable
internal data class ProfileDocument(
    val version: Int = PROFILE_DOCUMENT_VERSION,
    val profiles: List<ProfileRecord> = emptyList(),
    val currentProfileId: String? = null,
)

/** 档案的持久化形态：只用基本类型与字符串保存端点、信任策略与凭证引用（docs/ARCHITECTURE.md §6.1）。 */
@Serializable
internal data class ProfileRecord(
    val id: String,
    val displayName: String,
    val scheme: String,
    val host: String,
    val port: Int,
    val basePath: String,
    val trustPolicy: String,
    val pinnedCertificateSha256: String? = null,
    val cleartextAcknowledged: Boolean,
    val credential: String,
    val autoLogin: Boolean = false,
)

/**
 * 文件格式的版本。
 *
 * 档案文件格式只有版本 1，没有旧版本迁移表。读到其他版本（高于 1 来自降级安装，低于 1 只可能来自损坏）
 * 一律按数据损坏处理：由损坏处理器重置为空文档并记日志（docs/ARCHITECTURE.md §8）。
 */
internal const val PROFILE_DOCUMENT_VERSION: Int = 1

private const val TRUST_POLICY_SYSTEM: String = "system"
private const val TRUST_POLICY_PINNED: String = "pinned"

/**
 * 把文件内容还原为档案列表，顺序与写入顺序一致。
 *
 * 映射失败（未知枚举名、指纹缺失或长度不对）时抛出 [IllegalArgumentException]：文件被外部改坏
 * 属于数据损坏，读取方据此按损坏处理。
 */
internal fun ProfileDocument.toProfiles(): List<BackendProfile> =
    profiles.map { record ->
        BackendProfile(
            id = ProfileId(record.id),
            displayName = record.displayName,
            endpoint =
                ServerEndpoint(
                    scheme = schemeOf(record.scheme),
                    host = record.host,
                    port = record.port,
                    basePath = record.basePath,
                ),
            trustPolicy = trustPolicyOf(record.trustPolicy, record.pinnedCertificateSha256),
            cleartextAcknowledged = record.cleartextAcknowledged,
            credential = CredentialRef(record.credential),
            autoLogin = record.autoLogin,
        )
    }

/**
 * 把档案列表与当前项写成文件内容；纯函数，不读外部状态。
 */
internal fun toDocument(
    profiles: List<BackendProfile>,
    currentId: ProfileId?,
): ProfileDocument =
    ProfileDocument(
        version = PROFILE_DOCUMENT_VERSION,
        profiles = profiles.map { profile -> profile.toRecord() },
        currentProfileId = currentId?.value,
    )

private fun BackendProfile.toRecord(): ProfileRecord {
    val (trustPolicyKind: String, pinnedSha256: String?) =
        when (val policy: TrustPolicy = trustPolicy) {
            TrustPolicy.System -> {
                TRUST_POLICY_SYSTEM to null
            }

            is TrustPolicy.PinnedCertificate -> {
                TRUST_POLICY_PINNED to Base64.getEncoder().encodeToString(policy.sha256)
            }
        }
    return ProfileRecord(
        id = id.value,
        displayName = displayName,
        scheme = endpoint.scheme.name,
        host = endpoint.host,
        port = endpoint.port,
        basePath = endpoint.basePath,
        trustPolicy = trustPolicyKind,
        pinnedCertificateSha256 = pinnedSha256,
        cleartextAcknowledged = cleartextAcknowledged,
        credential = credential.value,
        autoLogin = autoLogin,
    )
}

private fun schemeOf(name: String): Scheme =
    Scheme.entries.firstOrNull { scheme -> scheme.name == name }
        ?: throw IllegalArgumentException("实例档案的端点协议无法识别：$name")

private fun trustPolicyOf(
    kind: String,
    pinnedSha256Base64: String?,
): TrustPolicy =
    when (kind) {
        TRUST_POLICY_SYSTEM -> {
            TrustPolicy.System
        }

        TRUST_POLICY_PINNED -> {
            val encoded: String =
                pinnedSha256Base64 ?: throw IllegalArgumentException("固定证书的信任策略缺少证书指纹")
            TrustPolicy.PinnedCertificate(Base64.getDecoder().decode(encoded))
        }

        else -> {
            throw IllegalArgumentException("实例档案的信任策略无法识别：$kind")
        }
    }
