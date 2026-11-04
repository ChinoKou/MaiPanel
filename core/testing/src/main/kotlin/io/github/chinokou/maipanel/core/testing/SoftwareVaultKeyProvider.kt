package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.security.VaultKeyProvider
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * 用 JCA 软件 AES 密钥实现的 [VaultKeyProvider]（docs/ARCHITECTURE.md §13 第 2 条）。
 *
 * Robolectric 没有 AndroidKeyStore provider，vault 的测试用它替换生产实现。可以注入一次失效：
 * [failNext] 非空时，下一次 [key] 抛出该异常后清空，用于验证密钥失效的处理路径。
 */
public class SoftwareVaultKeyProvider(
    private val secretKey: SecretKey = generateKey(),
) : VaultKeyProvider {
    /** 下一次 [key] 抛出的异常；读取一次后清空。 */
    public var failNext: Exception? = null

    /** 已经收到的 [key] 调用次数。 */
    public var calls: Int = 0
        private set

    override fun key(): SecretKey {
        calls++
        val failure: Exception? = failNext
        if (failure != null) {
            failNext = null
            throw failure
        }
        return secretKey
    }
}

private fun generateKey(): SecretKey =
    KeyGenerator
        .getInstance("AES")
        .apply { init(256) }
        .generateKey()
