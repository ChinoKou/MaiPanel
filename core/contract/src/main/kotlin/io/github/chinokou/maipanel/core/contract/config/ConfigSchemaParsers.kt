package io.github.chinokou.maipanel.core.contract.config

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 服务端多语言标签的取值（docs/ARCHITECTURE.md §11.9 第 1 条）。
 *
 * 标签是对象时逐语言键取值，只保留字符串值；标签是字符串时归入空键，由调用方把它当作
 * 没有语言标记的默认值。
 */
public fun FieldSchemaDto.localizedLabel(): Map<String, String> =
    when (val element: JsonElement? = label) {
        null -> {
            emptyMap()
        }

        is JsonObject -> {
            element
                .mapNotNull { (language, value) ->
                    val primitive: JsonPrimitive = value as? JsonPrimitive ?: return@mapNotNull null
                    if (primitive.isString) language to primitive.content else null
                }.toMap()
        }

        is JsonPrimitive -> {
            if (element.isString) mapOf("" to element.content) else emptyMap()
        }

        else -> {
            emptyMap()
        }
    }

/**
 * 控件建议 `x-widget` 的原值（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 不识别的取值原样返回，由 `core:form` 按字段类型选择默认控件；没有该键时为 null。
 */
public fun FieldSchemaDto.widgetHint(): String? {
    val hint: String = widget?.trim().orEmpty()
    return hint.takeIf { text -> text.isNotEmpty() }
}

/** 字段默认值；缺失或显式 null 时为 null（`default_factory` 字段没有这个键）。 */
public fun FieldSchemaDto.defaultValue(): JsonElement? = default?.takeUnless { element -> element is JsonNull }
