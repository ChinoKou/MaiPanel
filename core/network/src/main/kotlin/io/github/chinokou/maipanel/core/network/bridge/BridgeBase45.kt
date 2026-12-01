package io.github.chinokou.maipanel.core.network.bridge

import java.io.ByteArrayOutputStream

/** 紧凑文本编解码工具。 */
public object BridgeBase45 {
    private const val ALPHABET: String = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"
    private val decodeTable: IntArray =
        IntArray(128) { -1 }.apply {
            ALPHABET.forEachIndexed { index, ch ->
                this[ch.code] = index
            }
        }

    public fun encode(input: ByteArray): String {
        val builder = StringBuilder((input.size * 3 + 1) / 2)
        var index = 0
        while (index < input.size) {
            if (index + 1 < input.size) {
                val combined: Int = ((input[index].toInt() and 0xFF) shl 8) or (input[index + 1].toInt() and 0xFF)
                val e: Int = combined / (45 * 45)
                val rem: Int = combined % (45 * 45)
                val d: Int = rem / 45
                val c: Int = rem % 45
                builder.append(ALPHABET[c]).append(ALPHABET[d]).append(ALPHABET[e])
                index += 2
            } else {
                val single: Int = input[index].toInt() and 0xFF
                val d: Int = single / 45
                val c: Int = single % 45
                builder.append(ALPHABET[c]).append(ALPHABET[d])
                index += 1
            }
        }
        return builder.toString()
    }

    public fun decode(encoded: String): ByteArray {
        require(encoded.length % 3 != 1) { "配对码长度不合法" }
        val output = ByteArrayOutputStream((encoded.length * 2) / 3 + 1)
        var index = 0
        while (index < encoded.length) {
            if (index + 2 < encoded.length) {
                val c: Int = lookup(encoded[index])
                val d: Int = lookup(encoded[index + 1])
                val e: Int = lookup(encoded[index + 2])
                val value: Int = c + d * 45 + e * 45 * 45
                require(value in 0..0xFFFF) { "配对码块超出字节范围" }
                output.write((value ushr 8) and 0xFF)
                output.write(value and 0xFF)
                index += 3
            } else {
                val c: Int = lookup(encoded[index])
                val d: Int = lookup(encoded[index + 1])
                val value: Int = c + d * 45
                require(value in 0..0xFF) { "配对码尾块超出字节范围" }
                output.write(value)
                index += 2
            }
        }
        return output.toByteArray()
    }

    private fun lookup(ch: Char): Int {
        val code: Int = ch.code
        require(code in decodeTable.indices) { "包含不支持的字符" }
        val value: Int = decodeTable[code]
        require(value >= 0) { "包含不支持的字符" }
        return value
    }
}
