package io.github.chinokou.maipanel.core.contract.error

import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 错误响应体的解析结果；两项都可为空（docs/ARCHITECTURE.md §6.4 的错误模型）。 */
public data class ParsedError(
    val message: String?,
    val fieldErrors: List<FieldError>,
)

/**
 * 解析 FastAPI 形态的错误响应体（docs/ARCHITECTURE.md §6.4）。
 *
 * 错误响应体不可信：不是 JSON、没有 `detail` 或 `detail` 为其他形态时返回空结果，不抛出。
 * `detail` 为字符串时作为消息；为数组时逐项取 `loc`、`msg`、`type`，`loc` 的数字段写成十进制文字。
 */
public fun parseErrorBody(text: String): ParsedError {
    val root: JsonElement =
        try {
            ContractJson.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return ParsedError(message = null, fieldErrors = emptyList())
        }
    val detail: JsonElement = (root as? JsonObject)?.get(DETAIL) ?: return ParsedError(null, emptyList())
    return when (detail) {
        is JsonPrimitive -> {
            if (detail.isString) {
                ParsedError(message = detail.content, fieldErrors = emptyList())
            } else {
                ParsedError(message = null, fieldErrors = emptyList())
            }
        }

        is JsonArray -> {
            ParsedError(message = null, fieldErrors = detail.map(::parseFieldError))
        }

        else -> {
            ParsedError(message = null, fieldErrors = emptyList())
        }
    }
}

private const val DETAIL: String = "detail"
private const val LOCATIONS: String = "loc"
private const val MESSAGE: String = "msg"
private const val TYPE: String = "type"

/** 解析错误响应体的一项 `detail`；形态不符合时返回空位置与空消息。 */
internal fun parseFieldError(element: JsonElement): FieldError {
    val item: JsonObject = element as? JsonObject ?: return FieldError(emptyList(), "", null)
    val location: List<String> = (item[LOCATIONS] as? JsonArray).orEmpty().mapNotNull(::locationSegment)
    return FieldError(
        location = location,
        message = (item[MESSAGE] as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content ?: "",
        type = (item[TYPE] as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content,
    )
}

/** `loc` 的一段：字符串原样，数字取十进制文字，其他形态忽略。 */
private fun locationSegment(element: JsonElement): String? =
    when (element) {
        is JsonNull -> null
        is JsonPrimitive -> element.content
        else -> null
    }
