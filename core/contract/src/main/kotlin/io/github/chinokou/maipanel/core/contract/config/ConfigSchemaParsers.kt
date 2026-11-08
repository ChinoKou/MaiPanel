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

/**
 * schema 字段的类型分类（FieldSchema.type）。
 *
 * 服务端把 `Literal[...]` 归为 `select`、`list` / `set` / `tuple` 归为 `array`、`dict` 与配置类归为
 * `object`，其余落到基本类型。当前实现不识别的类型归入 [UnknownKind]，保留服务端给出的原始名称。
 */
public sealed interface ConfigFieldKind {
    /** `array`：`items` 给出元素类型。 */
    public data object ArrayKind : ConfigFieldKind

    /** `object`：子配置或字典。 */
    public data object ObjectKind : ConfigFieldKind

    /** `boolean`。 */
    public data object BooleanKind : ConfigFieldKind

    /** `integer`。 */
    public data object IntegerKind : ConfigFieldKind

    /** `number`。 */
    public data object NumberKind : ConfigFieldKind

    /** `string`；`Optional[T]` 也会退化成这个类型。 */
    public data object StringKind : ConfigFieldKind

    /** `select`：`options` 给出合法取值。 */
    public data object SelectKind : ConfigFieldKind

    /** 当前实现不识别的类型；[rawType] 是服务端给出的原始类型名。 */
    public data class UnknownKind(
        public val rawType: String,
    ) : ConfigFieldKind
}

/** 字段的类型分类；未知类型保留原始名称（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
public fun FieldSchemaDto.fieldKind(): ConfigFieldKind =
    when (type) {
        "array" -> {
            ConfigFieldKind.ArrayKind
        }

        "object" -> {
            ConfigFieldKind.ObjectKind
        }

        "boolean" -> {
            ConfigFieldKind.BooleanKind
        }

        "integer" -> {
            ConfigFieldKind.IntegerKind
        }

        "number" -> {
            ConfigFieldKind.NumberKind
        }

        "string" -> {
            ConfigFieldKind.StringKind
        }

        "select" -> {
            ConfigFieldKind.SelectKind
        }

        else -> {
            ConfigFieldKind.UnknownKind(type)
        }
    }

/** 该类型能否由表单渲染；未知类型返回 false，由表单层标为不可渲染。 */
public fun ConfigFieldKind.isRenderable(): Boolean = this !is ConfigFieldKind.UnknownKind

/**
 * `select` 字段的合法取值（Pydantic Literal）。
 *
 * 取值来自 `options`；不是枚举字段时通常为空列表。无法识别的字段类型不丢弃这些取值。
 */
public fun FieldSchemaDto.selectOptionValues(): List<String> = options.orEmpty()

/** 枚举值的显示标签；没有标签时退回枚举值本身（`x-option-labels`）。 */
public fun FieldSchemaDto.selectOptionLabel(value: String): String = optionLabels?.get(value) ?: value

/** 枚举值的说明；没有说明时为 null（`x-option-descriptions`）。 */
public fun FieldSchemaDto.selectOptionDescription(value: String): String? = optionDescriptions?.get(value)

/** 服务端标记的只读字段（当前仅复古提示词锁）；缺省按可编辑处理。 */
public fun FieldSchemaDto.isReadOnly(): Boolean = readOnly == true

/** 服务端标记的隐藏项；缺省按可见处理。 */
public fun FieldSchemaDto.isHidden(): Boolean = hidden == true

/**
 * 字段与子配置的联动关系：取 [ConfigSchemaDto.nested] 中的同名项。
 *
 * 对象字段指向子配置 schema，配置类数组字段指向元素类 schema；其他字段或没有该项时为 null。
 */
public fun ConfigSchemaDto.nestedSchemaOf(field: FieldSchemaDto): ConfigSchemaDto? = nested[field.name]

/** 按字段名取当前层的字段；不存在时为 null。 */
public fun ConfigSchemaDto.fieldNamed(name: String): FieldSchemaDto? = fields.firstOrNull { field -> field.name == name }

/** 当前 schema 作为子 Tab 时的父字段名（`uiParent`）；没有该归属时为 null。 */
public fun ConfigSchemaDto.subTabParent(): String? = uiParent?.trim()?.takeIf { parent -> parent.isNotEmpty() }
