package io.github.chinokou.maipanel.core.network.transfer

import java.nio.charset.StandardCharsets

/**
 * 原始请求的令牌路径守卫（docs/ARCHITECTURE.md §6.6 第 3 条）。
 *
 * 检查在请求管线拼接 `basePath` 之后的最终路径上执行：文件传输令牌路径只由 [TransferChannel] 访问，
 * 原始请求命中即拒绝。拒绝范围还包括编码形式的分隔符、点段、以 `//` 开头的路径与大小写变体，
 * 它们都可能在服务端被归一成令牌路径。
 */
internal object TransferTokenGuard {
    /** 文件传输令牌路径前缀；在最终路径上比较，`basePath` 可能本身就是或包含这个前缀。 */
    private const val FILE_TRANSFER_PREFIX: String = "/api/files/transfers/"

    /** 校验最终路径 [finalPath] 可以经原始请求发出；不满足时抛出 [IllegalArgumentException]。 */
    fun requireRawPathAllowed(finalPath: String) {
        val lowerCasePath: String = finalPath.lowercase()
        require(!lowerCasePath.contains("%2f") && !lowerCasePath.contains("%2e")) {
            "原始请求的路径不允许编码后的分隔符与点段：$finalPath"
        }
        require(!finalPath.startsWith("//")) {
            "原始请求的路径不允许以 // 开头：$finalPath"
        }
        require(finalPath.split('/').none { segment -> segment == "." || segment == ".." }) {
            "原始请求的路径不允许点段：$finalPath"
        }
        val decodedPath: String = percentDecode(finalPath)
        require(!decodedPath.lowercase().contains(FILE_TRANSFER_PREFIX)) {
            "文件传输令牌路径只能由文件传输通道访问：$finalPath"
        }
    }

    /** 解码百分号编码；只用于路径判断，非法编码已被 OkHttp 拒绝。 */
    private fun percentDecode(value: String): String {
        if (!value.contains('%')) {
            return value
        }
        val bytes: MutableList<Byte> = mutableListOf()
        var index: Int = 0
        while (index < value.length) {
            val character: Char = value[index]
            if (character == '%' && index + 2 < value.length) {
                val hex: Int = value.substring(index + 1, index + 3).toIntOrNull(16) ?: -1
                if (hex >= 0) {
                    bytes += hex.toByte()
                    index += 3
                    continue
                }
            }
            val code: ByteArray = character.toString().toByteArray(StandardCharsets.UTF_8)
            bytes += code.toList()
            index += 1
        }
        return bytes.toByteArray().toString(StandardCharsets.UTF_8)
    }
}
