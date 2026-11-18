package io.github.chinokou.maipanel.tools.contractextract

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** 静态事实里的一个配置类；[parents] 只保留类名。 */
internal data class StaticClass(
    val name: String,
    val parents: List<String>,
    val fields: List<StaticField>,
)

/** 静态事实里的一个字段；[label] 与 [widget] 从 `json_schema_extra` 的声明里取出。 */
internal data class StaticField(
    val name: String,
    val annotation: String,
    val type: String,
    val itemsType: String?,
    val label: Map<String, String>,
    val widget: String?,
)

/** 读取 `facts.json` 的 `configClasses` 数组。 */
internal fun parseStaticClasses(array: JsonArray): Map<String, StaticClass> {
    val result: MutableMap<String, StaticClass> = linkedMapOf()
    array.forEach { element ->
        val configClass: JsonObject = element.jsonObject
        val name: String = configClass.stringOrNull("name") ?: return@forEach
        val extra: Pair<Map<String, String>, String?> = parseJsonSchemaExtra(configClass.stringOrNull("jsonSchemaExtra"))
        val fields: List<StaticField> =
            (configClass["fields"] as? JsonArray ?: JsonArray(emptyList())).map { fieldElement ->
                val field: JsonObject = fieldElement.jsonObject
                val fieldExtra: Pair<Map<String, String>, String?> = parseJsonSchemaExtra(field.stringOrNull("jsonSchemaExtra"))
                StaticField(
                    name = field.stringOrNull("name").orEmpty(),
                    annotation = field.stringOrNull("annotation").orEmpty(),
                    type = field.stringOrNull("type").orEmpty(),
                    itemsType = field.stringOrNull("itemsType"),
                    label = fieldExtra.first.ifEmpty { extra.first },
                    widget = fieldExtra.second,
                )
            }
        val parents: List<String> =
            (configClass["parents"] as? JsonArray ?: JsonArray(emptyList()))
                .mapNotNull { parent -> (parent as? JsonPrimitive)?.content }
        result[name] = StaticClass(name = name, parents = parents, fields = fields)
    }
    return result
}

/** 读取 JSON 对象里的字符串字段；缺失或不是字符串时返回 null。 */
internal fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content

/**
 * 从 Python 的 `json_schema_extra` 声明文本里取标题表与控件提示。
 *
 * 声明是 Python 字典字面量，键值可能用单引号或双引号；只提取这两类信息，其余键保持原文不动。
 */
private fun parseJsonSchemaExtra(raw: String?): Pair<Map<String, String>, String?> {
    if (raw.isNullOrBlank()) return emptyMap<String, String>() to null
    val labelBody: String? = LABEL_BLOCK.find(raw)?.groupValues?.get(1)
    val label: Map<String, String> =
        if (labelBody != null) {
            LABEL_ENTRY
                .findAll(labelBody)
                .associate { match -> match.groupValues[1] to unescape(match.groupValues[2]) }
        } else {
            LABEL_STRING
                .find(raw)
                ?.groupValues
                ?.get(1)
                ?.let { text -> mapOf("zh_CN" to unescape(text)) }
                .orEmpty()
        }
    val widget: String? = WIDGET.find(raw)?.groupValues?.get(1)
    return label to widget
}

private fun unescape(text: String): String {
    val builder: StringBuilder = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        val character: Char = text[index]
        if (character == '\\' && index + 1 < text.length) {
            builder.append(text[index + 1])
            index += 2
        } else {
            builder.append(character)
            index++
        }
    }
    return builder.toString()
}

private val LABEL_BLOCK: Regex = Regex("[\"']label[\"']\\s*:\\s*\\{([^}]*)}")
private val LABEL_STRING: Regex = Regex("[\"']label[\"']\\s*:\\s*[\"']([^\"']*)[\"']")
private val LABEL_ENTRY: Regex = Regex("[\"']([A-Za-z0-9_-]+)[\"']\\s*:\\s*[\"']((?:[^\"'\\\\]|\\\\.)*)[\"']")
private val WIDGET: Regex = Regex("[\"']x-widget[\"']\\s*:\\s*[\"']([^\"']+)[\"']")
