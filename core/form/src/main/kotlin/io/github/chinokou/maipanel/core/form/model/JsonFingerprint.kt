package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest

/**
 * 基线指纹：按键排序后的规范编码的 SHA-256（docs/ARCHITECTURE.md §11.6 第 7 条）。
 *
 * 结构化排序后再编码，键序不同的等价对象得到同一个指纹；数字与字符串按原样参与编码。
 */
public fun JsonObject.fingerprint(): String {
    val canonical: JsonElement = canonicalize(this)
    val encoded: String = ContractJson.encodeToString(JsonElement.serializer(), canonical)
    val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(encoded.encodeToByteArray())
    return digest.joinToString(separator = "") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
}

private fun canonicalize(element: JsonElement): JsonElement =
    when (element) {
        is JsonObject -> {
            val sorted: Map<String, JsonElement> =
                element.entries
                    .sortedBy { entry -> entry.key }
                    .associate { entry -> entry.key to canonicalize(entry.value) }
            JsonObject(sorted)
        }

        is JsonArray -> {
            JsonArray(element.map { item -> canonicalize(item) })
        }

        else -> {
            element
        }
    }
