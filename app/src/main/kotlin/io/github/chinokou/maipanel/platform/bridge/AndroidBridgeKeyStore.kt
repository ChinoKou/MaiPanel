package io.github.chinokou.maipanel.platform.bridge

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyMaterial
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyStore
import io.github.chinokou.maipanel.core.network.bridge.formatShortFingerprint
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/** 基于系统密钥库的设备密钥管理实现。 */
internal class AndroidBridgeKeyStore : BridgeKeyStore {
    override fun ensureKeyPair(alias: String): BridgeKeyMaterial {
        require(alias.isNotBlank()) { "密钥别名不能为空" }
        val keyStore: KeyStore = loadKeyStore()
        val existingPublic: PublicKey? = keyStore.getCertificate(alias)?.publicKey
        val publicKey: PublicKey =
            if (existingPublic != null) {
                existingPublic
            } else {
                val generator: KeyPairGenerator =
                    KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEY_STORE)
                val spec: KeyGenParameterSpec =
                    KeyGenParameterSpec
                        .Builder(alias, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec(CURVE_NAME))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                generator.initialize(spec)
                generator.generateKeyPair().public
            }
        return BridgeKeyMaterial(
            alias = alias,
            publicKeySpkiBase64 = Base64.getEncoder().encodeToString(publicKey.encoded),
        )
    }

    override fun sign(
        alias: String,
        data: ByteArray,
    ): ByteArray {
        val keyStore: KeyStore = loadKeyStore()
        val privateKey: PrivateKey =
            (keyStore.getKey(alias, null) as? PrivateKey)
                ?: throw IllegalStateException("未找到设备密钥：$alias")
        val signature: Signature = Signature.getInstance(SIGNATURE_ALGORITHM)
        signature.initSign(privateKey)
        signature.update(data)
        return signature.sign()
    }

    override fun deleteKeyPair(alias: String) {
        val keyStore: KeyStore = loadKeyStore()
        if (keyStore.containsAlias(alias)) {
            keyStore.deleteEntry(alias)
        }
    }

    override fun publicKeyFingerprintShort(alias: String): String? {
        val keyStore: KeyStore = loadKeyStore()
        val publicKey: PublicKey = keyStore.getCertificate(alias)?.publicKey ?: return null
        val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(publicKey.encoded)
        return formatShortFingerprint(digest)
    }

    private fun loadKeyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    private companion object {
        private const val ANDROID_KEY_STORE: String = "AndroidKeyStore"
        private const val CURVE_NAME: String = "secp256r1"
        private const val SIGNATURE_ALGORITHM: String = "SHA256withECDSA"
    }
}
