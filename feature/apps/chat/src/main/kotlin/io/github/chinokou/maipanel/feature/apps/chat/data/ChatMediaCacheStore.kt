package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * 聊天大体积内联媒体本地文件缓存（docs/ARCHITECTURE.md §8）。
 *
 * 超过 32 KB 的图片、表情与语音字节不以 base64 文本写入 SQLite，按实例目录存放于
 * `filesDir/app_media/<profileId>/<sha256>.bin`，数据库仅保留本地引用键。
 */
public interface ChatMediaCacheStore {
    /** 将字节写入实例私有缓存并返回稳定引用键；写入失败时返回 null。 */
    public fun put(
        profileId: ProfileId,
        bytes: ByteArray,
    ): String?

    /** 按引用键读取缓存字节；文件不存在或读取失败时返回 null。 */
    public fun get(
        profileId: ProfileId,
        cacheKey: String,
    ): ByteArray?

    /** 清理指定实例的全部离线媒体缓存文件。 */
    public fun clearProfile(profileId: ProfileId)
}

/** 基于文件系统目录的实现；生产环境根路径为 `context.filesDir/app_media`。 */
public class FileChatMediaCacheStore(
    private val rootDir: File,
) : ChatMediaCacheStore {
    override fun put(
        profileId: ProfileId,
        bytes: ByteArray,
    ): String? =
        try {
            val dir: File = profileDir(profileId)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val sha: String = sha256Hex(bytes)
            val target = File(dir, "$sha.bin")
            if (!target.isFile) {
                val tmp = File(dir, "$sha.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(target)) {
                    target.writeBytes(bytes)
                    tmp.delete()
                }
            }
            sha
        } catch (_: IOException) {
            null
        }

    override fun get(
        profileId: ProfileId,
        cacheKey: String,
    ): ByteArray? {
        if (!SAFE_KEY_PATTERN.matches(cacheKey)) return null
        val file = File(profileDir(profileId), "$cacheKey.bin")
        if (!file.isFile) return null
        return try {
            file.readBytes()
        } catch (_: IOException) {
            null
        }
    }

    override fun clearProfile(profileId: ProfileId) {
        runCatching { profileDir(profileId).deleteRecursively() }
    }

    private fun profileDir(profileId: ProfileId): File {
        val safeId: String = profileId.value.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(rootDir, safeId)
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value: Int = byte.toInt() and 0xFF
                append(HEX_CHARS[value ushr 4])
                append(HEX_CHARS[value and 0x0F])
            }
        }
    }

    private companion object {
        val SAFE_KEY_PATTERN: Regex = Regex("^[a-fA-F0-9]{16,128}$")
        const val HEX_CHARS: String = "0123456789abcdef"
    }
}

/** 纯 JVM 单元测试用的内存媒体缓存实现。 */
public class InMemoryChatMediaCacheStore : ChatMediaCacheStore {
    private val store: MutableMap<Pair<String, String>, ByteArray> = LinkedHashMap()

    override fun put(
        profileId: ProfileId,
        bytes: ByteArray,
    ): String {
        val key: String = "mem_${bytes.contentHashCode().toUInt().toString(16).padStart(16, '0')}"
        store[profileId.value to key] = bytes.copyOf()
        return key
    }

    override fun get(
        profileId: ProfileId,
        cacheKey: String,
    ): ByteArray? = store[profileId.value to cacheKey]?.copyOf()

    override fun clearProfile(profileId: ProfileId) {
        store.keys.removeAll { (pid, _) -> pid == profileId.value }
    }
}
