package io.github.chinokou.maipanel.core.form.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** JSON 值的文本表示；缺失与 null 为空串。 */
public fun JsonElement?.textValue(): String =
    when (this) {
        null, is JsonNull -> ""
        is JsonPrimitive -> content
        else -> toString()
    }

/** JSON 值的布尔表示；缺失与非布尔值时取 [fallback]。 */
public fun JsonElement?.booleanValue(fallback: Boolean = false): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: fallback

/** JSON 值的数值表示；缺失与不是数值时取 [fallback]。 */
public fun JsonElement?.numberValue(fallback: Double = 0.0): Double = (this as? JsonPrimitive)?.doubleOrNull ?: fallback

/** JSON 数组的字符串列表；缺失、非数组与非字符串元素都跳过。 */
public fun JsonElement?.stringList(): List<String> =
    (this as? JsonArray)
        .orEmpty()
        .mapNotNull { element ->
            val primitive: JsonPrimitive = element as? JsonPrimitive ?: return@mapNotNull null
            if (primitive.isString) primitive.content else null
        }

/** 数值的显示文字：整数不带小数点，其余保留必要的位数。 */
public fun Double.displayText(): String =
    if (this % 1.0 == 0.0 && this in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) {
        toInt().toString()
    } else {
        toString()
    }
