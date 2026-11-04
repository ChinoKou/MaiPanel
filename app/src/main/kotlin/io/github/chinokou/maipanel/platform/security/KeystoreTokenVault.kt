package io.github.chinokou.maipanel.platform.security

import android.security.keystore.KeyPermanentlyInvalidatedException
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.security.CredentialRef
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.TokenVault
import io.github.chinokou.maipanel.core.security.VaultKeyProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.Key
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * 用 AndroidKeystore 密钥加密的 vault 文件（docs/ARCHITECTURE.md §9.1 第 2 条）。
 *
 * 文件是一个 JSON 对象（`CredentialRef.value` 到凭证原值）的 AES-GCM 密文，内容为版本字节、
 * IV 长度、IV 与密文。写入先写同目录的临时文件，文件描述符 `fsync` 后用 `Files.move` 的
 * `REPLACE_EXISTING` 替换正式文件：Android 的 Linux 内核上这一步是原子的重命名，进程终止或
 * 掉电都不会留下半个文件。密钥由 [VaultKeyProvider] 提供，生产实现读写 AndroidKeyStore，测试
 * 注入软件密钥。
 *
 * 密钥失效（读取密钥抛出 [UnrecoverableKeyException]、解密初始化抛出
 * [KeyPermanentlyInvalidatedException]）或密文被篡改（解密抛出 [AEADBadTagException]）时清空
 * vault 并让读取返回 null，全部实例因此进入 `NeedsLogin`。其他安全异常与 [IOException] 原样抛出。
 * 读写经 [Mutex] 串行并在注入的 IO 调度器上执行。
 */
internal class KeystoreTokenVault(
    private val file: File,
    private val keyProvider: VaultKeyProvider,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
) : TokenVault {
    private val mutex: Mutex = Mutex()

    override suspend fun read(ref: CredentialRef): Secret? =
        mutex.withLock {
            withContext(dispatchers.io) {
                val raw: String = readVault()?.get(ref.value) ?: return@withContext null
                Secret.of(raw)
            }
        }

    override suspend fun write(
        ref: CredentialRef,
        secret: Secret,
    ) {
        mutex.withLock {
            withContext(dispatchers.io) {
                writeVault(readVaultForWrite() + (ref.value to secret.rawValue()))
            }
        }
    }

    override suspend fun delete(ref: CredentialRef) {
        mutex.withLock {
            withContext(dispatchers.io) {
                val stored: Map<String, String> = readVaultForWrite()
                if (ref.value !in stored) {
                    return@withContext
                }
                val updated: Map<String, String> = stored - ref.value
                if (updated.isEmpty()) {
                    clearVault()
                } else {
                    writeVault(updated)
                }
            }
        }
    }

    /** 读取整个 vault；文件不存在或无法解密时返回 null。 */
    private fun readVault(): Map<String, String>? {
        val bytes: ByteArray =
            try {
                file.readBytes()
            } catch (_: FileNotFoundException) {
                return null
            }
        val plaintext: ByteArray = decrypt(bytes) ?: return null
        return try {
            LocalJson.decodeFromString(VAULT_SERIALIZER, plaintext.decodeToString())
        } catch (error: SerializationException) {
            logger.error("vault 文件内容无法解析，已清空", error)
            clearVault()
            null
        }
    }

    /** 写入前的现有内容；文件损坏时按空 vault 处理，写入会重建文件。 */
    private fun readVaultForWrite(): Map<String, String> = readVault() ?: emptyMap()

    private fun decrypt(bytes: ByteArray): ByteArray? {
        if (bytes.size < HEADER_SIZE) {
            logger.error("vault 文件格式不正确，已清空")
            clearVault()
            return null
        }
        val version: Int = bytes[0].toInt() and BYTE_MASK
        if (version != VAULT_VERSION) {
            logger.error("vault 文件版本 $version 与当前版本 $VAULT_VERSION 不一致，已清空")
            clearVault()
            return null
        }
        val ivLength: Int = bytes[1].toInt() and BYTE_MASK
        if (bytes.size < HEADER_SIZE + ivLength) {
            logger.error("vault 文件的 IV 长度不正确，已清空")
            clearVault()
            return null
        }
        val iv: ByteArray = bytes.copyOfRange(HEADER_SIZE, HEADER_SIZE + ivLength)
        val ciphertext: ByteArray = bytes.copyOfRange(HEADER_SIZE + ivLength, bytes.size)
        val key: Key =
            try {
                keyProvider.key()
            } catch (error: UnrecoverableKeyException) {
                logger.warn("vault 密钥不可用，已清空 vault", error)
                clearVault()
                return null
            }
        return try {
            val cipher: Cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (error: KeyPermanentlyInvalidatedException) {
            logger.warn("vault 密钥已失效，已清空 vault", error)
            clearVault()
            null
        } catch (error: AEADBadTagException) {
            logger.warn("vault 文件无法解密，已清空 vault", error)
            clearVault()
            null
        }
    }

    private fun writeVault(stored: Map<String, String>) {
        val plaintext: ByteArray = LocalJson.encodeToString(VAULT_SERIALIZER, stored).encodeToByteArray()
        val key: Key = keyProvider.key()
        val cipher: Cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv: ByteArray = cipher.iv
        val ciphertext: ByteArray = cipher.doFinal(plaintext)
        val output: ByteArray = ByteArray(HEADER_SIZE + iv.size + ciphertext.size)
        output[0] = VAULT_VERSION.toByte()
        output[1] = iv.size.toByte()
        iv.copyInto(destination = output, destinationOffset = HEADER_SIZE)
        ciphertext.copyInto(destination = output, destinationOffset = HEADER_SIZE + iv.size)
        writeAtomically(bytes = output)
    }

    /**
     * 先写同目录的临时文件（写入后 `fsync`），再替换正式文件；失败时删除临时文件并抛出
     * [IOException]，正式文件保持原内容。顺序与 `androidx.core.util.AtomicFile.finishWrite`
     * 的“写入、同步、关闭、重命名”一致。
     */
    private fun writeAtomically(bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val temporary: File = File(file.parentFile, "${file.name}.tmp")
        try {
            FileOutputStream(temporary).use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (error: IOException) {
            temporary.delete()
            throw error
        }
    }

    /** 删除 vault 文件；密钥别名的清理由 [VaultKeyProvider] 的实现负责。 */
    private fun clearVault() {
        if (file.exists() && !file.delete()) {
            logger.warn("vault 文件无法删除：${file.name}")
        }
    }
}

/** 读取凭证原值；准入位置是 `app/platform/security`（docs/ARCHITECTURE.md R5）。 */
@ExposedSecretApi
private fun Secret.rawValue(): String = reveal()

private const val VAULT_VERSION: Int = 1

private const val HEADER_SIZE: Int = 2

private const val BYTE_MASK: Int = 0xFF

private const val TRANSFORMATION: String = "AES/GCM/NoPadding"

private const val TAG_LENGTH_BITS: Int = 128

private val VAULT_SERIALIZER = MapSerializer(String.serializer(), String.serializer())
