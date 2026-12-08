package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.common.json.StructuredJsonNode
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * 服务端 JSON 的唯一配置（docs/ARCHITECTURE.md §5.4 第 2 条、R6）。
 *
 * 未知字段静默忽略；编码时省略值为 null 的字段，解码时把显式 null 按缺省处理。
 * `core:contract` 与 `core:data` 之外的模块与文件不得定义 Json 配置实例。
 */
public val ContractJson: Json =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

/**
 * 宽容字符串序列化器：服务端在日志 `message` 等自由文本字段中偶发写出非字符串 JSON 值（如数字、布尔值或对象）时，
 * 自动转换为文本而不令整条或整包消息解码失败（docs/ARCHITECTURE.md R6）。
 */
public object LenientStringSerializer : KSerializer<String> {
    public override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("io.github.chinokou.maipanel.core.contract.LenientString", PrimitiveKind.STRING)

    public override fun serialize(
        encoder: Encoder,
        value: String,
    ) {
        encoder.encodeString(value)
    }

    public override fun deserialize(decoder: Decoder): String {
        val jsonDecoder: JsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val element: JsonElement = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> ""
            is JsonPrimitive -> element.content
            else -> element.toString()
        }
    }
}

/**
 * 可空宽容字符串序列化器：服务端在可空编号等字段写出数字、布尔值或 null 时安全转换，
 * 避免整型编号触发字符串解码失败（docs/ARCHITECTURE.md R6）。
 */
public object LenientNullableStringSerializer : KSerializer<String?> {
    public override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("io.github.chinokou.maipanel.core.contract.LenientNullableString", PrimitiveKind.STRING)

    @OptIn(ExperimentalSerializationApi::class)
    public override fun serialize(
        encoder: Encoder,
        value: String?,
    ) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            encoder.encodeString(value)
        }
    }

    public override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder: JsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val element: JsonElement = jsonDecoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.content
            else -> element.toString()
        }
    }
}

/**
 * 用于展示与编辑器缩进排版的美化 JSON 配置（两空格缩进）。
 */
@OptIn(ExperimentalSerializationApi::class) // prettyPrintIndent 在当前 serialization 版本仍带可选特性标注。
public val ContractPrettyJson: Json =
    Json(ContractJson) {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

private val JSON_NUMBER_REGEX: Regex = Regex("-?(?:0|[1-9]\\d*)(?:\\.\\d+)?(?:[eE][+-]?\\d+)?")

/** 将 [JsonElement] 递归转换为与序列化库解耦的 [StructuredJsonNode]。 */
public fun JsonElement.toStructuredJsonNode(): StructuredJsonNode =
    when (this) {
        is JsonNull -> {
            StructuredJsonNode.NullNode
        }

        is JsonPrimitive -> {
            if (isString) {
                StructuredJsonNode.StringNode(content)
            } else {
                val boolVal: Boolean? = booleanOrNull
                when {
                    boolVal != null -> StructuredJsonNode.BooleanNode(boolVal)
                    JSON_NUMBER_REGEX.matches(content) -> StructuredJsonNode.NumberNode(content)
                    else -> StructuredJsonNode.StringNode(content)
                }
            }
        }

        is JsonObject -> {
            StructuredJsonNode.ObjectNode(entries.map { (k, v) -> k to v.toStructuredJsonNode() })
        }

        is JsonArray -> {
            StructuredJsonNode.ArrayNode(map { it.toStructuredJsonNode() })
        }
    }

/** 使用两空格缩进将 [JsonElement] 编码为便于阅读的多行 JSON 文本。 */
public fun formatPrettyJsonElement(element: JsonElement): String = ContractPrettyJson.encodeToString(JsonElement.serializer(), element)

/** 将已知合法的 [JsonElement] 构建为 [StructuredJsonDocument]。 */
public fun parseStructuredJsonFromElement(element: JsonElement): StructuredJsonDocument {
    val resolved: JsonElement = unwrapEmbeddedJsonPrimitive(element)
    return StructuredJsonDocument(
        root = resolved.toStructuredJsonNode(),
        prettyText = formatPrettyJsonElement(resolved),
    )
}

/**
 * 解析并美化 JSON 字符串；支持自动解包单层转义嵌入的 JSON 对象或数组字符串。
 *
 * 解析失败时不抛出异常，返回 `root = null` 且 `prettyText` 保留原始文本以便回退查看。
 */
public fun parseStructuredJsonDocument(raw: String): StructuredJsonDocument {
    val trimmed: String = raw.trim()
    if (trimmed.isEmpty()) {
        return StructuredJsonDocument(root = null, prettyText = "")
    }
    val parsed: JsonElement =
        try {
            ContractJson.parseToJsonElement(trimmed)
        } catch (_: SerializationException) {
            return StructuredJsonDocument(root = null, prettyText = raw)
        } catch (_: IllegalArgumentException) {
            return StructuredJsonDocument(root = null, prettyText = raw)
        }
    if (parsed is JsonPrimitive && !parsed.isString && parsed.booleanOrNull == null && !JSON_NUMBER_REGEX.matches(parsed.content)) {
        return StructuredJsonDocument(root = null, prettyText = raw)
    }
    return parseStructuredJsonFromElement(parsed)
}

/** 将 JSON 字符串格式化为两空格缩进的多行文本；非合法 JSON 返回原文本。 */
public fun formatPrettyJson(raw: String): String = parseStructuredJsonDocument(raw).prettyText

private fun unwrapEmbeddedJsonPrimitive(element: JsonElement): JsonElement {
    if (element !is JsonPrimitive || !element.isString) return element
    val inner: String = element.content.trim()
    if (!(inner.startsWith("{") || inner.startsWith("["))) return element
    return try {
        val nested = ContractJson.parseToJsonElement(inner)
        if (nested is JsonObject || nested is JsonArray) nested else element
    } catch (_: SerializationException) {
        element
    } catch (_: IllegalArgumentException) {
        element
    }
}
