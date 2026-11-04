package io.github.chinokou.maipanel.platform.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.security.VaultKeyProvider
import java.security.Key
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * 用 AndroidKeystore 提供 vault 加密密钥（docs/ARCHITECTURE.md §9.1 第 2 条）。
 *
 * 密钥不绑定用户身份验证：应用锁定时后台传输仍能读取凭证。别名不存在、密钥无法读取（例如
 * Keystore 数据损坏）时删除别名并新建密钥，旧 vault 因此无法解密，由 `KeystoreTokenVault`
 * 清空文件。
 */
internal class AndroidKeystoreKeyProvider(
    private val logger: Logger,
) : VaultKeyProvider {
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    override fun key(): SecretKey {
        val existing: Key? =
            try {
                keyStore.getKey(KEY_ALIAS, null)
            } catch (error: UnrecoverableKeyException) {
                logger.warn("vault 密钥无法读取，已删除并重新生成", error)
                keyStore.deleteEntry(KEY_ALIAS)
                null
            }
        (existing as? SecretKey)?.let { return it }
        return generateKey()
    }

    private fun generateKey(): SecretKey {
        val generator: KeyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec
                .Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .setUserAuthenticationRequired(false)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }
}

private const val ANDROID_KEYSTORE: String = "AndroidKeyStore"

private const val KEY_ALIAS: String = "maipanel.vault"

private const val KEY_SIZE_BITS: Int = 256
