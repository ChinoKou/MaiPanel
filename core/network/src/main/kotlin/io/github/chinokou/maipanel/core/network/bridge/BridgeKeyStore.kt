package io.github.chinokou.maipanel.core.network.bridge

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/** 设备密钥材料摘要。 */
public data class BridgeKeyMaterial(
    public val alias: String,
    public val publicKeySpkiBase64: String,
)

/** 远程接入桥设备密钥管理接口。 */
public interface BridgeKeyStore {
    /** 确保指定别名存在可用密钥对并返回公开信息。 */
    public fun ensureKeyPair(alias: String): BridgeKeyMaterial

    /** 使用指定别名的设备密钥对数据生成认证结果。 */
    public fun sign(
        alias: String,
        data: ByteArray,
    ): ByteArray

    /** 删除指定别名的设备密钥对；不存在时静默忽略。 */
    public fun deleteKeyPair(alias: String)

    /** 返回设备公开密钥的短摘要用于界面展示；密钥不存在时返回 null。 */
    public fun publicKeyFingerprintShort(alias: String): String?
}

/** 纯内存密钥管理实现，用于纯 JVM 测试环境。 */
public class SoftwareBridgeKeyStore : BridgeKeyStore {
    private val keyPairs: ConcurrentHashMap<String, KeyPair> = ConcurrentHashMap()

    override fun ensureKeyPair(alias: String): BridgeKeyMaterial {
        require(alias.isNotBlank()) { "密钥别名不能为空" }
        val pair: KeyPair =
            keyPairs.computeIfAbsent(alias) {
                val generator: KeyPairGenerator = KeyPairGenerator.getInstance("EC")
                generator.initialize(ECGenParameterSpec("secp256r1"))
                generator.generateKeyPair()
            }
        val encoded: ByteArray = pair.public.encoded
        return BridgeKeyMaterial(
            alias = alias,
            publicKeySpkiBase64 = Base64.getEncoder().encodeToString(encoded),
        )
    }

    override fun sign(
        alias: String,
        data: ByteArray,
    ): ByteArray {
        val pair: KeyPair = requireNotNull(keyPairs[alias]) { "未找到指定别名的设备密钥：$alias" }
        val signature: Signature = Signature.getInstance("SHA256withECDSA")
        signature.initSign(pair.private)
        signature.update(data)
        return signature.sign()
    }

    override fun deleteKeyPair(alias: String) {
        keyPairs.remove(alias)
    }

    override fun publicKeyFingerprintShort(alias: String): String? {
        val pair: KeyPair = keyPairs[alias] ?: return null
        val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(pair.public.encoded)
        return formatShortFingerprint(digest)
    }
}

/** 生成用于界面展示的 8 字节短摘要。 */
public fun formatShortFingerprint(sha256: ByteArray): String =
    sha256
        .take(8)
        .joinToString(separator = ":") { byte -> "%02X".format(byte.toInt() and 0xFF) }
