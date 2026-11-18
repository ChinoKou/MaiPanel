package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.contract.config.defaultValue
import io.github.chinokou.maipanel.core.contract.config.widgetHint
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.form.schema.schemaLanguageKey
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 按 schema 构造默认对象，是表单基线默认值构造的起点（docs/ARCHITECTURE.md §11.8）。
 *
 * schema 只描述形状，不保证服务端当前值包含全部字段。构造表单时按 [FieldSchemaDto.defaultValue]
 * 补齐缺失字段，没有默认值的字段保持缺失，由字段自身的必填校验提示。对象的子字段递归补齐，
 * 密码字段与隐藏字段不写入。
 */
public fun schemaDefaults(schema: ConfigSchemaDto): JsonObject =
    buildJsonObject {
        schema.fields.forEach { field ->
            if (field.hidden == true || field.widgetHint() == PASSWORD_WIDGET) {
                return@forEach
            }
            val value: JsonElement? = defaultValueOf(field = field, nested = schema.nested[field.name])
            if (value != null) {
                put(field.name, value)
            }
        }
    }

/**
 * 把 schema 的默认值补进 [baseline]：已有键保持原值，缺失键按默认值补齐。
 *
 * 值为对象的键递归补齐，值为数组的键不展开元素。
 */
public fun withSchemaDefaults(
    baseline: JsonObject,
    schema: ConfigSchemaDto,
): JsonObject {
    var merged: JsonObject = baseline
    schema.fields.forEach { field ->
        if (field.hidden == true || field.widgetHint() == PASSWORD_WIDGET) {
            return@forEach
        }
        val nested: ConfigSchemaDto? = schema.nested[field.name]
        val existing: JsonElement? = baseline[field.name]
        if (existing is JsonObject && nested != null) {
            merged = JsonObject(merged + (field.name to withSchemaDefaults(existing, nested)))
            return@forEach
        }
        if (existing == null) {
            defaultValueOf(field = field, nested = nested)?.let { value ->
                merged = JsonObject(merged + (field.name to value))
            }
        }
    }
    return merged
}

/** 把对象包一层固定根键；[value] 为 null 时使用空对象。字段路径因此从根键开始，不会出现空段。 */
public fun wrapInRoot(
    root: String,
    value: JsonObject?,
): JsonObject = JsonObject(mapOf(root to (value ?: JsonObject(emptyMap()))))

/**
 * 按 schema 建立一个表单：基线补齐默认值，字段路径从 [root] 开始。
 *
 * @param schema 分区或对象的 schema。
 * @param root 固定根键组成的字段路径（例如分区名）。
 * @param baseline 服务端当前值；工具会按默认值补齐缺失键。
 * @param language 标签取值优先使用的语言键。
 */
public fun formStateOf(
    schema: ConfigSchemaDto,
    root: FieldPath,
    baseline: JsonObject = JsonObject(emptyMap()),
    language: String = schemaLanguageKey(),
): FormState =
    FormState(
        baseline = withSchemaDefaults(baseline, schema),
        fields = formFieldsOf(schema = schema, root = root, language = language),
    )

/**
 * 去掉 schema 标为密码的标量字段值。
 *
 * 表单基线中不保留已存密钥：未修改的密码字段不参与提交，服务端的对象合并会保留原值。
 * 对象字段递归处理，配置类数组的每个对象按元素 schema 递归处理。
 */
public fun JsonObject.withoutPasswordValues(schema: ConfigSchemaDto): JsonObject =
    buildJsonObject {
        forEach { (key, value) ->
            val field: FieldSchemaDto? = schema.fields.firstOrNull { candidate -> candidate.name == key }
            val nested: ConfigSchemaDto? = field?.let { candidate -> schema.nested[candidate.name] }
            when {
                field?.widgetHint() == PASSWORD_WIDGET -> {
                    // 密码字段的值不写入基线。
                }

                field == null || nested == null -> {
                    put(key, value)
                }

                value is JsonObject -> {
                    put(key, value.withoutPasswordValues(nested))
                }

                value is JsonArray -> {
                    put(key, JsonArray(value.map { element -> element.withoutPasswordValues(nested) }))
                }

                else -> {
                    put(key, value)
                }
            }
        }
    }

/** 从 schema 默认值与类型推出一个字段的初始值；没有可用默认值时返回 null。 */
private fun defaultValueOf(
    field: FieldSchemaDto,
    nested: ConfigSchemaDto?,
): JsonElement? {
    val declared: JsonElement? = field.defaultValue()
    if (declared != null) {
        return declared
    }
    if (field.type == OBJECT_TYPE && nested != null) {
        val defaults: JsonObject = schemaDefaults(nested)
        return defaults.takeIf { value -> value.isNotEmpty() }
    }
    return null
}

/** 数组元素不是对象时保持原值；对象元素按元素 schema 去密码。 */
private fun JsonElement.withoutPasswordValues(schema: ConfigSchemaDto): JsonElement =
    when (this) {
        is JsonObject -> withoutPasswordValues(schema)
        else -> this
    }

private const val PASSWORD_WIDGET: String = "password"
private const val OBJECT_TYPE: String = "object"
