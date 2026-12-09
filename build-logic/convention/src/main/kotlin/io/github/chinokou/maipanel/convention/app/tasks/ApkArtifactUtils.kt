package io.github.chinokou.maipanel.convention.app.tasks

import com.android.build.api.variant.BuiltArtifact
import com.android.build.api.variant.FilterConfiguration
import com.android.build.api.variant.VariantOutputConfiguration
import java.io.File
import java.security.MessageDigest

internal const val UNIVERSAL_ABI_KEY: String = "universal"

/**
 * 从 AGP [BuiltArtifact] 元数据中提取目标架构标识（具体 ABI 名或 `universal`）。
 *
 * 优先依据 `outputType` 与 `FilterConfiguration.FilterType.ABI` 判定，避免依赖易碎的 APK 文件名子串匹配。
 */
internal fun BuiltArtifact.resolveAbiTarget(): String? {
    val abiFilter: String? =
        filters
            .firstOrNull { filter -> filter.filterType == FilterConfiguration.FilterType.ABI }
            ?.identifier
    return when {
        abiFilter != null -> abiFilter
        outputType == VariantOutputConfiguration.OutputType.UNIVERSAL -> UNIVERSAL_ABI_KEY
        else -> null
    }
}

/** 计算指定文件的十六进制小写 SHA-256 摘要。 */
internal fun sha256Hex(file: File): String {
    val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val read: Int = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}
