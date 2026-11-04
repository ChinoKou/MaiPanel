package io.github.chinokou.maipanel.core.contract.raw

import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.common.json.PrimitiveKind
import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecodingException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 原始 JSON 的解析结果。 */
public sealed interface RawJsonResult {
    /** 解析成功；[root] 保持对象键顺序与数字原文。 */
    public data class Parsed(
        public val root: MaiJsonNode,
    ) : RawJsonResult

    /**
     * 解析失败。
     *
     * [offset] 是输入字符串的 0 基字符下标，位置未知时为 -1；[path] 形如 `$.user.address[0].city`，
     * 未知时为 null；[message] 是面向用户的短描述。
     */
    public data class Invalid(
        public val offset: Int,
        public val path: String?,
        public val message: String,
    ) : RawJsonResult
}

/**
 * 把原始响应字节解析为 [MaiJsonNode]（docs/ARCHITECTURE.md §11.5、§11.6 第 9 条）。
 *
 * 解析使用 `core:contract` 的 [ContractJson]；`JsonDecodingException` 的位置、路径与短描述在这里
 * 转换成本项目的 [RawJsonResult.Invalid]。[SerializationException] 的其他分支与
 * `IllegalArgumentException` 属于编程错误，按原样抛出（`AGENTS.md` §5.1）。
 *
 * 本函数是纯函数，调用方在计算调度器上执行它。
 */
@OptIn(ExperimentalSerializationApi::class) // JsonDecodingException 的 offset、path 与 shortMessage 仍是实验 API。
public fun parseRawJson(bytes: ByteArray): RawJsonResult {
    val text: String = bytes.decodeToString()
    return try {
        RawJsonResult.Parsed(root = toNode(ContractJson.parseToJsonElement(text)))
    } catch (error: JsonDecodingException) {
        RawJsonResult.Invalid(
            offset = error.offset,
            path = error.path,
            message = error.shortMessage,
        )
    }
}

private const val JSON_NULL_TEXT: String = "null"
private const val JSON_TRUE_TEXT: String = "true"
private const val JSON_FALSE_TEXT: String = "false"

/** 把解析出的元素转换成界面模型；对象与数组保持文档顺序。 */
private fun toNode(element: JsonElement): MaiJsonNode =
    when (element) {
        is JsonObject -> {
            MaiJsonNode.Object(
                entries =
                    element.entries.map { (key, value) ->
                        MaiJsonNode.Object.Entry(key = key, value = toNode(value))
                    },
            )
        }

        is JsonArray -> {
            MaiJsonNode.Array(items = element.map(::toNode))
        }

        is JsonNull -> {
            MaiJsonNode.Primitive(text = JSON_NULL_TEXT, kind = PrimitiveKind.Null)
        }

        is JsonPrimitive -> {
            MaiJsonNode.Primitive(text = element.content, kind = element.primitiveKind())
        }
    }

/** 字符串按 `isString` 判定，其余原始值按字面量判定。 */
private fun JsonPrimitive.primitiveKind(): PrimitiveKind =
    when {
        isString -> PrimitiveKind.String
        content == JSON_TRUE_TEXT || content == JSON_FALSE_TEXT -> PrimitiveKind.Boolean
        else -> PrimitiveKind.Number
    }
