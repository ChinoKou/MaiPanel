package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.ContractPrettyJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 语料导入导出 JSON 协议编解码助手（docs/ARCHITECTURE.md §5.4 第 2 条、R6）。
 *
 * 将所有 `ContractJson` / `ContractPrettyJson` 解析与序列化收拢在 `core:contract`，
 * 业务层不直接接触 JSON 序列化配置或对 JSON 字符串做手工拼接。
 */
public object CorpusTransferJson {
    /** 将表达方式导出结果编码为便于保存和阅读的美化 JSON。 */
    public fun encodeExpressionExport(payload: ExpressionExportResponseDto): String =
        ContractPrettyJson.encodeToString(ExpressionExportResponseDto.serializer(), payload)

    /**
     * 解码表达方式导入 JSON 文本。
     *
     * 同时兼容完整导出对象（包含 `expressions` 数组字段）与顶层条目数组两种常见文件形态；
     * 无法解析或格式不符时返回 `null`。
     */
    public fun decodeExpressionImportItems(rawJson: String): List<ExpressionExportItemDto>? {
        val element: JsonElement = parseJsonElementOrNull(rawJson) ?: return null
        val itemsArray: JsonElement =
            when (element) {
                is JsonArray -> element
                is JsonObject -> element["expressions"] ?: return null
                else -> return null
            }
        return try {
            ContractJson.decodeFromJsonElement(ListSerializer(ExpressionExportItemDto.serializer()), itemsArray)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** 将黑话导出结果编码为便于保存和阅读的美化 JSON。 */
    public fun encodeJargonExport(payload: JargonExportResponseDto): String =
        ContractPrettyJson.encodeToString(JargonExportResponseDto.serializer(), payload)

    /**
     * 解码黑话导入 JSON 文本。
     *
     * 同时兼容完整导出对象（包含 `jargons` 数组字段）与顶层条目数组两种常见文件形态；
     * 无法解析或格式不符时返回 `null`。
     */
    public fun decodeJargonImportItems(rawJson: String): List<JargonExportItemDto>? {
        val element: JsonElement = parseJsonElementOrNull(rawJson) ?: return null
        val itemsArray: JsonElement =
            when (element) {
                is JsonArray -> element
                is JsonObject -> element["jargons"] ?: return null
                else -> return null
            }
        return try {
            ContractJson.decodeFromJsonElement(ListSerializer(JargonExportItemDto.serializer()), itemsArray)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** 将表达方式的上下文字符串列表编码为服务端要求的 JSON 数组文本。 */
    public fun encodeExpressionContentList(items: List<String>): String =
        ContractJson.encodeToString(ListSerializer(String.serializer()), items)

    /** 将服务端返回的 `content_list` JSON 数组文本解码为字符串列表；格式不符时返回空列表。 */
    public fun decodeExpressionContentList(raw: String): List<String> {
        val trimmed: String = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            ContractJson.decodeFromString(ListSerializer(String.serializer()), trimmed)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun parseJsonElementOrNull(rawJson: String): JsonElement? {
        val trimmed: String = rawJson.trim()
        if (trimmed.isEmpty()) return null
        return try {
            ContractJson.parseToJsonElement(trimmed)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
