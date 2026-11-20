package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.data.profile.ProfileId
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.exists

/**
 * 本机历史记录的分目录根目录与实例级清理（docs/ARCHITECTURE.md §8）。
 *
 * 每个实例档案拥有独立目录 `<baseDir>/profiles/<safeProfileId>/<domain>`，统一供日志与未来聊天等
 * 本地历史仓库复用。
 */
public class HistoryStorageRoot(
    public val baseDir: Path,
) {
    /** 返回 [profileId] 对应的根目录。 */
    public fun profileDir(profileId: ProfileId): Path =
        baseDir.resolve(PROFILES_DIR_NAME).resolve(sanitizeDirectorySegment(profileId.value))

    /** 返回 [profileId] 下指定功能域 [domain] 的存储目录。 */
    public fun domainDir(
        profileId: ProfileId,
        domain: String,
    ): Path = profileDir(profileId).resolve(sanitizeDirectorySegment(domain))

    /** 递归删除 [profileId] 下的全部历史数据目录。 */
    public fun deleteProfileHistory(profileId: ProfileId) {
        deleteRecursively(profileDir(profileId))
    }

    /** 递归删除 [profileId] 下指定 [domain] 的历史目录。 */
    public fun deleteDomainHistory(
        profileId: ProfileId,
        domain: String,
    ) {
        deleteRecursively(domainDir(profileId, domain))
    }

    private fun deleteRecursively(target: Path) {
        if (!target.exists()) {
            return
        }
        Files.walk(target).use { stream ->
            stream
                .sorted(Comparator.reverseOrder())
                .forEach { path -> Files.deleteIfExists(path) }
        }
    }

    internal companion object {
        private const val PROFILES_DIR_NAME: String = "profiles"
        private const val ENCODED_PREFIX: String = "enc_"
        private val SAFE_DIRECT_PATTERN: Regex = Regex("^[A-Za-z0-9_-]{1,64}$")

        /**
         * 把任意标识转换为不会触发路径穿越且无碰撞的单层目录名。
         *
         * 常规 UUID 等安全字符（且不与编码前缀冲突）直接保留原值，其余取值附加 SHA-256 摘要。
         */
        internal fun sanitizeDirectorySegment(raw: String): String {
            if (SAFE_DIRECT_PATTERN.matches(raw) && !raw.startsWith(ENCODED_PREFIX)) {
                return raw
            }
            val safePrefix: String =
                raw
                    .replace(Regex("[^A-Za-z0-9_-]"), "_")
                    .trim('_')
                    .take(24)
                    .ifBlank { "id" }
            val digest: String =
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(raw.toByteArray(StandardCharsets.UTF_8))
                    .take(8)
                    .joinToString(separator = "") { byte -> "%02x".format(byte) }
            return "$ENCODED_PREFIX${safePrefix}_$digest"
        }
    }
}
